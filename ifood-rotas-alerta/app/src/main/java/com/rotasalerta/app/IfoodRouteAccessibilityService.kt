package com.rotasalerta.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class IfoodRouteAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastClickTimestamp = 0L
    private var lastOfferSignature = ""

    companion object {
        private const val CLICK_COOLDOWN_MS = 2500L

        @Volatile
        var lastLogMessage: String = "Aguardando tela 'ROTAS DISPONÍVEIS' do iFood..."
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val rootNode = rootInActiveWindow ?: return
        val settings = AppSettings.load(this)
        if (!settings.monitorEnabled) return

        val texts = mutableListOf<String>()
        collectTexts(rootNode, texts)

        val isRoutesScreen = texts.any {
            it.contains("ROTAS DISPONÍVEIS", ignoreCase = true) ||
                it.contains("Escolha a melhor rota pra você", ignoreCase = true)
        }
        if (!isRoutesScreen) return

        val offer = RouteParser.parse(texts) ?: return
        val signature = "${offer.fare}_${offer.distanceKm}_${offer.establishment}"

        if (!RouteFilter.matches(offer, settings)) {
            if (signature != lastOfferSignature) {
                lastOfferSignature = signature
                lastLogMessage = "Ignorada: R$ %.2f | %.2f km (R$ %.2f/km)".format(
                    offer.fare, offer.distanceKm, offer.pricePerKm
                )
            }
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastClickTimestamp < CLICK_COOLDOWN_MS) return

        lastClickTimestamp = now
        lastOfferSignature = signature

        Alerter.notifyMatch(this)

        if (settings.autoClickEnabled) {
            val clicked = clickGenerateRouteButton(rootNode)
            lastLogMessage = if (clicked) {
                "ACEITA! R$ %.2f | %.2f km (R$ %.2f/km)".format(
                    offer.fare, offer.distanceKm, offer.pricePerKm
                )
            } else {
                "Match encontrado, mas botão 'Gerar Rota' não respondeu."
            }
        } else {
            lastLogMessage = "ALERTA (sem clique): R$ %.2f | %.2f km".format(
                offer.fare, offer.distanceKm
            )
        }
    }

    private fun collectTexts(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null) return
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            collectTexts(node.getChild(i), out)
        }
    }

    private fun clickGenerateRouteButton(rootNode: AccessibilityNodeInfo): Boolean {
        val targetNode = findNodeByExactText(rootNode, "Gerar Rota") ?: return false

        // 1. Tenta clique de acessibilidade no nó ou nos containers pais
        var current: AccessibilityNodeInfo? = targetNode
        while (current != null) {
            if (current.isClickable) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
            }
            current = current.parent
        }

        // 2. Fallback: toque físico simulado nas coordenadas do botão
        val bounds = Rect()
        targetNode.getBoundsInScreen(bounds)
        if (!bounds.isEmpty) {
            return performTapGesture(bounds.exactCenterX(), bounds.exactCenterY())
        }

        return false
    }

    private fun findNodeByExactText(node: AccessibilityNodeInfo?, target: String): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString()?.trim() ?: ""
        val desc = node.contentDescription?.toString()?.trim() ?: ""
        if (text.equals(target, ignoreCase = true) || desc.equals(target, ignoreCase = true)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findNodeByExactText(node.getChild(i), target)
            if (found != null) return found
        }
        return null
    }

    private fun performTapGesture(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, handler)
    }

    override fun onInterrupt() {
        lastLogMessage = "Serviço de acessibilidade interrompido."
    }
}
