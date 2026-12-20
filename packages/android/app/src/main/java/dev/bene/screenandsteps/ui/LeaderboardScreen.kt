package dev.bene.screenandsteps.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bene.screenandsteps.core.Board
import dev.bene.screenandsteps.core.BoardEntry
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Period
import dev.bene.screenandsteps.ui.parts.AnimatedNumber
import dev.bene.screenandsteps.ui.parts.Avatar
import dev.bene.screenandsteps.ui.parts.CrownBadge
import dev.bene.screenandsteps.ui.parts.NameLabel
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Hairline
import dev.bene.screenandsteps.ui.theme.PillPicker
import dev.bene.screenandsteps.ui.theme.PlateButton
import dev.bene.screenandsteps.ui.theme.Type
import dev.bene.screenandsteps.ui.theme.card
import dev.bene.screenandsteps.ui.theme.pressable
import dev.bene.screenandsteps.ui.theme.stamp

@Composable
fun LeaderboardScreen(model: AppModel, overlays: Overlays) {
    val period = model.leaderboardPeriod
    val friends = model.friends.size
    TabPage(model) {
        PageHeader(
            "Leaderboard",
            when {
                friends == 0 -> "See how you stack up against friends"
                period == Period.Today -> "You and $friends ${Fmt.plural(friends, "friend")}, since midnight"
                else -> "You and $friends ${Fmt.plural(friends, "friend")}, over the last 7 days"
            },
        )
        val board = model.board
        if (board != null && board.entries.size > 1) {
            PillPicker(Period.entries, period, { it.title }, model::choosePeriod)
            Standings(board, period) { overlays.person = it.id }
            CrownNote()
        } else {
            EmptyLeaderboard { model.tab = AppTab.Friends }
        }
    }
}

@Composable
private fun Standings(board: Board, period: Period, select: (BoardEntry) -> Unit) {
    val c = AppTheme.colors
    val ranked = board.ranked(period)
    val podium = if (ranked.size >= 3) ranked.take(3) else emptyList()
    val rest = ranked.drop(podium.size)
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (podium.isNotEmpty()) Podium(podium, period, select)
        if (rest.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).animateContentSize()) {
                rest.forEachIndexed { index, entry ->
                    LeaderRow(entry, period, Modifier.clickable { select(entry) })
                    if (index < rest.lastIndex) Hairline(inset = 104.dp)
                }
            }
        }
    }
}

// Podium

private data class PlateStyle(val fill: Color, val text: Color, val height: Dp)

/** The top three on bumper plates: first in the middle on the yellow one. */
@Composable
private fun Podium(entries: List<BoardEntry>, period: Period, select: (BoardEntry) -> Unit) {
    val c = AppTheme.colors
    val styles = listOf(
        PlateStyle(c.yellow, c.onYellow, 96.dp),
        PlateStyle(c.inkCard, c.onInk, 70.dp),
        PlateStyle(c.sunken, c.ink, 52.dp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        // Second, first, third, left to right.
        listOf(1, 0, 2).filter { it < entries.size }.forEach { place ->
            val entry = entries[place]
            val style = styles[place]
            val totals = entry.totals(period)
            val plateHeight by animateDpAsState(style.height, label = "plate")
            Column(
                Modifier
                    .weight(1f)
                    .pressable({ select(entry) }, scaleTo = 0.96f)
                    .clearAndSetSemantics {
                        contentDescription = "${Fmt.ordinal(entry.rank(period))}: ${if (entry.isMe) "You" else entry.name}" +
                            (if (entry.crowned) ", wearing the crown" else "") + ", ${Fmt.points(totals.score)} points"
                        onClick(label = "Show their week") { select(entry); true }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Avatar(entry.avatar, entry.color, size = if (place == 0) 64.dp else 52.dp, crowned = entry.crowned)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NameLabel(if (entry.isMe) "You" else entry.name, style = Type.subheadlineStrong)
                    AnimatedNumber(totals.score, Fmt.points(totals.score), Type.title3, if (totals.score < 0) c.down else c.ink, textAlign = TextAlign.Center)
                    Text(
                        "${Fmt.compactSteps(totals.steps)} · ${Fmt.minutes(totals.screenMinutes)}",
                        style = Type.caption2,
                        color = c.inkSoft,
                        maxLines = 1,
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(plateHeight)
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                        .background(style.fill),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Text(
                        "${entry.rank(period)}",
                        style = stamp(if (place == 0) 34.sp else 28.sp),
                        color = style.text,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    }
}

// Row

@Composable
fun LeaderRow(entry: BoardEntry, period: Period, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val totals = entry.totals(period)
    Row(
        modifier
            .fillMaxWidth()
            .background(if (entry.isMe) c.yellow.copy(alpha = 0.16f) else Color.Transparent)
            .padding(12.dp)
            .clearAndSetSemantics {
                contentDescription = "${Fmt.ordinal(entry.rank(period))}: ${if (entry.isMe) "You" else entry.name}" +
                    (if (entry.crowned) ", wearing the crown" else "") +
                    ". ${Fmt.points(totals.score)} points. ${Fmt.steps(totals.steps)} steps, screen time ${Fmt.spokenMinutes(totals.screenMinutes)}"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${entry.rank(period)}", style = Type.stampHeadline, color = c.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.width(34.dp))
        Spacer(Modifier.width(12.dp))
        Avatar(entry.avatar, entry.color, size = 44.dp, crowned = entry.crowned)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            NameLabel(entry.name, crowned = entry.crowned, isMe = entry.isMe)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniStat(Icons.AutoMirrored.Filled.DirectionsWalk, Fmt.steps(totals.steps))
                Spacer(Modifier.width(8.dp))
                MiniStat(Icons.Filled.Smartphone, if (totals.screenMinutes == null) "Not tracked" else Fmt.minutes(totals.screenMinutes))
            }
        }
        Spacer(Modifier.width(4.dp))
        AnimatedNumber(totals.score, Fmt.points(totals.score), Type.title3, if (totals.score < 0) c.down else c.ink)
    }
}

/** A small icon and a number, like "🚶 8,412". */
@Composable
fun MiniStat(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val c = AppTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, tint = c.inkSoft, modifier = Modifier.size(13.dp))
        Text(text, style = Type.footnote, color = c.inkSoft, maxLines = 1)
    }
}

// Notes

@Composable
private fun CrownNote() {
    val c = AppTheme.colors
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Top) {
        CrownBadge(size = 28.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            "The crown goes to whoever beats every one of their own friends over the last 7 days. Not all of their friends are yours, so more than one person here can wear one.",
            style = Type.footnote,
            color = c.inkSoft,
        )
    }
}

@Composable
private fun EmptyLeaderboard(onInvite: () -> Unit) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxWidth().card(c, padding = 22.dp, radius = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.padding(top = 14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                listOf(c.inkCard to 44.dp, c.yellow to 64.dp, c.sunken to 32.dp).forEach { (color, height) ->
                    Box(
                        Modifier
                            .size(34.dp, height)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(color),
                    )
                }
            }
            CrownBadge(Modifier.offset(x = 42.dp, y = (-22).dp), size = 30.dp)
        }
        Text("A podium needs people", style = Type.title2, color = c.ink)
        Text(
            "Add friends with their code or send them yours. Then you'll see who's walking the most and scrolling the least, today and over the week.",
            style = Type.body,
            color = c.inkSoft,
        )
        PlateButton("Invite friends", onInvite, Modifier.padding(top = 4.dp), icon = Icons.Filled.PersonAdd)
    }
}
