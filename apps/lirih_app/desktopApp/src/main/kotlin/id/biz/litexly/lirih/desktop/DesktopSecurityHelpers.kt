package id.biz.litexly.lirih.desktop

import id.biz.litexly.lirih.app.platform.SensitiveClipboard
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.util.Timer
import java.util.TimerTask

/** Desktop AWT clipboard helper with 60-second auto-clear when enabled (I-17). */
class DesktopSecurityHelpers(
    private val autoClearDelayMs: Long = 60_000L,
) : SensitiveClipboard {
    private val timer = Timer("lirih-clipboard-clear", true)

    override fun copySensitive(
        text: String,
        autoClearEnabled: Boolean,
    ) {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        clipboard.setContents(StringSelection(text), null)
        if (autoClearEnabled) {
            timer.schedule(
                object : TimerTask() {
                    override fun run() {
                        val current =
                            try {
                                clipboard.getData(DataFlavor.stringFlavor) as? String
                            } catch (_: Exception) {
                                null
                            }
                        if (current == text) {
                            clipboard.setContents(StringSelection(""), null)
                        }
                    }
                },
                autoClearDelayMs,
            )
        }
    }
}
