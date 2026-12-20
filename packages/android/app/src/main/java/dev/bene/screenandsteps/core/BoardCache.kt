package dev.bene.screenandsteps.core

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.io.File

/** The last leaderboard and profile, saved for the widgets and for starting offline. */
object BoardCache {
    private lateinit var file: File
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        file = File(context.filesDir, "board.json")
        prefs = context.getSharedPreferences("cache", Context.MODE_PRIVATE)
    }

    fun load(): Board? = runCatching { AppJson.decodeFromString(Board.serializer(), file.readText()) }.getOrNull()

    fun save(board: Board) {
        val temp = File(file.parentFile, "board.json.tmp")
        temp.writeText(AppJson.encodeToString(Board.serializer(), board))
        temp.renameTo(file)
    }

    /** The board as the app and widgets should show it right now. */
    fun current(): Board? = load()?.rolledOver()?.mergingLocal(LocalLog.recentDays())

    var profile: Profile?
        get() = prefs.getString("profile", null)?.let { runCatching { AppJson.decodeFromString(Profile.serializer(), it) }.getOrNull() }
        set(value) = prefs.edit {
            if (value == null) remove("profile") else putString("profile", AppJson.encodeToString(Profile.serializer(), value))
        }

    fun clear() {
        file.delete()
        prefs.edit { clear() }
    }
}

/** The one sync routine the app, the widgets and the background worker all use. */
object Sync {
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    }

    val lastUpload: Long get() = prefs.getLong("lastUpload", 0)

    /** Uploads the last week from the local log, caches the board that comes back, and returns it. */
    suspend fun run(timeoutSeconds: Long = 20): Board {
        val token = SessionStore.token ?: throw ApiError.SignedOut()
        val board = ApiClient(token = token, timeoutSeconds = timeoutSeconds)
            .upload(LocalLog.recentDays(), LocalLog.screenScope)
        BoardCache.save(board)
        prefs.edit { putLong("lastUpload", System.currentTimeMillis()) }
        return board
    }

    /** For background work: sync unless it happened within [minimumIntervalMs], and never throw. */
    suspend fun runQuietly(minimumIntervalMs: Long, timeoutSeconds: Long): Board? {
        if (System.currentTimeMillis() - lastUpload < minimumIntervalMs) return null
        return runCatching { run(timeoutSeconds) }.getOrNull()
    }
}
