package com.rotasalerta.app

object RouteFilter {
    fun matches(offer: RouteOffer, settings: FilterSettings): Boolean {
        if (offer.fare < settings.minFare) return false
        if (offer.distanceKm > settings.maxDistanceKm) return false
        if (offer.pricePerKm < settings.minPerKm) return false

        val blockedList = settings.blockedKeywords
            .split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        if (blockedList.isNotEmpty()) {
            val haystack = offer.fullTextDump.lowercase()
            if (blockedList.any { keyword -> haystack.contains(keyword) }) {
                return false
            }
        }

        return true
    }
}
