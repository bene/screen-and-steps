package dev.bene.screenandsteps.ui.parts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.bene.screenandsteps.core.DayStat
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Score
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Type
import java.time.format.TextStyle as DateStyle

/** Progress toward the 10,000-step goal. */
@Composable
fun StepsBar(steps: Int, modifier: Modifier = Modifier, height: Dp = 8.dp, track: Color = AppTheme.colors.sunken) {
    val c = AppTheme.colors
    val fraction by animateFloatAsState((steps.toFloat() / Score.STEP_GOAL).coerceIn(0f, 1f), label = "steps")
    Canvas(modifier.fillMaxWidth().height(height).clearAndSetSemantics {}) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = radius)
        if (fraction > 0f) {
            drawRoundRect(c.steps, size = Size(maxOf(size.height, size.width * fraction), size.height), cornerRadius = radius)
        }
    }
}

/**
 * Screen time on a 0–8 hour track with par at the middle. Under par fills blue; the part over
 * par turns red.
 */
@Composable
fun ScreenBar(
    minutes: Int?,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    track: Color = AppTheme.colors.sunken,
    parColor: Color = AppTheme.colors.ink,
) {
    val c = AppTheme.colors
    val span = Score.PAR_MINUTES * 2f
    val value by animateFloatAsState((minutes ?: 0).toFloat(), label = "screen")
    Canvas(modifier.fillMaxWidth().height(height + 6.dp).clearAndSetSemantics {}) {
        val barTop = 3.dp.toPx()
        val barHeight = size.height - 6.dp.toPx()
        val radius = CornerRadius(barHeight / 2)
        drawRoundRect(track, topLeft = Offset(0f, barTop), size = Size(size.width, barHeight), cornerRadius = radius)
        if (minutes != null && value > 0) {
            val under = minOf(value, Score.PAR_MINUTES.toFloat()) / span * size.width
            val over = (minOf(value, span) - Score.PAR_MINUTES).coerceAtLeast(0f) / span * size.width
            val total = maxOf(barHeight, under + over)
            val bar = Path().apply { addRoundRect(RoundRect(0f, barTop, total, barTop + barHeight, radius)) }
            clipPath(bar) {
                val blue = if (over > 0) under else total
                drawRect(c.screen, topLeft = Offset(0f, barTop), size = Size(blue, barHeight))
                if (over > 0) drawRect(c.over, topLeft = Offset(blue, barTop), size = Size(total - blue, barHeight))
            }
        }
        // Par: the 4-hour mark.
        val mark = 2.dp.toPx()
        drawRoundRect(parColor, topLeft = Offset(size.width / 2 - mark / 2, 0f), size = Size(mark, size.height), cornerRadius = CornerRadius(mark / 2))
    }
}

/**
 * A week of days as stacked plates: green for step points, blue for screen points earned under
 * par, red hanging below the line for points lost over it.
 */
@Composable
fun WeekBars(
    days: List<DayStat>,
    modifier: Modifier = Modifier,
    highlightLast: Boolean = true,
    showsScores: Boolean = true,
    height: Dp = 92.dp,
    selected: String? = null,
    onSelect: ((String) -> Unit)? = null,
) {
    val c = AppTheme.colors
    val parts = days.map { Score.stepPoints(it.steps) to Score.screenPoints(it.screenMinutes) }
    val maxUp = maxOf(1, parts.maxOfOrNull { it.first + maxOf(it.second, 0) } ?: 1)
    val maxDown = parts.maxOfOrNull { -minOf(it.second, 0) } ?: 0
    val downHeight = if (maxDown > 0) minOf(22.dp, height * 0.25f) else 0.dp
    val upHeight = height - downHeight
    val perPoint = upHeight / maxUp
    val downPerPoint = if (maxDown > 0) minOf(perPoint, downHeight / maxDown) else 0.dp

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        days.forEachIndexed { index, day ->
            val (stepPoints, screenPoints) = parts[index]
            val isLast = highlightLast && index == days.lastIndex
            val isSelected = selected == day.date
            Column(
                Modifier
                    .weight(1f)
                    .alpha(if (selected == null || isSelected) 1f else 0.55f)
                    .then(if (onSelect != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSelect(day.date) } else Modifier)
                    .clearAndSetSemantics {
                        contentDescription = "${Fmt.weekday(day.date, DateStyle.FULL)}: ${Fmt.points(day.score)} points. " +
                            "${Fmt.steps(day.steps)} steps, screen time ${Fmt.spokenMinutes(day.screenMinutes)}"
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showsScores) {
                    Text(
                        Fmt.points(day.score),
                        style = Type.caption2.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            day.score < 0 -> c.down
                            isLast || isSelected -> c.ink
                            else -> c.inkSoft
                        },
                        maxLines = 1,
                    )
                }
                Box(Modifier.height(upHeight).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (screenPoints > 0) Plate(c.screen, perPoint * screenPoints)
                        if (stepPoints > 0) Plate(c.steps, perPoint * stepPoints)
                        if (stepPoints == 0 && screenPoints <= 0) {
                            Box(Modifier.size(4.dp, 10.dp).clip(CircleShape).background(c.line))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                }
                if (downHeight > 0.dp) {
                    Box(Modifier.height(downHeight).padding(top = 0.dp), contentAlignment = Alignment.TopCenter) {
                        if (screenPoints < 0) Plate(c.over, downPerPoint * -screenPoints)
                    }
                }
                Box(
                    Modifier
                        .size(26.dp, 22.dp)
                        .clip(CircleShape)
                        .background(if (isLast) c.yellow else if (isSelected) c.sunken else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        Fmt.weekday(day.date, DateStyle.NARROW),
                        style = Type.caption.copy(fontWeight = if (isLast) FontWeight.ExtraBold else FontWeight.Medium),
                        color = if (isLast) c.onYellow else c.inkSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun Plate(color: Color, height: Dp) {
    Box(Modifier.size(24.dp, maxOf(3.dp, height)).clip(RoundedCornerShape(3.dp)).background(color))
}

/** "Steps · 8,412 · +84" with a pip in the metric's color. */
@Composable
fun MetricLine(steps: Boolean, value: String, points: Int?, modifier: Modifier = Modifier, onInk: Boolean = false) {
    val c = AppTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(4.dp, 14.dp).clip(RoundedCornerShape(2.dp)).background(if (steps) c.steps else c.screen))
        Spacer(Modifier.width(8.dp))
        Text(
            if (steps) "Steps" else "Screen time",
            style = Type.subheadlineStrong,
            color = if (onInk) c.onInk.copy(alpha = 0.75f) else c.inkSoft,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = Type.subheadlineStrong, color = if (onInk) c.onInk else c.ink)
        if (points != null) {
            AnimatedNumber(
                points,
                Fmt.signed(points),
                Type.subheadline.copy(fontWeight = FontWeight.ExtraBold),
                if (points < 0) c.over else if (onInk) c.onInk else c.ink,
                Modifier.widthIn(min = 52.dp),
                TextAlign.End,
            )
        }
    }
}

/** A number that rolls up or down when it changes. */
@Composable
fun AnimatedNumber(
    value: Int,
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    AnimatedContent(
        targetState = value to text,
        modifier = modifier,
        transitionSpec = {
            val up = targetState.first > initialState.first
            (slideInVertically { if (up) it / 2 else -it / 2 } + fadeIn()) togetherWith
                (slideOutVertically { if (up) -it / 2 else it / 2 } + fadeOut())
        },
        contentAlignment = when (textAlign) {
            TextAlign.Center -> Alignment.Center
            TextAlign.Start, TextAlign.Left -> Alignment.CenterStart
            else -> Alignment.CenterEnd
        },
        label = "number",
    ) { (_, shown) ->
        // Wraps its text, so a row's other children keep their room; the box aligns it.
        Text(shown, style = style, color = color, maxLines = 1, textAlign = textAlign)
    }
}

@Composable
fun ScoreLegend(modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
        listOf(c.steps to "Steps", c.screen to "Under par", c.over to "Over par").forEach { (color, title) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(10.dp, 6.dp).clip(RoundedCornerShape(2.dp)).background(color))
                Text(title, style = Type.caption.copy(fontWeight = FontWeight.Medium), color = c.inkSoft)
            }
        }
    }
}
