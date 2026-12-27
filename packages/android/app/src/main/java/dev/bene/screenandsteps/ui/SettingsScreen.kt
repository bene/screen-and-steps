package dev.bene.screenandsteps.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.health.connect.client.HealthConnectClient
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bene.screenandsteps.BuildConfig
import dev.bene.screenandsteps.core.Api
import dev.bene.screenandsteps.core.ApiError
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.core.Profile
import dev.bene.screenandsteps.core.ScreenScope
import dev.bene.screenandsteps.data.HealthSteps
import dev.bene.screenandsteps.ui.parts.Avatar
import dev.bene.screenandsteps.ui.parts.NameLabel
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Hairline
import dev.bene.screenandsteps.ui.theme.Palette
import dev.bene.screenandsteps.ui.theme.Type
import kotlinx.coroutines.launch
import java.net.URI

@Composable
fun SettingsScreen(model: AppModel, overlays: Overlays, onClose: () -> Unit) {
    val c = AppTheme.colors
    var editing by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(c.ground)) {
        AnimatedContent(
            editing,
            transitionSpec = {
                if (targetState) slideInHorizontally { it } togetherWith slideOutHorizontally { -it / 3 }
                else slideInHorizontally { -it / 3 } togetherWith slideOutHorizontally { it }
            },
            label = "settings",
        ) { isEditing ->
            val profile = model.profile
            if (isEditing && profile != null) {
                BackHandler { editing = false }
                EditProfile(model, profile, onDone = { editing = false })
            } else {
                SettingsList(model, overlays, onClose, onEditProfile = { editing = true })
            }
        }
    }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = c.ink) }
        Text(title, style = Type.stampHeadline, color = c.ink, modifier = Modifier.weight(1f).padding(start = 4.dp))
        action()
    }
}

@Composable
private fun SettingsList(model: AppModel, overlays: Overlays, onClose: () -> Unit, onEditProfile: () -> Unit) {
    val c = AppTheme.colors
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val connectHealth = rememberConnectHealth(model)
    val requestScreenTime = rememberRequestScreenTime(model)
    var confirm by remember { mutableStateOf<Confirm?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onClose)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 32.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            model.profile?.let { profile ->
                Group {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onEditProfile).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(profile.avatar, profile.color, size = 52.dp, crowned = model.me?.crowned ?: false)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(profile.name, style = Type.stampHeadline, color = c.ink)
                            Text("Edit name and avatar", style = Type.footnote, color = c.inkSoft)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkFaint)
                    }
                }
            }

            Group(
                header = "Tracking",
                footer = "Steps come from Health Connect. Screen time comes from Android's usage access and stays on this phone: the app sends only how many minutes, never which apps.",
            ) {
                val health = model.health
                // Health Connect's settings, where access can be changed.
                val openHealthSettings: () -> Unit = {
                    runCatching { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }
                }
                SettingRow(
                    Icons.AutoMirrored.Filled.DirectionsWalk, c.steps, "Health Connect",
                    value = if (health == HealthSteps.Status.Granted) "Connected" else if (health == HealthSteps.Status.Unavailable) "Not available" else null,
                    action = when (health) {
                        HealthSteps.Status.NotGranted -> "Connect"
                        HealthSteps.Status.NeedsInstall -> "Install"
                        else -> null
                    },
                    onClick = when (health) {
                        HealthSteps.Status.Granted -> openHealthSettings
                        HealthSteps.Status.Unavailable -> null
                        else -> connectHealth
                    },
                )
                Hairline(inset = 60.dp)
                SettingRow(
                    Icons.Filled.Smartphone, c.screen, "Screen time",
                    value = when {
                        !model.screenTimeAccess -> null
                        model.screenScope == ScreenScope.All -> "Every app"
                        model.screenScope == ScreenScope.Some -> "${model.countedApps.size} ${Fmt.plural(model.countedApps.size, "app")}"
                        else -> "Off"
                    },
                    action = if (model.screenTimeAccess) null else "Turn on",
                    onClick = if (model.screenTimeAccess) ({ overlays.appPicker = true }) else requestScreenTime,
                )
            }

            Group(footer = "A new code stops old invite links from working. Friends you have stay.") {
                SettingRow(Icons.Outlined.Info, c.ink, "How points work", onClick = { overlays.rules = true })
                model.profile?.let { profile ->
                    Hairline(inset = 60.dp)
                    SettingRow(Icons.Filled.Refresh, c.ink, "New friend code", value = Fmt.code(profile.friendCode), onClick = { confirm = Confirm.NewCode })
                }
            }

            Group(footer = versionLine()) {
                SettingRow(Icons.Outlined.PrivacyTip, c.ink, "Privacy policy", onClick = { runCatching { uriHandler.openUri(Api.privacyUrl) } })
                Hairline(inset = 60.dp)
                SettingRow(Icons.AutoMirrored.Filled.Logout, c.ink, "Sign out", onClick = { confirm = Confirm.SignOut })
                Hairline(inset = 60.dp)
                SettingRow(Icons.Filled.DeleteOutline, c.down, "Delete account", titleColor = c.down, onClick = { confirm = Confirm.Delete })
            }
        }
    }

    confirm?.let { which ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = c.surface,
            title = { Text(which.title, color = c.ink) },
            text = { Text(which.message, color = c.inkSoft) },
            confirmButton = {
                TextButton({
                    confirm = null
                    when (which) {
                        Confirm.NewCode -> model.resetFriendCode()
                        Confirm.SignOut -> {
                            model.signOut()
                            onClose()
                        }
                        Confirm.Delete -> {
                            model.deleteAccount()
                            onClose()
                        }
                    }
                }) { Text(which.action, style = Type.bodyStrong, color = if (which.destructive) c.down else c.ink) }
            },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel", color = c.ink) } },
        )
    }
}

private enum class Confirm(val title: String, val message: String, val action: String, val destructive: Boolean) {
    NewCode("Get a new friend code?", "Links and codes you've shared stop working. Your friends stay.", "New code", false),
    SignOut("Sign out?", "Sign in the same way again to pick up where you left off.", "Sign out", true),
    Delete(
        "Delete your account?",
        "Your scores, history and friendships are deleted from the server for good. Friends won't see you anymore.",
        "Delete account",
        true,
    ),
}

private fun versionLine(): String {
    val base = "Screen & Steps ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    return if (BuildConfig.DEBUG) "$base · ${runCatching { URI(Api.baseUrl).authority }.getOrNull() ?: Api.baseUrl}" else base
}

/** A rounded group of rows, with an optional caption above and note below. */
@Composable
private fun Group(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (header != null) Text(header, style = Type.footnoteStrong, color = c.inkSoft, modifier = Modifier.padding(horizontal = 16.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface), content = content)
        if (footer != null) Text(footer, style = Type.footnote, color = c.inkFaint, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    value: String? = null,
    action: String? = null,
    titleColor: Color = AppTheme.colors.ink,
    onClick: (() -> Unit)? = null,
) {
    val c = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(20.dp))
        Text(title, style = Type.body, color = titleColor, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = Type.body, color = c.inkSoft)
        if (action != null) Text(action, style = Type.bodyStrong, color = c.tint)
    }
}

// Profile

@Composable
private fun EditProfile(model: AppModel, profile: Profile, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val nameField = rememberTextFieldState(profile.name)
    val name = nameField.text.toString()
    var avatar by rememberSaveable { mutableStateOf(profile.avatar) }
    var color by rememberSaveable { mutableIntStateOf(profile.color) }
    var saving by remember { mutableStateOf(false) }
    val c = AppTheme.colors

    Column(Modifier.fillMaxSize()) {
        TopBar("Profile", onDone) {
            TextButton(
                onClick = {
                    scope.launch {
                        saving = true
                        try {
                            model.updateProfile(name.trim(), avatar, color)
                            onDone()
                        } catch (e: ApiError) {
                            model.alert = e.message
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving && name.isNotBlank(),
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(20.dp), color = c.ink, strokeWidth = 2.dp)
                else Text("Save", style = Type.bodyStrong, color = if (name.isNotBlank()) c.ink else c.inkFaint)
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp).navigationBarsPadding(),
        ) {
            ProfileEditor(nameField, avatar, color, { avatar = it }, { color = it })
        }
    }
}

/** Name, emoji and color, with a preview of how friends will see you. Used in onboarding and Settings. */
@Composable
fun ProfileEditor(
    nameField: TextFieldState,
    avatar: String,
    color: Int,
    onAvatar: (String) -> Unit,
    onColor: (Int) -> Unit,
    onDone: () -> Unit = {},
) {
    val c = AppTheme.colors
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val name = nameField.text.toString()

    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        // A leaderboard row as friends will see it.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(14.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("1", style = Type.stampHeadline, color = c.inkSoft, modifier = Modifier.width(28.dp))
            Avatar(avatar, color, size = 48.dp, crowned = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                NameLabel(name.trim().ifEmpty { "Your name" }, crowned = true)
                Text("How friends see you", style = Type.footnote, color = c.inkSoft)
            }
            Text("142", style = Type.title3, color = c.ink)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Name", style = Type.footnoteStrong, color = c.inkSoft)
            val shape = RoundedCornerShape(16.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(shape)
                    .background(c.surface)
                    .border(if (focused) 2.dp else 1.dp, if (focused) c.ink else c.line, shape)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val style = Type.headline.copy(fontSize = 19.sp, color = c.ink)
                if (name.isEmpty()) Text("What friends call you", style = style.copy(color = c.inkFaint))
                BasicTextField(
                    state = nameField,
                    inputTransformation = InputTransformation.maxLengthTrim(24),
                    textStyle = style,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    cursorBrush = SolidColor(c.ink),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    onKeyboardAction = {
                        focusManager.clearFocus()
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.semantics { contentDescription = "Name" },
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Avatar", style = Type.footnoteStrong, color = c.inkSoft)
            val tint = Palette.color(color)
            Palette.avatars.chunked(6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { emoji ->
                        val selected = emoji == avatar
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(shape)
                                .background(if (selected) tint.copy(alpha = 0.22f) else c.surface)
                                .border(2.dp, if (selected) tint else Color.Transparent, shape)
                                .selectable(selected, role = Role.RadioButton) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onAvatar(emoji)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 26.sp)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                repeat(Palette.count) { index ->
                    val selected = index == color
                    val swatch = Palette.color(index)
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .selectable(selected, role = Role.RadioButton) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onColor(index)
                            }
                            .semantics { contentDescription = "Color ${index + 1}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .border(1.dp, if (selected) swatch else Color.Transparent, CircleShape)
                                .padding(3.dp)
                                .border(3.dp, if (selected) c.ground else Color.Transparent, CircleShape)
                                .clip(CircleShape)
                                .background(swatch),
                        )
                    }
                }
            }
        }
    }
}
