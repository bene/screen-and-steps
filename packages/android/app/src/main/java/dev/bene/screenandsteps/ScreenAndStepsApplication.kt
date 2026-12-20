package dev.bene.screenandsteps

import android.app.Application
import dev.bene.screenandsteps.core.Api
import dev.bene.screenandsteps.core.BoardCache
import dev.bene.screenandsteps.core.LocalLog
import dev.bene.screenandsteps.core.SessionStore
import dev.bene.screenandsteps.core.Sync
import dev.bene.screenandsteps.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Opens the stores the app, the widgets and the background sync share. */
class ScreenAndStepsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        LocalLog.init(this)
        SessionStore.init(this)
        Api.init(this)
        BoardCache.init(this)
        Sync.init(this)
        // The widget picker's previews, drawn from sample data (Android 15 and later).
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { Widgets.publishPreviews(this@ScreenAndStepsApplication) }
    }
}
