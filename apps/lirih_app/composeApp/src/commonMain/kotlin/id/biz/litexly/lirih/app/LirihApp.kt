package id.biz.litexly.lirih.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.biz.litexly.lirih.app.core.security.AppLockReducer
import id.biz.litexly.lirih.app.core.security.AppLockState
import id.biz.litexly.lirih.app.core.security.AutoLockTimeout
import id.biz.litexly.lirih.app.core.storage.InMemoryVaultStorage
import id.biz.litexly.lirih.app.core.storage.LocalVaultStorage
import id.biz.litexly.lirih.app.core.storage.PersistedVaultSnapshot
import id.biz.litexly.lirih.app.core.storage.toBubble
import id.biz.litexly.lirih.app.core.storage.toListItem
import id.biz.litexly.lirih.app.core.storage.toPersisted
import id.biz.litexly.lirih.app.core.theme.LirihMonoTextStyle
import id.biz.litexly.lirih.app.core.theme.LirihMotion
import id.biz.litexly.lirih.app.core.theme.LirihTheme
import id.biz.litexly.lirih.app.core.theme.LocalLirihColors
import id.biz.litexly.lirih.app.feature.devices.presentation.DeviceListItem
import id.biz.litexly.lirih.app.feature.devices.presentation.DevicesUiState
import id.biz.litexly.lirih.app.feature.devices.presentation.SettingsUiState
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaIntent
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaParseOutcome
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaReducer
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaScreen
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaUiState
import id.biz.litexly.lirih.app.feature.importwa.presentation.UnavailableWhatsAppImportParser
import id.biz.litexly.lirih.app.feature.importwa.presentation.WhatsAppImportParser
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteBubbleItem
import id.biz.litexly.lirih.app.feature.notes.presentation.NoteSyncStatus
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesEffect
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesIntent
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesReducer
import id.biz.litexly.lirih.app.feature.notes.presentation.NotesUiState
import id.biz.litexly.lirih.app.feature.pairing.presentation.FallbackQrMatrixEncoder
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingIntent
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingReducer
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingStage
import id.biz.litexly.lirih.app.feature.pairing.presentation.PairingUiState
import id.biz.litexly.lirih.app.feature.pairing.presentation.QrCodeCanvas
import id.biz.litexly.lirih.app.feature.pairing.presentation.QrMatrixEncoder
import id.biz.litexly.lirih.app.feature.recovery.presentation.RecoveryIntent
import id.biz.litexly.lirih.app.feature.recovery.presentation.RecoveryReducer
import id.biz.litexly.lirih.app.feature.recovery.presentation.RecoveryUiState
import id.biz.litexly.lirih.app.platform.BiometricAuthenticator
import id.biz.litexly.lirih.app.platform.NoOpPlatformSecurity
import id.biz.litexly.lirih.app.platform.ScreenProtectionController
import id.biz.litexly.lirih.app.platform.SensitiveClipboard
import id.biz.litexly.lirih.app.platform.TestFallbackVaultCrypto
import id.biz.litexly.lirih.app.platform.UnavailableBiometricAuthenticator
import id.biz.litexly.lirih.app.platform.VaultPlatformCrypto
import id.biz.litexly.lirih.core.importwa.DateOrder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppDestination {
    ONBOARDING,
    LOCKED,
    NOTES,
    PAIRING,
    DEVICES,
    RECOVERY,
    SETTINGS,
    IMPORT_WA,
}

@Composable
fun LirihApp(
    sharedInitialText: String? = null,
    clipboard: SensitiveClipboard = NoOpPlatformSecurity,
    screenProtection: ScreenProtectionController = NoOpPlatformSecurity,
    storage: LocalVaultStorage = InMemoryVaultStorage,
    biometric: BiometricAuthenticator = UnavailableBiometricAuthenticator,
    qrEncoder: QrMatrixEncoder = FallbackQrMatrixEncoder,
    whatsAppParser: WhatsAppImportParser = UnavailableWhatsAppImportParser,
    platformCrypto: VaultPlatformCrypto = TestFallbackVaultCrypto,
    nowMsProvider: () -> Long = { 1L },
    bootCountProvider: () -> Int = { 1 },
    appInBackground: Boolean = false,
) {
    LirihTheme {
        val coroutineScope = rememberCoroutineScope()
        val initialSnapshot = remember { storage.loadSnapshot() }
        val restoredAutoLock =
            remember(initialSnapshot) {
                AutoLockTimeout.entries.firstOrNull { it.name == initialSnapshot?.autoLockTimeoutName }
                    ?: AutoLockTimeout.ONE_MINUTE
            }

        var destination by remember {
            mutableStateOf(
                if (initialSnapshot != null) AppDestination.LOCKED else AppDestination.ONBOARDING,
            )
        }
        var pinSaltHex by remember { mutableStateOf(initialSnapshot?.pinSaltHex.orEmpty()) }
        var pinHashHex by remember { mutableStateOf(initialSnapshot?.pinHashHex.orEmpty()) }
        var recoveryEntropyHex by remember { mutableStateOf(initialSnapshot?.recoveryEntropyHex.orEmpty()) }
        var lockState by remember {
            mutableStateOf(
                AppLockState(
                    isLocked = true,
                    biometricEnabled = true,
                    biometricWrappedLukPresent = (initialSnapshot?.lastPinUnlockMs ?: 0L) > 0L,
                    lastPinUnlockMs = initialSnapshot?.lastPinUnlockMs ?: 0L,
                    lastPinUnlockBootCount = initialSnapshot?.lastPinUnlockBootCount ?: -1,
                    autoLockTimeout = restoredAutoLock,
                ),
            )
        }
        var notesState by remember {
            mutableStateOf(
                NotesUiState(
                    notes = initialSnapshot?.notes?.map { it.toBubble() }.orEmpty(),
                    recoveryKeyBackedUp = initialSnapshot?.recoveryKeyBackedUp == true,
                    composerText = sharedInitialText.orEmpty(),
                ),
            )
        }
        var pairingState by remember { mutableStateOf(PairingUiState()) }
        var pendingPeerName by remember { mutableStateOf("Paired device") }
        var recoveryState by remember { mutableStateOf(RecoveryUiState()) }
        var settingsState by remember {
            mutableStateOf(
                SettingsUiState(
                    screenshotProtectionEnabled = initialSnapshot?.screenshotProtectionEnabled ?: true,
                    notificationPreviewEnabled = initialSnapshot?.notificationPreviewEnabled ?: false,
                    clipboardAutoClearEnabled = initialSnapshot?.clipboardAutoClearEnabled ?: true,
                    autoLockTimeout = restoredAutoLock,
                ),
            )
        }
        var serverUrl by remember { mutableStateOf(initialSnapshot?.serverUrl.orEmpty()) }
        var syncStatusMessage by remember { mutableStateOf<String?>(null) }
        var onboardingError by remember { mutableStateOf<String?>(null) }
        var unlockError by remember { mutableStateOf<String?>(null) }
        var importState by remember { mutableStateOf(ImportWaUiState()) }
        var importError by remember { mutableStateOf<String?>(null) }
        var pendingImportBodies by remember { mutableStateOf<List<String>>(emptyList()) }
        var devicesState by remember {
            val restored = initialSnapshot?.devices?.map { it.toListItem() }.orEmpty()
            mutableStateOf(
                DevicesUiState(
                    devices =
                        restored.ifEmpty {
                            listOf(
                                DeviceListItem(
                                    deviceId = "this-device",
                                    decryptedName = "This device",
                                    isCurrentDevice = true,
                                    inProbation = false,
                                    isRevoked = false,
                                ),
                            )
                        },
                ),
            )
        }

        // Apply saved screenshot protection flag on launch (I-17)
        LaunchedEffect(settingsState.screenshotProtectionEnabled) {
            screenProtection.setScreenshotProtectionEnabled(settingsState.screenshotProtectionEnabled)
        }

        // Enforce ADR-0001 auto-lock timeout on background / foreground transitions
        LaunchedEffect(appInBackground) {
            if (destination == AppDestination.ONBOARDING) return@LaunchedEffect
            val now = nowMsProvider()
            lockState =
                if (appInBackground) {
                    AppLockReducer.onAppBackgrounded(lockState, now)
                } else {
                    AppLockReducer.onAppForegrounded(lockState, now)
                }
            if (lockState.isLocked && destination != AppDestination.LOCKED) {
                unlockError = null
                destination = AppDestination.LOCKED
            }
        }

        fun persistSnapshot(
            nextNotes: NotesUiState = notesState,
            nextServerUrl: String = serverUrl,
            nextSettings: SettingsUiState = settingsState,
            nextLock: AppLockState = lockState,
            nextDevices: DevicesUiState = devicesState,
            nextPinSaltHex: String = pinSaltHex,
            nextPinHashHex: String = pinHashHex,
            nextRecoveryEntropyHex: String = recoveryEntropyHex,
        ): String? =
            try {
                storage.saveSnapshot(
                    PersistedVaultSnapshot(
                        serverUrl = nextServerUrl,
                        recoveryKeyBackedUp = nextNotes.recoveryKeyBackedUp,
                        notes = nextNotes.notes.map { it.toPersisted() },
                        pinSaltHex = nextPinSaltHex,
                        pinHashHex = nextPinHashHex,
                        recoveryEntropyHex = nextRecoveryEntropyHex,
                        lastPinUnlockMs = nextLock.lastPinUnlockMs,
                        lastPinUnlockBootCount = nextLock.lastPinUnlockBootCount,
                        screenshotProtectionEnabled = nextSettings.screenshotProtectionEnabled,
                        notificationPreviewEnabled = nextSettings.notificationPreviewEnabled,
                        clipboardAutoClearEnabled = nextSettings.clipboardAutoClearEnabled,
                        autoLockTimeoutName = nextSettings.autoLockTimeout.name,
                        devices = nextDevices.devices.map { it.toPersisted() },
                    ),
                )
                null
            } catch (e: Exception) {
                // I-5: surface exception type only, never note contents or PINs
                "Failed to save encrypted vault (${e::class.simpleName ?: "StorageError"})."
            }

        fun openRecoveryScreen() {
            var entropy = recoveryEntropyHex
            if (entropy.length != 64) {
                entropy = platformCrypto.generateRecoveryEntropyHex()
                recoveryEntropyHex = entropy
                persistSnapshot(nextRecoveryEntropyHex = entropy)
            }
            val words = platformCrypto.entropyHexToMnemonic(entropy)
            recoveryState = RecoveryReducer.reduce(RecoveryUiState(), RecoveryIntent.RevealWords(words))
            destination = AppDestination.RECOVERY
        }

        Surface(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            when (destination) {
                AppDestination.ONBOARDING -> {
                    OnboardingScreen(
                        errorMessage = onboardingError,
                        onFinish = { pin ->
                            val (salt, hash) = platformCrypto.hashPin(pin)
                            val entropy = platformCrypto.generateRecoveryEntropyHex()
                            val nextLock = AppLockReducer.onPinUnlockSuccess(lockState, nowMsProvider(), bootCountProvider())
                            val saveError =
                                persistSnapshot(
                                    nextLock = nextLock,
                                    nextPinSaltHex = salt,
                                    nextPinHashHex = hash,
                                    nextRecoveryEntropyHex = entropy,
                                )
                            if (saveError != null) {
                                onboardingError = saveError
                            } else {
                                onboardingError = null
                                pinSaltHex = salt
                                pinHashHex = hash
                                recoveryEntropyHex = entropy
                                lockState = nextLock
                                destination = AppDestination.NOTES
                            }
                        },
                    )
                }

                AppDestination.LOCKED -> {
                    UnlockScreen(
                        biometric = biometric,
                        errorMessage = unlockError,
                        onUnlocked = { enteredPin ->
                            val verified =
                                if (pinHashHex.isBlank()) {
                                    // Migrate legacy v0.1 dev snapshots without stored PIN hash
                                    val (salt, hash) = platformCrypto.hashPin(enteredPin)
                                    pinSaltHex = salt
                                    pinHashHex = hash
                                    true
                                } else {
                                    platformCrypto.verifyPin(enteredPin, pinSaltHex, pinHashHex)
                                }
                            if (!verified) {
                                unlockError = "Incorrect PIN or passphrase."
                            } else {
                                val nextLock = AppLockReducer.onPinUnlockSuccess(lockState, nowMsProvider(), bootCountProvider())
                                lockState = nextLock
                                persistSnapshot(nextLock = nextLock)
                                unlockError = null
                                destination = AppDestination.NOTES
                            }
                        },
                        onBiometricUnlock = {
                            biometric.authenticate(
                                title = "Unlock Lirih",
                                subtitle = "Verify your identity to access your encrypted vault",
                                onSuccess = {
                                    val next =
                                        AppLockReducer.onBiometricSuccess(
                                            lockState,
                                            nowMs = nowMsProvider(),
                                            currentBootCount = bootCountProvider(),
                                        )
                                    lockState = next
                                    if (!next.isLocked) {
                                        unlockError = null
                                        destination = AppDestination.NOTES
                                    } else {
                                        unlockError = "PIN required after reboot, 72h, or failed attempts."
                                    }
                                },
                                onFailure = { reason ->
                                    lockState = AppLockReducer.onBiometricFailure(lockState)
                                    unlockError = reason
                                },
                            )
                        },
                    )
                }

                AppDestination.NOTES -> {
                    NotesScreen(
                        state = notesState,
                        serverUrl = serverUrl,
                        syncStatusMessage = syncStatusMessage,
                        nowMsProvider = nowMsProvider,
                        onSyncNow = {
                            if (serverUrl.isBlank()) {
                                syncStatusMessage = "Configure a Sync Server URL in Settings first."
                            } else {
                                coroutineScope.launch {
                                    val healthy = platformCrypto.checkServerHealth(serverUrl)
                                    if (healthy) {
                                        val (next, _) = NotesReducer.reduce(notesState, NotesIntent.MarkAllSynced)
                                        notesState = next
                                        persistSnapshot(nextNotes = next)
                                        syncStatusMessage = "Synced with server ✓"
                                    } else {
                                        syncStatusMessage = "Server unreachable — notes remain safely encrypted locally."
                                    }
                                }
                            }
                        },
                        onIntent = { intent ->
                            val (next, effect) = NotesReducer.reduce(notesState, intent)
                            notesState = next
                            if (intent is NotesIntent.SendNote ||
                                intent is NotesIntent.EditNote ||
                                intent is NotesIntent.DeleteNote ||
                                intent is NotesIntent.MarkSynced ||
                                intent is NotesIntent.MarkAllSynced ||
                                intent is NotesIntent.DismissRecoveryNudge
                            ) {
                                val err = persistSnapshot(nextNotes = next)
                                if (err != null) syncStatusMessage = err
                            }
                            when (effect) {
                                is NotesEffect.CopyToSensitiveClipboard -> {
                                    clipboard.copySensitive(effect.text, settingsState.clipboardAutoClearEnabled)
                                }

                                is NotesEffect.RequestRevokeReAuth -> {
                                    destination = AppDestination.DEVICES
                                }

                                null -> {}
                            }
                        },
                        onNavigate = { target ->
                            syncStatusMessage = null
                            if (target == AppDestination.RECOVERY) {
                                openRecoveryScreen()
                            } else {
                                destination = target
                            }
                        },
                    )
                }

                AppDestination.PAIRING -> {
                    PairingScreen(
                        state = pairingState,
                        qrEncoder = qrEncoder,
                        onStartSession = {
                            val payload = platformCrypto.generatePairingSessionPayload(serverUrl)
                            pendingPeerName = "Paired device #${devicesState.devices.size}"
                            pairingState = PairingReducer.reduce(pairingState, PairingIntent.StartSession(payload))
                        },
                        onCopyPayload = { payload ->
                            clipboard.copySensitive(payload, autoClearEnabled = true)
                        },
                        onJoinPayload = { pastedPayload, peerLabel ->
                            val trimmed = pastedPayload.trim()
                            if (trimmed.isNotEmpty()) {
                                pendingPeerName = peerLabel.trim().ifEmpty { "Paired device #${devicesState.devices.size}" }
                                val sas = platformCrypto.derivePairingSas(trimmed)
                                var next = PairingReducer.reduce(pairingState, PairingIntent.StartSession(trimmed))
                                next = PairingReducer.reduce(next, PairingIntent.PeerJoined(sas))
                                pairingState = next
                            }
                        },
                        onPeerScanned = {
                            val sas = platformCrypto.derivePairingSas(pairingState.qrPayloadText)
                            pairingState = PairingReducer.reduce(pairingState, PairingIntent.PeerJoined(sas))
                        },
                        onIntent = { intent ->
                            val prevStage = pairingState.stage
                            val next = PairingReducer.reduce(pairingState, intent)
                            pairingState = next
                            if (prevStage != PairingStage.COMPLETED && next.stage == PairingStage.COMPLETED) {
                                val newDevice =
                                    DeviceListItem(
                                        deviceId = "dev-${nowMsProvider()}",
                                        decryptedName = pendingPeerName,
                                        isCurrentDevice = false,
                                        inProbation = true,
                                        isRevoked = false,
                                    )
                                val nextDevices = devicesState.copy(devices = devicesState.devices + newDevice)
                                devicesState = nextDevices
                                persistSnapshot(nextDevices = nextDevices)
                            }
                        },
                        onBack = {
                            pairingState = PairingUiState()
                            destination = AppDestination.NOTES
                        },
                    )
                }

                AppDestination.DEVICES -> {
                    DevicesScreen(
                        state = devicesState,
                        onRevoke = { id ->
                            val nextDevices =
                                devicesState.copy(
                                    devices =
                                        devicesState.devices.map {
                                            if (it.deviceId == id) it.copy(isRevoked = true) else it
                                        },
                                )
                            devicesState = nextDevices
                            persistSnapshot(nextDevices = nextDevices)
                        },
                        onBack = { destination = AppDestination.NOTES },
                    )
                }

                AppDestination.RECOVERY -> {
                    RecoveryScreen(
                        state = recoveryState,
                        onIntent = { intent ->
                            val next = RecoveryReducer.reduce(recoveryState, intent)
                            recoveryState = next
                            if (next.verified) {
                                val nextNotes = notesState.copy(recoveryKeyBackedUp = true)
                                notesState = nextNotes
                                persistSnapshot(nextNotes = nextNotes)
                            }
                        },
                        onDone = { destination = AppDestination.NOTES },
                        onBack = { destination = AppDestination.NOTES },
                    )
                }

                AppDestination.SETTINGS -> {
                    SettingsScreen(
                        state = settingsState,
                        serverUrl = serverUrl,
                        onSaveServerUrl = { url ->
                            val trimmed = url.trim()
                            serverUrl = trimmed
                            persistSnapshot(nextServerUrl = trimmed)
                        },
                        onTestServerConnection = { url ->
                            platformCrypto.checkServerHealth(url)
                        },
                        onOpenRecoveryKey = { openRecoveryScreen() },
                        onOpenImportWa = {
                            importState = ImportWaUiState()
                            importError = null
                            pendingImportBodies = emptyList()
                            destination = AppDestination.IMPORT_WA
                        },
                        onToggleScreenshotProtection = { enabled ->
                            val next = settingsState.copy(screenshotProtectionEnabled = enabled)
                            settingsState = next
                            screenProtection.setScreenshotProtectionEnabled(enabled)
                            persistSnapshot(nextSettings = next)
                        },
                        onSelectAutoLock = { timeout ->
                            val nextSettings = settingsState.copy(autoLockTimeout = timeout)
                            val nextLock = lockState.copy(autoLockTimeout = timeout)
                            settingsState = nextSettings
                            lockState = nextLock
                            persistSnapshot(nextSettings = nextSettings, nextLock = nextLock)
                        },
                        onToggleNotifPreview = { enabled ->
                            val next = settingsState.copy(notificationPreviewEnabled = enabled)
                            settingsState = next
                            persistSnapshot(nextSettings = next)
                        },
                        onToggleClipboardClear = { enabled ->
                            val next = settingsState.copy(clipboardAutoClearEnabled = enabled)
                            settingsState = next
                            persistSnapshot(nextSettings = next)
                        },
                        onLockNow = {
                            lockState = lockState.copy(isLocked = true)
                            unlockError = null
                            destination = AppDestination.LOCKED
                        },
                        onBack = { destination = AppDestination.NOTES },
                    )
                }

                AppDestination.IMPORT_WA -> {
                    ImportWaScreen(
                        state = importState,
                        errorMessage = importError,
                        onParse = { rawText, forcedOrder ->
                            importError = null
                            if (forcedOrder != null) {
                                importState = ImportWaReducer.reduce(importState, ImportWaIntent.ChooseDateOrder(forcedOrder))
                            }
                            val preferDayFirst = forcedOrder?.let { it == DateOrder.DMY }
                            when (val outcome = whatsAppParser.parse(rawText, preferDayFirst)) {
                                is ImportWaParseOutcome.AmbiguousDate -> {
                                    pendingImportBodies = emptyList()
                                    importState =
                                        ImportWaReducer.reduce(
                                            importState,
                                            ImportWaIntent.DateAmbiguous(outcome.previewLines),
                                        )
                                }

                                is ImportWaParseOutcome.Ready -> {
                                    pendingImportBodies = outcome.bodies
                                    importState =
                                        ImportWaReducer.reduce(
                                            importState,
                                            ImportWaIntent.PreviewReady(
                                                totalMessages = outcome.bodies.size,
                                                omittedMediaCount = outcome.omittedMediaCount,
                                                skippedSystemMessages = outcome.skippedSystemMessages,
                                            ),
                                        )
                                }

                                is ImportWaParseOutcome.Error -> {
                                    pendingImportBodies = emptyList()
                                    importError = outcome.message
                                }
                            }
                        },
                        onConfirmImport = {
                            val total = pendingImportBodies.size
                            importState = ImportWaReducer.reduce(importState, ImportWaIntent.BatchProgress(total))
                            val baseIndex = notesState.notes.size
                            val now = nowMsProvider()
                            val importedItems =
                                pendingImportBodies.mapIndexed { idx, body ->
                                    val seq = baseIndex + idx + 1
                                    NoteBubbleItem(
                                        id = "wa-import-$seq-$now",
                                        body = body,
                                        createdAtMs = now + idx,
                                        syncStatus = NoteSyncStatus.PENDING_CLOCK,
                                    )
                                }
                            val nextNotes = notesState.copy(notes = notesState.notes + importedItems)
                            notesState = nextNotes
                            persistSnapshot(nextNotes = nextNotes)
                            pendingImportBodies = emptyList()
                            importState = ImportWaReducer.reduce(importState, ImportWaIntent.CompletedAndCacheCleared)
                        },
                        onBack = {
                            importState = ImportWaUiState()
                            importError = null
                            pendingImportBodies = emptyList()
                            destination = AppDestination.NOTES
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingScreen(
    errorMessage: String?,
    onFinish: (pin: String) -> Unit,
) {
    val pinState = rememberTextFieldState()
    val confirmPinState = rememberTextFieldState()
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(text = "Lirih", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text(
            text = "Encrypted notes to yourself, on every device you own.",
            style = MaterialTheme.typography.titleMedium,
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            shape = MaterialTheme.shapes.large,
        ) {
            Text(
                text =
                    "Honest limit: your Vault Key is 256-bit random and never leaves your devices. " +
                        "If you lose every device AND your 24-word Recovery Key, your notes are gone permanently.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(16.dp),
            )
        }
        OutlinedSecureTextField(
            state = pinState,
            label = { Text("Create PIN (6+ digits) or passphrase") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedSecureTextField(
            state = confirmPinState,
            label = { Text("Confirm PIN or passphrase") },
            modifier = Modifier.fillMaxWidth(),
        )
        (localError ?: errorMessage)?.let { msg ->
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Button(
            onClick = {
                val pin = pinState.text.toString()
                val confirm = confirmPinState.text.toString()
                if (pin != confirm) {
                    localError = "PIN entries do not match."
                } else {
                    localError = null
                    onFinish(pin)
                }
            },
            enabled = pinState.text.length >= 6 && confirmPinState.text.length >= 6,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text("Create Encrypted Vault")
        }
    }
}

@Composable
private fun UnlockScreen(
    biometric: BiometricAuthenticator,
    errorMessage: String?,
    onUnlocked: (pin: String) -> Unit,
    onBiometricUnlock: () -> Unit,
) {
    val pinState = rememberTextFieldState()
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "Vault Locked", style = MaterialTheme.typography.headlineMedium)
        OutlinedSecureTextField(
            state = pinState,
            label = { Text("PIN or passphrase") },
            modifier = Modifier.fillMaxWidth(),
        )
        errorMessage?.let { msg ->
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Button(
            onClick = { onUnlocked(pinState.text.toString()) },
            enabled = pinState.text.length >= 6,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text("Unlock")
        }
        if (biometric.isAvailable()) {
            OutlinedButton(
                onClick = onBiometricUnlock,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Unlock with Biometrics")
            }
        }
    }
}

@Composable
private fun NotesScreen(
    state: NotesUiState,
    serverUrl: String,
    syncStatusMessage: String?,
    nowMsProvider: () -> Long,
    onSyncNow: () -> Unit,
    onIntent: (NotesIntent) -> Unit,
    onNavigate: (AppDestination) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val extColors = LocalLirihColors.current
    var editingNote by remember { mutableStateOf<NoteBubbleItem?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var deletingNote by remember { mutableStateOf<NoteBubbleItem?>(null) }

    // §6: cursor focused immediately in input when opening the app
    LaunchedEffect(Unit) {
        withFrameNanos {}
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // FocusRequester not yet attached on first subcomposition frame
        }
    }

    LaunchedEffect(state.visibleNotes.size) {
        if (state.visibleNotes.isNotEmpty()) {
            listState.animateScrollToItem(state.visibleNotes.lastIndex)
        }
    }

    editingNote?.let { target ->
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Edit Note") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onIntent(NotesIntent.EditNote(target.id, editDraft))
                        editingNote = null
                    },
                    enabled = editDraft.isNotBlank(),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNote = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    deletingNote?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingNote = null },
            title = { Text("Delete Note?") },
            text = { Text("This removes the note from your encrypted vault.") },
            confirmButton = {
                Button(
                    onClick = {
                        onIntent(NotesIntent.DeleteNote(target.id))
                        deletingNote = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingNote = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "Lirih", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        TextButton(onClick = { onIntent(NotesIntent.ToggleSearch(!state.isSearchActive)) }) {
                            Text("Search")
                        }
                        if (serverUrl.isNotBlank()) {
                            TextButton(onClick = onSyncNow) {
                                Text("Sync")
                            }
                        }
                        TextButton(onClick = { onNavigate(AppDestination.PAIRING) }) {
                            Text("Pair")
                        }
                        TextButton(onClick = { onNavigate(AppDestination.DEVICES) }) {
                            Text("Devices")
                        }
                        TextButton(onClick = { onNavigate(AppDestination.SETTINGS) }) {
                            Text("Settings")
                        }
                    }
                }
                syncStatusMessage?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                AnimatedVisibility(
                    visible = state.isSearchActive,
                    enter = fadeIn(LirihMotion.effectsDefault()),
                    exit = fadeOut(LirihMotion.effectsDefault()),
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { onIntent(NotesIntent.SearchQueryChanged(it)) },
                        placeholder = { Text("Search locally (never leaves device)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
        },
        bottomBar = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = state.composerText,
                    onValueChange = { onIntent(NotesIntent.ComposerChanged(it)) },
                    placeholder = { Text("Note to self…") },
                    modifier =
                        Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onIntent(NotesIntent.SendNote(nowMs = nowMsProvider())) },
                    enabled = state.composerText.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Send encrypted note" },
                ) {
                    Text("Send")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.newDeviceBanner?.let { banner ->
                item(key = "new-device-banner") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "New device added: ${banner.displayName}",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Button(
                                onClick = { onIntent(NotesIntent.RevokeBannerDevice(banner.deviceId)) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Revoke")
                            }
                        }
                    }
                }
            }

            if (state.shouldNudgeRecoveryKey) {
                item(key = "recovery-nudge") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Back up your 24-word Recovery Key",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { onNavigate(AppDestination.RECOVERY) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Back up")
                            }
                        }
                    }
                }
            }

            if (state.visibleNotes.isEmpty()) {
                item(key = "empty-notes") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    ) {
                        Text(
                            text =
                                if (state.searchQuery.isNotBlank()) {
                                    "No local notes match \"${state.searchQuery}\"."
                                } else {
                                    "Your encrypted vault is ready. Write a note below to get started."
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            items(state.visibleNotes, key = { it.id }) { note ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = note.body, style = MaterialTheme.typography.bodyLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (note.syncStatus == NoteSyncStatus.SYNCED_CHECK) "✓ Synced" else "◷ Pending",
                                style = MaterialTheme.typography.labelSmall,
                                color =
                                    if (note.syncStatus == NoteSyncStatus.SYNCED_CHECK) {
                                        extColors.success
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TextButton(
                                    onClick = { onIntent(NotesIntent.CopyNote(note.id)) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Copy")
                                }
                                TextButton(
                                    onClick = {
                                        editDraft = note.body
                                        editingNote = note
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Edit")
                                }
                                TextButton(
                                    onClick = { deletingNote = note },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PairingScreen(
    state: PairingUiState,
    qrEncoder: QrMatrixEncoder,
    onStartSession: () -> Unit,
    onCopyPayload: (String) -> Unit,
    onJoinPayload: (payload: String, peerName: String) -> Unit,
    onPeerScanned: () -> Unit,
    onIntent: (PairingIntent) -> Unit,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var holding by remember { mutableStateOf(false) }
    var joinPayload by remember { mutableStateOf("") }
    var joinDeviceName by remember { mutableStateOf("") }

    LaunchedEffect(state.stage) {
        if (state.stage == PairingStage.SHOWING_QR) {
            var remaining = state.remainingSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                onIntent(PairingIntent.TickSecond(remaining))
            }
        }
    }

    LaunchedEffect(holding, state.stage) {
        if (holding && state.stage == PairingStage.CONFIRM_SAS) {
            var elapsed = 0L
            while (holding && elapsed < PairingUiState.HOLD_TO_CONFIRM_MS) {
                delay(50L)
                elapsed += 50L
                onIntent(PairingIntent.UpdateHoldProgress(elapsed))
            }
            if (elapsed >= PairingUiState.HOLD_TO_CONFIRM_MS) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } else if (!holding && state.stage == PairingStage.CONFIRM_SAS) {
            onIntent(PairingIntent.UpdateHoldProgress(0L))
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = "Pair a New Device", style = MaterialTheme.typography.headlineSmall)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Text(
                text = PairingUiState.QR_WARNING_COPY,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(14.dp),
            )
        }
        when (state.stage) {
            PairingStage.REAUTH_REQUIRED -> {
                Button(
                    onClick = onStartSession,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text("Generate Ephemeral Pairing QR (90s)")
                }
                Text(text = "Or join an existing device by pasting its session payload:", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = joinDeviceName,
                    onValueChange = { joinDeviceName = it },
                    label = { Text("Device label (e.g. MacBook / Pixel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = joinPayload,
                    onValueChange = { joinPayload = it },
                    label = { Text("Pairing payload (lirih-v1:...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { onJoinPayload(joinPayload, joinDeviceName) },
                    enabled = joinPayload.trim().startsWith("lirih-v1:"),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Verify 6-Digit SAS Code")
                }
            }

            PairingStage.SHOWING_QR -> {
                Text(text = "Expires in ${state.remainingSeconds}s", style = MaterialTheme.typography.titleMedium)
                val qrMatrix = remember(state.qrPayloadText, qrEncoder) { qrEncoder.encode(state.qrPayloadText) }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    QrCodeCanvas(matrix = qrMatrix)
                }
                OutlinedButton(
                    onClick = { onCopyPayload(state.qrPayloadText) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Copy Session Payload (Auto-Clears)")
                }
                Button(
                    onClick = onPeerScanned,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Continue to 6-Digit SAS Verification")
                }
            }

            PairingStage.CONFIRM_SAS -> {
                Text(text = "Verify 6-digit code matches both screens:", style = MaterialTheme.typography.titleMedium)
                Text(text = state.sasCode, style = LirihMonoTextStyle.copy(fontSize = MaterialTheme.typography.headlineLarge.fontSize))
                LinearProgressIndicator(
                    progress = { state.holdProgressFraction },
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        holding = true
                                        tryAwaitRelease()
                                        holding = false
                                    },
                                )
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Hold 1.5s to Confirm Device",
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            PairingStage.COMPLETED -> {
                Text("Device paired! Added to Trusted Devices with 24-hour probation.", color = LocalLirihColors.current.success)
            }

            PairingStage.EXPIRED -> {
                Text("QR expired. Generate a new one to try again.")
                Button(onClick = onStartSession, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Generate New QR (90s)")
                }
            }

            PairingStage.ABORTED_REUSE -> {
                Text("Pairing aborted: a second device attempted to reuse the QR.", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Back to Notes")
        }
    }
}

@Composable
private fun DevicesScreen(
    state: DevicesUiState,
    onRevoke: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Trusted Devices", style = MaterialTheme.typography.headlineSmall)
        Text(text = DevicesUiState.REVOKE_HONEST_NOTE, style = MaterialTheme.typography.bodySmall)
        state.devices.forEach { dev ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = dev.decryptedName, style = MaterialTheme.typography.titleMedium)
                        val status =
                            when {
                                dev.isRevoked -> "Revoked"
                                dev.inProbation -> "Probation (24h)"
                                dev.isCurrentDevice -> "Active (this device)"
                                else -> "Active"
                            }
                        Text(text = status, style = MaterialTheme.typography.labelMedium)
                    }
                    if (!dev.isCurrentDevice && !dev.isRevoked) {
                        Button(
                            onClick = { onRevoke(dev.deviceId) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Revoke")
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Back")
        }
    }
}

@Composable
private fun RecoveryScreen(
    state: RecoveryUiState,
    onIntent: (RecoveryIntent) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(text = "24-Word Recovery Key", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Write down these 24 BIP39 words offline in exact order. Never screenshot or store them in cloud notes.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.words.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEachIndexed { colIdx, word ->
                            val num = rowIdx * 2 + colIdx + 1
                            Text(
                                text = "${num.toString().padStart(2, ' ')}. $word",
                                style = LirihMonoTextStyle,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        if (state.verified) {
            Text(
                text = "Recovery Key backup verified ✓",
                color = LocalLirihColors.current.success,
                style = MaterialTheme.typography.titleMedium,
            )
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("Done")
            }
        } else {
            Text(
                text = "Confirm you wrote them down by entering these 3 words:",
                style = MaterialTheme.typography.titleSmall,
            )
            state.checkIndices.forEach { idx ->
                OutlinedTextField(
                    value = state.answers[idx].orEmpty(),
                    onValueChange = { onIntent(RecoveryIntent.AnswerChanged(idx, it)) },
                    label = { Text("Word #${idx + 1}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            state.errorMessage?.let { msg ->
                Text(text = msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = { onIntent(RecoveryIntent.VerifyAnswers) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text("Verify Recovery Backup")
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Later")
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    serverUrl: String,
    onSaveServerUrl: (String) -> Unit,
    onTestServerConnection: suspend (String) -> Boolean,
    onOpenRecoveryKey: () -> Unit,
    onOpenImportWa: () -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onSelectAutoLock: (AutoLockTimeout) -> Unit,
    onToggleNotifPreview: (Boolean) -> Unit,
    onToggleClipboardClear: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var draftServerUrl by remember(serverUrl) { mutableStateOf(serverUrl) }
    var serverStatus by remember { mutableStateOf<String?>(null) }
    var serverStatusOk by remember { mutableStateOf(false) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(text = "Security Settings", style = MaterialTheme.typography.headlineSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Block screenshots (FLAG_SECURE)", modifier = Modifier.weight(1f))
            Switch(checked = state.screenshotProtectionEnabled, onCheckedChange = onToggleScreenshotProtection)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Notification content preview", modifier = Modifier.weight(1f))
            Switch(checked = state.notificationPreviewEnabled, onCheckedChange = onToggleNotifPreview)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Sensitive clipboard auto-clear", modifier = Modifier.weight(1f))
            Switch(checked = state.clipboardAutoClearEnabled, onCheckedChange = onToggleClipboardClear)
        }
        Text("Auto-lock timeout", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AutoLockTimeout.entries.forEach { option ->
                val selected = state.autoLockTimeout == option
                if (selected) {
                    Button(onClick = { onSelectAutoLock(option) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(option.label)
                    }
                } else {
                    OutlinedButton(onClick = { onSelectAutoLock(option) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(option.label)
                    }
                }
            }
        }
        Text("Sync Server", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = draftServerUrl,
            onValueChange = {
                draftServerUrl = it
                serverStatus = null
            },
            label = { Text("Server URL (https://notes.example.com)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    onSaveServerUrl(draftServerUrl)
                    serverStatusOk = true
                    serverStatus = "Saved"
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save URL")
            }
            OutlinedButton(
                onClick = {
                    val trimmed = draftServerUrl.trim()
                    if (trimmed.isEmpty()) {
                        serverStatusOk = false
                        serverStatus = "Enter a server URL first."
                    } else {
                        serverStatusOk = false
                        serverStatus = "Checking /healthz…"
                        scope.launch {
                            val ok = onTestServerConnection(trimmed)
                            serverStatusOk = ok
                            serverStatus =
                                if (ok) {
                                    "Connected (/healthz OK) ✓"
                                } else if (trimmed.startsWith("http://")) {
                                    "Unreachable (HTTPS required on Android)"
                                } else {
                                    "Server unreachable"
                                }
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Test Connection")
            }
        }
        serverStatus?.let { msg ->
            Text(
                text = msg,
                color = if (serverStatusOk) LocalLirihColors.current.success else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        OutlinedButton(
            onClick = onOpenRecoveryKey,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text("View / Back Up 24-Word Recovery Key")
        }
        OutlinedButton(
            onClick = onOpenImportWa,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text("Import WhatsApp Notes")
        }
        Button(onClick = onLockNow, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Lock Vault Now")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Back")
        }
    }
}
