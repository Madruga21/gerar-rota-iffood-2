# Auto Aceite - Rotas iFood (v3)

## Estrutura
```
app/src/main/java/com/rotasalerta/app/
├── RotasApp.kt                      # init + handler global de crash (grava em disco)
├── core/        EventLog, ServiceState          # logs estruturados + estado compartilhado
├── domain/      RouteOffer, RouteParser, RouteEvaluator, FilterSettings   # regras puras
├── data/        SettingsRepository              # configurações em memória (sem disco no caminho crítico)
├── capture/     ScreenReader                    # leitura rápida da tela
├── action/      ClickExecutor, Alerter          # clique (ACTION_CLICK -> gesto) e alerta
├── service/     IfoodRouteAccessibilityService, RouteMonitor, WatchdogService,
│                AccessibilityRecovery, ControlReceiver, BootReceiver
└── ui/          MainActivity, StatusBadge, BatterySettings
```

## Log
Arquivo: `/data/data/com.rotasalerta.app/files/events.log` (JSON por linha). Use o botão
"Copiar últimos eventos" no app. Campos de tempo em ms: `detect_ms`, `read_ms`, `decide_ms`,
`click_ms`, `total_ms` (evento -> clique).

## Reinício automático da acessibilidade (opcional, recomendado)
Conecte o celular com Depuração USB e rode uma vez:
```
adb shell pm grant com.rotasalerta.app android.permission.WRITE_SECURE_SETTINGS
```
Com isso o watchdog faz sozinho o "desligar e ligar" se o serviço perder a conexão ou travar.

## Release assinado
1. Gere o keystore (uma vez):
   `keytool -genkeypair -v -keystore release.jks -alias rotas -keyalg RSA -keysize 2048 -validity 10000`
2. GitHub > Settings > Secrets and variables > Actions, crie:
   `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. O workflow gera `app-release.apk` assinado junto com o debug. NUNCA suba o .jks para o repositório.
Local: crie `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword) e rode `gradle assembleRelease`.
