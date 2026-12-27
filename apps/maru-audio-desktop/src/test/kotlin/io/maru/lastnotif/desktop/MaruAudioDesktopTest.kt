package io.maru.lastnotif.desktop

import io.maru.lastnotif.LastNotifFormat
import io.maru.lastnotif.MaruAudioVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MaruAudioDesktopTest {

    @Test
    fun desktopAppFilterMatchesExpectedPlayers() {
        val selected = setOf("Apple Music", "Cider", "Spotify")
        assertTrue(DesktopMediaApps.matchesFilter("Cider", selected))
        assertTrue(DesktopMediaApps.matchesFilter("Apple Music", selected))
        assertFalse(DesktopMediaApps.matchesFilter("Google Chrome", selected))
        assertTrue(DesktopMediaApps.matchesFilter("Google Chrome", emptySet()))
    }

    @Test
    fun desktopBuildInfoUsesUnifiedOption1Versioning() {
        assertTrue(MaruAudioDesktopBuildInfo.VERSION_CODE >= 3000L)
        assertTrue(MaruAudioVersion.isNewerRelease("3-rotator.01", 3000L, "3", 3000L, targetRotatorChannel = true))
        assertTrue(MaruAudioVersion.isNewerRelease("3", 3000L, "3-rotator.01", 3000L, targetRotatorChannel = false))
    }

    @Test
    fun sharedFormatterWorksOnDesktopJvm() {
        assertEquals(
            "kz (livetune) - Tell Your World",
            LastNotifFormat.applyFormat("{artist} - {song_name}", "Tell Your World", "kz (livetune)", "EP", "Cider 4")
        )
    }
}
