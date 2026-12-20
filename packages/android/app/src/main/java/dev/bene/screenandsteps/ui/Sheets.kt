@file:OptIn(ExperimentalMaterial3Api::class)

package dev.bene.screenandsteps.ui

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.bene.screenandsteps.core.ApiError
import dev.bene.screenandsteps.core.BoardEntry
import dev.bene.screenandsteps.core.CodeOwner
import dev.bene.screenandsteps.core.FriendCode
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Score
import dev.bene.screenandsteps.core.ScreenScope
import dev.bene.screenandsteps.data.ScreenTime
import dev.bene.screenandsteps.ui.parts.Avatar
import dev.bene.screenandsteps.ui.parts.ScoreLegend
import dev.bene.screenandsteps.ui.parts.WeekBars
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.BrandStripe
import dev.bene.screenandsteps.ui.theme.CrownIcon
import dev.bene.screenandsteps.ui.theme.Hairline
import dev.bene.screenandsteps.ui.theme.PlateButton
import dev.bene.screenandsteps.ui.theme.QuietButton
import dev.bene.screenandsteps.ui.theme.SectionTitle
import dev.bene.screenandsteps.ui.theme.Type
import dev.bene.screenandsteps.ui.theme.card
import dev.bene.screenandsteps.ui.theme.stamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.TextStyle as DateStyle

// A sheet on the app's ground, with one text button in the corner.

@Composable
internal fun AppSheet(
    onDismiss: () -> Unit,
    action: String = "Done",
    // Deprecated in this Material release, but the replacement it names isn't public yet.
    @Suppress("DEPRECATION")
    state: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val c = AppTheme.colors
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { state.hide() }.invokeOnCompletion { if (!state.isVisible) onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = c.ground,
        contentColor = c.ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        // The handle and the button share one row, so content starts high.
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                BottomSheetDefaults.DragHandle(Modifier.align(Alignment.TopCenter), color = c.inkFaint)
                TextButton(close, Modifier.align(Alignment.CenterEnd).padding(top = 8.dp)) {
                    Text(action, style = Type.bodyStrong, color = c.ink)
                }
            }
        },
    ) {
        content(close)
    }
}

// Add a friend

/** Keeps only what a code can hold: six characters from its alphabet, or a pasted link's code. */
private object CodeInput : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence().toString()
        val clean = FriendCode.sanitize(typed)
        if (clean != typed) replace(0, length, clean)
    }
}

/** Shows "K7P2QX" as "K7P-2QX" while the field holds only the six characters. */
private object CodeDash : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (length > 3) insert(3, "-")
    }
}

@Composable
fun AddFriendSheet(model: AppModel, initialCode: String, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val haptics = LocalHapticFeedback.current
    val focus = remember { FocusRequester() }
    val field = rememberTextFieldState(FriendCode.sanitize(initialCode))
    val code = field.text.toString()
    var owner by remember { mutableStateOf<CodeOwner?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var looking by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (code.isEmpty()) focus.requestFocus() }
    LaunchedEffect(code) {
        owner = null
        error = null
        if (code.length != FriendCode.LENGTH) return@LaunchedEffect
        looking = true
        try {
            owner = model.lookUp(code)
        } catch (e: ApiError) {
            error = e.message
        } finally {
            looking = false
        }
    }

    AppSheet(onDismiss, action = "Cancel") { close ->
        fun add() {
            val found = owner ?: return
            if (found.isSelf || found.isFriend || adding) return
            scope.launch {
                adding = true
                try {
                    model.addFriend(code)
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    model.tab = AppTab.Board
                    close()
                } catch (e: ApiError) {
                    error = e.message
                    owner = null
                } finally {
                    adding = false
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Add a friend", style = Type.title, color = c.ink)
                Text("Enter the 6-character code from their Friends tab.", style = Type.body, color = c.inkSoft)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val shape = RoundedCornerShape(18.dp)
                Box(
                    Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clip(shape)
                        .background(c.surface)
                        .border(if (focused) 2.dp else 1.dp, if (focused) c.ink else c.line, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    val style = stamp(30.sp).copy(color = c.ink, textAlign = TextAlign.Center, letterSpacing = 2.sp)
                    if (code.isEmpty()) Text("K7P-2QX", style = style.copy(color = c.inkFaint))
                    BasicTextField(
                        state = field,
                        inputTransformation = CodeInput,
                        outputTransformation = CodeDash,
                        textStyle = style,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        cursorBrush = SolidColor(c.ink),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Go,
                        ),
                        onKeyboardAction = { add() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .focusRequester(focus)
                            .onFocusChanged { focused = it.isFocused }
                            .semantics { contentDescription = "Friend code" },
                    )
                }
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.inkCard)
                        .clickable(onClickLabel = "Paste") {
                            scope.launch {
                                val text = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text
                                if (text != null) field.setTextAndPlaceCursorAtEnd(FriendCode.sanitize(text.toString()))
                            }
                        }
                        .semantics { contentDescription = "Paste" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.ContentPaste, null, tint = c.onInk)
                }
            }

            Box(Modifier.fillMaxWidth().heightIn(min = 80.dp).animateContentSize()) {
                AnimatedContent(
                    targetState = Triple(owner, error, looking),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "lookup",
                ) { (found, message, busy) ->
                    when {
                        found != null -> OwnerPreview(found)
                        message != null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ErrorOutline, null, tint = c.down, modifier = Modifier.size(20.dp))
                            Text(message, style = Type.subheadlineStrong, color = c.down)
                        }
                        busy -> Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(28.dp), color = c.ink, strokeWidth = 3.dp)
                        }
                        else -> Spacer(Modifier.fillMaxWidth())
                    }
                }
            }

            val found = owner
            PlateButton(
                found?.let { "Add ${it.name}" } ?: "Add friend",
                onClick = ::add,
                enabled = found != null && !found.isSelf && !found.isFriend,
                loading = adding,
            )
        }
    }
}

@Composable
private fun OwnerPreview(owner: CodeOwner) {
    val c = AppTheme.colors
    Row(Modifier.fillMaxWidth().card(c, padding = 14.dp, radius = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(owner.avatar, owner.color, size = 52.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(owner.name, style = Type.stampHeadline, color = c.ink)
            Text(
                when {
                    owner.isSelf -> "That's your own code"
                    owner.isFriend -> "Already on your leaderboard"
                    else -> "Will see your scores, and you theirs"
                },
                style = Type.footnote,
                color = c.inkSoft,
            )
        }
        if (owner.isFriend) Icon(Icons.Filled.CheckCircle, null, tint = c.up, modifier = Modifier.size(28.dp))
    }
}

// Someone's week

@Composable
fun PersonSheet(model: AppModel, id: String, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val entries = model.board?.entries.orEmpty()
    val entry = entries.firstOrNull { it.id == id }
    var confirmRemove by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<String?>(null) }

    AppSheet(onDismiss) { close ->
        if (entry == null) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.PersonOff, null, tint = c.inkSoft, modifier = Modifier.size(40.dp))
                Text("Not on your leaderboard anymore", style = Type.headline, color = c.ink)
            }
            return@AppSheet
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            PersonHeader(entry)
            PersonStats(entry, entries.size)
            Column(Modifier.fillMaxWidth().card(c, padding = 16.dp, radius = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                WeekBars(entry.days, selected = selectedDay, onSelect = { selectedDay = if (selectedDay == it) null else it })
                Hairline()
                ScoreLegend()
            }
            PersonDays(entry, selectedDay) { selectedDay = if (selectedDay == it) null else it }
            if (!entry.isMe) {
                TextButton({ confirmRemove = true }, Modifier.fillMaxWidth()) {
                    Text("Remove ${entry.name}", style = Type.bodyStrong, color = c.down)
                }
            }
        }
        if (confirmRemove) {
            AlertDialog(
                onDismissRequest = { confirmRemove = false },
                containerColor = c.surface,
                title = { Text("Remove ${entry.name}?", color = c.ink) },
                text = { Text("You'll disappear from each other's leaderboards. You can add each other again with a friend code.", color = c.inkSoft) },
                confirmButton = {
                    TextButton({
                        confirmRemove = false
                        model.removeFriend(entry)
                        close()
                    }) { Text("Remove", color = c.down, style = Type.bodyStrong) }
                },
                dismissButton = { TextButton({ confirmRemove = false }) { Text("Cancel", color = c.ink) } },
            )
        }
    }
}

@Composable
private fun PersonHeader(entry: BoardEntry) {
    val c = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Avatar(entry.avatar, entry.color, size = 84.dp, crowned = entry.crowned)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (entry.isMe) "Your week" else entry.name, style = Type.largeTitle, color = c.ink, maxLines = 2)
            if (entry.crowned) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(CrownIcon, null, tint = c.yellow, modifier = Modifier.size(18.dp))
                    val count = entry.friendCount
                    Text(
                        "${if (entry.isMe) "You lead" else "Leads"} all $count ${Fmt.plural(count, "friend")} this week",
                        style = Type.subheadlineStrong,
                        color = c.ink,
                    )
                }
            }
            val who = if (entry.isMe) "Your" else "Their"
            Text(
                when (entry.screenScope) {
                    ScreenScope.All -> "$who screen time counts every app."
                    ScreenScope.Some -> "$who screen time counts only some apps."
                    ScreenScope.Off -> "${if (entry.isMe) "You don't" else "Doesn't"} track screen time, so every day counts as par (4 hours)."
                },
                style = Type.subheadline,
                color = c.inkSoft,
            )
        }
    }
}

@Composable
private fun PersonStats(entry: BoardEntry, count: Int) {
    val c = AppTheme.colors
    val trackedDays = entry.days.count { it.screenMinutes != null }.coerceAtLeast(1)
    val screenDetail = entry.week.screenMinutes?.let { "${Fmt.minutes(it / trackedDays)} a day" } ?: "Not tracked"
    Column(Modifier.fillMaxWidth().card(c, padding = 20.dp, radius = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatTile(Fmt.points(entry.today.score), "Today", "${Fmt.ordinal(entry.rank.today)} of $count", Modifier.weight(1f))
            StatTile(Fmt.points(entry.week.score), "Last 7 days", "${Fmt.ordinal(entry.rank.week)} of $count", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatTile(Fmt.steps(entry.week.steps), "Steps", "${Fmt.steps(entry.week.steps / Score.WEEK_DAYS)} a day", Modifier.weight(1f))
            StatTile(Fmt.minutes(entry.week.screenMinutes), "Screen time", screenDetail, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, detail: String, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Column(
        modifier.clearAndSetSemantics { contentDescription = "$label: $value, $detail" },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = stamp(21.sp, androidx.compose.ui.text.font.FontWeight.ExtraBold), color = c.ink, maxLines = 1)
        Text(label, style = Type.subheadlineStrong, color = c.ink)
        Text(detail, style = Type.caption, color = c.inkSoft)
    }
}

@Composable
private fun PersonDays(entry: BoardEntry, selected: String?, select: (String) -> Unit) {
    val c = AppTheme.colors
    val days = entry.days.reversed()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)) {
        days.forEachIndexed { index, day ->
            val label = when (index) {
                0 -> "Today"
                1 -> "Yesterday"
                else -> Fmt.weekday(day.date, DateStyle.FULL)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (day.date == selected) c.sunken.copy(alpha = 0.6f) else Color.Transparent)
                    .clickable { select(day.date) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clearAndSetSemantics {
                        contentDescription = "$label: ${Fmt.points(day.score)} points. ${Fmt.steps(day.steps)} steps, " +
                            if (day.screenMinutes == null) "screen time not tracked" else "screen time ${Fmt.spokenMinutes(day.screenMinutes)}"
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, style = Type.bodyStrong, color = c.ink)
                    Row {
                        MiniStat(Icons.AutoMirrored.Filled.DirectionsWalk, Fmt.steps(day.steps))
                        Spacer(Modifier.width(8.dp))
                        MiniStat(Icons.Filled.Smartphone, if (day.screenMinutes == null) "Not tracked" else Fmt.minutes(day.screenMinutes))
                    }
                }
                Text(Fmt.points(day.score), style = Type.stampHeadline, color = if (day.score < 0) c.down else c.ink)
            }
            if (index < days.lastIndex) Hairline(inset = 16.dp)
        }
    }
}

// How points work

@Composable
fun RulesSheet(onDismiss: () -> Unit) {
    val c = AppTheme.colors
    AppSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BrandStripe(Modifier.width(84.dp))
                Text("How points work", style = Type.largeTitle, color = c.ink, modifier = Modifier.padding(top = 10.dp))
                Text(
                    "Steps earn points. Screen time costs them. One hour on your phone weighs as much as ${Fmt.steps(2_000)} steps.",
                    style = Type.body,
                    color = c.inkSoft,
                )
            }
            Rule(
                c.steps, Icons.AutoMirrored.Filled.DirectionsWalk, "+1",
                "For every 100 steps",
                "Counted up to ${Fmt.steps(Score.STEP_CAP)} steps a day, from Health Connect.",
            )
            Rule(
                c.screen, Icons.Filled.Smartphone, "±1",
                "For every 3 minutes under or over par",
                "Par is 4 hours of screen time a day. Stay under it and you earn up to 80 points; go over and you lose them. Not tracking? Every day counts as par.",
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Examples")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)) {
                    val examples = listOf(10_000 to 120, 6_000 to 360, 14_000 to 240, 2_500 to 480)
                    examples.forEachIndexed { index, (steps, minutes) ->
                        Example(steps, minutes)
                        if (index < examples.lastIndex) Hairline(inset = 16.dp)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("The week and the crown")
                Column(Modifier.fillMaxWidth().card(c, padding = 18.dp, radius = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Note(Icons.Filled.CalendarMonth, c.ink, "Your week is the last 7 days added up, today included. Each midnight the oldest day drops off, so there's no Monday reset.")
                    Note(CrownIcon, c.yellow, "Beat every one of your friends over those 7 days and you wear the crown. Your friends see it next to your name, and so do their friends. A tie means no crown.")
                    Note(Icons.Filled.Lock, c.ink, "Usage access stays on your phone. The app sends only how many minutes, never which apps.")
                }
            }
        }
    }
}

@Composable
private fun Rule(color: Color, icon: ImageVector, value: String, title: String, detail: String) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().card(c, padding = 14.dp, radius = 22.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            Modifier.size(64.dp, 72.dp).clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.14f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            Text(value, style = Type.title2, color = c.ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = Type.stampHeadline, color = c.ink)
            Text(detail, style = Type.subheadline, color = c.inkSoft)
        }
    }
}

@Composable
private fun Example(steps: Int, minutes: Int) {
    val c = AppTheme.colors
    val stepPoints = Score.stepPoints(steps)
    val screenPoints = Score.screenPoints(minutes)
    val total = stepPoints + screenPoints
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${Fmt.steps(steps)} steps, ${Fmt.minutes(minutes)}", style = Type.subheadlineStrong, color = c.ink)
            Text("${Fmt.signed(stepPoints)} for steps, ${Fmt.signed(screenPoints)} for screen time", style = Type.footnote, color = c.inkSoft)
        }
        Text(Fmt.points(total), style = Type.title3, color = if (total < 0) c.down else c.ink)
    }
}

@Composable
private fun Note(icon: ImageVector, tint: Color, text: String) {
    val c = AppTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text, style = Type.subheadline, color = c.ink)
    }
}

// Which apps count

/** Every app, or only the ones the person picks. App names never leave the phone. */
@Composable
fun AppPickerSheet(model: AppModel, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    var scope by remember { mutableStateOf(if (model.screenScope == ScreenScope.Some) ScreenScope.Some else ScreenScope.All) }
    var chosen by remember { mutableStateOf(model.countedApps) }
    val apps by produceState<List<ScreenTime.App>?>(null) {
        value = withContext(Dispatchers.Default) { ScreenTime.launchableApps(context).filter { it.packageName != context.packageName } }
    }
    val canSave = scope == ScreenScope.All || chosen.isNotEmpty()

    AppSheet(onDismiss, action = "Cancel") { close ->
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f, fill = false),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Which apps count", style = Type.title, color = c.ink)
                    Text(
                        "Count every app for a fair score. Friends see whether you count everything.",
                        style = Type.body,
                        color = c.inkSoft,
                    )
                }
            }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)) {
                    ScopeOption("Every app", "Recommended. Your home screen doesn't count.", scope == ScreenScope.All) { scope = ScreenScope.All }
                    Hairline(inset = 56.dp)
                    ScopeOption(
                        "Only apps I choose",
                        if (chosen.isEmpty()) "Pick the apps that pull you in" else "${chosen.size} ${Fmt.plural(chosen.size, "app")} chosen",
                        scope == ScreenScope.Some,
                    ) { scope = ScreenScope.Some }
                }
            }
            if (scope == ScreenScope.Some) {
                val list = apps
                if (list == null) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(28.dp), color = c.ink, strokeWidth = 3.dp)
                        }
                    }
                } else {
                    item { SectionTitle("Apps on this phone", detail = "Today") }
                    items(list, key = { it.packageName }) { app ->
                        AppRow(app, app.packageName in chosen) { on ->
                            chosen = if (on) chosen + app.packageName else chosen - app.packageName
                        }
                    }
                }
            }
            item {
                Text(
                    "Only the minutes leave your phone, never which apps you used.",
                    style = Type.footnote,
                    color = c.inkFaint,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 12.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PlateButton("Save", {
                model.setScreenScope(scope, if (scope == ScreenScope.Some) chosen else model.countedApps)
                close()
            }, enabled = canSave)
            if (model.screenScope != ScreenScope.Off) {
                QuietButton("Stop counting screen time", {
                    model.setScreenScope(ScreenScope.Off, model.countedApps)
                    close()
                }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ScopeOption(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) c.ink else c.inkFaint, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(if (selected) c.ink else Color.Transparent),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Type.bodyStrong, color = c.ink)
            Text(detail, style = Type.footnote, color = c.inkSoft)
        }
    }
}

@Composable
private fun AppRow(app: ScreenTime.App, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(app.packageName).asBitmap(96) }.getOrNull()
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) c.surface else Color.Transparent)
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            icon?.let { Image(it, null, Modifier.size(40.dp)) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = Type.bodyStrong, color = c.ink, maxLines = 1)
            if (app.minutesToday > 0) Text(Fmt.minutes(app.minutesToday), style = Type.footnote, color = c.inkSoft)
        }
        val shape = RoundedCornerShape(7.dp)
        Box(
            Modifier
                .size(24.dp)
                .clip(shape)
                .background(if (checked) c.ink else Color.Transparent)
                .border(2.dp, if (checked) c.ink else c.inkFaint, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(Icons.Filled.Check, null, tint = c.ground, modifier = Modifier.size(18.dp))
        }
    }
}

private fun Drawable.asBitmap(size: Int): ImageBitmap = toBitmap(size, size).asImageBitmap()
