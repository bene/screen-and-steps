package dev.bene.screenandsteps.core

import java.net.URI

/**
 * `screenandsteps://today`, `…://board`, `…://friends`, and friend invites, either
 * `screenandsteps://add/K7P2QX` or `https://screenandsteps.bene.dev/add/K7P2QX`.
 */
sealed interface DeepLink {
    data object Today : DeepLink
    data object Board : DeepLink
    data object Friends : DeepLink
    data class Add(val code: String) : DeepLink

    companion object {
        const val SCHEME = "screenandsteps"

        fun url(link: DeepLink): String = when (link) {
            Today -> "$SCHEME://today"
            Board -> "$SCHEME://board"
            Friends -> "$SCHEME://friends"
            is Add -> "$SCHEME://add/${link.code}"
        }

        fun parse(url: String): DeepLink? {
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            val path = (uri.rawPath ?: "").split("/").filter { it.isNotEmpty() }
            val parts = when (uri.scheme) {
                SCHEME -> listOfNotNull(uri.host) + path
                "https", "http" -> path
                else -> return null
            }
            return when (parts.firstOrNull()) {
                "today" -> Today
                "board" -> Board
                "friends" -> Friends
                "add" -> parts.getOrNull(1)?.let(FriendCode::normalize)?.let(::Add)
                else -> null
            }
        }
    }
}

object FriendCode {
    /** No 0/O or 1/I, same as the server. */
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val LENGTH = 6

    /** "k7p-2qx", "K7P 2QX" or an invite link → "K7P2QX". Null if it can't be a code. */
    fun normalize(input: String): String? {
        val text = input.substringAfter("/add/", input)
        val code = text.uppercase().filter { !it.isWhitespace() && it != '-' }
        return if (code.length == LENGTH && code.all { it in ALPHABET }) code else null
    }

    /** Keeps only characters a code can have, up to 6, while typing. */
    fun sanitize(input: String): String =
        normalize(input) ?: input.uppercase().filter { it in ALPHABET }.take(LENGTH)
}
