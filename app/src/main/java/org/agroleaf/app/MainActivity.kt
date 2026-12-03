package org.agroleaf.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.agroleaf.app.ui.language.languageStore
import org.agroleaf.app.ui.navigation.AgroLeafRoot

/** Single activity: all screens are Compose destinations in ui/navigation/AppNavHost.kt. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val languageStore = languageStore()
        setContent {
            AgroLeafRoot(
                languageStore = languageStore,
                imageSource = (application as AgroLeafApp).container.imageSource,
            )
        }
    }
}
