package com.rotasalerta.app.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.rotasalerta.app.action.Alerter
import com.rotasalerta.app.action.ClickExecutor
import com.rotasalerta.app.action.ClickMethod
import com.rotasalerta.app.capture.ScreenReader
import com.rotasalerta.app.core.EventLog
import com.rotasalerta.app.core.ServiceState
import com.rotasalerta.app.data.SettingsRepository
import com.rotasalerta.app.domain.FilterSettings
import com.rotasalerta.app.domain.RouteEvaluator
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pipeline: evento -> (coalescência) -> leitura -> decisão -> clique -> alerta/log.
 * Tudo roda numa HandlerThread de prioridade alta, fora da UI thread do serviço.
 */
class RouteMonitor(private val service: AccessibilityService) {

    companion object {
        private const val MIN_GAP_MS = 400L
        private const val SAME_OFFER_COOLDOWN_MS = 1500L
        private const val VERIFY_DELAY_MS = 500L
        private const val HOUR_MS = 3_600_000L
    }

    private val thread = HandlerThread("route-monitor", Process.THREAD_PRIORITY_URGENT_DISPLAY).also { it.start() }
    private val handler = Handler(thread.looper)
    private val pending = AtomicBoolean(false)

    private val reader = ScreenReader()
    private val clicker = ClickExecutor(service)

    // Estado acessado apenas pela thread do monitor.
    private var lastClickAt = 0L
    private var lastClickSig = ""
    private val rejectedSeen = HashSet<String>()
    private var rateLimitLogged = false
    private val clickHistory = ArrayDeque<Long>()

    /** Chamado na thread principal; faz o mínimo possível. Eventos em rajada viram UMA leitura. */
    fun onEvent(eventUptime: Long) {
        if (!pending.compareAndSet(false, true)) return
        handler.post {
            pending.set(false)
            safely("process") { process(eventUptime) }
        }
    }

    fun shutdown() {
        handler.removeCallbacksAndMessages(null)
        thread.quitSafely()
    }

    private inline fun safely(where: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            EventLog.error(where, t)
        }
    }

    private fun process(eventAt: Long) {
        val s = SettingsRepository.current()
        if (!s.monitorEnabled || s.paused) return
        val root = service.rootInActiveWindow ?: return

        ServiceState.busySince = SystemClock.uptimeMillis()
        try {
            handle(root, s, eventAt)
        } finally {
            ServiceState.busySince = 0L
        }
    }

    private fun handle(root: AccessibilityNodeInfo, s: FilterSettings, eventAt: Long) {
        val readStart = SystemClock.uptimeMillis()
        val candidates = reader.read(root)
        if (candidates.isEmpty()) return
        val readMs = SystemClock.uptimeMillis() - readStart

        // Avalia TODAS as ofertas visíveis na lista e escolhe a melhor (maior R$/km) entre as aprovadas.
        var best: ScreenReader.Candidate? = null
        var bestDecideMs = 0L
        for (cand in candidates) {
            val o = cand.offer
            val decideStart = SystemClock.uptimeMillis()
            val decision = RouteEvaluator.evaluate(o, s)
            val dMs = SystemClock.uptimeMillis() - decideStart

            if (!decision.accept) {
                // Loga cada oferta recusada uma única vez (evita spam quando a lista tem várias).
                if (rejectedSeen.add(o.signature)) {
                    if (rejectedSeen.size > 100) rejectedSeen.clear()
                    EventLog.status("Ignorada: R$ %.2f | %.2f km (%s)".format(o.fare, o.distanceKm, decision.reason))
                    EventLog.log(
                        "REJECT",
                        "fare" to o.fare, "km" to o.distanceKm, "per_km" to o.pricePerKm,
                        "reason" to decision.reason
                    )
                }
                continue
            }
            if (best == null || o.pricePerKm > best.offer.pricePerKm) {
                best = cand
                bestDecideMs = dMs
            }
        }

        val c = best ?: return
        val offer = c.offer
        val sig = offer.signature
        val decideMs = bestDecideMs

        val now = SystemClock.uptimeMillis()
        if (now - lastClickAt < MIN_GAP_MS) return
        if (sig == lastClickSig && now - lastClickAt < SAME_OFFER_COOLDOWN_MS) return
        if (!allowedByRateLimit(s)) return

        if (!s.autoClickEnabled) {
            lastClickAt = now
            lastClickSig = sig
            Alerter.notifyMatch(service)
            EventLog.status("ALERTA (sem clique): R$ %.2f | %.2f km".format(offer.fare, offer.distanceKm))
            EventLog.log(
                "ALERT_ONLY",
                "fare" to offer.fare, "km" to offer.distanceKm,
                "offers_on_screen" to candidates.size,
                "detect_ms" to (readStart - eventAt), "read_ms" to readMs, "decide_ms" to decideMs
            )
            return
        }

        val method = clicker.click(c.button)
        val clickedAt = SystemClock.uptimeMillis()
        val ok = method != ClickMethod.FAILED

        if (ok) {
            lastClickAt = now
            lastClickSig = sig
            clickHistory.addLast(System.currentTimeMillis())
            ServiceState.acceptCount++
            EventLog.status(
                "ACEITA! R$ %.2f | %.2f km (R$ %.2f/km) em %d ms".format(
                    offer.fare, offer.distanceKm, offer.pricePerKm, clickedAt - eventAt
                )
            )
        } else {
            EventLog.status("Match, mas o botão 'Gerar Rota' não respondeu.")
        }

        EventLog.log(
            if (ok) "ACCEPT" else "CLICK_FAILED",
            "fare" to offer.fare, "km" to offer.distanceKm, "per_km" to offer.pricePerKm,
            "method" to method.name,
            "offers_on_screen" to candidates.size,
            "detect_ms" to (readStart - eventAt),   // evento -> início da leitura
            "read_ms" to readMs,                    // leitura da tela
            "decide_ms" to decideMs,                // avaliação dos filtros
            "click_ms" to (clickedAt - now),        // execução do clique
            "total_ms" to (clickedAt - eventAt)     // evento -> clique
        )

        Alerter.notifyMatch(service)
        if (method == ClickMethod.NODE_ACTION) {
            handler.postDelayed({ safely("verify") { verify(sig) } }, VERIFY_DELAY_MS)
        }
    }

    /** Se o botão continua na tela depois do ACTION_CLICK, o app o ignorou: repete por gesto (1x). */
    private fun verify(sig: String) {
        val s = SettingsRepository.current()
        if (!s.monitorEnabled || s.paused) return
        val root = service.rootInActiveWindow ?: return
        val still = reader.read(root).firstOrNull { it.offer.signature == sig } ?: return
        val dispatched = clicker.tap(still.button)
        EventLog.log("RETRY_GESTURE", "sig" to sig, "dispatched" to dispatched)
    }

    private fun allowedByRateLimit(s: FilterSettings): Boolean {
        val cutoff = System.currentTimeMillis() - HOUR_MS
        while (clickHistory.isNotEmpty() && clickHistory.first() < cutoff) clickHistory.removeFirst()
        if (clickHistory.size >= s.maxClicksPerHour) {
            if (!rateLimitLogged) {
                rateLimitLogged = true
                EventLog.status("Limite de aceites por hora atingido (${s.maxClicksPerHour}).")
                EventLog.log("RATE_LIMIT", "limit" to s.maxClicksPerHour)
            }
            return false
        }
        rateLimitLogged = false
        return true
    }
}
