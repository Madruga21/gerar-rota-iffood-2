package com.rotasalerta.app.core

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * Log local estruturado (JSON por linha) em filesDir/events.log, com rotação em 512 KB.
 * A escrita em disco acontece numa thread própria, então nunca atrasa a detecção/clique.
 */
object EventLog {
    private const val TAG = "RotasAlerta"
    private const val FILE = "events.log"
    private const val MAX_BYTES = 512 * 1024L
    private const val RING_SIZE = 60

    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "event-log").apply { isDaemon = true }
    }
    private val ring = ArrayDeque<String>()
    @Volatile private var dir: File? = null

    /** Texto curto para mostrar na tela inicial. */
    @Volatile var lastSummary: String = "Aguardando tela de rotas do iFood..."
        private set

    fun init(context: Context) {
        if (dir == null) dir = context.applicationContext.filesDir
    }

    fun status(text: String) {
        lastSummary = text
    }

    fun log(type: String, vararg fields: Pair<String, Any?>) {
        val line = build(type, fields)
        synchronized(ring) {
            ring.addLast(line)
            while (ring.size > RING_SIZE) ring.removeFirst()
        }
        io.execute { append(line) }
    }

    /** Usado no handler de crash: precisa gravar antes do processo morrer. */
    fun logBlocking(type: String, vararg fields: Pair<String, Any?>) {
        append(build(type, fields))
    }

    fun error(where: String, t: Throwable) {
        Log.e(TAG, "Erro em $where", t)
        log(
            "ERROR",
            "where" to where,
            "type" to t.javaClass.simpleName,
            "msg" to t.message,
            "stack" to Log.getStackTraceString(t).take(800)
        )
    }

    fun recent(n: Int): List<String> = synchronized(ring) { ring.toList().takeLast(n) }

    private fun build(type: String, fields: Array<out Pair<String, Any?>>): String {
        val json = JSONObject()
        json.put("t", System.currentTimeMillis())
        json.put("type", type)
        for ((k, v) in fields) json.put(k, v)
        return json.toString()
    }

    private fun append(line: String) {
        try {
            val d = dir ?: return
            val f = File(d, FILE)
            if (f.length() > MAX_BYTES) f.renameTo(File(d, "events.1.log"))
            f.appendText(line + "\n")
        } catch (_: Throwable) {
        }
    }
}
