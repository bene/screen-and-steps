package dev.bene.screenandsteps.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bene.screenandsteps.core.Board
import dev.bene.screenandsteps.core.BoardEntry
import dev.bene.screenandsteps.core.DayKey
import dev.bene.screenandsteps.core.DayStat
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Period
import dev.bene.screenandsteps.core.Score
import dev.bene.screenandsteps.core.ScreenScope
import dev.bene.screenandsteps.data.HealthSteps
import dev.bene.screenandsteps.ui.parts.AnimatedNumber
import dev.bene.screenandsteps.ui.parts.Avatar
import dev.bene.screenandsteps.ui.parts.CrownBadge
import dev.bene.screenandsteps.ui.parts.MetricLine
import dev.bene.screenandsteps.ui.parts.ScoreLegend
import dev.bene.screenandsteps.ui.parts.ScreenBar
import dev.bene.screenandsteps.ui.parts.StepsBar
import dev.bene.screenandsteps.ui.parts.WeekBars
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Hairline
import dev.bene.screenandsteps.ui.theme.PlateButton
import dev.bene.screenandsteps.ui.theme.SectionTitle
import dev.bene.screenandsteps.ui.theme.SunkenButton
import dev.bene.screenandsteps.ui.theme.Type
import dev.bene.screenandsteps.ui.theme.card
import dev.bene.screenandsteps.ui.theme.pressable
import dev.bene.screenandsteps.ui.theme.stamp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateStyle
import java.util.Locale

@Composable
fun TodayScreen(model: AppModel, overlays: Overlays) {
    val c = AppTheme.colors
    val connectHealth = rememberConnectHealth(model)
    val requestScreenTime = rememberRequestScreenTime(model)
    // Ticks every minute so "updated 3 minutes ago" and the date stay true.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }

    TabPage(model) {
        Header(model, now, onSettings = { overlays.settings = true })
        ScoreHero(model.myDays, model.board)
        val board = model.board
        val me = board?.me
        if (board != null && me != null && board.entries.size > 1) {
            RaceCard(board, me)
        } else {
            InviteNudge { model.tab = AppTab.Friends }
        }
        if (model.health != HealthSteps.Status.Granted && model.health != HealthSteps.Status.Unavailable) {
            SetupCard(
                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                color = c.steps,
                title = "Count your steps",
                message = if (model.health == HealthSteps.Status.NeedsInstall) {
                    "Steps come from Health Connect. Install it from Google Play so your steps earn points."
                } else {
                    "Connect Health Connect so your steps earn points. Until then they count as zero."
                },
                action = if (model.health == HealthSteps.Status.NeedsInstall) "Get Health Connect" else "Connect Health Connect",
                primary = true,
                onClick = connectHealth,
            )
        }
        if (!model.isDemo && (!model.screenTimeAccess || model.screenScope == ScreenScope.Off)) {
            SetupCard(
                icon = Icons.Filled.Smartphone,
                color = c.screen,
                title = "Track screen time",
                message = "Without it every day counts as par, 4 hours: no bonus for putting your phone down.",
                action = "Turn on screen time",
                primary = model.health == HealthSteps.Status.Granted,
                onClick = requestScreenTime,
            )
        }
        Week(model.myDays)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { overlays.rules = true }
                .padding(10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Info, null, tint = c.tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("How points work", style = Type.subheadlineStrong, color = c.tint)
        }
    }
}

@Composable
private fun Header(model: AppModel, now: Long, onSettings: () -> Unit) {
    val c = AppTheme.colors
    val today = LocalDate.now()
    val locale = LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(today.dayOfWeek.getDisplayName(DateStyle.FULL, locale), style = Type.largeTitle, color = c.ink)
            // "20 December" or "December 20", as the language puts it.
            val date = today.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale))
            val error = model.syncError
            val updated = model.board?.generatedInstant?.toEpochMilli()
            val detail = when {
                error != null -> error
                updated != null && !model.isDemo ->
                    if (now - updated < 60_000) "updated just now"
                    else "updated " + DateUtils.getRelativeTimeSpanString(updated, now, DateUtils.MINUTE_IN_MILLIS).toString().lowercase()
                else -> null
            }
            Row {
                Text(date, style = Type.body, color = c.inkSoft)
                if (detail != null) {
                    Text(" · ", style = Type.body, color = c.inkSoft)
                    Text(detail, style = Type.body, color = if (error != null) c.down else c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val profile = model.profile
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(c.surface)
                .border(1.dp, c.line, CircleShape)
                .pressable(onSettings)
                .semantics { contentDescription = "Settings" },
            contentAlignment = Alignment.Center,
        ) {
            Text(profile?.avatar ?: "⚙️", fontSize = 22.sp)
        }
    }
}

// Hero

/** Today's score on the ink card, and what it's made of. */
@Composable
fun ScoreHero(days: List<DayStat>, board: Board?) {
    val c = AppTheme.colors
    val today = days.lastOrNull() ?: DayStat(DayKey.today(), 0, null, 0)
    val stepPoints = Score.stepPoints(today.steps)
    val screenPoints = Score.screenPoints(today.screenMinutes)
    val onInkSoft = c.onInk.copy(alpha = 0.6f)

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.inkCard).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(c.yellow))
            Spacer(Modifier.width(6.dp))
            Text("Today's score", style = Type.footnoteStrong, color = c.onInk.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
            val me = board?.me
            if (board != null && me != null && board.entries.size > 1) RankChip(me.rank.today, board.entries.size)
        }

        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedNumber(
                today.score,
                Fmt.points(today.score),
                stamp(72.sp),
                if (today.score < 0) c.over else c.onInk,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                Fmt.plural(kotlin.math.abs(today.score), "point"),
                style = Type.headline,
                color = onInkSoft,
                modifier = Modifier.padding(bottom = 14.dp),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricLine(steps = true, value = Fmt.steps(today.steps), points = stepPoints, onInk = true)
            StepsBar(today.steps, track = c.onInk.copy(alpha = 0.14f))
            Text(stepsNote(today.steps), style = Type.caption, color = c.onInk.copy(alpha = 0.55f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricLine(
                steps = false,
                value = if (today.screenMinutes == null) "Not tracked" else Fmt.minutes(today.screenMinutes),
                points = if (today.screenMinutes == null) null else screenPoints,
                onInk = true,
            )
            ScreenBar(today.screenMinutes, track = c.onInk.copy(alpha = 0.14f), parColor = c.onInk)
            Box(Modifier.fillMaxWidth()) {
                Text(screenNote(today.screenMinutes), style = Type.caption, color = c.onInk.copy(alpha = 0.55f))
                // Sits under the par mark in the middle of the bar.
                Text("par 4h", style = Type.caption.copy(fontWeight = FontWeight.Bold), color = c.onInk.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

private fun stepsNote(steps: Int): String = when {
    steps >= Score.STEP_CAP -> "Daily maximum reached: 300 points"
    steps >= Score.STEP_GOAL -> "${Fmt.steps(Score.STEP_GOAL)} reached. Every 100 more is another point"
    else -> "${Fmt.steps(Score.STEP_GOAL - steps)} to ${Fmt.steps(Score.STEP_GOAL)}"
}

private fun screenNote(minutes: Int?): String = when {
    minutes == null -> "Counts as par"
    minutes < Score.PAR_MINUTES -> "${Fmt.minutes(Score.PAR_MINUTES - minutes)} under"
    minutes == Score.PAR_MINUTES -> "Right at par"
    else -> "${Fmt.minutes(minutes - Score.PAR_MINUTES)} over"
}

/** "#2 of 5" */
@Composable
private fun RankChip(rank: Int, of: Int) {
    val c = AppTheme.colors
    Row(
        Modifier
            .clip(CircleShape)
            .background(c.onInk.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Rank $rank of $of today" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("#$rank", style = Type.footnote.copy(fontWeight = FontWeight.ExtraBold), color = c.onInk)
        Spacer(Modifier.width(5.dp))
        Text("of $of", style = Type.footnote.copy(fontWeight = FontWeight.Medium), color = c.onInk.copy(alpha = 0.65f))
    }
}

// Race

/** Who to catch today, and who wears the crown this week. */
@Composable
private fun RaceCard(board: Board, me: BoardEntry) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)) {
        val ranked = board.ranked(Period.Today)
        val index = ranked.indexOfFirst { it.isMe }.coerceAtLeast(0)
        val mine = me.today.score
        val next = ranked.getOrNull(1)
        if (index == 0 && next != null) {
            val lead = mine - next.today.score
            RaceRow(
                avatar = { Avatar(me.avatar, me.color, size = 42.dp) },
                title = if (lead == 0) "Tied for first today" else "You're first today",
                detail = if (lead == 0) "With ${next.name}. Another 100 steps breaks the tie."
                else "$lead ${Fmt.plural(lead, "point")} ahead of ${next.name}. Keep moving.",
            )
        } else {
            val target = ranked[maxOf(index - 1, 0)]
            val gap = target.today.score - mine
            val steps = Score.stepsToGain(gap + 1, me.today.steps)
            RaceRow(
                avatar = { Avatar(target.avatar, target.color, size = 42.dp, crowned = target.crowned) },
                title = if (gap == 0) "Tied with ${target.name} today" else "${target.name} is $gap ${Fmt.plural(gap, "point")} ahead",
                detail = if (steps != null) "Walk ${Fmt.steps(roundUp(steps))} more steps to pass ${target.name}."
                else "Steps are maxed out today: every 3 minutes off your phone counts.",
            )
        }
        Hairline(inset = 70.dp)
        val leader = board.ranked(Period.Week).firstOrNull() ?: me
        val friends = board.entries.size - 1
        val (title, detail) = when {
            me.crowned -> "You wear the crown" to "You lead all $friends ${Fmt.plural(friends, "friend")} over the last 7 days."
            leader.isMe || leader.week.score == me.week.score -> "Tied for the crown" to "Pull ahead over the next days to wear it."
            else -> "${leader.name} leads the week" to "${leader.week.score - me.week.score} points ahead of you over 7 days."
        }
        RaceRow(avatar = { CrownBadge(size = 42.dp) }, title = title, detail = detail)
    }
}

@Composable
private fun RaceRow(avatar: @Composable () -> Unit, title: String, detail: String) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(14.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(42.dp)) { avatar() }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Type.bodyStrong, color = c.ink)
            Text(detail, style = Type.footnote, color = c.inkSoft)
        }
    }
}

/** 2,830 → 2,900: a number to aim for, not a calculation. */
private fun roundUp(steps: Int): Int = if (steps <= 100) steps else ((steps + 99) / 100) * 100

@Composable
private fun InviteNudge(onInvite: () -> Unit) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().card(c, padding = 14.dp, radius = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp)) {
            Avatar("🐢", 3, Modifier.offset(x = 0.dp, y = 0.dp), size = 34.dp)
            Avatar("🐙", 5, Modifier.offset(x = 16.dp, y = 14.dp), size = 34.dp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Better with friends", style = Type.bodyStrong, color = c.ink)
            Text("Invite someone to race for the crown.", style = Type.footnote, color = c.inkSoft)
        }
        Text(
            "Invite",
            style = Type.subheadline.copy(fontWeight = FontWeight.Bold),
            color = c.ink,
            modifier = Modifier.clip(CircleShape).background(c.sunken).clickable(onClick = onInvite).padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun SetupCard(icon: ImageVector, color: Color, title: String, message: String, action: String, primary: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth().card(c, padding = 18.dp, radius = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = Type.stampHeadline, color = c.ink)
                Text(message, style = Type.subheadline, color = c.inkSoft)
            }
        }
        if (primary) PlateButton(action, onClick) else SunkenButton(action, onClick)
    }
}

@Composable
private fun Week(days: List<DayStat>) {
    val c = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Last 7 days", detail = "${Fmt.points(days.sumOf { it.score })} points")
        Column(Modifier.fillMaxWidth().card(c, padding = 16.dp, radius = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            WeekBars(days)
            Hairline()
            ScoreLegend()
        }
    }
}
