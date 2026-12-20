package dev.bene.screenandsteps.widget

import android.content.Context
import android.text.format.DateFormat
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
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import dev.bene.screenandsteps.core.Board
import dev.bene.screenandsteps.core.BoardEntry
import dev.bene.screenandsteps.core.DeepLink
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Period
import java.util.Date

/** You and your friends, ranked by points, with crowns for whoever leads. */
class LeaderboardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val version = prefs[Widgets.versionKey]
            val data = remember(version) { WidgetData.load() }
            Leaderboard(data, Widgets.period(prefs))
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { Leaderboard(WidgetData.sample, Period.Today, preview = true) }
    }
}

private const val PADDING = 12
private const val HEADER = 26
private const val FOOTER = 30
private const val MIN_ROW = 27f
private const val MAX_ROW = 38f
private const val PREVIEW_ROWS = 4

@Composable
private fun Leaderboard(data: WidgetData, period: Period, preview: Boolean = false) {
    val context = LocalContext.current
    val board = data.board
    Column(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(W.surface)
            .widgetCorners()
            .clickable(actionStartActivity(openIntent(context, if (data.hasFriends) DeepLink.Board else DeepLink.Friends)))
            .padding(PADDING.dp),
    ) {
        when {
            !data.signedIn -> WidgetNote("Not signed in", "Open Screen & Steps to join the race.")
            board == null || !data.hasFriends -> WidgetNote("Just you so far", "Invite friends from the Friends tab and the leaderboard shows up here.")
            else -> Content(board, period, preview)
        }
    }
}

@Composable
private fun ColumnScope.Content(board: Board, period: Period, preview: Boolean) {
    val size = LocalSize.current
    // The footer when there's height to spare; then as many rows as fit, stretched to fill.
    // A preview is laid out at the minimum size but the picker shows it at about 4×2, so it
    // gets four rows that share whatever height the picker gives it.
    val footer = !preview && size.height >= 200.dp && board.me != null
    val room = size.height.value - PADDING * 2 - HEADER - (if (footer) FOOTER else 0)
    val limit = if (preview) PREVIEW_ROWS else (room / MIN_ROW).toInt().coerceIn(1, 7)
    val rows = visibleRows(board, period, limit)
    val rowHeight = if (preview) null else minOf(MAX_ROW, room / rows.size.coerceAtLeast(1)).toInt()
    val large = rowHeight == null || (rowHeight >= 32 && size.width >= 280.dp)

    Row(GlanceModifier.fillMaxWidth().height(HEADER.dp), verticalAlignment = Alignment.CenterVertically) {
        StampText("Leaderboard", 13f, W.ink, heavy = true)
        Spacer(GlanceModifier.defaultWeight())
        // Flips between today and the week without opening the app.
        Box(
            GlanceModifier
                .background(W.sunken)
                .cornerRadius(10.dp)
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .clickable(actionRunCallback<TogglePeriod>(actionParametersOf(TogglePeriod.kindKey to TogglePeriod.LEADERBOARD)))
                .semantics { contentDescription = "Showing ${period.title.lowercase()}. Switch period." },
        ) {
            Text("${period.title}  ⇄", style = W.text(W.ink, 11.sp, bold = true), maxLines = 1)
        }
    }
    Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
        rows.forEach { entry -> WidgetRow(entry, period, large, rowHeight) }
    }
    if (footer) {
        board.me?.let { Footer(board, it, period) }
    }
}

/** The top rows, with you swapped in for the last one if you'd be cut off. */
private fun visibleRows(board: Board, period: Period, limit: Int): List<BoardEntry> {
    val ranked = board.ranked(period)
    val rows = ranked.take(limit).toMutableList()
    val me = board.me
    if (me != null && rows.none { it.isMe } && rows.isNotEmpty()) rows[rows.lastIndex] = me
    return rows
}

@Composable
private fun ColumnScope.WidgetRow(entry: BoardEntry, period: Period, large: Boolean, height: Int?) {
    val totals = entry.totals(period)
    val rank = entry.rank(period)
    val name = if (entry.isMe) "You" else entry.name
    Row(
        GlanceModifier
            .fillMaxWidth()
            .let { if (height == null) it.defaultWeight() else it.height((height - 2).dp) }
            .background(if (entry.isMe) W.meRow else W.surface)
            .cornerRadius(8.dp)
            .padding(horizontal = 6.dp)
            .semantics {
                contentDescription = "${Fmt.ordinal(rank)}: $name${if (entry.crowned) ", crowned" else ""}, ${totals.score} points"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            GlanceModifier.size(20.dp).let { if (rank == 1) it.background(W.yellow).cornerRadius(10.dp) else it },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$rank",
                style = TextStyle(color = if (rank == 1) W.onYellow else W.inkSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        WidgetAvatar(entry.avatar, entry.color, if (large) 28.dp else 22.dp)
        // A row keeps only its first ten children, so the name and crown share one and
        // padding stands in for spacers; otherwise a crowned row loses its score.
        Row(GlanceModifier.defaultWeight().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = W.text(W.ink, if (large) 14.sp else 12.sp, bold = true), maxLines = 1)
            if (entry.crowned) {
                Spacer(GlanceModifier.width(4.dp))
                InlineCrown(if (large) 14.dp else 12.dp)
            }
        }
        if (large && LocalSize.current.width >= 300.dp) {
            Text(
                "${Fmt.compactSteps(totals.steps)} · ${Fmt.minutes(totals.screenMinutes)}",
                style = W.text(W.inkSoft, 11.sp),
                maxLines = 1,
                modifier = GlanceModifier.padding(start = 8.dp, end = 10.dp),
            )
        }
        StampText(Fmt.points(totals.score), if (large) 15f else 12f, W.score(totals.score), heavy = true)
    }
}

@Composable
private fun Footer(board: Board, me: BoardEntry, period: Period) {
    val context = LocalContext.current
    val totals = me.totals(period)
    Column(GlanceModifier.fillMaxWidth().height(FOOTER.dp)) {
        Spacer(GlanceModifier.height(8.dp))
        WidgetDivider()
        Spacer(GlanceModifier.height(6.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WidgetMetric(W.steps, Fmt.steps(totals.steps), "steps")
            Spacer(GlanceModifier.width(14.dp))
            WidgetMetric(W.screen, if (totals.screenMinutes == null) "Not tracked" else Fmt.minutes(totals.screenMinutes), "")
            Spacer(GlanceModifier.defaultWeight())
            board.generatedInstant?.let { updated ->
                // A fixed time, not a ticking timer: calmer, and it says how fresh the board is.
                Text(
                    "Updated ${DateFormat.getTimeFormat(context).format(Date.from(updated))}",
                    style = W.text(W.inkFaint, 11.sp, bold = true),
                    maxLines = 1,
                )
            }
        }
    }
}
