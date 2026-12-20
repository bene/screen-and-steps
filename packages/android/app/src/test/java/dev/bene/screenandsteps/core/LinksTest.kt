package dev.bene.screenandsteps.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinksTest {
    @Test
    fun friendCodesAreReadForgivingly() {
        assertEquals("K7P2QX", FriendCode.normalize("k7p-2qx"))
        assertEquals("K7P2QX", FriendCode.normalize(" K7P 2QX "))
        assertEquals("K7P2QX", FriendCode.normalize("https://screenandsteps.bene.dev/add/K7P2QX"))
        assertEquals("K7P2QX", FriendCode.normalize("screenandsteps://add/k7p2qx"))
        assertNull("0 is not in the alphabet", FriendCode.normalize("K7P2Q0"))
        assertNull(FriendCode.normalize("K7P2"))
    }

    @Test
    fun typingKeepsOnlyWhatACodeCanHold() {
        assertEquals("K7P", FriendCode.sanitize("k7p-"))
        assertEquals("K7P2QX", FriendCode.sanitize("k7p2qxyz"))
        assertEquals("K7P2Q", FriendCode.sanitize("K7P2Q0"))
        assertEquals("K7P2QX", FriendCode.sanitize("Add me: https://screenandsteps.bene.dev/add/K7P2QX"))
    }

    @Test
    fun deepLinks() {
        assertEquals(DeepLink.Today, DeepLink.parse("screenandsteps://today"))
        assertEquals(DeepLink.Board, DeepLink.parse("screenandsteps://board"))
        assertEquals(DeepLink.Friends, DeepLink.parse("screenandsteps://friends"))
        assertEquals(DeepLink.Add("K7P2QX"), DeepLink.parse("screenandsteps://add/k7p-2qx"))
        assertEquals(DeepLink.Add("K7P2QX"), DeepLink.parse("https://screenandsteps.bene.dev/add/K7P2QX"))
        assertNull(DeepLink.parse("https://screenandsteps.bene.dev/add/nope"))
        assertNull(DeepLink.parse("mailto:someone"))
        for (link in listOf(DeepLink.Today, DeepLink.Board, DeepLink.Friends, DeepLink.Add("K7P2QX"))) {
            assertEquals(link, DeepLink.parse(DeepLink.url(link)))
        }
    }
}
