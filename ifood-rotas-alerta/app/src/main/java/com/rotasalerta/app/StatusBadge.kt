package com.rotasalerta.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun StatusBadge(isEnabled: Boolean) {
    val bgColor = if (isEnabled) Color(0xFFDFF6DD) else Color(0xFFFDE7E9)
    val textColor = if (isEnabled) Color(0xFF107C10) else Color(0xFFA80000)
    val label = if (isEnabled) {
        "SERVIÇO ATIVO: Pronto para ler e clicar"
    } else {
        "SERVIÇO DESATIVADO: Ative na Acessibilidade"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp)
        )
    }
}
