package org.agroleaf.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.agroleaf.app.ui.language.languageStore
import org.agroleaf.app.ui.navigation.AgroLeafRoot
import org.agroleaf.app.ui.onboarding.consentStore

/** Single activity: all screens are Compose destinations in ui/navigation/AppNavHost.kt. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val languageStore = languageStore()
        val consentStore = consentStore()
        val container = (application as AgroLeafApp).container
        setContent {
            AgroLeafRoot(
                languageStore = languageStore,
                imageSource = container.imageSource,
                consentStore = consentStore,
                historyRepository = container.historyRepository,
            )
        }
    }
}
