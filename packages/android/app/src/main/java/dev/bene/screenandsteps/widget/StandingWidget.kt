package dev.bene.screenandsteps.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import dev.bene.screenandsteps.core.DeepLink
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Period
import dev.bene.screenandsteps.core.Totals

/** Your points and place among friends, with the crown when you lead. */
class StandingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val version = prefs[Widgets.versionKey]
            val data = remember(version) { WidgetData.load() }
            Standing(data, Widgets.period(prefs))
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { Standing(WidgetData.sample, Period.Today) }
    }
}

@Composable
private fun Standing(data: WidgetData, period: Period) {
    val context = LocalContext.current
    Column(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(W.surface)
            .widgetCorners()
            .clickable(actionStartActivity(openIntent(context, DeepLink.Today)))
            .padding(14.dp),
    ) {
        val me = data.me
        if (!data.signedIn || me == null) {
            WidgetNote("Not signed in", "Open Screen & Steps to join the race.")
            return@Column
        }
        val totals = me.totals(period)
        val count = data.board?.entries?.size ?: 1
        val width = LocalSize.current.width - 28.dp

        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WidgetAvatar(me.avatar, me.color, 26.dp)
            Spacer(GlanceModifier.width(6.dp))
            if (data.hasFriends) {
                StampText("#${me.rank(period)}", 14f, W.ink, heavy = true, description = "${Fmt.ordinal(me.rank(period))} of $count")
                Text(" of $count", style = W.text(W.inkSoft, 12.sp, bold = true), maxLines = 1)
            }
            Spacer(GlanceModifier.defaultWeight())
            if (me.crowned) WidgetCrown(24.dp)
        }
        Spacer(GlanceModifier.defaultWeight())
        StampText(Fmt.points(totals.score), 40f, W.score(totals.score), maxWidth = width, description = "${totals.score} points")
        // Tapping the label flips between today and the week.
        Text(
            if (period == Period.Today) "points today  ⇄" else "points in 7 days  ⇄",
            style = W.text(W.inkSoft, 11.sp, bold = true),
            maxLines = 1,
            modifier = GlanceModifier.clickable(
                actionRunCallback<TogglePeriod>(actionParametersOf(TogglePeriod.kindKey to TogglePeriod.STANDING)),
            ),
        )
        Spacer(GlanceModifier.height(6.dp))
        Metrics(totals)
    }
}

@Composable
private fun Metrics(totals: Totals) {
    Column {
        WidgetMetric(W.steps, Fmt.compactSteps(totals.steps), "steps")
        Spacer(GlanceModifier.height(3.dp))
        WidgetMetric(W.screen, if (totals.screenMinutes == null) "–" else Fmt.minutes(totals.screenMinutes), "screen")
    }
}
