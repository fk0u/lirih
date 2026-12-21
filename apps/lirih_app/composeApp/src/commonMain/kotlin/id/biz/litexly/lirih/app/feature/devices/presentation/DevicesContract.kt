package id.biz.litexly.lirih.app.feature.devices.presentation

import id.biz.litexly.lirih.app.core.mvi.UiState
import id.biz.litexly.lirih.app.core.security.AutoLockTimeout

data class DeviceListItem(
    val deviceId: String,
    val decryptedName: String,
    val isCurrentDevice: Boolean,
    val inProbation: Boolean,
    val isRevoked: Boolean,
)

data class DevicesUiState(
    val devices: List<DeviceListItem> = emptyList(),
) : UiState {
    companion object {
        /** I-10 honest disclosure copy when revoking a lost device. */
        const val REVOKE_HONEST_NOTE: String =
            "Revoking rotates the Vault Key and blocks future sync. Data already synced to that device remains on it."
    }
}

data class SettingsUiState(
    /** I-17: FLAG_SECURE enabled by default, user-toggleable. */
    val screenshotProtectionEnabled: Boolean = true,
    /** I-17: notification content preview OFF by default. */
    val notificationPreviewEnabled: Boolean = false,
    /** I-17: sensitive clipboard auto-clear ON by default. */
    val clipboardAutoClearEnabled: Boolean = true,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.ONE_MINUTE,
    /** Explicit opt-in dark mode; light mode is always the default. */
    val darkModeEnabled: Boolean = false,
) : UiState
