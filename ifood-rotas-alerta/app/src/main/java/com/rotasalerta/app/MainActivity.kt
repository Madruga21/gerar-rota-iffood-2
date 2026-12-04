package com.rotasalerta.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val initial = remember { AppSettings.load(context) }

    var minFareText by remember { mutableStateOf(initial.minFare.toString()) }
    var minPerKmText by remember { mutableStateOf(initial.minPerKm.toString()) }
    var maxDistanceText by remember { mutableStateOf(initial.maxDistanceKm.toString()) }
    var blockedKeywords by remember { mutableStateOf(initial.blockedKeywords) }
    var monitorEnabled by remember { mutableStateOf(initial.monitorEnabled) }
    var autoClickEnabled by remember { mutableStateOf(initial.autoClickEnabled) }

    var serviceActive by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var statusLog by remember { mutableStateOf(IfoodRouteAccessibilityService.lastLogMessage) }

    LaunchedEffect(Unit) {
        while (true) {
            serviceActive = isAccessibilityEnabled(context)
            statusLog = IfoodRouteAccessibilityService.lastLogMessage
            delay(1000L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Auto Aceite - Rotas iFood",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        StatusBadge(isEnabled = serviceActive)

        Button(
            onClick = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (serviceActive) "Gerenciar Acessibilidade" else "Ativar Acessibilidade do App")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Monitoramento ativo", fontWeight = FontWeight.Medium)
                    Switch(
                        checked = monitorEnabled,
                        onCheckedChange = { monitorEnabled = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clicar em 'Gerar Rota'", fontWeight = FontWeight.Medium)
                        Text(
                            text = if (autoClickEnabled) "Modo Automático (aceita sozinho)" else "Modo Apenas Alerta (não clica)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = autoClickEnabled,
                        onCheckedChange = { autoClickEnabled = it }
                    )
                }
            }
        }

        OutlinedTextField(
            value = minFareText,
            onValueChange = { minFareText = it },
            label = { Text("Valor mínimo da corrida (R$)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = minPerKmText,
            onValueChange = { minPerKmText = it },
            label = { Text("Mínimo por km (R$/km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = maxDistanceText,
            onValueChange = { maxDistanceText = it },
            label = { Text("Distância máxima total (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = blockedKeywords,
            onValueChange = { blockedKeywords = it },
            label = { Text("Bairros/palavras bloqueadas (vírgula)") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val updated = FilterSettings(
                    minFare = minFareText.replace(",", ".").toDoubleOrNull() ?: 7.0,
                    minPerKm = minPerKmText.replace(",", ".").toDoubleOrNull() ?: 2.0,
                    maxDistanceKm = maxDistanceText.replace(",", ".").toDoubleOrNull() ?: 5.0,
                    blockedKeywords = blockedKeywords,
                    monitorEnabled = monitorEnabled,
                    autoClickEnabled = autoClickEnabled
                )
                AppSettings.save(context, updated)
                Toast.makeText(context, "Configurações salvas!", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Salvar Regras")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Último evento:", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = statusLog, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val expectedService = "${context.packageName}/${IfoodRouteAccessibilityService::class.java.canonicalName}"
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
        if (splitter.next().equals(expectedService, ignoreCase = true)) {
            return true
        }
    }
    return false
}
