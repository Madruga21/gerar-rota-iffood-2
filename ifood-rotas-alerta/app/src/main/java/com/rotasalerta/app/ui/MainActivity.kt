package com.rotasalerta.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import com.rotasalerta.app.core.EventLog
import com.rotasalerta.app.core.ServiceState
import com.rotasalerta.app.data.SettingsRepository
import com.rotasalerta.app.domain.FilterSettings
import com.rotasalerta.app.service.AccessibilityRecovery
import com.rotasalerta.app.service.WatchdogService
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val initial = remember { SettingsRepository.current() }

    var minFareText by remember { mutableStateOf(initial.minFare.toString()) }
    var minPerKmText by remember { mutableStateOf(initial.minPerKm.toString()) }
    var maxDistanceText by remember { mutableStateOf(initial.maxDistanceKm.toString()) }
    var maxClicksText by remember { mutableStateOf(initial.maxClicksPerHour.toString()) }
    var blockedKeywords by remember { mutableStateOf(initial.blockedKeywords) }
    var monitorEnabled by remember { mutableStateOf(initial.monitorEnabled) }
    var autoClickEnabled by remember { mutableStateOf(initial.autoClickEnabled) }

    var paused by remember { mutableStateOf(initial.paused) }
    var a11yEnabled by remember { mutableStateOf(AccessibilityRecovery.isEnabled(context)) }
    var a11yConnected by remember { mutableStateOf(ServiceState.connected) }
    var batteryOk by remember { mutableStateOf(BatterySettings.isIgnoringOptimizations(context)) }
    var status by remember { mutableStateOf(EventLog.lastSummary) }
    var accepts by remember { mutableStateOf(ServiceState.acceptCount) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(Unit) {
        WatchdogService.start(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        while (true) {
            a11yEnabled = AccessibilityRecovery.isEnabled(context)
            a11yConnected = ServiceState.connected
            batteryOk = BatterySettings.isIgnoringOptimizations(context)
            paused = SettingsRepository.current().paused
            status = EventLog.lastSummary
            accepts = ServiceState.acceptCount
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
        Text("Auto Aceite - Rotas iFood", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        when {
            !a11yEnabled -> StatusBadge("SERVIÇO DESATIVADO: ative na Acessibilidade", false)
            !a11yConnected -> StatusBadge("ATIVADO, MAS SEM CONEXÃO: aguarde ou reinicie o serviço", false)
            paused -> StatusBadge("PAUSADO (nenhum clique será feito)", false)
            else -> StatusBadge("SERVIÇO ATIVO · aceites nesta sessão: $accepts", true)
        }

        // Botão rápido de pausa
        Button(
            onClick = { SettingsRepository.setPaused(!paused); paused = !paused },
            modifier = Modifier.fillMaxWidth(),
            colors = if (paused) ButtonDefaults.buttonColors()
            else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Text(if (paused) "RETOMAR" else "PAUSAR AGORA")
        }

        Button(
            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (a11yEnabled) "Gerenciar Acessibilidade" else "Ativar Acessibilidade do App")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Monitoramento ativo", fontWeight = FontWeight.Medium)
                    Switch(checked = monitorEnabled, onCheckedChange = { monitorEnabled = it })
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Clicar em 'Gerar Rota'", fontWeight = FontWeight.Medium)
                        Text(
                            if (autoClickEnabled) "Modo Automático (aceita sozinho)" else "Modo Apenas Alerta (não clica)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = autoClickEnabled, onCheckedChange = { autoClickEnabled = it })
                }
            }
        }

        OutlinedTextField(
            value = minFareText, onValueChange = { minFareText = it },
            label = { Text("Valor mínimo da corrida (R$)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = minPerKmText, onValueChange = { minPerKmText = it },
            label = { Text("Mínimo por km (R$/km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = maxDistanceText, onValueChange = { maxDistanceText = it },
            label = { Text("Distância máxima total (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = maxClicksText, onValueChange = { maxClicksText = it },
            label = { Text("Trava: máximo de aceites por hora") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = blockedKeywords, onValueChange = { blockedKeywords = it },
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
                    autoClickEnabled = autoClickEnabled,
                    paused = SettingsRepository.current().paused,
                    maxClicksPerHour = (maxClicksText.toIntOrNull() ?: 30).coerceIn(1, 500)
                )
                SettingsRepository.save(updated)
                Toast.makeText(context, "Configurações salvas!", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Salvar Regras") }

        // ---- Estabilidade ----
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Estabilidade (evita ter que ligar/desligar)", fontWeight = FontWeight.Bold)
                Text(
                    if (batteryOk) "✔ Bateria: sem restrições" else "✖ Bateria: o Android pode matar o app",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!batteryOk) {
                    OutlinedButton(
                        onClick = { BatterySettings.requestIgnoreOptimizations(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Permitir uso sem restrição de bateria") }
                }
                OutlinedButton(
                    onClick = {
                        val found = BatterySettings.openOemAutostart(context)
                        if (!found) Toast.makeText(
                            context,
                            "Abra Bateria > Sem restrições e ative 'Início automático' manualmente.",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Início automático / bateria do fabricante") }
                Text(
                    if (AccessibilityRecovery.canWriteSecureSettings(context))
                        "✔ Reinício automático da acessibilidade: liberado"
                    else "• Reinício automático: opcional (requer comando ADB, veja o README)",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // ---- Log ----
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Último evento:", fontWeight = FontWeight.Bold)
                Text(status, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("log", EventLog.recent(40).joinToString("\n")))
                        Toast.makeText(context, "Últimos eventos copiados", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Copiar últimos eventos (log)") }
            }
        }
    }
}
