package dev.bene.screenandsteps.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dev.bene.screenandsteps.BuildConfig
import dev.bene.screenandsteps.core.ApiClient
import dev.bene.screenandsteps.core.AuthResponse
import dev.bene.screenandsteps.core.ApiError
import dev.bene.screenandsteps.core.Board
import dev.bene.screenandsteps.core.BoardCache
import dev.bene.screenandsteps.core.BoardEntry
import dev.bene.screenandsteps.core.CodeOwner
import dev.bene.screenandsteps.core.DayStat
import dev.bene.screenandsteps.core.DeepLink
import dev.bene.screenandsteps.core.LocalLog
import dev.bene.screenandsteps.core.Period
import dev.bene.screenandsteps.core.Profile
import dev.bene.screenandsteps.core.SampleData
import dev.bene.screenandsteps.core.ScreenScope
import dev.bene.screenandsteps.core.SessionStore
import dev.bene.screenandsteps.core.Sync
import dev.bene.screenandsteps.data.Background
import dev.bene.screenandsteps.data.HealthSteps
import dev.bene.screenandsteps.data.ScreenTime
import dev.bene.screenandsteps.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom

enum class AppTab { Today, Board, Friends }

enum class OnboardingStep { Welcome, Profile, Health, ScreenTime, Friends }

/** Debug-build launch extras, for screenshots and testing against a local server. */
data class LaunchOptions(
    val demo: Boolean = false,
    val tab: AppTab? = null,
    val onboarding: OnboardingStep? = null,
    val sheet: String? = null,
    val devToken: String? = null,
) {
    companion object {
        /** `adb shell am start -n dev.bene.screenandsteps/.MainActivity --ez demo true --es tab board` */
        fun from(intent: Intent?): LaunchOptions {
            if (!BuildConfig.DEBUG || intent == null) return LaunchOptions()
            fun <T : Enum<T>> enumOf(values: Array<T>, key: String) =
                intent.getStringExtra(key)?.let { name -> values.firstOrNull { it.name.equals(name, ignoreCase = true) } }
            return LaunchOptions(
                demo = intent.getBooleanExtra("demo", false),
                tab = enumOf(AppTab.entries.toTypedArray(), "tab"),
                onboarding = enumOf(OnboardingStep.entries.toTypedArray(), "onboarding"),
                sheet = intent.getStringExtra("sheet"),
                devToken = intent.getStringExtra("devToken"),
            )
        }
    }
}

/** The signed-in person, their leaderboard, and everything that changes either. */
class AppModel(app: Application, val launch: LaunchOptions) : AndroidViewModel(app) {
    enum class Stage { Onboarding, Ready }

    private val context: Context get() = getApplication()
    private val prefs = app.getSharedPreferences("app", Context.MODE_PRIVATE)

    var stage by mutableStateOf(Stage.Onboarding)
        private set
    var profile by mutableStateOf<Profile?>(null)
        private set
    var board by mutableStateOf<Board?>(null)
        private set

    /** A pull to refresh in progress (automatic refreshes don't show a spinner). */
    var isPulling by mutableStateOf(false)
        private set

    /** Set when the last sync failed; cleared by the next one that works. */
    var syncError by mutableStateOf<String?>(null)
        private set
    var signingIn by mutableStateOf(false)
        private set
    var health by mutableStateOf(HealthSteps.Status.NotGranted)
        private set
    var screenTimeAccess by mutableStateOf(false)
        private set
    var screenScope by mutableStateOf(ScreenScope.Off)
        private set
    var countedApps by mutableStateOf(emptySet<String>())
        private set

    var onboardingStep by mutableStateOf(OnboardingStep.Welcome)
        private set
    var tab by mutableStateOf(launch.tab ?: AppTab.Today)
    var leaderboardPeriod by mutableStateOf(
        if (prefs.getString("leaderboardPeriod", null) == Period.Today.name) Period.Today else Period.Week,
    )
        private set

    /** A friend code waiting to be confirmed in the add-friend sheet. */
    var invite by mutableStateOf<String?>(null)

    /** Errors from actions the person took, shown in a dialog. */
    var alert by mutableStateOf<String?>(null)

    val isDemo = BuildConfig.DEBUG && launch.demo
    val canSignInWithGoogle = BuildConfig.GOOGLE_SERVER_CLIENT_ID.isNotBlank()

    /** Waiting for the person to come back from the usage-access page in Settings. */
    private var awaitingUsageAccess = false
    private var refreshing = false

    init {
        when {
            isDemo -> {
                profile = SampleData.profile
                board = SampleData.board()
                health = HealthSteps.Status.Granted
                screenTimeAccess = true
                screenScope = ScreenScope.All
                onboardingStep = launch.onboarding ?: OnboardingStep.Welcome
                stage = if (launch.onboarding == null) Stage.Ready else Stage.Onboarding
            }
            BuildConfig.DEBUG && launch.devToken != null -> {
                // A token made with curl against a dev server (`POST /api/auth/dev`).
                SessionStore.token = launch.devToken
                BoardCache.profile = null
                prefs.edit { putBoolean("onboardingDone", true) }
                stage = Stage.Ready
                startSignedIn()
            }
            else -> {
                profile = BoardCache.profile
                board = BoardCache.current()
                val signedIn = SessionStore.token != null && profile != null
                val saved = OnboardingStep.entries.getOrNull(prefs.getInt("onboardingStep", 0)) ?: OnboardingStep.Welcome
                onboardingStep = if (signedIn) maxOf(saved, OnboardingStep.Profile) else OnboardingStep.Welcome
                stage = if (signedIn && prefs.getBoolean("onboardingDone", false)) Stage.Ready else Stage.Onboarding
                if (signedIn) startSignedIn()
            }
        }
        if (!isDemo) viewModelScope.launch { checkPermissions() }
    }

    val me: BoardEntry? get() = board?.me
    val friends: List<BoardEntry> get() = board?.friends ?: emptyList()

    /** Your last 7 days: from the board, or straight from this phone before the first sync. */
    val myDays: List<DayStat>
        get() = board?.me?.days ?: LocalLog.recentDays().map { it.toStat() }

    fun choosePeriod(period: Period) {
        leaderboardPeriod = period
        prefs.edit { putString("leaderboardPeriod", period.name) }
    }

    // Sign in

    fun signInWithGoogle(activity: Activity) {
        if (signingIn) return
        val clientId = BuildConfig.GOOGLE_SERVER_CLIENT_ID
        if (clientId.isBlank()) {
            alert = "Sign in with Google isn't set up in this build."
            return
        }
        viewModelScope.launch {
            signingIn = true
            try {
                val rawNonce = randomNonce()
                val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).setNonce(sha256(rawNonce)).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val credential = CredentialManager.create(activity).getCredential(activity, request).credential
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val google = GoogleIdTokenCredential.createFrom(credential.data)
                    didSignIn(ApiClient(token = null).signInWithGoogle(google.idToken, rawNonce, google.givenName))
                } else {
                    alert = "Google didn't send a sign-in token. Try again."
                }
            } catch (_: GetCredentialCancellationException) {
                // Closed the account picker: nothing to say.
            } catch (_: NoCredentialException) {
                alert = "There's no Google account on this phone yet. Add one in Settings, then try again."
            } catch (error: GetCredentialException) {
                alert = "Sign in with Google didn't finish. ${error.message ?: ""}".trim()
            } catch (error: ApiError) {
                alert = error.message
            } finally {
                signingIn = false
            }
        }
    }

    /** Emails a sign-in code and returns the address as the server will use it. Throws [ApiError]. */
    suspend fun sendEmailCode(email: String): String {
        if (isDemo) {
            delay(600)
            return email.trim().lowercase()
        }
        return ApiClient(token = null).sendEmailCode(email)
    }

    /**
     * Checks the emailed code. The sheet closes before [finishEmailSignIn] moves onboarding on,
     * so it slides away instead of vanishing with the welcome page. Null in demo mode.
     */
    suspend fun verifyEmailCode(email: String, code: String): AuthResponse? {
        if (isDemo) {
            delay(600)
            return null
        }
        return ApiClient(token = null).signInWithEmail(email, code)
    }

    fun finishEmailSignIn(response: AuthResponse?) {
        if (response == null) setStep(OnboardingStep.Profile) else didSignIn(response)
    }

    /** Debug builds against a server with ALLOW_DEV_LOGIN=true. */
    fun developerSignIn() {
        viewModelScope.launch {
            signingIn = true
            try {
                didSignIn(ApiClient(token = null).devSignIn(listOf("Robin", "Sam", "Alex", "Kim", "Jo").random()))
            } catch (error: ApiError) {
                alert = error.message
            } finally {
                signingIn = false
            }
        }
    }

    private fun didSignIn(response: AuthResponse) {
        SessionStore.token = response.token
        save(response.profile)
        // Returning on a new phone: the profile exists already, so go straight to permissions.
        setStep(if (response.isNew) OnboardingStep.Profile else OnboardingStep.Health)
        startSignedIn()
        // The first sync runs on its own; the next step needn't wait for it.
        refresh()
    }

    private fun startSignedIn() {
        Background.schedule(context)
    }

    // Onboarding

    fun advanceOnboarding() {
        val next = OnboardingStep.entries.getOrNull(onboardingStep.ordinal + 1)
        if (next == null) finishOnboarding() else setStep(next)
    }

    fun backOnboarding() {
        if (onboardingStep > OnboardingStep.Profile) setStep(OnboardingStep.entries[onboardingStep.ordinal - 1])
    }

    fun finishOnboarding() {
        prefs.edit { putBoolean("onboardingDone", true) }
        stage = Stage.Ready
        refresh()
    }

    private fun setStep(step: OnboardingStep) {
        onboardingStep = step
        if (!isDemo) prefs.edit { putInt("onboardingStep", step.ordinal) }
    }

    // Permissions

    /** Health Connect and usage access can change in Settings at any time; check on every return. */
    suspend fun checkPermissions() {
        if (isDemo) return
        health = HealthSteps.status(context)
        screenTimeAccess = ScreenTime.hasAccess(context)
        if (!screenTimeAccess && LocalLog.screenScope != ScreenScope.Off) {
            // Access was taken away: from now on days count as par, not as zero minutes.
            LocalLog.screenScope = ScreenScope.Off
        }
        screenScope = LocalLog.screenScope
        countedApps = LocalLog.countedApps
    }

    fun healthPermissions(): Set<String> = HealthSteps.permissionsToRequest(context)

    fun onHealthResult() {
        viewModelScope.launch {
            checkPermissions()
            refreshNow()
        }
    }

    /** Opens the usage-access page; [onResume] picks up the answer. */
    fun requestScreenTime(activity: Activity) {
        if (ScreenTime.hasAccess(context)) {
            enableScreenTime()
            return
        }
        awaitingUsageAccess = true
        runCatching { activity.startActivity(ScreenTime.settingsIntent(context)) }
            .onFailure { alert = "Couldn't open Settings. Turn on usage access for Screen & Steps under Settings › Apps › Special app access." }
    }

    private fun enableScreenTime() {
        if (LocalLog.screenScope == ScreenScope.Off) LocalLog.screenScope = ScreenScope.All
        screenScope = LocalLog.screenScope
        screenTimeAccess = true
        if (stage == Stage.Onboarding && onboardingStep == OnboardingStep.ScreenTime) advanceOnboarding()
        refresh()
    }

    fun setScreenScope(scope: ScreenScope, apps: Set<String>) {
        LocalLog.countedApps = apps
        LocalLog.screenScope = scope
        screenScope = scope
        countedApps = apps
        refresh()
    }

    // Lifecycle

    fun onResume() {
        if (isDemo) return
        viewModelScope.launch {
            checkPermissions()
            if (awaitingUsageAccess) {
                awaitingUsageAccess = false
                if (screenTimeAccess) {
                    enableScreenTime()
                    return@launch
                } else {
                    alert = "Usage access is still off, so screen time can't be counted. You can turn it on later in Settings."
                }
            }
            refreshNow()
        }
    }

    // Sync

    fun refresh() {
        viewModelScope.launch { refreshNow() }
    }

    fun pullToRefresh() {
        viewModelScope.launch {
            isPulling = true
            refreshNow()
            isPulling = false
        }
    }

    /** Reads this phone's numbers, uploads the week and fetches the board. Local readings show at once. */
    suspend fun refreshNow() {
        if (isDemo || SessionStore.token == null || refreshing) return
        refreshing = true
        try {
            if (profile == null) {
                try {
                    save(ApiClient().profile())
                } catch (_: ApiError.SignedOut) {
                    signOutLocally()
                    return
                } catch (_: ApiError) {
                }
            }
            withContext(Dispatchers.Default) { Background.readLocal(context) }
            board?.let { board = it.rolledOver().mergingLocal(LocalLog.recentDays()) }
            val fresh = Sync.run()
            board = fresh.mergingLocal(LocalLog.recentDays())
            syncError = null
            Widgets.update(context)
            val scope = fresh.me?.screenScope
            profile?.let { if (scope != null && it.screenScope != scope) save(it.copy(screenScope = scope)) }
        } catch (_: ApiError.SignedOut) {
            signOutLocally()
        } catch (error: ApiError) {
            syncError = error.message
        } finally {
            refreshing = false
        }
    }

    // Profile

    suspend fun updateProfile(name: String, avatar: String, color: Int) {
        if (isDemo) {
            profile = (profile ?: SampleData.profile).copy(name = name, avatar = avatar, color = color)
            return
        }
        save(ApiClient().updateProfile(name, avatar, color))
        refreshNow()
    }

    fun resetFriendCode() {
        if (isDemo) return
        viewModelScope.launch {
            try {
                save(ApiClient().resetFriendCode())
            } catch (error: ApiError) {
                handle(error)
            }
        }
    }

    private fun save(profile: Profile) {
        this.profile = profile
        BoardCache.profile = profile
    }

    // Friends

    suspend fun lookUp(code: String): CodeOwner {
        if (isDemo) return CodeOwner("new", "Jo", "🐳", 1, isSelf = code == profile?.friendCode, isFriend = false)
        return ApiClient().lookUp(code)
    }

    suspend fun addFriend(code: String) {
        if (isDemo) return
        val response = ApiClient().addFriend(code)
        BoardCache.save(response.board)
        board = response.board.mergingLocal(LocalLog.recentDays())
        Widgets.update(context)
    }

    fun removeFriend(entry: BoardEntry) {
        if (isDemo) {
            board = board?.let { it.copy(entries = it.entries.filter { e -> e.id != entry.id }).reranked() }
            return
        }
        viewModelScope.launch {
            try {
                val fresh = ApiClient().removeFriend(entry.id)
                BoardCache.save(fresh)
                board = fresh.mergingLocal(LocalLog.recentDays())
                Widgets.update(context)
            } catch (error: ApiError) {
                handle(error)
            }
        }
    }

    fun open(link: DeepLink) {
        when (link) {
            DeepLink.Today -> tab = AppTab.Today
            DeepLink.Board -> tab = AppTab.Board
            DeepLink.Friends -> tab = AppTab.Friends
            is DeepLink.Add -> {
                // Signed out, the invite waits until onboarding reaches the friends step.
                invite = link.code
                if (stage == Stage.Ready) tab = AppTab.Friends
            }
        }
    }

    // Account

    fun signOut() {
        viewModelScope.launch {
            if (!isDemo) runCatching { ApiClient().signOut() }
            signOutLocally()
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            try {
                if (!isDemo) ApiClient().deleteAccount()
                LocalLog.reset()
                signOutLocally()
            } catch (error: ApiError) {
                handle(error)
            }
        }
    }

    private suspend fun signOutLocally() {
        SessionStore.token = null
        BoardCache.clear()
        prefs.edit {
            remove("onboardingDone")
            remove("onboardingStep")
        }
        Background.cancel(context)
        Widgets.update(context)
        profile = null
        board = null
        tab = AppTab.Today
        onboardingStep = OnboardingStep.Welcome
        stage = Stage.Onboarding
    }

    private suspend fun handle(error: ApiError) {
        if (error is ApiError.SignedOut) signOutLocally() else alert = error.message
    }

    private companion object {
        fun randomNonce(): String {
            val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
