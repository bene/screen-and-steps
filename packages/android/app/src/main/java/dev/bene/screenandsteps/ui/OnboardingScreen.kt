package dev.bene.screenandsteps.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bene.screenandsteps.BuildConfig
import dev.bene.screenandsteps.core.Api
import dev.bene.screenandsteps.core.ApiError
import dev.bene.screenandsteps.core.AuthResponse
import dev.bene.screenandsteps.core.Fmt
import dev.bene.screenandsteps.data.HealthSteps
import dev.bene.screenandsteps.ui.parts.CrownBadge
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.Palette
import dev.bene.screenandsteps.ui.theme.PlateButton
import dev.bene.screenandsteps.ui.theme.QuietButton
import dev.bene.screenandsteps.ui.theme.SunkenButton
import dev.bene.screenandsteps.ui.theme.Type
import dev.bene.screenandsteps.ui.theme.pressable
import dev.bene.screenandsteps.ui.theme.stamp
import kotlinx.coroutines.launch

/** Sign in, pick a look, connect Health Connect and usage access, invite friends. */
@Composable
fun OnboardingScreen(model: AppModel) {
    val c = AppTheme.colors
    BackHandler(enabled = model.onboardingStep > OnboardingStep.Profile) { model.backOnboarding() }
    Box(Modifier.fillMaxSize().background(c.ground)) {
        AnimatedContent(
            model.onboardingStep,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally { if (forward) it else -it } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 2 else it / 2 } + fadeOut())
            },
            label = "onboarding",
        ) { step ->
            when (step) {
                OnboardingStep.Welcome -> WelcomeStep(model)
                OnboardingStep.Profile -> ProfileStep(model)
                OnboardingStep.Health -> HealthStep(model)
                OnboardingStep.ScreenTime -> ScreenTimeStep(model)
                OnboardingStep.Friends -> FriendsStep(model)
            }
        }
    }
}

/** Art, a stamped title, a few lines, and the actions pinned to the bottom. */
@Composable
private fun OnboardingPage(
    step: OnboardingStep,
    title: String,
    message: String,
    art: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit,
) {
    val c = AppTheme.colors
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        if (step > OnboardingStep.Welcome) StepDots(step, Modifier.padding(horizontal = 20.dp).padding(top = 12.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 22.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (art != null) Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { art() }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = Type.largeTitle, color = c.ink)
                Text(message, style = Type.body, color = c.inkSoft)
            }
            content()
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = actions,
        )
    }
}

@Composable
private fun StepDots(current: OnboardingStep, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    val steps = OnboardingStep.entries.filter { it > OnboardingStep.Welcome }
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Step ${current.ordinal} of ${steps.size}" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        steps.forEach { step ->
            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (step <= current) c.ink else c.line))
        }
    }
}

// Welcome

@Composable
private fun WelcomeStep(model: AppModel) {
    val c = AppTheme.colors
    val activity = LocalActivity.current
    var showEmail by rememberSaveable { mutableStateOf(model.launch.sheet?.startsWith("email") == true) }
    // Set when the code checks out; onboarding moves on once the sheet has slid away.
    var emailDone by remember { mutableStateOf(false) }
    var emailResponse by remember { mutableStateOf<AuthResponse?>(null) }
    if (showEmail) {
        EmailSignInSheet(
            model,
            onSignedIn = {
                emailResponse = it
                emailDone = true
            },
            onDismiss = {
                showEmail = false
                if (emailDone) model.finishEmailSignIn(emailResponse)
            },
        )
    }
    OnboardingPage(
        OnboardingStep.Welcome,
        "Less screen.\nMore steps.",
        "Steps earn points, screen time costs them. Race your friends every day, and lead them all week to wear the crown.",
        art = { PodiumArt() },
    ) {
        if (model.canSignInWithGoogle) {
            GoogleButton(model.signingIn) { activity?.let(model::signInWithGoogle) }
        }
        SunkenButton("Continue with email", { showEmail = true }, icon = Icons.Filled.Email, enabled = !model.signingIn)
        if (BuildConfig.DEBUG) {
            QuietButton("Developer sign-in", model::developerSignIn, Modifier.fillMaxWidth())
        }
        Text(
            buildAnnotatedString {
                append("We store your name, avatar, friends and daily totals. Nothing about which apps you use. ")
                withLink(LinkAnnotation.Url(Api.privacyUrl, TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline)))) {
                    append("Privacy policy")
                }
            },
            style = Type.caption,
            color = c.inkFaint,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

/** The ink plate: Google's account picker opens on top of the app. */
@Composable
private fun GoogleButton(loading: Boolean, onClick: () -> Unit) {
    val c = AppTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(c.ink)
            .pressable(onClick, enabled = !loading),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(22.dp), color = c.ground, strokeWidth = 2.5.dp)
        } else {
            Text("Continue with Google", style = Type.stampHeadline, color = c.ground)
        }
    }
}

/** Three plates rising: steps, the crown, screen time. */
@Composable
private fun PodiumArt() {
    val c = AppTheme.colors
    var raised by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { raised = true }
    Box(Modifier.height(250.dp).padding(top = 20.dp).clearAndSetSemantics {}, contentAlignment = Alignment.BottomCenter) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            RisingPlate(c.steps, 150.dp, raised, 50) {
                PlateLabel(Icons.AutoMirrored.Filled.DirectionsWalk, "+84")
            }
            Box(contentAlignment = Alignment.TopCenter) {
                RisingPlate(c.yellow, 196.dp, raised, 150) {
                    Text("1", style = stamp(44.sp), color = c.onYellow)
                }
                val crown = remember { Animatable(0f) }
                LaunchedEffect(raised) {
                    if (raised) {
                        kotlinx.coroutines.delay(550)
                        crown.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
                    }
                }
                CrownBadge(
                    Modifier.offset(y = (-40).dp).scale(0.2f + 0.8f * crown.value).alpha(crown.value.coerceIn(0f, 1f)),
                    size = 56.dp,
                )
            }
            RisingPlate(c.screen, 104.dp, raised, 250) {
                PlateLabel(Icons.Filled.Smartphone, "−2h")
            }
        }
    }
}

@Composable
private fun RisingPlate(color: Color, height: Dp, raised: Boolean, delayMs: Int, label: @Composable () -> Unit) {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(raised) {
        if (raised) {
            kotlinx.coroutines.delay(delayMs.toLong())
            go = true
        }
    }
    val h by animateDpAsState(if (go) height else 12.dp, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow), label = "plate")
    Box(
        Modifier
            .size(92.dp, h)
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
            .background(color),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.padding(top = 16.dp).alpha(if (go) 1f else 0f)) { label() }
    }
}

@Composable
private fun PlateLabel(icon: ImageVector, text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
        Text(text, style = Type.stampHeadline, color = Color.White)
    }
}

// Profile

@Composable
private fun ProfileStep(model: AppModel) {
    val scope = rememberCoroutineScope()
    val profile = model.profile
    val nameField = rememberTextFieldState(profile?.name?.takeIf { it != "Walker" } ?: "")
    val name = nameField.text.toString()
    var avatar by rememberSaveable { mutableStateOf(profile?.avatar ?: Palette.avatars[0]) }
    var color by rememberSaveable { mutableIntStateOf(profile?.color ?: 6) }
    var saving by remember { mutableStateOf(false) }

    fun save() {
        if (saving || name.isBlank()) return
        scope.launch {
            saving = true
            try {
                model.updateProfile(name.trim(), avatar, color)
                model.advanceOnboarding()
            } catch (e: ApiError) {
                model.alert = e.message
            } finally {
                saving = false
            }
        }
    }

    OnboardingPage(
        OnboardingStep.Profile,
        "Pick your look",
        "This is how you'll show up on your friends' leaderboards.",
        content = { ProfileEditor(nameField, avatar, color, { avatar = it }, { color = it }, onDone = ::save) },
    ) {
        PlateButton("Continue", ::save, enabled = name.isNotBlank(), loading = saving)
    }
}

// Health Connect

@Composable
private fun HealthStep(model: AppModel) {
    val c = AppTheme.colors
    val connect = rememberConnectHealth(model) { model.advanceOnboarding() }
    OnboardingPage(
        OnboardingStep.Health,
        "Count your steps",
        "Steps come from Health Connect, which combines your phone, watch and fitness apps so nothing counts twice. The app reads your daily step count and nothing else.",
        art = { MetricArt(c.steps, Icons.AutoMirrored.Filled.DirectionsWalk, Fmt.steps(8_412), "steps today") },
        content = { RuleChip(c.steps, "+1 point for every 100 steps") },
    ) {
        PlateButton(
            when (model.health) {
                HealthSteps.Status.NeedsInstall -> "Install Health Connect"
                HealthSteps.Status.Granted -> "Continue"
                else -> "Connect Health Connect"
            },
            connect,
        )
        if (model.health != HealthSteps.Status.Granted) QuietButton("Not now", model::advanceOnboarding, Modifier.fillMaxWidth())
    }
}

// Screen time

@Composable
private fun ScreenTimeStep(model: AppModel) {
    val c = AppTheme.colors
    val request = rememberRequestScreenTime(model)
    OnboardingPage(
        OnboardingStep.ScreenTime,
        "Measure screen time",
        "Turn on usage access for Screen & Steps on the next screen. Which apps you use never leaves your phone: the app sends only how many minutes.",
        art = { MetricArt(c.screen, Icons.Filled.Smartphone, "3h 12m", "screen time today") },
        content = { RuleChip(c.screen, "Par is 4 hours. ±1 point for every 3 minutes under or over") },
    ) {
        PlateButton(if (model.screenTimeAccess) "Continue" else "Turn on usage access", request)
        if (!model.screenTimeAccess) QuietButton("Not now", model::advanceOnboarding, Modifier.fillMaxWidth())
    }
}

// Friends

@Composable
private fun FriendsStep(model: AppModel) {
    var adding by remember { mutableStateOf(false) }
    OnboardingPage(
        OnboardingStep.Friends,
        "Bring your friends",
        "A leaderboard needs people. Send your code, or enter one a friend sent you.",
        content = {
            model.profile?.let { InviteCard(it) }
            SunkenButton("Enter a friend's code", { adding = true }, icon = Icons.Filled.Add)
        },
    ) {
        PlateButton("Start competing", model::finishOnboarding)
    }
    if (adding || model.invite != null) {
        AddFriendSheet(
            model,
            initialCode = model.invite ?: "",
            onDismiss = {
                adding = false
                model.invite = null
            },
        )
    }
}

// Art

/** A big number on a tinted plate, for the permission steps. */
@Composable
private fun MetricArt(color: Color, icon: ImageVector, value: String, label: String) {
    val c = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(vertical = 28.dp)
            .clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(76.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Text(value, style = stamp(44.sp), color = c.ink)
        Text(label, style = Type.subheadlineStrong, color = c.inkSoft)
    }
}

@Composable
private fun RuleChip(color: Color, text: String) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(4.dp, 18.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(text, style = Type.subheadlineStrong, color = c.ink)
    }
}
