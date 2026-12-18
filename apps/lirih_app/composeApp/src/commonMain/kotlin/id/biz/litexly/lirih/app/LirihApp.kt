package id.biz.litexly.lirih.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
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
import id.biz.litexly.lirih.app.platform.BiometricAuthenticator
import id.biz.litexly.lirih.app.platform.NoOpPlatformSecurity
import id.biz.litexly.lirih.app.platform.ScreenProtectionController
import id.biz.litexly.lirih.app.platform.SensitiveClipboard
import id.biz.litexly.lirih.app.platform.UnavailableBiometricAuthenticator
import id.biz.litexly.lirih.core.importwa.DateOrder
import kotlinx.coroutines.delay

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
    nowMsProvider: () -> Long = { 1L },
    bootCountProvider: () -> Int = { 1 },
) {
    LirihTheme {
        val initialSnapshot = remember { storage.loadSnapshot() }
        var destination by remember {
            mutableStateOf(
                if (initialSnapshot != null) AppDestination.LOCKED else AppDestination.ONBOARDING,
            )
        }
        var lockState by remember { mutableStateOf(AppLockState()) }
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
        var settingsState by remember { mutableStateOf(SettingsUiState()) }
        var serverUrl by remember { mutableStateOf(initialSnapshot?.serverUrl.orEmpty()) }
        var onboardingError by remember { mutableStateOf<String?>(null) }
        var unlockError by remember { mutableStateOf<String?>(null) }
        var importState by remember { mutableStateOf(ImportWaUiState()) }
        var importError by remember { mutableStateOf<String?>(null) }
        var pendingImportBodies by remember { mutableStateOf<List<String>>(emptyList()) }
        var devicesState by remember {
            mutableStateOf(
                DevicesUiState(
                    devices =
                        listOf(
                            DeviceListItem(
                                deviceId = "this-device",
                                decryptedName = "This device",
                                isCurrentDevice = true,
                                inProbation = false,
                                isRevoked = false,
                            ),
                        ),
                ),
            )
        }

        fun persistSnapshot(
            nextNotes: NotesUiState = notesState,
            nextServerUrl: String = serverUrl,
        ): String? =
            try {
                storage.saveSnapshot(
                    PersistedVaultSnapshot(
                        serverUrl = nextServerUrl,
                        recoveryKeyBackedUp = nextNotes.recoveryKeyBackedUp,
                        notes = nextNotes.notes.map { it.toPersisted() },
                    ),
                )
                null
            } catch (e: Exception) {
                // I-5: surface exception type only, never note contents or PINs
                "Failed to save encrypted vault (${e::class.simpleName ?: "StorageError"})."
            }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            when (destination) {
                AppDestination.ONBOARDING -> {
                    OnboardingScreen(
                        errorMessage = onboardingError,
                        onFinish = {
                            val saveError = persistSnapshot()
                            if (saveError != null) {
                                onboardingError = saveError
                            } else {
                                onboardingError = null
                                lockState = AppLockReducer.onPinUnlockSuccess(lockState, nowMsProvider(), bootCountProvider())
                                destination = AppDestination.NOTES
                            }
                        },
                    )
                }

                AppDestination.LOCKED -> {
                    UnlockScreen(
                        biometric = biometric,
                        errorMessage = unlockError,
                        onUnlocked = {
                            lockState = AppLockReducer.onPinUnlockSuccess(lockState, nowMsProvider(), bootCountProvider())
                            unlockError = null
                            destination = AppDestination.NOTES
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
                        nowMsProvider = nowMsProvider,
                        onIntent = { intent ->
                            val (next, effect) = NotesReducer.reduce(notesState, intent)
                            notesState = next
                            if (intent is NotesIntent.SendNote ||
                                intent is NotesIntent.MarkSynced ||
                                intent is NotesIntent.DismissRecoveryNudge
                            ) {
                                persistSnapshot(nextNotes = next)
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
                        onNavigate = { destination = it },
                    )
                }

                AppDestination.PAIRING -> {
                    PairingScreen(
                        state = pairingState,
                        qrEncoder = qrEncoder,
                        onIntent = { pairingState = PairingReducer.reduce(pairingState, it) },
                        onBack = { destination = AppDestination.NOTES },
                    )
                }

                AppDestination.DEVICES -> {
                    DevicesScreen(
                        state = devicesState,
                        onRevoke = { id ->
                            devicesState =
                                devicesState.copy(
                                    devices =
                                        devicesState.devices.map {
                                            if (it.deviceId == id) it.copy(isRevoked = true) else it
                                        },
                                )
                        },
                        onBack = { destination = AppDestination.NOTES },
                    )
                }

                AppDestination.RECOVERY -> {
                    RecoveryScreen(
                        onComplete = {
                            val next = notesState.copy(recoveryKeyBackedUp = true)
                            notesState = next
                            persistSnapshot(nextNotes = next)
                            destination = AppDestination.NOTES
                        },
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
                        onOpenImportWa = {
                            importState = ImportWaUiState()
                            importError = null
                            pendingImportBodies = emptyList()
                            destination = AppDestination.IMPORT_WA
                        },
                        onToggleScreenshotProtection = { enabled ->
                            settingsState = settingsState.copy(screenshotProtectionEnabled = enabled)
                            screenProtection.setScreenshotProtectionEnabled(enabled)
                        },
                        onSelectAutoLock = { timeout ->
                            settingsState = settingsState.copy(autoLockTimeout = timeout)
                            lockState = lockState.copy(autoLockTimeout = timeout)
                        },
                        onToggleNotifPreview = { enabled ->
                            settingsState = settingsState.copy(notificationPreviewEnabled = enabled)
                        },
                        onToggleClipboardClear = { enabled ->
                            settingsState = settingsState.copy(clipboardAutoClearEnabled = enabled)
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
                            val importedItems =
                                pendingImportBodies.mapIndexed { idx, body ->
                                    val seq = baseIndex + idx + 1
                                    NoteBubbleItem(
                                        id = "wa-import-$seq",
                                        body = body,
                                        createdAtMs = seq.toLong(),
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
    onFinish: () -> Unit,
) {
    val pinState = rememberTextFieldState()
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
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
        errorMessage?.let { msg ->
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Button(
            onClick = onFinish,
            enabled = pinState.text.length >= 6,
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
    onUnlocked: () -> Unit,
    onBiometricUnlock: () -> Unit,
) {
    val pinState = rememberTextFieldState()
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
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
            onClick = onUnlocked,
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
    nowMsProvider: () -> Long,
    onIntent: (NotesIntent) -> Unit,
    onNavigate: (AppDestination) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val extColors = LocalLirihColors.current

    // §6: cursor focused immediately in input when opening the app
    LaunchedEffect(Unit) {
        withFrameNanos {}
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // FocusRequester not yet attached on first subcomposition frame
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "Lirih", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onIntent(NotesIntent.ToggleSearch(!state.isSearchActive)) }) {
                            Text("Search")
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
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Send encrypted note" },
                ) {
                    Text("Send")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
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
                            TextButton(
                                onClick = { onIntent(NotesIntent.CopyNote(note.id)) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Copy")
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
    onIntent: (PairingIntent) -> Unit,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var holding by remember { mutableStateOf(false) }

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
        modifier = Modifier.fillMaxSize().padding(24.dp),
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
                    onClick = { onIntent(PairingIntent.StartSession("lirih-qr-session-ephemeral")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text("Authenticate & Show Pairing QR (90s)")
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
                    onClick = { onIntent(PairingIntent.PeerJoined("482 917")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Continue once new device scans")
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
                Text("Device paired! 24-hour probation active.", color = LocalLirihColors.current.success)
            }

            PairingStage.EXPIRED -> {
                Text("QR expired. Generate a new one to try again.")
            }

            PairingStage.ABORTED_REUSE -> {
                Text("Pairing aborted: a second device attempted to reuse the QR.", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(modifier = Modifier.weight(1f))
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
        modifier = Modifier.fillMaxSize().padding(24.dp),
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
                    Column {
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
        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Back")
        }
    }
}

@Composable
private fun RecoveryScreen(
    onComplete: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = "Recovery Key Backup", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Write down your 24 words offline. Never screenshot or store them in cloud notes.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onComplete, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("I Have Written Down My 24 Words")
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Later")
        }
    }
}

@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    serverUrl: String,
    onSaveServerUrl: (String) -> Unit,
    onOpenImportWa: () -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onSelectAutoLock: (AutoLockTimeout) -> Unit,
    onToggleNotifPreview: (Boolean) -> Unit,
    onToggleClipboardClear: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onBack: () -> Unit,
) {
    var draftServerUrl by remember(serverUrl) { mutableStateOf(serverUrl) }
    var urlSaved by remember { mutableStateOf(false) }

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
            Text("Block screenshots (FLAG_SECURE)")
            Switch(checked = state.screenshotProtectionEnabled, onCheckedChange = onToggleScreenshotProtection)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Notification content preview")
            Switch(checked = state.notificationPreviewEnabled, onCheckedChange = onToggleNotifPreview)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Sensitive clipboard auto-clear")
            Switch(checked = state.clipboardAutoClearEnabled, onCheckedChange = onToggleClipboardClear)
        }
        Text("Auto-lock timeout", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                urlSaved = false
            },
            label = { Text("Server URL (e.g. https://notes.example.com)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    onSaveServerUrl(draftServerUrl)
                    urlSaved = true
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save Server URL")
            }
            if (urlSaved) {
                Text(
                    text = "Saved",
                    color = LocalLirihColors.current.success,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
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
        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Back")
        }
    }
}
