package id.biz.litexly.lirih

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import id.biz.litexly.lirih.app.LirihApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // I-17: FLAG_SECURE enabled by default (user-toggleable in Phase 4 settings)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            LirihApp()
        }
    }
}
