package dev.odinportal.lumen.core.metadata

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class UserArtFilesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val longShortcutId =
        "shortcut:dev.lemon.lemon_emulator:pin_content://com.android.externalstorage.documents/tree/6549-E5EC%3AROMs%2FSwitch/document/6549-E5EC%3AROMs%2FSwitch%2FDRAGON%20QUEST%20VII%20Reimagined%20%5B0100A9D01C446000%5D.nsp"

    @Test
    fun shortGameIdKeepsUrlEncodedFolderName() {
        val name = artDirName("android:com.example.game")
        assertEquals("android%3Acom.example.game", name)
    }

    @Test
    fun longShortcutGameIdUsesShortDeterministicHashUnderNameMax() {
        val name = artDirName(longShortcutId)
        assertTrue("expected hashed prefix, got $name", name.startsWith("h_"))
        assertTrue("must stay well under 255-byte NAME_MAX, was ${name.length}", name.toByteArray().size < 100)
        assertEquals(name, artDirName(longShortcutId))
    }

    @Test
    fun userArtFilesCanWriteScanAndClearLongGameId() {
        val files = UserArtFiles(temp.newFolder("user_art"))
        val dir = files.ensureDir(longShortcutId)
        assertTrue(dir.isDirectory)

        val logo = files.file(longShortcutId, ArtKind.LOGO)
        logo.writeBytes(byteArrayOf(1, 2, 3, 4))

        val uris = files.uris(longShortcutId)
        assertTrue(ArtKind.LOGO in uris)

        val scanned = files.scan()
        assertEquals(mapOf(longShortcutId to setOf(ArtKind.LOGO)), scanned)

        files.clear(longShortcutId, ArtKind.LOGO)
        assertFalse(dir.exists())
        assertTrue(files.scan().isEmpty())
    }
}
