package com.rotasalerta.app

data class RouteOffer(
    val fare: Double,
    val distanceKm: Double,
    val durationMin: Int,
    val establishment: String,
    val fullTextDump: String
) {
    val pricePerKm: Double
        get() = if (distanceKm > 0.0) fare / distanceKm else 0.0
}

object RouteParser {
    private val summaryRegex = Regex(
        """R\$\s*(\d+[.,]\d{2})\s*[•·\-]?\s*(\d+[.,]\d+)\s*km(?:\s*em\s*(\d+)\s*min)?""",
        RegexOption.IGNORE_CASE
    )
    private val fareRegex = Regex("""R\$\s*(\d+[.,]\d{2})""", RegexOption.IGNORE_CASE)
    private val distanceRegex = Regex("""(\d+[.,]\d+)\s*km""", RegexOption.IGNORE_CASE)
    private val durationRegex = Regex("""em\s*(\d+)\s*min""", RegexOption.IGNORE_CASE)

    fun parse(texts: List<String>): RouteOffer? {
        if (texts.isEmpty()) return null
        val joined = texts.joinToString("\n")

        // Tenta primeiro casar a linha completa: "R$ 7,00 • 1,33 km em 13 min"
        val summaryIndex = texts.indexOfFirst { summaryRegex.containsMatchIn(it) }
        if (summaryIndex >= 0) {
            val match = summaryRegex.find(texts[summaryIndex])!!
            val fare = match.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
            val distance = match.groupValues[2].replace(",", ".").toDoubleOrNull() ?: return null
            val duration = match.groupValues[3].toIntOrNull() ?: 0
            val establishment = texts.getOrNull(summaryIndex + 1) ?: "Estabelecimento"

            return RouteOffer(
                fare = fare,
                distanceKm = distance,
                durationMin = duration,
                establishment = establishment,
                fullTextDump = joined
            )
        }

        // Fallback caso o iFood quebre valor e km em TextViews separados
        val fareMatch = fareRegex.find(joined) ?: return null
        val distMatch = distanceRegex.find(joined) ?: return null
        val durMatch = durationRegex.find(joined)

        val fare = fareMatch.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
        val distance = distMatch.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
        val duration = durMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0

        return RouteOffer(
            fare = fare,
            distanceKm = distance,
            durationMin = duration,
            establishment = "Oferta iFood",
            fullTextDump = joined
        )
    }
}
