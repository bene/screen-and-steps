package dev.bene.screenandsteps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.bene.screenandsteps.core.Api
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.PlateButton
import dev.bene.screenandsteps.ui.theme.ScreenAndStepsTheme
import dev.bene.screenandsteps.ui.theme.SunkenButton
import dev.bene.screenandsteps.ui.theme.Type

/**
 * What the app does with step data. Health Connect opens this from its permission screen,
 * and Android from the app's permission usage page.
 */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScreenAndStepsTheme {
                val c = AppTheme.colors
                Column(
                    Modifier.fillMaxSize().background(c.ground).systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Your data", style = Type.largeTitle, color = c.ink)
                    Paragraph("Screen & Steps reads your daily step count from Health Connect, for the last 7 days. It reads no other health data.")
                    Paragraph("With usage access, it adds up how many minutes you spent in apps today. Which apps you use stays on this phone; only the total leaves it.")
                    Paragraph("The server stores your name, avatar, friend code, friends and one line per day: steps, screen minutes and points. Your friends see those totals and nothing else. If you sign in with email, the server also keeps your address, only to sign you in.")
                    Paragraph("Delete your account in Settings and all of it is gone from the server for good.")
                    val uriHandler = LocalUriHandler.current
                    SunkenButton("Read the full privacy policy", { runCatching { uriHandler.openUri(Api.privacyUrl) } })
                    PlateButton("Done", ::finish, Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun Paragraph(text: String) {
    Text(text, style = Type.body, color = AppTheme.colors.ink)
}
