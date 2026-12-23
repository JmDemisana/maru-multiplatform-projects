package io.maru.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SquareHomeImporterTest {

    @Test
    fun parsesStartGridFoldersAndWidgetStacks() {
        val initialJson = """
            [
              {"I":"_initial_12","T":0,"Lp":{"3":{"O":0,"X":0,"HW":true,"HH":true}},"t":"{\"T\":0,\"c\":\"io.maru.nanamibrowser\/.MainActivity\"}"},
              {"I":"197edf6bd37","T":0,"Lp":{"3":{"O":1,"X":0,"HP":true,"HW":true,"HH":true}},"t":"{\"T\":0,\"c\":\"com.otraku.app\/.MainActivity\"}"},
              {"I":"197edf6bd3a","T":12,"Lp":{"3":{"O":2,"X":1,"W":2,"H":2}},"t":[
                {"I":"w1","T":1,"Lp":{"3":{"O":2,"X":1,"W":2,"H":2}},"p":"com.sec.android.daemonapp\/.appwidget.WeatherAppWidget"},
                {"I":"w2","T":1,"Lp":{"3":{"O":2,"X":1,"W":2,"H":2}},"p":"com.android.settings.intelligence\/.ListTypeBatteryWidget"},
                null
              ]},
              {"I":"_initial_8","T":0,"Lp":{"3":{"O":3,"X":0}},"t":"{\"T\":0,\"c\":\"app.revanced.android.photos\/.HomeActivity\"}"},
              {"I":"197edf6bd31","T":7,"Lp":{"3":{"O":4,"X":2}},"id":"grp_social","l":"Social","i":"r:com.pashapuma.pix.material.dark:drawable\/facebook_dym"}
            ]
        """.trimIndent()

        val socialJson = """
            [
              {"I":"s1","T":0,"Lp":{"3":{"O":0,"X":0}},"t":"{\"T\":0,\"c\":\"com.facebook.katana\/.LoginActivity\"}"},
              {"I":"s2","T":0,"Lp":{"3":{"O":1,"X":1,"W":2}},"t":"{\"T\":0,\"c\":\"com.facebook.orca\/.StartScreenActivity\"}"}
            ]
        """.trimIndent()

        val mediaFolder = """{"l":"Media","i":["com.apple.android.music\/.SplashActivity"]}"""
        val prefs = """{"hideStatus":true,"tileSpacing":100}"""

        val result = SquareHomeImporter.parseEntries(
            mapOf(
                "layout/_initial" to initialJson.toByteArray(),
                "layout/grp_social" to socialJson.toByteArray(),
                "folders/f1" to mediaFolder.toByteArray(),
                "prefs" to prefs.toByteArray()
            )
        )

        assertEquals(5, result.importedTileCount)
        assertEquals(1, result.importedFolderCount)
        assertEquals(2, result.widgetProvidersFound.size)
        assertEquals("com.pashapuma.pix.material.dark", result.config.theme.iconPackPackage)
        assertTrue(result.config.theme.hideStatusBar)

        val browser = result.config.startTiles.first { it.id == "_initial_12" }
        assertEquals(0, browser.col)
        assertEquals(0, browser.row)
        assertEquals(1, browser.colSpan)
        assertEquals(1, browser.rowSpan)

        val otraku = result.config.startTiles.first { it.id == "197edf6bd37" }
        assertEquals(1, otraku.col)
        assertEquals(0, otraku.row)

        val stack = result.config.startTiles.first { it.id == "197edf6bd3a" }
        assertEquals(TileKind.STACK, stack.kind)
        assertEquals(2, stack.col)
        assertEquals(4, stack.colSpan)
        assertEquals(4, stack.rowSpan)
        assertEquals(2, stack.stackItems.size)

        val social = result.config.startTiles.first { it.id == "197edf6bd31" }
        assertEquals(TileKind.FOLDER, social.kind)
        assertEquals("Social", social.label)
        assertEquals(2, social.folderChildren.size)
    }
}
