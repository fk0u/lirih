package id.biz.litexly.lirih.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import id.biz.litexly.lirih.app.LirihApp

fun main() =
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Lirih",
        ) {
            LirihApp()
        }
    }
