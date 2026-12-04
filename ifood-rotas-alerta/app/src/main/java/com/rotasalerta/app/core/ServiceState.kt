package com.rotasalerta.app.core

/** Estado compartilhado (mesmo processo) entre serviço de acessibilidade, watchdog e UI. */
object ServiceState {
    @Volatile var connected = false
    @Volatile var connectedAtUptime = 0L
    @Volatile var lastEventUptime = 0L
    /** != 0 enquanto uma leitura/decisão está em andamento (o watchdog detecta travas). */
    @Volatile var busySince = 0L
    @Volatile var acceptCount = 0
}
