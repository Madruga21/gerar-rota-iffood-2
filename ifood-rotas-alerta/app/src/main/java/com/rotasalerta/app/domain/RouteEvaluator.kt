package com.rotasalerta.app.domain

data class Decision(val accept: Boolean, val reason: String)

/** Função pura, sem I/O e sem Android: decide em microssegundos e é fácil de testar. */
object RouteEvaluator {
    fun evaluate(o: RouteOffer, s: FilterSettings): Decision {
        if (o.fare < s.minFare) return Decision(false, "valor %.2f < mínimo %.2f".format(o.fare, s.minFare))
        if (o.distanceKm > s.maxDistanceKm) return Decision(false, "dist %.2f > máx %.2f".format(o.distanceKm, s.maxDistanceKm))
        if (o.pricePerKm < s.minPerKm) return Decision(false, "R$/km %.2f < mínimo %.2f".format(o.pricePerKm, s.minPerKm))

        if (s.blockedList.isNotEmpty()) {
            val hay = o.rawText.lowercase()
            val hit = s.blockedList.firstOrNull { hay.contains(it) }
            if (hit != null) return Decision(false, "palavra bloqueada: $hit")
        }
        return Decision(true, "passou nos filtros")
    }
}
