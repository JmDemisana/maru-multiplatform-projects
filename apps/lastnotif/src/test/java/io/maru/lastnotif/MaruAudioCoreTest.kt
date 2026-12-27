package io.maru.lastnotif

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MaruAudioCoreTest {

    @Test
    fun option1VersioningSupportsBidirectionalReleaseAndRotator() {
        assertTrue(MaruAudioVersion.compareSemver("3-rotator.01", "3") > 0)
        assertTrue(MaruAudioVersion.compareSemver("3-rotator.02", "3-rotator.01") > 0)
        assertTrue(MaruAudioVersion.compareSemver("4", "3-rotator.09") > 0)

        // Stable 3 -> Rotator 3-01 (same versionCode 3000)
        assertTrue(MaruAudioVersion.isNewerRelease("3-rotator.01", 3000L, "3", 3000L, targetRotatorChannel = true))
        // Rotator 3-02 -> Rotator 3-01 blocked (prevent downgrade)
        assertFalse(MaruAudioVersion.isNewerRelease("3-rotator.01", 3000L, "3-rotator.02", 3000L, targetRotatorChannel = true))
        // Rotator 3-02 -> Stable 3 allowed (same versionCode rollback to stable)
        assertTrue(MaruAudioVersion.isNewerRelease("3", 3000L, "3-rotator.02", 3000L, targetRotatorChannel = false))
        // Stable 3 -> Stable 3 not newer
        assertFalse(MaruAudioVersion.isNewerRelease("3", 3000L, "3", 3000L, targetRotatorChannel = false))
        // Release 4 upgrades both channels
        assertTrue(MaruAudioVersion.isNewerRelease("4", 4000L, "3-rotator.05", 3000L, targetRotatorChannel = false))
        assertTrue(MaruAudioVersion.isNewerRelease("4", 4000L, "3", 3000L, targetRotatorChannel = false))
    }

    @Test
    fun displayVersionFormatsReleaseAndRotatorCleanly() {
        assertEquals("Release 3", MaruAudioVersion.displayVersion("3"))
        assertEquals("Rotator 3-01", MaruAudioVersion.displayVersion("3-rotator.01"))
        assertEquals("Rotator 3-12", MaruAudioVersion.displayVersion("3-rotator.12"))
    }

    @Test
    fun formatPlaceholdersReplaceCaseInsensitively() {
        val result = LastNotifFormat.applyFormat(
            fmt = "{ARTIST} - {song_name} ({Source})",
            title = "Tell Your World",
            artist = "kz (livetune)",
            album = "Tell Your World EP",
            pollingMethod = "Cider 4"
        )
        assertEquals("kz (livetune) - Tell Your World (Cider 4)", result)
    }

    @Test
    fun canonicalArtistAliasesResolveProperly() {
        assertEquals("GUMI", ArtistCanonicalResolver.resolveCanonicalName("megpoid"))
        assertEquals("Pastel*Palettes", ArtistCanonicalResolver.resolveCanonicalName("pasupare"))
        assertEquals("Hatsune Miku", ArtistCanonicalResolver.resolveCanonicalName("初音ミク"))
    }

    @Test
    fun lastFmSignatureIsDeterministicMd5() {
        val sig = LastFmScrobbler.generateSignature(
            mapOf(
                "api_key" to LastFmScrobbler.API_KEY,
                "method" to "auth.getSession",
                "token" to "abc123",
                "format" to "json"
            )
        )
        assertEquals(32, sig.length)
        assertTrue(sig.all { it in '0'..'9' || it in 'a'..'f' })
    }
}
