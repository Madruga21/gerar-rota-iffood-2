package com.rotasalerta.app.domain

data class RouteOffer(
    val fare: Double,
    val distanceKm: Double,
    val durationMin: Int,
    val rawText: String
) {
    val pricePerKm: Double
        get() = if (distanceKm > 0.0) fare / distanceKm else 0.0

    val signature: String
        get() = "${fare}_${distanceKm}_$durationMin"
}
