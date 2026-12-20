package dev.bene.screenandsteps.widget

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.bene.screenandsteps.R
import dev.bene.screenandsteps.ui.theme.AppColors
import dev.bene.screenandsteps.ui.theme.DarkColors
import dev.bene.screenandsteps.ui.theme.LightColors
import dev.bene.screenandsteps.ui.theme.Palette

/** The app's colors, by day and by night. */
internal object W {
    private fun pick(of: (AppColors) -> Color): ColorProvider = ColorProvider(day = of(LightColors), night = of(DarkColors))

    val surface = pick { it.surface }
    val sunken = pick { it.sunken }
    val ink = pick { it.ink }
    val inkSoft = pick { it.inkSoft }
    val inkFaint = pick { it.inkFaint }
    val line = pick { it.line }
    val steps = pick { it.steps }
    val screen = pick { it.screen }
    val down = pick { it.down }
    val yellow = ColorProvider(day = LightColors.yellow, night = DarkColors.yellow)
    val onYellow = ColorProvider(day = LightColors.onYellow, night = DarkColors.onYellow)
    val meRow = ColorProvider(day = LightColors.yellow.copy(alpha = 0.18f), night = DarkColors.yellow.copy(alpha = 0.2f))

    fun avatar(index: Int) = ColorProvider(
        day = Palette.color(index, dark = false).copy(alpha = 0.2f),
        night = Palette.color(index, dark = true).copy(alpha = 0.26f),
    )

    fun score(points: Int) = if (points < 0) down else ink

    fun text(color: ColorProvider, size: TextUnit, bold: Boolean = false) =
        TextStyle(color = color, fontSize = size, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
}

/** The launcher's own widget corner radius, from Android 12 on. */
internal fun GlanceModifier.widgetCorners(): GlanceModifier =
    if (Build.VERSION.SDK_INT >= 31) cornerRadius(android.R.dimen.system_app_widget_background_radius) else this

/** Text in the app's stamped type, drawn as a tinted bitmap (see [Stamp]). */
@Composable
internal fun StampText(
    text: String,
    size: Float,
    color: ColorProvider,
    heavy: Boolean = false,
    maxWidth: Dp = Dp.Infinity,
    description: String = text,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val rendered = Stamp.render(context, text, size, heavy, if (maxWidth == Dp.Infinity) Float.MAX_VALUE else maxWidth.value)
    Image(
        provider = ImageProvider(rendered.bitmap),
        contentDescription = description,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.width(rendered.widthDp.dp).height(rendered.heightDp.dp),
    )
}

/** The emoji on a soft disc of the person's color. */
@Composable
internal fun WidgetAvatar(emoji: String, color: Int, size: Dp) {
    Box(
        GlanceModifier.size(size).background(W.avatar(color)).cornerRadius(size / 2),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, style = TextStyle(fontSize = (size.value * 0.56f).sp))
    }
}

/** The yellow disc with the crown, as in the app. */
@Composable
internal fun WidgetCrown(size: Dp) {
    Box(
        GlanceModifier.size(size).background(W.yellow).cornerRadius(size / 2).semantics { contentDescription = "Wears the crown" },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.ic_crown),
            contentDescription = null,
            colorFilter = ColorFilter.tint(W.onYellow),
            modifier = GlanceModifier.size(size * 0.62f),
        )
    }
}

/** A small crown after a name. */
@Composable
internal fun InlineCrown(size: Dp = 12.dp) {
    Image(
        ImageProvider(R.drawable.ic_crown),
        contentDescription = "crowned",
        colorFilter = ColorFilter.tint(W.yellow),
        modifier = GlanceModifier.size(size),
    )
}

/** A colored tick, a value and a label: "▍6.2K steps". */
@Composable
internal fun WidgetMetric(color: ColorProvider, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(3.dp, 10.dp).background(color).cornerRadius(1.5.dp)) {}
        Spacer(GlanceModifier.width(5.dp))
        Text(value, style = W.text(W.ink, 12.sp, bold = true), maxLines = 1)
        Spacer(GlanceModifier.width(4.dp))
        Text(label, style = W.text(W.inkSoft, 11.sp), maxLines = 1)
    }
}

/** For a widget with nothing to show: what's missing and how to get it. */
@Composable
internal fun WidgetNote(title: String, message: String) {
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.width(54.dp).height(6.dp).cornerRadius(3.dp)) {
            Box(GlanceModifier.defaultWeight().height(6.dp).background(W.steps)) {}
            Box(GlanceModifier.defaultWeight().height(6.dp).background(W.yellow)) {}
            Box(GlanceModifier.defaultWeight().height(6.dp).background(W.screen)) {}
        }
        Spacer(GlanceModifier.defaultWeight())
        StampText(title, 13f, W.ink, heavy = true)
        Spacer(GlanceModifier.height(4.dp))
        Text(message, style = W.text(W.inkSoft, 12.sp))
    }
}

/** A one-pixel rule. */
@Composable
internal fun WidgetDivider() {
    Box(GlanceModifier.fillMaxWidth().height(1.dp).background(W.line)) {}
}
