package com.rotasalerta.app.capture

import android.view.accessibility.AccessibilityNodeInfo
import com.rotasalerta.app.domain.RouteOffer
import com.rotasalerta.app.domain.RouteParser

/**
 * Leitura da tela com custo mínimo:
 *  1. "Porta de entrada": findAccessibilityNodeInfosByText("Gerar Rota") faz a busca no lado do app
 *     alvo. Se não há botão, sai na hora, sem percorrer a árvore (antes: árvore inteira a cada evento).
 *  2. Só então confirma que é a tela de rotas e lê o cartão do botão.
 *  3. A oferta é lida do cartão do próprio botão (menor ancestral que contém o resumo "R$ • km"),
 *     então o clique vai para a oferta que foi avaliada, mesmo com várias ofertas na tela.
 */
class ScreenReader {

    data class Candidate(val button: AccessibilityNodeInfo, val offer: RouteOffer)

    companion object {
        const val BUTTON_TEXT = "Gerar Rota"
        private const val SCREEN_TITLE = "ROTAS DISPONÍVEIS"
        private const val SCREEN_SUBTITLE = "Escolha a melhor rota pra você"
        private const val MAX_CLIMB = 6
        private const val MAX_NODES = 120
    }

    fun read(root: AccessibilityNodeInfo): List<Candidate> {
        val matches = root.findAccessibilityNodeInfosByText(BUTTON_TEXT)
        if (matches.isNullOrEmpty()) return emptyList()

        val buttons = matches.filter { n ->
            BUTTON_TEXT.equals(n.text?.toString()?.trim(), ignoreCase = true) ||
                BUTTON_TEXT.equals(n.contentDescription?.toString()?.trim(), ignoreCase = true)
        }
        if (buttons.isEmpty()) return emptyList()
        if (!isRoutesScreen(root)) return emptyList()

        val out = ArrayList<Candidate>(buttons.size)
        for (b in buttons) {
            val offer = findOfferForButton(b) ?: continue
            out.add(Candidate(b, offer))
        }
        return out
    }

    private fun isRoutesScreen(root: AccessibilityNodeInfo): Boolean =
        !root.findAccessibilityNodeInfosByText(SCREEN_TITLE).isNullOrEmpty() ||
            !root.findAccessibilityNodeInfosByText(SCREEN_SUBTITLE).isNullOrEmpty()

    private fun findOfferForButton(button: AccessibilityNodeInfo): RouteOffer? {
        var node: AccessibilityNodeInfo? = button.parent
        var depth = 0
        while (node != null && depth < MAX_CLIMB) {
            val texts = ArrayList<String>(16)
            collect(node, texts, intArrayOf(MAX_NODES))
            val offer = RouteParser.parse(texts)
            if (offer != null) return offer
            node = node.parent
            depth++
        }
        return null
    }

    private fun collect(node: AccessibilityNodeInfo?, out: MutableList<String>, budget: IntArray) {
        if (node == null || budget[0] <= 0) return
        budget[0]--
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            collect(node.getChild(i), out, budget)
        }
    }
}
