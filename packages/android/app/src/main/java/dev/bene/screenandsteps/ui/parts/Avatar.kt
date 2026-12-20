package dev.bene.screenandsteps.ui.parts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Chip
import dev.bene.screenandsteps.ui.theme.CrownIcon
import dev.bene.screenandsteps.ui.theme.Palette
import dev.bene.screenandsteps.ui.theme.Type

/** An emoji on a tinted disc, with the crown when they lead their friends. */
@Composable
fun Avatar(emoji: String, color: Int, modifier: Modifier = Modifier, size: Dp = 40.dp, crowned: Boolean = false) {
    val fontSize = with(LocalDensity.current) { (size * 0.5f).toSp() }
    Box(modifier.size(size).clearAndSetSemantics {}) {
        Box(
            Modifier.size(size).clip(CircleShape).background(Palette.color(color).copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(emoji, style = TextStyle(fontSize = fontSize))
        }
        AnimatedVisibility(
            crowned,
            Modifier.align(Alignment.TopEnd).offset(x = size * 0.16f, y = -size * 0.16f),
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            CrownBadge(size = size * 0.46f)
        }
    }
}

/** The crown: a yellow disc with an ink crown, tilted like it was just put on. */
@Composable
fun CrownBadge(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    val c = AppTheme.colors
    Box(
        modifier
            .size(size)
            .rotate(14f)
            .clip(CircleShape)
            .background(c.yellow)
            .border(maxOf(1.5.dp, size * 0.09f), c.surface, CircleShape)
            .semantics { contentDescription = "Crowned" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(CrownIcon, null, tint = c.onYellow, modifier = Modifier.size(size * 0.58f))
    }
}

/** A name with the crown after it when they lead all their friends. */
@Composable
fun NameLabel(
    name: String,
    modifier: Modifier = Modifier,
    crowned: Boolean = false,
    isMe: Boolean = false,
    style: TextStyle = Type.bodyStrong,
) {
    val c = AppTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = style, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (crowned) {
            Icon(CrownIcon, "leads all their friends", tint = c.yellow, modifier = Modifier.size(15.dp))
        }
        if (isMe) Chip("You")
    }
}
