package dev.bene.screenandsteps

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import dev.bene.screenandsteps.core.Api
import dev.bene.screenandsteps.core.DeepLink
import dev.bene.screenandsteps.ui.AppModel
import dev.bene.screenandsteps.ui.AppRoot
import dev.bene.screenandsteps.ui.LaunchOptions
import dev.bene.screenandsteps.ui.theme.ScreenAndStepsTheme

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
                AppModel(application, LaunchOptions.from(intent)) as T
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Debug builds can point at a server on this computer: --es apiBaseURL http://10.0.2.2:3000
        if (BuildConfig.DEBUG) intent?.getStringExtra("apiBaseURL")?.let(Api::overrideBaseUrl)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ScreenAndStepsTheme {
                AppRoot(model)
            }
        }
        if (savedInstanceState == null) open(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(intent)
    }

    /** Invite links, widget taps and the like. */
    private fun open(intent: Intent?) {
        val url = intent?.dataString ?: return
        DeepLink.parse(url)?.let(model::open)
    }
}
