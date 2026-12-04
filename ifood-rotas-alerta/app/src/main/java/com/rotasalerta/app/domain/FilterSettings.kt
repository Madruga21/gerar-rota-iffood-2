package com.rotasalerta.app.domain

data class FilterSettings(
    val minFare: Double = 7.00,
    val minPerKm: Double = 2.00,
    val maxDistanceKm: Double = 5.0,
    val blockedKeywords: String = "",
    val monitorEnabled: Boolean = true,
    val autoClickEnabled: Boolean = true,
    /** Botão rápido de pausa (também na notificação). */
    val paused: Boolean = false,
    /** Trava de segurança: máximo de cliques automáticos por hora. */
    val maxClicksPerHour: Int = 30
) {
    /** Pré-computado uma vez, não a cada avaliação. */
    val blockedList: List<String> = blockedKeywords
        .split(",")
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
}
