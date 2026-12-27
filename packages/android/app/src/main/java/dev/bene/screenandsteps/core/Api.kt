package dev.bene.screenandsteps.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import dev.bene.screenandsteps.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.serializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.ZoneId
import java.util.concurrent.TimeUnit

sealed class ApiError(message: String) : Exception(message) {
    /** The session ended (401). The app signs out. */
    class SignedOut : ApiError("Your session has ended. Sign in again.")

    /** The server said no, with a message written for people. */
    class Server(val status: Int, message: String, val code: String?) : ApiError(message)

    class Offline : ApiError("Can't reach the server. Check your connection and try again.")

    class InvalidResponse : ApiError("The server sent something unexpected. Try again in a moment.")
}

/** Talks to the server at screenandsteps.bene.dev. */
class ApiClient(
    private val token: String? = SessionStore.token,
    private val baseUrl: String = Api.baseUrl,
    private val timeoutSeconds: Long = 20,
) {
    private val timezone get() = ZoneId.systemDefault().id

    // Endpoints

    suspend fun signInWithGoogle(idToken: String, nonce: String, name: String?): AuthResponse =
        send("POST", "api/auth/google", buildJsonObject {
            put("idToken", idToken)
            put("nonce", nonce)
            if (name != null) put("name", name)
            put("timezone", timezone)
        })

    /** Emails a sign-in code. Answers with the address as the server spells it. */
    suspend fun sendEmailCode(email: String): String =
        send<EmailCodeResponse>("POST", "api/auth/email/start", buildJsonObject { put("email", email) }).email

    suspend fun signInWithEmail(email: String, code: String): AuthResponse =
        send("POST", "api/auth/email/verify", buildJsonObject {
            put("email", email)
            put("code", code)
            put("timezone", timezone)
        })

    suspend fun devSignIn(name: String): AuthResponse =
        send("POST", "api/auth/dev", buildJsonObject {
            put("name", name)
            put("timezone", timezone)
        })

    suspend fun signOut() {
        perform("POST", "api/auth/logout", null)
    }

    suspend fun profile(): Profile = send<ProfileResponse>("GET", "api/me").profile

    suspend fun updateProfile(name: String? = null, avatar: String? = null, color: Int? = null): Profile =
        send<ProfileResponse>("PATCH", "api/me", buildJsonObject {
            if (name != null) put("name", name)
            if (avatar != null) put("avatar", avatar)
            if (color != null) put("color", color)
        }).profile

    suspend fun resetFriendCode(): Profile = send<ProfileResponse>("POST", "api/me/code").profile

    suspend fun deleteAccount() {
        perform("DELETE", "api/me", null)
    }

    suspend fun board(): Board = send("GET", "api/board")

    /** Uploads recent days; answers with the fresh board. */
    suspend fun upload(days: List<DayRecord>, scope: ScreenScope): Board =
        send("PUT", "api/days", AppJson.encodeToJsonElement(DaysUpload.serializer(), DaysUpload(timezone, scope, days)) as JsonObject)

    suspend fun lookUp(code: String): CodeOwner =
        send("GET", "api/friends/lookup?code=" + java.net.URLEncoder.encode(code, "UTF-8"))

    suspend fun addFriend(code: String): AddFriendResponse =
        send("POST", "api/friends", buildJsonObject { put("code", code) })

    suspend fun removeFriend(id: String): Board =
        send("DELETE", "api/friends/" + java.net.URLEncoder.encode(id, "UTF-8"))

    // Transport

    private suspend inline fun <reified T> send(method: String, path: String, body: JsonObject? = null): T =
        decode(serializer(), perform(method, path, body))

    private fun <T> decode(serializer: KSerializer<T>, text: String): T =
        try {
            AppJson.decodeFromString(serializer, text)
        } catch (_: Exception) {
            throw ApiError.InvalidResponse()
        }

    private suspend fun perform(method: String, path: String, body: JsonObject?): String = withContext(Dispatchers.IO) {
        val client = Api.http.newBuilder().callTimeout(timeoutSeconds, TimeUnit.SECONDS).build()
        val requestBody = body?.toString()?.toRequestBody("application/json".toMediaType())
            ?: if (method == "POST" || method == "PUT" || method == "PATCH") ByteArray(0).toRequestBody() else null
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/" + path)
            .method(method, requestBody)
            .header("Accept", "application/json")
            .apply { if (token != null) header("Authorization", "Bearer $token") }
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            Log.w("Api", "$method $path failed", e)
            throw ApiError.Offline()
        }
        response.use {
            val text = it.body.string()
            when {
                it.isSuccessful -> text
                it.code == 401 -> throw ApiError.SignedOut()
                else -> {
                    val error = runCatching { AppJson.decodeFromString(ServerError.serializer(), text) }.getOrNull()
                    throw ApiError.Server(
                        it.code,
                        error?.message ?: "Something went wrong on the server (${it.code}).",
                        error?.data?.code,
                    )
                }
            }
        }
    }

    /** The server's error body: `{ "message": "…", "data": { "code": "…" } }`. */
    @Serializable
    private data class ServerError(val message: String? = null, val data: Details? = null) {
        @Serializable
        data class Details(val code: String? = null)
    }
}

object Api {
    const val PRODUCTION_URL = BuildConfig.API_BASE_URL
    private const val OVERRIDE = "apiBaseURL"

    private lateinit var prefs: SharedPreferences
    internal val http = OkHttpClient()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("debug", Context.MODE_PRIVATE)
    }

    /** The production server, unless a debug build was started with `--es apiBaseURL http://…`. */
    val baseUrl: String
        get() = if (BuildConfig.DEBUG) prefs.getString(OVERRIDE, null) ?: PRODUCTION_URL else PRODUCTION_URL

    fun overrideBaseUrl(url: String?) {
        if (!BuildConfig.DEBUG) return
        prefs.edit { if (url.isNullOrBlank()) remove(OVERRIDE) else putString(OVERRIDE, url) }
    }

    /** The privacy policy, which Google Play wants linked in the app too. */
    val privacyUrl: String get() = baseUrl.trimEnd('/') + "/privacy"

    fun inviteUrl(code: String): String = baseUrl.trimEnd('/') + "/add/" + code

    val signedIn: ApiClient? get() = SessionStore.token?.let { ApiClient(token = it) }
}
