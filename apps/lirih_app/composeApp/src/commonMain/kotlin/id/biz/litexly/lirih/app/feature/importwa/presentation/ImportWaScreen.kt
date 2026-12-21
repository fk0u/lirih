package id.biz.litexly.lirih.app.feature.importwa.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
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

object UnavailableWhatsAppImportParser : WhatsAppImportParser {
    override fun parse(
        rawText: String,
        preferDayFirst: Boolean?,
    ): ImportWaParseOutcome = ImportWaParseOutcome.Error("WhatsApp import parser is not wired on this platform build yet.")
}

@Composable
internal fun ImportWaScreen(
    state: ImportWaUiState,
    errorMessage: String?,
    onParse: (rawText: String, forcedOrder: DateOrder?) -> Unit,
    onConfirmImport: () -> Unit,
    onBack: () -> Unit,
) {
    var rawText by remember { mutableStateOf("") }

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
                text = "Parsing runs 100% locally on this device. Your export is never uploaded before encryption.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            errorMessage?.let { msg ->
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
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("Paste WhatsApp exported _chat.txt") },
                        minLines = 6,
                        maxLines = 12,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onParse(rawText, null) },
                        enabled = rawText.isNotBlank(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text("Parse & Preview")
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
                            Text(text = "Messages ready to import: ${state.totalMessages}", style = MaterialTheme.typography.titleMedium)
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
                    Button(
                        onClick = onConfirmImport,
                        enabled = state.totalMessages > 0,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text("Import Notes")
                    }
                }

                ImportWaStage.IMPORTING -> {
                    Text(
                        text = "Encrypting & importing ${state.importedMessages} / ${state.totalMessages}…",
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
