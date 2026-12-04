package com.rotasalerta.app.domain

object RouteParser {
    // Pré-compilados: nenhuma Regex é criada durante a detecção.
    private val summary = Regex(
        """R\$\s*(\d+[.,]\d{2})\s*[•·\-]?\s*(\d+[.,]\d+)\s*km(?:\s*em\s*(\d+)\s*min)?""",
        RegexOption.IGNORE_CASE
    )
    private val fare = Regex("""R\$\s*(\d+[.,]\d{2})""", RegexOption.IGNORE_CASE)
    private val distance = Regex("""(\d+[.,]\d+)\s*km""", RegexOption.IGNORE_CASE)
    private val duration = Regex("""em\s*(\d+)\s*min""", RegexOption.IGNORE_CASE)

    private fun num(s: String): Double? = s.replace(",", ".").toDoubleOrNull()

    fun parse(texts: List<String>): RouteOffer? {
        if (texts.isEmpty()) return null
        val joined = texts.joinToString("\n")

        // 1) Linha completa: "R$ 7,00 • 1,33 km em 13 min"
        for (t in texts) {
            val m = summary.find(t) ?: continue
            val f = num(m.groupValues[1]) ?: continue
            val d = num(m.groupValues[2]) ?: continue
            return RouteOffer(f, d, m.groupValues[3].toIntOrNull() ?: 0, joined)
        }

        // 2) Valor e km em TextViews separados
        val fm = fare.find(joined) ?: return null
        val dm = distance.find(joined) ?: return null
        val f = num(fm.groupValues[1]) ?: return null
        val d = num(dm.groupValues[1]) ?: return null
        val mins = duration.find(joined)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return RouteOffer(f, d, mins, joined)
    }
}
