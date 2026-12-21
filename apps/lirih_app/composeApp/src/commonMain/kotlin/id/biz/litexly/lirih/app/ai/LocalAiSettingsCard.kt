package id.biz.litexly.lirih.app.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.biz.litexly.lirih.app.core.theme.LocalLirihColors
import id.biz.litexly.lirih.app.core.ui.HairlineCard
import kotlinx.coroutines.launch

/**
 * Interactive Settings card for downloading, verifying, deleting, and managing
 * optional offline AI / NLP modules (e.g. Gemma / LiteRT-LM NPU packs).
 *
 * Strictly zero-cloud-data: only HTTPS model pack downloads occur; note content
 * never leaves the device (I-16).
 */
@Composable
fun LocalAiSettingsCard(
    modelManager: LocalAiModelManager,
    onAutoSortVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val ext = LocalLirihColors.current
    val states =
        remember {
            mutableStateMapOf<String, ModelInstallState>().apply {
                modelManager.listInstalled().forEach { (id, installed) -> put(id, installed) }
            }
        }
    val urlInputs = remember { mutableStateMapOf<String, String>() }
    var activeDownloadId by remember { mutableStateOf<String?>(null) }

    HairlineCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Local AI & NLP Modules", style = MaterialTheme.typography.titleSmall)
            Text(
                text =
                    "Optional offline packs (HTTPS-only, SHA-256 verified, stored in app-private storage). " +
                        "Notes never leave your device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
                onClick = onAutoSortVault,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Auto-Sort All Notes & Topics Now")
            }

            LocalAiModelCatalog.MODELS.forEach { spec ->
                val state = states[spec.id] ?: ModelInstallState.NotInstalled
                HairlineCard(
                    backgroundColor = ext.cardMuted,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.name, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = spec.sizeLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (spec.builtIn) ext.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (spec.supportsNpu) {
                                Text(
                                    text = "NPU",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            text = spec.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (spec.builtIn) {
                            Text(
                                text = "Active · Ready offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.success,
                            )
                        } else {
                            when (state) {
                                is ModelInstallState.NotInstalled,
                                is ModelInstallState.Error,
                                -> {
                                    if (state is ModelInstallState.Error) {
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    val urlValue = urlInputs[spec.id].orEmpty()
                                    OutlinedTextField(
                                        value = urlValue,
                                        onValueChange = { urlInputs[spec.id] = it },
                                        label = { Text("Direct HTTPS model URL") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Button(
                                        onClick = {
                                            activeDownloadId = spec.id
                                            states[spec.id] = ModelInstallState.Downloading(0f, 0L)
                                            scope.launch {
                                                val res =
                                                    modelManager.downloadModel(
                                                        spec = spec,
                                                        downloadUrl = urlValue,
                                                        onProgress = { frac, bytes ->
                                                            states[spec.id] = ModelInstallState.Downloading(frac, bytes)
                                                        },
                                                    )
                                                activeDownloadId = null
                                                res
                                                    .onSuccess { installed -> states[spec.id] = installed }
                                                    .onFailure { err ->
                                                        states[spec.id] =
                                                            ModelInstallState.Error(
                                                                err.message ?: "Download failed",
                                                            )
                                                    }
                                            }
                                        },
                                        enabled = urlValue.trim().startsWith("https://") && activeDownloadId == null,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Text("Download Module")
                                    }
                                }

                                is ModelInstallState.Downloading -> {
                                    if (state.progressFraction >= 0f) {
                                        LinearProgressIndicator(
                                            progress = { state.progressFraction },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                    Text(
                                        text = "Downloading… ${state.bytesDownloaded / 1024} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                is ModelInstallState.Installed -> {
                                    Text(
                                        text =
                                            "Installed (${state.sizeBytes / 1024} KB)" +
                                                if (state.sha256Hex.isNotBlank()) " · SHA-256 ${state.sha256Hex.take(12)}…" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.success,
                                    )
                                    TextButton(
                                        onClick = {
                                            if (modelManager.deleteModel(spec)) {
                                                states[spec.id] = ModelInstallState.NotInstalled
                                            }
                                        },
                                    ) {
                                        Text("Remove Module", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
