package dev.bene.screenandsteps.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.bene.screenandsteps.data.HealthSteps
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Type
import kotlinx.coroutines.delay

/** Sheets and pages on top of the tabs. */
class Overlays(sheet: String?) {
    var settings by mutableStateOf(sheet == "settings")
    var rules by mutableStateOf(sheet == "rules")
    var addFriend by mutableStateOf(sheet == "add")
    var appPicker by mutableStateOf(sheet == "apps")
    var person by mutableStateOf<String?>(null)
}

@Composable
fun AppRoot(model: AppModel) {
    val c = AppTheme.colors
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.onResume() }

    Box(Modifier.fillMaxSize().background(c.ground)) {
        AnimatedContent(model.stage, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "stage") { stage ->
            when (stage) {
                AppModel.Stage.Onboarding -> OnboardingScreen(model)
                AppModel.Stage.Ready -> MainScreen(model)
            }
        }
    }

    model.alert?.let { message ->
        AlertDialog(
            onDismissRequest = { model.alert = null },
            confirmButton = { TextButton(onClick = { model.alert = null }) { Text("OK") } },
            title = { Text("Something went wrong", style = Type.headline) },
            text = { Text(message, style = Type.body) },
            containerColor = c.surface,
        )
    }
}

@Composable
private fun MainScreen(model: AppModel) {
    val c = AppTheme.colors
    val overlays = remember { Overlays(model.launch.sheet) }
    LaunchedEffect(Unit) {
        if (model.launch.sheet == "person") overlays.person = model.friends.firstOrNull()?.id
    }

    // Refresh every few minutes while the app is open, so friends' numbers move.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(180_000)
                model.refresh()
            }
        }
    }

    Scaffold(
        containerColor = c.ground,
        bottomBar = { TabBar(model) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            AnimatedContent(model.tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { tab ->
                when (tab) {
                    AppTab.Today -> TodayScreen(model, overlays)
                    AppTab.Board -> LeaderboardScreen(model, overlays)
                    AppTab.Friends -> FriendsScreen(model, overlays)
                }
            }
        }
    }

    AnimatedVisibility(
        overlays.settings,
        enter = slideInHorizontally { it } + fadeIn(),
        exit = slideOutHorizontally { it } + fadeOut(),
    ) {
        BackHandler { overlays.settings = false }
        SettingsScreen(model, overlays, onClose = { overlays.settings = false })
    }

    if (overlays.rules) RulesSheet(onDismiss = { overlays.rules = false })
    if (overlays.addFriend || model.invite != null) {
        AddFriendSheet(
            model,
            initialCode = model.invite ?: "",
            onDismiss = {
                overlays.addFriend = false
                model.invite = null
            },
        )
    }
    if (overlays.appPicker) AppPickerSheet(model, onDismiss = { overlays.appPicker = false })
    overlays.person?.let { id -> PersonSheet(model, id, onDismiss = { overlays.person = null }) }
}

@Composable
private fun TabBar(model: AppModel) {
    val c = AppTheme.colors
    val colors = NavigationBarItemDefaults.colors(
        selectedIconColor = c.ground,
        selectedTextColor = c.ink,
        indicatorColor = c.ink,
        unselectedIconColor = c.inkSoft,
        unselectedTextColor = c.inkSoft,
    )
    NavigationBar(containerColor = c.surface, tonalElevation = 0.dp) {
        listOf<Triple<AppTab, String, ImageVector>>(
            Triple(AppTab.Today, "Today", Icons.AutoMirrored.Filled.DirectionsWalk),
            Triple(AppTab.Board, "Leaderboard", Icons.Filled.EmojiEvents),
            Triple(AppTab.Friends, "Friends", Icons.Filled.Group),
        ).forEach { (tab, title, icon) ->
            NavigationBarItem(
                selected = model.tab == tab,
                onClick = { model.tab = tab },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(title, style = Type.captionStrong) },
                colors = colors,
            )
        }
    }
}

/** A tab's scrolling page with pull to refresh. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabPage(model: AppModel, content: @Composable ColumnScope.() -> Unit) {
    PullToRefreshBox(isRefreshing = model.isPulling, onRefresh = { model.pullToRefresh() }, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(if (model.launch.sheet == "scrolled") Int.MAX_VALUE else 0))
                .statusBarsPadding()
                .padding(PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp)),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            content = content,
        )
    }
}

/** A stamped page title with a line under it. */
@Composable
fun PageHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Column(modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = Type.largeTitle, color = c.ink, maxLines = 1)
        Text(subtitle, style = Type.body, color = c.inkSoft)
    }
}

/** Connects Health Connect: asks for access, or opens Google Play when it needs installing. */
@Composable
fun rememberConnectHealth(model: AppModel, after: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    var disclosing by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        model.onHealthResult()
        after()
    }
    if (disclosing) {
        DisclosureDialog(
            Disclosure.Steps,
            onAgree = {
                disclosing = false
                launcher.launch(model.healthPermissions())
            },
            onDecline = { disclosing = false },
        )
    }
    return {
        when (model.health) {
            HealthSteps.Status.NeedsInstall -> runCatching { context.startActivity(HealthSteps.installIntent()) }
                .onFailure { model.alert = "Install Health Connect from Google Play, then come back." }
            HealthSteps.Status.NotGranted -> disclosing = true
            HealthSteps.Status.Unavailable -> {
                model.alert = "Health Connect isn't available on this phone, so steps can't be counted."
                after()
            }
            HealthSteps.Status.Granted -> after()
        }
    }
}

/** Sends the person to turn on usage access; the model notices when they come back. */
@Composable
fun rememberRequestScreenTime(model: AppModel): () -> Unit {
    val activity = LocalActivity.current
    var disclosing by remember { mutableStateOf(false) }
    if (disclosing) {
        DisclosureDialog(
            Disclosure.ScreenTime,
            onAgree = {
                disclosing = false
                activity?.let(model::requestScreenTime)
            },
            onDecline = { disclosing = false },
        )
    }
    return { if (model.screenTimeAccess) activity?.let(model::requestScreenTime) else disclosing = true }
}

/**
 * What is collected, why, who sees it and that it goes on in the background. Google Play requires
 * this before each permission, agreed to with a tap; dismissing the dialog is not agreeing.
 */
private enum class Disclosure(val title: String, val message: String) {
    Steps(
        "Share your steps?",
        "Screen & Steps collects your daily step count from Health Connect to work out your score and rank you among your friends, " +
            "even when the app is closed or not in use.\n\n" +
            "Your daily totals are sent to our server, and the friends you add can see them. They are never used for ads or sold.",
    ),
    ScreenTime(
        "Share your screen time?",
        "Screen & Steps collects app usage data, the time you spend in apps, to work out your score and rank you among your friends, " +
            "even when the app is closed or not in use.\n\n" +
            "Your minutes per day are sent to our server, and the friends you add can see them. Which apps you use stays on this phone. " +
            "The data is never used for ads or sold.\n\n" +
            "If you agree, turn on usage access for Screen & Steps on the next screen.",
    ),
}

@Composable
private fun DisclosureDialog(disclosure: Disclosure, onAgree: () -> Unit, onDecline: () -> Unit) {
    val c = AppTheme.colors
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = c.surface,
        title = { Text(disclosure.title, style = Type.headline, color = c.ink) },
        text = { Text(disclosure.message, style = Type.body, color = c.inkSoft, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onAgree) { Text("Agree", style = Type.bodyStrong, color = c.ink) } },
        dismissButton = { TextButton(onDecline) { Text("Not now", color = c.ink) } },
    )
}
