package dev.bene.screenandsteps.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import dev.bene.screenandsteps.core.Api
import dev.bene.screenandsteps.core.BoardEntry
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Profile
import dev.bene.screenandsteps.core.ScreenScope
import dev.bene.screenandsteps.ui.parts.Avatar
import dev.bene.screenandsteps.ui.parts.NameLabel
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Hairline
import dev.bene.screenandsteps.ui.theme.LightColors
import dev.bene.screenandsteps.ui.theme.PlateButton
import dev.bene.screenandsteps.ui.theme.SectionTitle
import dev.bene.screenandsteps.ui.theme.SunkenButton
import dev.bene.screenandsteps.ui.theme.Type
import dev.bene.screenandsteps.ui.theme.pressable
import dev.bene.screenandsteps.ui.theme.stamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FriendsScreen(model: AppModel, overlays: Overlays) {
    val c = AppTheme.colors
    val friends = model.friends.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    TabPage(model) {
        PageHeader(
            "Friends",
            if (friends.isEmpty()) "Share your code to start competing"
            else "${friends.size} ${Fmt.plural(friends.size, "friend")} on your leaderboard",
        )
        model.profile?.let { InviteCard(it) }
        SunkenButton("Add a friend by code", { overlays.addFriend = true }, icon = Icons.Filled.Add)
        if (friends.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Your friends")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)) {
                    friends.forEachIndexed { index, friend ->
                        FriendRow(friend, onOpen = { overlays.person = friend.id }, onRemove = { model.removeFriend(friend) })
                        if (index < friends.lastIndex) Hairline(inset = 72.dp)
                    }
                }
                Text("Touch and hold a friend to remove them.", style = Type.footnote, color = c.inkFaint, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FriendRow(entry: BoardEntry, onOpen: () -> Unit, onRemove: () -> Unit) {
    val c = AppTheme.colors
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onOpen,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                    onLongClickLabel = "Remove ${entry.name}",
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(entry.avatar, entry.color, size = 44.dp, crowned = entry.crowned)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                NameLabel(entry.name, crowned = entry.crowned)
                Text(
                    when (entry.screenScope) {
                        ScreenScope.Off -> "Steps only"
                        ScreenScope.Some -> "Steps and some apps"
                        ScreenScope.All -> "Steps and screen time"
                    },
                    style = Type.footnote,
                    color = c.inkSoft,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.points(entry.week.score), style = Type.stampHeadline, color = c.ink)
                Text("7 days", style = Type.caption2, color = c.inkSoft)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkFaint)
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = c.surface) {
            DropdownMenuItem(
                text = { Text("Remove ${entry.name}", color = c.down) },
                leadingIcon = { Icon(Icons.Filled.PersonRemove, null, tint = c.down) },
                onClick = {
                    menu = false
                    onRemove()
                },
            )
        }
    }
}

// Invite card

/** Your code on the ink card, as text, a QR code and a link to share. */
@Composable
fun InviteCard(profile: Profile) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val url = Api.inviteUrl(profile.friendCode)

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600)
            copied = false
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.inkCard).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Your friend code", style = Type.footnoteStrong, color = c.onInk.copy(alpha = 0.7f))
                Text(
                    Fmt.code(profile.friendCode),
                    style = stamp(30.sp).copy(letterSpacing = 1.sp),
                    color = c.onInk,
                    maxLines = 1,
                    modifier = Modifier.semantics { contentDescription = profile.friendCode.toList().joinToString(" ") },
                )
                Text(
                    "Friends enter it under Friends, or scan the code with their camera.",
                    style = Type.caption,
                    color = c.onInk.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.width(16.dp))
            // Always dark on white, in dark mode too, so every camera reads it.
            val qr = remember(url) { qrCode(url, LightColors.ink.toArgb()) }
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color.White).padding(8.dp)) {
                Image(
                    qr,
                    contentDescription = "QR code for your invite link",
                    modifier = Modifier.size(92.dp),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PlateButton(
                "Invite friends",
                onClick = {
                    val text = "Fewer screen minutes, more steps. Add me on Screen & Steps with ${Fmt.code(profile.friendCode)}: $url"
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Race me on Screen & Steps")
                        .putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, "Invite friends"))
                },
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Share,
            )
            Box(
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.onInk.copy(alpha = 0.12f))
                    .pressable({
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("Friend code", Fmt.code(profile.friendCode))))
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        copied = true
                    })
                    .semantics { contentDescription = if (copied) "Copied" else "Copy code" },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(copied, label = "copy") { done ->
                    Icon(if (done) Icons.Filled.Check else Icons.Filled.ContentCopy, null, tint = c.onInk)
                }
            }
        }
    }
}

/** Ink modules on white, like the rest of the app. */
private fun qrCode(text: String, ink: Int): ImageBitmap {
    val hints = mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
    val bitmap = createBitmap(matrix.width, matrix.height)
    for (x in 0 until matrix.width) for (y in 0 until matrix.height) {
        bitmap[x, y] = if (matrix[x, y]) ink else android.graphics.Color.WHITE
    }
    return bitmap.asImageBitmap()
}
