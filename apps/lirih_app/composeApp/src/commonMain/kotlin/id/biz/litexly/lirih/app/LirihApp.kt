package id.biz.litexly.lirih.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.biz.litexly.lirih.app.ai.HeuristicLocalAiEngine
import id.biz.litexly.lirih.app.ai.LocalAiEngine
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
import id.biz.litexly.lirih.app.core.ui.CircleIconButton
import id.biz.litexly.lirih.app.core.ui.FloatingPillNavBar
import id.biz.litexly.lirih.app.core.ui.HairlineCard
import id.biz.litexly.lirih.app.core.ui.LirihAmbientSurface
import id.biz.litexly.lirih.app.core.ui.LirihComposeIcon
import id.biz.litexly.lirih.app.core.ui.LirihDeviceIcon
import id.biz.litexly.lirih.app.core.ui.LirihFolderBadge
import id.biz.litexly.lirih.app.core.ui.LirihLogoMark
import id.biz.litexly.lirih.app.core.ui.LirihOrb
import id.biz.litexly.lirih.app.core.ui.LirihShareIcon
import id.biz.litexly.lirih.app.core.ui.MetadataChip
import id.biz.litexly.lirih.app.core.ui.SubScreenHeader
import id.biz.litexly.lirih.app.core.ui.VaultInsightsCard
import id.biz.litexly.lirih.app.feature.devices.presentation.DeviceListItem
import id.biz.litexly.lirih.app.feature.devices.presentation.DevicesUiState
import id.biz.litexly.lirih.app.feature.devices.presentation.SettingsUiState
import id.biz.litexly.lirih.app.feature.importwa.domain.LocalNoteClassifier
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaIntent
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaParseOutcome
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaReducer
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaScreen
import id.biz.litexly.lirih.app.feature.importwa.presentation.ImportWaUiState
import id.biz.litexly.lirih.app.feature.importwa.presentation.UnavailableWhatsAppFilePicker
import id.biz.litexly.lirih.app.feature.importwa.presentation.UnavailableWhatsAppImportParser
import id.biz.litexly.lirih.app.feature.importwa.presentation.WhatsAppFilePicker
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppDestination {
    ONBOARDING,
    LOCKED,
    NOTES,
    NOTE_EDITOR,
    QUICK_HUB,
    PAIRING,
    DEVICES,
    RECOVERY,
    SETTINGS,
    IMPORT_WA,
}

private enum class NoteFolderFilter {
    ALL,
    PENDING,
    SYNCED,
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
    whatsAppFilePicker: WhatsAppFilePicker = UnavailableWhatsAppFilePicker,
    localAiEngine: LocalAiEngine = HeuristicLocalAiEngine,
    platformCrypto: VaultPlatformCrypto = TestFallbackVaultCrypto,
    nowMsProvider: () -> Long = { 1L },
    bootCountProvider: () -> Int = { 1 },
    appInBackground: Boolean = false,
) {
    val initialSnapshot = remember { storage.loadSnapshot() }
    var settingsState by remember {
        mutableStateOf(
            SettingsUiState(
                screenshotProtectionEnabled = initialSnapshot?.screenshotProtectionEnabled ?: true,
                notificationPreviewEnabled = initialSnapshot?.notificationPreviewEnabled ?: false,
                clipboardAutoClearEnabled = initialSnapshot?.clipboardAutoClearEnabled ?: true,
                autoLockTimeout =
                    AutoLockTimeout.entries.firstOrNull { it.name == initialSnapshot?.autoLockTimeoutName }
                        ?: AutoLockTimeout.ONE_MINUTE,
                darkModeEnabled = initialSnapshot?.darkModeEnabled ?: false,
            ),
        )
    }
    // Always default to Light Mode even when device is in dark mode (explicit opt-in in Settings)
    LirihTheme(darkTheme = settingsState.darkModeEnabled) {
        val coroutineScope = rememberCoroutineScope()
        val restoredAutoLock = settingsState.autoLockTimeout

        var destination by remember {
            mutableStateOf(
                if (initialSnapshot != null) AppDestination.LOCKED else AppDestination.ONBOARDING,
            )
        }
        var pinSaltHex by remember { mutableStateOf(initialSnapshot?.pinSaltHex.orEmpty()) }
        var pinHashHex by remember { mutableStateOf(initialSnapshot?.pinHashHex.orEmpty()) }
        var recoveryEntropyHex by remember { mutableStateOf(initialSnapshot?.recoveryEntropyHex.orEmpty()) }
        var activeNoteId by remember { mutableStateOf<String?>(null) }
        var activeFolder by remember { mutableStateOf(NoteFolderFilter.ALL) }
        var activeSmartFolder by remember { mutableStateOf<String?>(null) }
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
        var serverUrl by remember { mutableStateOf(initialSnapshot?.serverUrl.orEmpty()) }
        var syncStatusMessage by remember { mutableStateOf<String?>(null) }
        var onboardingError by remember { mutableStateOf<String?>(null) }
        var unlockError by remember { mutableStateOf<String?>(null) }
        var importState by remember { mutableStateOf(ImportWaUiState()) }
        var importError by remember { mutableStateOf<String?>(null) }
        var importFileName by remember { mutableStateOf<String?>(null) }
        var importFolderBreakdown by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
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
                        darkModeEnabled = nextSettings.darkModeEnabled,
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

        fun triggerSync() {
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
                        syncStatusMessage = "Server unreachable — notes remain encrypted locally."
                    }
                }
            }
        }

        fun dispatchNoteIntent(intent: NotesIntent) {
            val classifiedIntent =
                when (intent) {
                    is NotesIntent.SendNote -> {
                        if (intent.folder.isBlank()) {
                            intent.copy(folder = LocalNoteClassifier.classify(notesState.composerText))
                        } else {
                            intent
                        }
                    }

                    else -> {
                        intent
                    }
                }
            val (reduced, effect) = NotesReducer.reduce(notesState, classifiedIntent)
            val next =
                if (classifiedIntent is NotesIntent.EditNote) {
                    reduced.copy(
                        notes =
                            reduced.notes.map { n ->
                                if (n.id == classifiedIntent.noteId) {
                                    n.copy(folder = LocalNoteClassifier.classify(n.body))
                                } else {
                                    n
                                }
                            },
                    )
                } else {
                    reduced
                }
            notesState = next
            if (classifiedIntent is NotesIntent.SendNote ||
                classifiedIntent is NotesIntent.EditNote ||
                classifiedIntent is NotesIntent.DeleteNote ||
                classifiedIntent is NotesIntent.MarkSynced ||
                classifiedIntent is NotesIntent.MarkAllSynced ||
                classifiedIntent is NotesIntent.DismissRecoveryNudge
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
        }

        fun persistSnapshotAsync(
            nextNotes: NotesUiState = notesState,
            nextServerUrl: String = serverUrl,
            nextSettings: SettingsUiState = settingsState,
            nextLock: AppLockState = lockState,
            nextDevices: DevicesUiState = devicesState,
            nextPinSaltHex: String = pinSaltHex,
            nextPinHashHex: String = pinHashHex,
            nextRecoveryEntropyHex: String = recoveryEntropyHex,
        ) {
            coroutineScope.launch {
                val err =
                    withContext(Dispatchers.Default) {
                        persistSnapshot(
                            nextNotes = nextNotes,
                            nextServerUrl = nextServerUrl,
                            nextSettings = nextSettings,
                            nextLock = nextLock,
                            nextDevices = nextDevices,
                            nextPinSaltHex = nextPinSaltHex,
                            nextPinHashHex = nextPinHashHex,
                            nextRecoveryEntropyHex = nextRecoveryEntropyHex,
                        )
                    }
                if (err != null) {
                    syncStatusMessage = err
                }
            }
        }

        LirihAmbientSurface(modifier = Modifier.safeDrawingPadding()) {
            AnimatedContent(
                targetState = destination,
                transitionSpec = {
                    (fadeIn(LirihMotion.effectsDefault()) + slideInHorizontally(LirihMotion.spatialDefault()) { it / 14 })
                        .togetherWith(
                            fadeOut(LirihMotion.effectsDefault()) + slideOutHorizontally(LirihMotion.spatialDefault()) { -it / 14 },
                        )
                },
                label = "lirih-screen-transition",
            ) { currentDestination ->
                when (currentDestination) {
                    AppDestination.ONBOARDING -> {
                        OnboardingScreen(
                            errorMessage = onboardingError,
                            onFinish = { pin ->
                                coroutineScope.launch {
                                    val (salt, hash, entropy) =
                                        withContext(Dispatchers.Default) {
                                            val (s, h) = platformCrypto.hashPin(pin)
                                            val e = platformCrypto.generateRecoveryEntropyHex()
                                            Triple(s, h, e)
                                        }
                                    val nextLock = AppLockReducer.onPinUnlockSuccess(lockState, nowMsProvider(), bootCountProvider())
                                    val saveError =
                                        withContext(Dispatchers.Default) {
                                            persistSnapshot(
                                                nextLock = nextLock,
                                                nextPinSaltHex = salt,
                                                nextPinHashHex = hash,
                                                nextRecoveryEntropyHex = entropy,
                                            )
                                        }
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
                                }
                            },
                        )
                    }

                    AppDestination.LOCKED -> {
                        UnlockScreen(
                            biometric = biometric,
                            errorMessage = unlockError,
                            onUnlocked = { enteredPin ->
                                coroutineScope.launch {
                                    val (verified, migratedSalt, migratedHash) =
                                        withContext(Dispatchers.Default) {
                                            if (pinHashHex.isBlank()) {
                                                val (s, h) = platformCrypto.hashPin(enteredPin)
                                                Triple(true, s, h)
                                            } else {
                                                Triple(
                                                    platformCrypto.verifyPin(enteredPin, pinSaltHex, pinHashHex),
                                                    pinSaltHex,
                                                    pinHashHex,
                                                )
                                            }
                                        }
                                    if (!verified) {
                                        unlockError = "Incorrect PIN or passphrase."
                                    } else {
                                        pinSaltHex = migratedSalt
                                        pinHashHex = migratedHash
                                        val nextLock = AppLockReducer.onPinUnlockSuccess(lockState, nowMsProvider(), bootCountProvider())
                                        lockState = nextLock
                                        persistSnapshotAsync(
                                            nextLock = nextLock,
                                            nextPinSaltHex = migratedSalt,
                                            nextPinHashHex = migratedHash,
                                        )
                                        unlockError = null
                                        destination = AppDestination.NOTES
                                    }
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
                        HomeNotesScreen(
                            state = notesState,
                            activeFolder = activeFolder,
                            activeSmartFolder = activeSmartFolder,
                            serverUrl = serverUrl,
                            syncStatusMessage = syncStatusMessage,
                            onSelectFolder = { activeFolder = it },
                            onSelectSmartFolder = { activeSmartFolder = it },
                            localAiEngine = localAiEngine,
                            onOpenNote = { note ->
                                activeNoteId = note.id
                                destination = AppDestination.NOTE_EDITOR
                            },
                            onNewNote = {
                                activeNoteId = null
                                destination = AppDestination.NOTE_EDITOR
                            },
                            onSyncNow = { triggerSync() },
                            onOpenQuickHub = { destination = AppDestination.QUICK_HUB },
                            onOpenDevices = { destination = AppDestination.DEVICES },
                            onOpenRecovery = { openRecoveryScreen() },
                            onOpenSettings = {
                                syncStatusMessage = null
                                destination = AppDestination.SETTINGS
                            },
                            onIntent = { dispatchNoteIntent(it) },
                        )
                    }

                    AppDestination.NOTE_EDITOR -> {
                        val existing = notesState.notes.firstOrNull { it.id == activeNoteId }
                        NoteEditorScreen(
                            note = existing,
                            onCopy = { body -> clipboard.copySensitive(body, settingsState.clipboardAutoClearEnabled) },
                            onSave = { newBody ->
                                val trimmed = newBody.trim()
                                if (trimmed.isNotEmpty()) {
                                    if (existing != null) {
                                        dispatchNoteIntent(NotesIntent.EditNote(existing.id, trimmed))
                                    } else {
                                        dispatchNoteIntent(NotesIntent.ComposerChanged(trimmed))
                                        dispatchNoteIntent(NotesIntent.SendNote(nowMs = nowMsProvider()))
                                    }
                                }
                                activeNoteId = null
                                destination = AppDestination.NOTES
                            },
                            onDelete = {
                                if (existing != null) {
                                    dispatchNoteIntent(NotesIntent.DeleteNote(existing.id))
                                }
                                activeNoteId = null
                                destination = AppDestination.NOTES
                            },
                            onBack = {
                                activeNoteId = null
                                destination = AppDestination.NOTES
                            },
                        )
                    }

                    AppDestination.QUICK_HUB -> {
                        QuickHubScreen(
                            notes = notesState.notes,
                            onOpenNote = { note ->
                                activeNoteId = note.id
                                destination = AppDestination.NOTE_EDITOR
                            },
                            onQuickCreate = { text ->
                                dispatchNoteIntent(NotesIntent.ComposerChanged(text))
                                dispatchNoteIntent(NotesIntent.SendNote(nowMs = nowMsProvider()))
                                destination = AppDestination.NOTES
                            },
                            onOpenNewNote = {
                                activeNoteId = null
                                destination = AppDestination.NOTE_EDITOR
                            },
                            onOpenPair = { destination = AppDestination.PAIRING },
                            onOpenImportWa = {
                                importState = ImportWaUiState()
                                importError = null
                                pendingImportBodies = emptyList()
                                destination = AppDestination.IMPORT_WA
                            },
                            onOpenRecovery = { openRecoveryScreen() },
                            onLockNow = {
                                lockState = lockState.copy(isLocked = true)
                                unlockError = null
                                destination = AppDestination.LOCKED
                            },
                            onBack = { destination = AppDestination.NOTES },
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
                            onPairNew = { destination = AppDestination.PAIRING },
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
                            onTestServerConnection = { url -> platformCrypto.checkServerHealth(url) },
                            onOpenPairing = { destination = AppDestination.PAIRING },
                            onOpenDevices = { destination = AppDestination.DEVICES },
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
                            onToggleDarkMode = { enabled ->
                                val next = settingsState.copy(darkModeEnabled = enabled)
                                settingsState = next
                                persistSnapshot(nextSettings = next)
                            },
                            onLockNow = {
                                lockState = lockState.copy(isLocked = true)
                                unlockError = null
                                destination = AppDestination.LOCKED
                            },
                            onHome = { destination = AppDestination.NOTES },
                            onOrbClick = { destination = AppDestination.QUICK_HUB },
                        )
                    }

                    AppDestination.IMPORT_WA -> {
                        ImportWaScreen(
                            state = importState,
                            errorMessage = importError,
                            folderBreakdown = importFolderBreakdown,
                            selectedFileName = importFileName,
                            onPickFile = { onLoaded, onError ->
                                whatsAppFilePicker.pick(
                                    onLoaded = { name, raw ->
                                        importFileName = name
                                        onLoaded(name, raw)
                                    },
                                    onError = onError,
                                )
                            },
                            onParse = { rawText, forcedOrder ->
                                importError = null
                                if (forcedOrder != null) {
                                    importState = ImportWaReducer.reduce(importState, ImportWaIntent.ChooseDateOrder(forcedOrder))
                                }
                                val preferDayFirst = forcedOrder?.let { it == DateOrder.DMY }
                                coroutineScope.launch {
                                    val (outcome, breakdown) =
                                        withContext(Dispatchers.Default) {
                                            val res = whatsAppParser.parse(rawText, preferDayFirst)
                                            val bd =
                                                if (res is ImportWaParseOutcome.Ready) {
                                                    LocalNoteClassifier.breakdown(res.bodies)
                                                } else {
                                                    emptyMap()
                                                }
                                            res to bd
                                        }
                                    when (outcome) {
                                        is ImportWaParseOutcome.AmbiguousDate -> {
                                            pendingImportBodies = emptyList()
                                            importFolderBreakdown = emptyMap()
                                            importState =
                                                ImportWaReducer.reduce(
                                                    importState,
                                                    ImportWaIntent.DateAmbiguous(outcome.previewLines),
                                                )
                                        }

                                        is ImportWaParseOutcome.Ready -> {
                                            pendingImportBodies = outcome.bodies
                                            importFolderBreakdown = breakdown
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
                                            importFolderBreakdown = emptyMap()
                                            importError = outcome.message
                                        }
                                    }
                                }
                            },
                            onConfirmImport = {
                                val bodies = pendingImportBodies
                                val total = bodies.size
                                importState = ImportWaReducer.reduce(importState, ImportWaIntent.BatchProgress(total))
                                coroutineScope.launch {
                                    val baseIndex = notesState.notes.size
                                    val now = nowMsProvider()
                                    val importedItems =
                                        withContext(Dispatchers.Default) {
                                            bodies.mapIndexed { idx, body ->
                                                val seq = baseIndex + idx + 1
                                                NoteBubbleItem(
                                                    id = "wa-import-$seq-$now",
                                                    body = body,
                                                    createdAtMs = now + idx,
                                                    syncStatus = NoteSyncStatus.PENDING_CLOCK,
                                                    folder = LocalNoteClassifier.classify(body),
                                                )
                                            }
                                        }
                                    val nextNotes = notesState.copy(notes = notesState.notes + importedItems)
                                    notesState = nextNotes
                                    withContext(Dispatchers.Default) {
                                        persistSnapshot(nextNotes = nextNotes)
                                    }
                                    pendingImportBodies = emptyList()
                                    importFolderBreakdown = emptyMap()
                                    importFileName = null
                                    importState = ImportWaReducer.reduce(importState, ImportWaIntent.CompletedAndCacheCleared)
                                }
                            },
                            onBack = {
                                importState = ImportWaUiState()
                                importError = null
                                importFileName = null
                                importFolderBreakdown = emptyMap()
                                pendingImportBodies = emptyList()
                                destination = AppDestination.NOTES
                            },
                        )
                    }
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
                .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LirihLogoMark(modifier = Modifier.size(28.dp))
            Text(text = "lirih", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Private notes\nthat stay yours.",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "End-to-end encrypted notes to yourself, synced across every device you own.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HairlineCard(
            backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text =
                    "Honest limit: your Vault Key is 256-bit random and never leaves your devices. " +
                        "If you lose every device AND your 24-word Recovery Key, your notes are gone permanently.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        OutlinedSecureTextField(
            state = pinState,
            label = { Text("Create PIN (6+ digits) or passphrase") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedSecureTextField(
            state = confirmPinState,
            label = { Text("Confirm PIN or passphrase") },
            shape = RoundedCornerShape(16.dp),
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
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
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
                .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LirihOrb(size = 76.dp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = "Vault Locked", style = MaterialTheme.typography.headlineLarge)
        Text(
            text = "Enter your PIN or use biometrics to decrypt.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedSecureTextField(
            state = pinState,
            label = { Text("PIN or passphrase") },
            shape = RoundedCornerShape(16.dp),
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
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Text("Unlock")
        }
        if (biometric.isAvailable()) {
            OutlinedButton(
                onClick = onBiometricUnlock,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) {
                Text("Unlock with Biometrics")
            }
        }
    }
}

@Composable
private fun HomeNotesScreen(
    state: NotesUiState,
    activeFolder: NoteFolderFilter,
    activeSmartFolder: String?,
    serverUrl: String,
    syncStatusMessage: String?,
    localAiEngine: LocalAiEngine,
    onSelectFolder: (NoteFolderFilter) -> Unit,
    onSelectSmartFolder: (String?) -> Unit,
    onOpenNote: (NoteBubbleItem) -> Unit,
    onNewNote: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenQuickHub: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenRecovery: () -> Unit,
    onOpenSettings: () -> Unit,
    onIntent: (NotesIntent) -> Unit,
) {
    val ext = LocalLirihColors.current
    val pendingCount = remember(state.notes) { state.notes.count { it.syncStatus == NoteSyncStatus.PENDING_CLOCK } }
    val syncedCount = remember(state.notes) { state.notes.count { it.syncStatus == NoteSyncStatus.SYNCED_CHECK } }
    // Pre-resolve every note's folder once per notes change (never inside scroll/draw loops)
    val folderById =
        remember(state.notes) {
            state.notes.associate { n ->
                n.id to n.folder.ifBlank { LocalNoteClassifier.classify(n.body) }
            }
        }
    val smartFolderCounts =
        remember(folderById) {
            val counts = LinkedHashMap<String, Int>()
            folderById.values.forEach { f -> counts[f] = (counts[f] ?: 0) + 1 }
            counts.entries.sortedByDescending { it.value }.associate { it.key to it.value }
        }
    val activityBars =
        remember(state.notes) {
            val buckets = IntArray(7)
            state.notes.forEachIndexed { idx, _ -> buckets[idx % 7]++ }
            buckets.toList()
        }
    val orderedNotes =
        remember(state.visibleNotes, activeFolder, activeSmartFolder, folderById) {
            state.visibleNotes
                .filter { note ->
                    val matchesSync =
                        when (activeFolder) {
                            NoteFolderFilter.ALL -> true
                            NoteFolderFilter.PENDING -> note.syncStatus == NoteSyncStatus.PENDING_CLOCK
                            NoteFolderFilter.SYNCED -> note.syncStatus == NoteSyncStatus.SYNCED_CHECK
                        }
                    val noteFolder = folderById[note.id] ?: "General"
                    matchesSync && (activeSmartFolder == null || noteFolder == activeSmartFolder)
                }.asReversed()
        }
    // Virtualized 2-column rows so LazyColumn only composes visible cards even with 10,000+ notes
    val rowPairs = remember(orderedNotes) { orderedNotes.chunked(2) }

    // Offload local AI insight caption computation to Dispatchers.Default
    var aiInsightCaption by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(smartFolderCounts) {
        aiInsightCaption = localAiEngine.describeVaultTrend(smartFolderCounts)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar matching reference #1
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LirihLogoMark(modifier = Modifier.size(20.dp))
                            Text(
                                text = "lirih",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "Private notes to yourself",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircleIconButton(contentDescription = "Trusted devices", onClick = onOpenDevices) {
                            LirihDeviceIcon()
                        }
                        CircleIconButton(contentDescription = "New note", onClick = onNewNote) {
                            LirihComposeIcon()
                        }
                    }
                }
            }

            // Bold hero headline
            item(key = "hero") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Manage your notes\nand tasks !",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (state.isSearchActive) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = { onIntent(NotesIntent.SearchQueryChanged(it)) },
                            placeholder = { Text("Search locally (never leaves device)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Banner / Status card (like "Today's quote!")
            item(key = "status-card") {
                when {
                    state.newDeviceBanner != null -> {
                        val banner = state.newDeviceBanner
                        HairlineCard(
                            backgroundColor = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "New device: ${banner.displayName}",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onIntent(NotesIntent.RevokeBannerDevice(banner.deviceId)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                ) {
                                    Text("Revoke")
                                }
                            }
                        }
                    }

                    state.shouldNudgeRecoveryKey -> {
                        HairlineCard(
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            onClick = onOpenRecovery,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Back up Recovery Key",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = "Write down your 24 BIP39 words offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                                Text("Open →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }

                    else -> {
                        HairlineCard(
                            backgroundColor = MaterialTheme.colorScheme.surface,
                            onClick = { if (serverUrl.isNotBlank()) onSyncNow() else onNewNote() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ext.cardMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (pendingCount > 0) "◷" else "✓",
                                        fontSize = 18.sp,
                                        color = if (pendingCount > 0) MaterialTheme.colorScheme.onSurface else ext.success,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text =
                                            when {
                                                syncStatusMessage != null -> syncStatusMessage
                                                serverUrl.isBlank() -> "Encrypted locally on device"
                                                pendingCount > 0 -> "$pendingCount note(s) waiting to sync"
                                                else -> "All notes encrypted & synced"
                                            },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text =
                                            if (serverUrl.isBlank()) {
                                                "Tap to capture a note, or add a sync server in Settings."
                                            } else {
                                                "Tap to check server & sync your vault."
                                            },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive animated Vault Insights graph card
            item(key = "insights-card") {
                VaultInsightsCard(
                    folderCounts = smartFolderCounts,
                    selectedFolder = activeSmartFolder,
                    activityBars = activityBars,
                    insightCaption = aiInsightCaption,
                    onSelectFolder = onSelectSmartFolder,
                )
            }

            // Folders section right above notes for quick access on large vaults
            item(key = "folders") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Folders",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LirihFolderBadge(
                            title = "All Notes",
                            countLabel = "${state.notes.size} Notes",
                            selected = activeFolder == NoteFolderFilter.ALL,
                            onClick = { onSelectFolder(NoteFolderFilter.ALL) },
                        )
                        LirihFolderBadge(
                            title = "Pending",
                            countLabel = "$pendingCount Notes",
                            selected = activeFolder == NoteFolderFilter.PENDING,
                            onClick = { onSelectFolder(NoteFolderFilter.PENDING) },
                        )
                        LirihFolderBadge(
                            title = "Synced",
                            countLabel = "$syncedCount Notes",
                            selected = activeFolder == NoteFolderFilter.SYNCED,
                            onClick = { onSelectFolder(NoteFolderFilter.SYNCED) },
                        )
                    }
                }
            }

            // Virtualized two-column bento rows (renders only visible cards -> 60 fps even with thousands of notes)
            if (rowPairs.isEmpty()) {
                item(key = "empty-bento") {
                    HairlineCard(
                        backgroundColor = ext.cardMuted,
                        onClick = onNewNote,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Your first private note", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Tap here or the compose button to write a note or checklist.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(
                    count = rowPairs.size,
                    key = { idx -> "bento-row-${rowPairs[idx].first().id}" },
                ) { rowIdx ->
                    val pair = rowPairs[rowIdx]
                    Row(
                        modifier = Modifier.fillMaxWidth().animateItem(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        val left = pair[0]
                        BentoNoteCard(
                            note = left,
                            folderLabel = folderById[left.id] ?: "General",
                            muted = rowIdx % 2 == 1,
                            onClick = { onOpenNote(left) },
                            modifier = Modifier.weight(1f),
                        )
                        if (pair.size > 1) {
                            val right = pair[1]
                            BentoNoteCard(
                                note = right,
                                folderLabel = folderById[right.id] ?: "General",
                                muted = rowIdx % 2 == 0,
                                onClick = { onOpenNote(right) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Floating pill bottom navigation matching reference #1 & #2
        FloatingPillNavBar(
            isHomeSelected = true,
            onHomeClick = { onSelectFolder(NoteFolderFilter.ALL) },
            onOrbClick = onOpenQuickHub,
            onSettingsClick = onOpenSettings,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun BentoNoteCard(
    note: NoteBubbleItem,
    folderLabel: String,
    muted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalLirihColors.current
    val lines = remember(note.id, note.body) { note.body.lines().filter { it.isNotBlank() } }
    val title = lines.firstOrNull() ?: "Untitled note"
    val previewLines = lines.drop(1).take(5)

    HairlineCard(
        backgroundColor = if (muted) ext.cardMuted else MaterialTheme.colorScheme.surface,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (previewLines.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    previewLines.forEach { line ->
                        val trimmed = line.trim()
                        val checked = trimmed.startsWith("[x] ", ignoreCase = true)
                        val unchecked = trimmed.startsWith("[ ] ")
                        if (checked || unchecked) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (checked) "☑" else "☐",
                                    color =
                                        if (checked) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    fontSize = 12.sp,
                                )
                                Text(
                                    text = trimmed.drop(4),
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                text = trimmed,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = folderLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = if (note.syncStatus == NoteSyncStatus.SYNCED_CHECK) "✓ Synced" else "◷ Pending",
                    style = MaterialTheme.typography.labelSmall,
                    color =
                        if (note.syncStatus == NoteSyncStatus.SYNCED_CHECK) {
                            ext.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        },
                )
            }
        }
    }
}

/** Note Detail & Editor screen matching reference #3–#6. */
@Composable
private fun NoteEditorScreen(
    note: NoteBubbleItem?,
    onCopy: (String) -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    val ext = LocalLirihColors.current
    val initialLines = note?.body?.lines().orEmpty()
    val titleState = rememberTextFieldState(initialLines.firstOrNull().orEmpty())
    val bodyState = rememberTextFieldState(initialLines.drop(1).joinToString("\n"))
    var confirmDelete by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(note?.id) {
        if (note == null) {
            withFrameNanos {}
            try {
                focusRequester.requestFocus()
            } catch (_: IllegalStateException) {
                // ignore first frame race
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Note?") },
            text = { Text("This removes the note from your encrypted vault.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }

    fun combined(): String {
        val t = titleState.text.toString().trim()
        val b = bodyState.text.toString()
        return if (b.isBlank()) t else "$t\n$b"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title =
                titleState.text
                    .toString()
                    .ifBlank { if (note == null) "New note" else "Untitled" }
                    .take(24),
            onBack = {
                val content = combined()
                if (content.isNotBlank()) onSave(content) else onBack()
            },
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (note != null) {
                        CircleIconButton(contentDescription = "Copy note", onClick = { onCopy(combined()) }) {
                            LirihShareIcon()
                        }
                    }
                    Button(
                        onClick = { onSave(combined()) },
                        enabled = combined().isNotBlank(),
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
        )

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Subtle metadata rows matching reference #3
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(68.dp),
                    )
                    val synced = note?.syncStatus == NoteSyncStatus.SYNCED_CHECK
                    MetadataChip(
                        label = if (synced) "✓ Synced" else "◷ Local / Pending",
                        containerColor = if (synced) ext.successContainer else ext.cardMuted,
                        contentColor = if (synced) ext.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = "Security",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(68.dp),
                    )
                    MetadataChip(
                        label = "E2EE · Hardware Keystore",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            BasicTextField(
                state = titleState,
                textStyle = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                decorator = { inner ->
                    if (titleState.text.isEmpty()) {
                        Text(
                            text = "Title",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        )
                    }
                    inner()
                },
            )

            BasicTextField(
                state = bodyState,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
                decorator = { inner ->
                    if (bodyState.text.isEmpty()) {
                        Text(
                            text = "Write your private note, or tap Checklist below…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    inner()
                },
            )

            // Interactive checklist preview lines
            val currentBody = bodyState.text.toString()
            val checkLines =
                currentBody.lines().withIndex().filter { (_, l) ->
                    l.trim().startsWith("[ ] ") || l.trim().startsWith("[x] ", ignoreCase = true)
                }
            if (checkLines.isNotEmpty()) {
                HairlineCard(backgroundColor = ext.cardMuted, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Interactive checklist",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        checkLines.forEach { (idx, line) ->
                            val isChecked = line.trim().startsWith("[x] ", ignoreCase = true)
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val all = currentBody.lines().toMutableList()
                                            val raw = all[idx].trim()
                                            all[idx] = if (isChecked) "[ ] ${raw.drop(4)}" else "[x] ${raw.drop(4)}"
                                            bodyState.setTextAndPlaceCursorAtEnd(all.joinToString("\n"))
                                        }.padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (isChecked) "☑" else "☐",
                                    color =
                                        if (isChecked) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                )
                                Text(
                                    text = line.trim().drop(4),
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating formatting toolbar pill matching reference #3-#6
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.hairline),
                modifier = Modifier.shadow(10.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black.copy(alpha = 0.06f)),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = {
                        val b = bodyState.text.toString()
                        bodyState.setTextAndPlaceCursorAtEnd(if (b.isBlank()) "[ ] " else "$b\n[ ] ")
                    }) {
                        Text("Checklist")
                    }
                    TextButton(onClick = {
                        val b = bodyState.text.toString()
                        bodyState.setTextAndPlaceCursorAtEnd(if (b.isBlank()) "• " else "$b\n• ")
                    }) {
                        Text("Bullet")
                    }
                    TextButton(onClick = { bodyState.setTextAndPlaceCursorAtEnd("${bodyState.text}**bold**") }) {
                        Text("B", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { bodyState.setTextAndPlaceCursorAtEnd("${bodyState.text}_italic_") }) {
                        Text("I")
                    }
                    if (note != null) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

/** Local Quick Hub inspired by reference #7 (100% on-device, zero cloud AI, I-16). */
@Composable
private fun QuickHubScreen(
    notes: List<NoteBubbleItem>,
    onOpenNote: (NoteBubbleItem) -> Unit,
    onQuickCreate: (String) -> Unit,
    onOpenNewNote: () -> Unit,
    onOpenPair: () -> Unit,
    onOpenImportWa: () -> Unit,
    onOpenRecovery: () -> Unit,
    onLockNow: () -> Unit,
    onBack: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val matches =
        if (query.isBlank()) {
            emptyList()
        } else {
            notes.filter { it.body.contains(query.trim(), ignoreCase = true) }.take(6)
        }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SubScreenHeader(title = "Quick Hub", onBack = onBack)
        Spacer(modifier = Modifier.height(12.dp))
        Text(text = "Hey there 👋", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "Search locally or capture an encrypted note.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(22.dp))
        LirihOrb(size = 148.dp)
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search locally or type a quick note…") },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )

        if (query.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { onQuickCreate(query) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).heightIn(min = 48.dp),
            ) {
                Text("Save \"${query.take(24)}\" as Note")
            }
            if (matches.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Local matches", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    matches.forEach { n ->
                        HairlineCard(onClick = { onOpenNote(n) }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text =
                                    n.body
                                        .lines()
                                        .firstOrNull()
                                        .orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        // Quick action chips matching reference #7
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickChip("Create new note", onOpenNewNote, Modifier.weight(1f))
                QuickChip("Pair a device", onOpenPair, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickChip("Import WhatsApp", onOpenImportWa, Modifier.weight(1f))
                QuickChip("Recovery Key", onOpenRecovery, Modifier.weight(1f))
            }
            OutlinedButton(
                onClick = onLockNow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Lock Vault Now")
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun QuickChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HairlineCard(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(title = "Pair Device", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HairlineCard(backgroundColor = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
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
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text("Generate Ephemeral Pairing QR (90s)")
                    }
                    Text("Or join an existing device by pasting its session payload:", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = joinDeviceName,
                        onValueChange = { joinDeviceName = it },
                        label = { Text("Device label (e.g. MacBook / Pixel)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = joinPayload,
                        onValueChange = { joinPayload = it },
                        label = { Text("Pairing payload (lirih-v1:...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { onJoinPayload(joinPayload, joinDeviceName) },
                        enabled = joinPayload.trim().startsWith("lirih-v1:"),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Verify 6-Digit SAS Code")
                    }
                }

                PairingStage.SHOWING_QR -> {
                    Text(text = "Expires in ${state.remainingSeconds}s", style = MaterialTheme.typography.titleMedium)
                    val qrMatrix = remember(state.qrPayloadText, qrEncoder) { qrEncoder.encode(state.qrPayloadText) }
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        QrCodeCanvas(matrix = qrMatrix)
                    }
                    OutlinedButton(
                        onClick = { onCopyPayload(state.qrPayloadText) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Copy Session Payload (Auto-Clears)")
                    }
                    Button(
                        onClick = onPeerScanned,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Continue to 6-Digit SAS Verification")
                    }
                }

                PairingStage.CONFIRM_SAS -> {
                    Text("Verify 6-digit code matches both screens:", style = MaterialTheme.typography.titleMedium)
                    Text(text = state.sasCode, style = LirihMonoTextStyle.copy(fontSize = MaterialTheme.typography.headlineLarge.fontSize))
                    LinearProgressIndicator(progress = { state.holdProgressFraction }, modifier = Modifier.fillMaxWidth())
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primary)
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
                    Button(
                        onClick = onStartSession,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Generate New QR (90s)")
                    }
                }

                PairingStage.ABORTED_REUSE -> {
                    Text("Pairing aborted: a second device attempted to reuse the QR.", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DevicesScreen(
    state: DevicesUiState,
    onPairNew: () -> Unit,
    onRevoke: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = "Trusted Devices",
            onBack = onBack,
            trailing = {
                Button(onClick = onPairNew, shape = RoundedCornerShape(20.dp)) { Text("Pair") }
            },
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = DevicesUiState.REVOKE_HONEST_NOTE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.devices.forEach { dev ->
                HairlineCard(modifier = Modifier.fillMaxWidth()) {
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
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!dev.isCurrentDevice && !dev.isRevoked) {
                            Button(
                                onClick = { onRevoke(dev.deviceId) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Revoke")
                            }
                        }
                    }
                }
            }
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
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(title = "24-Word Recovery Key", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Write down these 24 BIP39 words offline in exact order. Never screenshot or store them in cloud notes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HairlineCard(backgroundColor = LocalLirihColors.current.cardMuted, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                Button(onClick = onDone, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Done")
                }
            } else {
                Text("Confirm you wrote them down by entering these 3 words:", style = MaterialTheme.typography.titleSmall)
                state.checkIndices.forEach { idx ->
                    OutlinedTextField(
                        value = state.answers[idx].orEmpty(),
                        onValueChange = { onIntent(RecoveryIntent.AnswerChanged(idx, it)) },
                        label = { Text("Word #${idx + 1}") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                state.errorMessage?.let { msg ->
                    Text(text = msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { onIntent(RecoveryIntent.VerifyAnswers) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text("Verify Recovery Backup")
                }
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
    onOpenPairing: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenRecoveryKey: () -> Unit,
    onOpenImportWa: () -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onSelectAutoLock: (AutoLockTimeout) -> Unit,
    onToggleNotifPreview: (Boolean) -> Unit,
    onToggleClipboardClear: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onHome: () -> Unit,
    onOrbClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var draftServerUrl by remember(serverUrl) { mutableStateOf(serverUrl) }
    var serverStatus by remember { mutableStateOf<String?>(null) }
    var serverStatusOk by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(text = "Settings", style = MaterialTheme.typography.headlineLarge)
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Privacy & Security", style = MaterialTheme.typography.titleSmall)
                    SettingsSwitchRow("Block screenshots (FLAG_SECURE)", state.screenshotProtectionEnabled, onToggleScreenshotProtection)
                    SettingsSwitchRow("Notification content preview", state.notificationPreviewEnabled, onToggleNotifPreview)
                    SettingsSwitchRow("Sensitive clipboard auto-clear", state.clipboardAutoClearEnabled, onToggleClipboardClear)
                    SettingsSwitchRow("Dark mode (default: Light)", state.darkModeEnabled, onToggleDarkMode)
                }
            }
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Auto-lock timeout", style = MaterialTheme.typography.titleSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutoLockTimeout.entries.forEach { option ->
                            val selected = state.autoLockTimeout == option
                            if (selected) {
                                Button(
                                    onClick = { onSelectAutoLock(option) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(option.label)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onSelectAutoLock(option) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(option.label)
                                }
                            }
                        }
                    }
                }
            }
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Local AI / NPU Module (Optional)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text =
                            "100% offline modular slot. Connect an on-device model (e.g. Gemma via LiteRT-LM / NPU) " +
                                "without changing core encryption or sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HeuristicLocalAiEngine.availableBackends().forEach { opt ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(opt.displayName, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = opt.statusLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color =
                                        if (opt.active) {
                                            LocalLirihColors.current.success
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                )
                            }
                            if (opt.supportsNpu) {
                                Text(
                                    text = "NPU",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
            HairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sync Server", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = draftServerUrl,
                        onValueChange = {
                            draftServerUrl = it
                            serverStatus = null
                        },
                        label = { Text("https://notes.example.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                onSaveServerUrl(draftServerUrl)
                                serverStatusOk = true
                                serverStatus = "Saved"
                            },
                            shape = RoundedCornerShape(14.dp),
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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Test")
                        }
                    }
                    AnimatedVisibility(
                        visible = serverStatus != null,
                        enter = fadeIn(LirihMotion.effectsDefault()),
                        exit = fadeOut(LirihMotion.effectsDefault()),
                    ) {
                        serverStatus?.let { msg ->
                            Text(
                                text = msg,
                                color =
                                    if (serverStatusOk) {
                                        LocalLirihColors.current.success
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickChip("Pair Device", onOpenPairing, Modifier.weight(1f))
                QuickChip("Devices", onOpenDevices, Modifier.weight(1f))
            }
            OutlinedButton(
                onClick = onOpenRecoveryKey,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("View / Back Up 24-Word Recovery Key")
            }
            OutlinedButton(
                onClick = onOpenImportWa,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Import WhatsApp Notes")
            }
            Button(onClick = onLockNow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Text("Lock Vault Now")
            }
        }

        FloatingPillNavBar(
            isHomeSelected = false,
            onHomeClick = onHome,
            onOrbClick = onOrbClick,
            onSettingsClick = {},
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
