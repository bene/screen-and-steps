package dev.bene.screenandsteps.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.util.TypedValue
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.core.content.res.ResourcesCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dev.bene.screenandsteps.R
import dev.bene.screenandsteps.core.Api
import dev.bene.screenandsteps.core.Board
import dev.bene.screenandsteps.core.BoardCache
import dev.bene.screenandsteps.core.DeepLink
import dev.bene.screenandsteps.core.Period
import dev.bene.screenandsteps.core.SampleData
import kotlin.math.ceil

/** Redraws every widget on the home screen from the cached board. */
object Widgets {
    /** Bumped on every update, so a widget that's still composed reads the board again. */
    internal val versionKey = longPreferencesKey("version")
    internal val periodKey = stringPreferencesKey("period")

    suspend fun update(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val now = System.currentTimeMillis()
        for (widget in listOf(StandingWidget(), LeaderboardWidget())) {
            for (id in manager.getGlanceIds(widget.javaClass)) {
                updateAppWidgetState(context, id) { it[versionKey] = now }
            }
            widget.updateAll(context)
        }
    }

    /**
     * Generated previews for the widget picker on Android 15 and later. The system limits how
     * often an app may publish them, so this runs once per install or update.
     */
    suspend fun publishPreviews(context: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (prefs.getLong("previewsInstalledAt", 0) == installed) return
        val manager = GlanceAppWidgetManager(context)
        val success = GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS
        val done = runCatching {
            manager.setWidgetPreviews(StandingWidgetReceiver::class) == success &&
                manager.setWidgetPreviews(LeaderboardWidgetReceiver::class) == success
        }.getOrDefault(false)
        if (done) prefs.edit { putLong("previewsInstalledAt", installed) }
    }

    fun period(prefs: Preferences): Period =
        Period.entries.firstOrNull { it.name == prefs[periodKey] } ?: Period.Today
}

/** What a widget shows: the board as this phone knows it right now. */
internal data class WidgetData(val signedIn: Boolean, val board: Board?) {
    val me get() = board?.me
    val hasFriends get() = (board?.entries?.size ?: 0) > 1

    companion object {
        fun load(): WidgetData {
            val signedIn = Api.signedIn != null
            return WidgetData(signedIn, if (signedIn) BoardCache.current() else null)
        }
        val sample get() = WidgetData(true, SampleData.board())
    }
}

/** Opens the app on a tab. */
internal fun openIntent(context: Context, link: DeepLink): Intent =
    Intent(Intent.ACTION_VIEW, DeepLink.url(link).toUri())
        .setPackage(context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

/** Flips a widget between today and the last 7 days. */
class TogglePeriod : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[Widgets.periodKey] = if (Widgets.period(prefs) == Period.Today) Period.Week.name else Period.Today.name
        }
        val widget: GlanceAppWidget = when (parameters[kindKey]) {
            LEADERBOARD -> LeaderboardWidget()
            else -> StandingWidget()
        }
        widget.update(context, glanceId)
    }

    companion object {
        val kindKey = ActionParameters.Key<String>("kind")
        const val STANDING = "standing"
        const val LEADERBOARD = "leaderboard"
    }
}

class StandingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StandingWidget()
}

class LeaderboardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LeaderboardWidget()
}

/**
 * Widgets can't load the app's fonts, so stamped numbers and titles are drawn into a white
 * bitmap here and tinted in the widget, which keeps them right in light and dark mode.
 */
internal object Stamp {
    class Rendered(val bitmap: Bitmap, val widthDp: Float, val heightDp: Float)

    /** Draws [text] at [sizeSp], shrinking it to fit [maxWidthDp] down to half size. */
    fun render(context: Context, text: String, sizeSp: Float, heavy: Boolean = false, maxWidthDp: Float = Float.MAX_VALUE): Rendered {
        val metrics = context.resources.displayMetrics
        val typeface = ResourcesCompat.getFont(context, if (heavy) R.font.stamp_heavy else R.font.stamp_black)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = android.graphics.Color.WHITE
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, metrics)
        }
        val maxWidthPx = maxWidthDp * metrics.density
        val natural = paint.measureText(text)
        if (natural > maxWidthPx) paint.textSize *= maxOf(0.5f, maxWidthPx / natural)
        val fm = paint.fontMetrics
        val width = ceil(paint.measureText(text)).toInt().coerceAtLeast(1)
        val height = ceil(fm.descent - fm.ascent).toInt().coerceAtLeast(1)
        val bitmap = createBitmap(width, height)
        Canvas(bitmap).drawText(text, 0f, -fm.ascent, paint)
        return Rendered(bitmap, width / metrics.density, height / metrics.density)
    }
}
