package com.resonance.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Fake storage only: no Keystore, no WebView, no network. Cookie strings are synthetic placeholders.
class YouTubeMusicSessionTest {
    private class FakeStore(var value: String? = null) : SessionStore {
        override fun read() = value
        override fun write(cookie: String) { value = cookie }
        override fun clear() { value = null }
    }

    @Test fun detectsSessionByCookieNameOnly() {
        assertTrue(hasYtmSession("PREF=a; SAPISID=placeholder"))
        assertTrue(hasYtmSession("__Secure-3PAPISID=placeholder"))
        assertFalse(hasYtmSession("PREF=SAPISID=x; HSID=y"))
        assertFalse(hasYtmSession(null))
    }

    @Test fun signInKeepsOnlySignedInSessions() {
        val store = FakeStore()
        val session = YouTubeMusicSession(store)
        assertFalse(session.signIn("PREF=a"))
        assertNull(store.value)
        assertFalse(session.signedIn.value)
        assertTrue(session.signIn("SAPISID=placeholder"))
        assertEquals("SAPISID=placeholder", store.value)
        assertEquals("SAPISID=placeholder", session.cookie())
        assertTrue(session.signedIn.value)
    }

    @Test fun restoresStoredSessionAndSignOutClearsStoreAndWebCookies() {
        var webCleared = false
        val store = FakeStore("SAPISID=placeholder")
        val session = YouTubeMusicSession(store) { webCleared = true }
        assertTrue(session.signedIn.value)
        session.signOut()
        assertNull(store.value)
        assertNull(session.cookie())
        assertFalse(session.signedIn.value)
        assertTrue(webCleared)
    }

    @Test fun unreadableStoreStaysAnonymous() {
        val store = object : SessionStore {
            override fun read(): String = error("corrupt")
            override fun write(cookie: String) {}
            override fun clear() {}
        }
        assertNull(YouTubeMusicSession(store).cookie())
    }

    @Test fun sapisidHashFormat() {
        assertNull(sapisidHash("PREF=a", "https://www.youtube.com", 1))
        val hash = sapisidHash("SAPISID=placeholder", "https://www.youtube.com", 1700000000)!!
        assertTrue(hash.matches(Regex("SAPISIDHASH 1700000000_[0-9a-f]{40}")))
    }

    @Test fun loginFlagFollowsDebugAndPilot() {
        assertEquals(BuildConfig.DEBUG && BuildConfig.YTM_PILOT, youTubeMusicLogin)
    }
}
