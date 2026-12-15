# lirih_app

Compose Multiplatform app (ADR-0009) targeting Android (`id.biz.litexly.lirih`, `minSdk 29`) and Desktop JVM (Windows, Linux; macOS/iOS in Phase 2) with native Material 3 Expressive UI.

## Modules

- `composeApp/`: Shared Compose Multiplatform UI (`commonMain`, `androidMain`, `desktopMain`), depending on `:packages:lirih_core`.
- `androidApp/`: Android application host (`MainActivity`, `FLAG_SECURE`, StrongBox/TEE Keystore, `BiometricPrompt`, `allowBackup="false"`).
- `desktopApp/`: Desktop JVM host (DPAPI / libsecret / Keychain).

## Architecture (MVI, Feature-First)

Shared UI in `composeApp/src/commonMain/kotlin/id/biz/litexly/lirih/app/` follows unidirectional **MVI** (`UiState`, `UiIntent`, `UiEffect`):

```text
app/
├─ core/
│  ├─ mvi/            # UiState, UiIntent, UiEffect contracts
│  ├─ theme/          # Material 3 Expressive theme from assets/brand/tokens.json
│  └─ navigation/     # App navigation graph
├─ platform/          # expect/actual hardware keystore, biometrics, clipboard, flags
└─ feature/
   ├─ onboarding/     # data/  domain/  presentation/
   ├─ notes/          # data/  domain/  presentation/
   ├─ pairing/        # data/  domain/  presentation/
   ├─ devices/        # data/  domain/  presentation/
   ├─ recovery/       # data/  domain/  presentation/
   ├─ settings/       # data/  domain/  presentation/
   └─ importwa/       # data/  domain/  presentation/
```
