package id.biz.litexly.lirih.app.feature.importwa.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import id.biz.litexly.lirih.app.core.theme.LocalLirihColors
import id.biz.litexly.lirih.app.core.ui.HairlineCard
import id.biz.litexly.lirih.app.core.ui.SubScreenHeader
import id.biz.litexly.lirih.core.importwa.DateOrder

/** Result of parsing a pasted or selected local WhatsApp text export. */
sealed interface ImportWaParseOutcome {
    data class AmbiguousDate(
        val previewLines: List<String>,
    ) : ImportWaParseOutcome

    data class Ready(
        val bodies: List<String>,
        val omittedMediaCount: Int,
        val skippedSystemMessages: Int,
    ) : ImportWaParseOutcome

    data class Error(
        val message: String,
    ) : ImportWaParseOutcome
}

/** Injectable local-only WhatsApp export parser (backed by `WhatsAppImporter` + `SodiumCrypto`). */
fun interface WhatsAppImportParser {
    fun parse(
        rawText: String,
        preferDayFirst: Boolean?,
    ): ImportWaParseOutcome
}

/**
 * Injectable platform picker that opens a local WhatsApp `.zip` or `.txt` export
 * and returns its extracted UTF-8 chat text in memory (zero plaintext temp files).
 */
fun interface WhatsAppFilePicker {
    fun pick(
        onLoaded: (fileName: String, rawText: String) -> Unit,
        onError: (String) -> Unit,
    )
}

object UnavailableWhatsAppImportParser : WhatsAppImportParser {
    override fun parse(
        rawText: String,
        preferDayFirst: Boolean?,
    ): ImportWaParseOutcome = ImportWaParseOutcome.Error("WhatsApp import parser is not wired on this platform build yet.")
}

object UnavailableWhatsAppFilePicker : WhatsAppFilePicker {
    override fun pick(
        onLoaded: (fileName: String, rawText: String) -> Unit,
        onError: (String) -> Unit,
    ) {
        onError("File picker unavailable on this platform. Paste exported _chat.txt below.")
    }
}

@Composable
internal fun ImportWaScreen(
    state: ImportWaUiState,
    errorMessage: String?,
    folderBreakdown: Map<String, Int>,
    selectedFileName: String?,
    onPickFile: (onLoaded: (fileName: String, rawText: String) -> Unit, onError: (String) -> Unit) -> Unit,
    onParse: (rawText: String, forcedOrder: DateOrder?) -> Unit,
    onConfirmImport: () -> Unit,
    onBack: () -> Unit,
) {
    var rawText by remember { mutableStateOf("") }
    var pickedName by remember(selectedFileName) { mutableStateOf(selectedFileName) }
    var pickerError by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(title = "Import WhatsApp", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text =
                    "Extracts .zip directly in memory and auto-sorts notes into smart folders " +
                        "100% locally on your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            (pickerError ?: errorMessage)?.let { msg ->
                HairlineCard(backgroundColor = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            when (state.stage) {
                ImportWaStage.SELECT_FILE -> {
                    Button(
                        onClick = {
                            pickerError = null
                            onPickFile(
                                { name, content ->
                                    pickedName = name
                                    rawText = content
                                    onParse(content, null)
                                },
                                { err -> pickerError = err },
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    ) {
                        Text("Pick WhatsApp .zip or .txt Export")
                    }
                    pickedName?.let { name ->
                        Text(
                            text = "Loaded: $name",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalLirihColors.current.success,
                        )
                    }
                    Text(
                        text = "Or paste exported _chat.txt text:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("WhatsApp exported _chat.txt") },
                        minLines = 5,
                        maxLines = 10,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            pickerError = null
                            onParse(rawText, null)
                        },
                        enabled = rawText.isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Text("Parse & Auto-Categorize")
                    }
                }

                ImportWaStage.DISAMBIGUATE_DATE -> {
                    Text(
                        text = "Confirm the date format used in these sample lines:",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    HairlineCard(backgroundColor = LocalLirihColors.current.cardMuted, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            state.previewDateLines.forEach { line ->
                                Text(text = line, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { onParse(rawText, DateOrder.DMY) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("DD/MM (DMY)")
                        }
                        OutlinedButton(
                            onClick = { onParse(rawText, DateOrder.MDY) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("MM/DD (MDY)")
                        }
                    }
                }

                ImportWaStage.PREVIEW -> {
                    HairlineCard(backgroundColor = LocalLirihColors.current.cardMuted, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Ready to import: ${state.totalMessages} notes",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Omitted media placeholders: ${state.omittedMediaCount}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Skipped system messages: ${state.skippedSystemMessages}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    if (folderBreakdown.isNotEmpty()) {
                        val maxCount = folderBreakdown.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                        HairlineCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("Smart Folder Preview (On-Device)", style = MaterialTheme.typography.titleSmall)
                                folderBreakdown.forEach { (folder, count) ->
                                    val fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(folder, style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                "$count notes",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(LocalLirihColors.current.cardMuted),
                                        ) {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth(fraction)
                                                        .height(8.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(MaterialTheme.colorScheme.secondary),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = onConfirmImport,
                        enabled = state.totalMessages > 0,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    ) {
                        Text("Import & Organize Notes")
                    }
                }

                ImportWaStage.IMPORTING -> {
                    Text(
                        text = "Encrypting & sorting ${state.importedMessages} / ${state.totalMessages}…",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    LinearProgressIndicator(
                        progress = { state.progressFraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                ImportWaStage.DONE -> {
                    HairlineCard(backgroundColor = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = ImportWaUiState.DELETE_ZIP_REMINDER,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    Button(
                        onClick = onBack,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text("Back to Notes")
                    }
                }
            }
        }
    }
}
