package dev.odinportal.lumen.home.launch

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import dev.odinportal.lumen.core.settings.UiSettings
import dev.odinportal.lumen.home.theme.LumenTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * System-wide media volume key mapping and the custom accessibility-overlay indicator.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w832dp-h468dp-land-xhdpi")
class CoverVolumeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theAccessibilityServiceRequestsKeyFilteringWhenItConnects() {
        val xml = RuntimeEnvironment.getApplication().resources.getXml(dev.odinportal.lumen.home.R.xml.game_screen_service)
        try {
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG && xml.name == "accessibility-service") {
                    val flags = xml.getAttributeIntValue(
                        "http://schemas.android.com/apk/res/android",
                        "accessibilityFlags",
                        0,
                    )
                    assertTrue(flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS != 0)
                    return
                }
            }
            throw AssertionError("Accessibility-service metadata not found")
        } finally {
            xml.close()
        }
    }

    @Test
    fun volumeKeysAreMappedToMediaActionsAndPowerStillPassesThrough() {
        assertEquals(VolumeKeyAction.RAISE, CoverVolume.actionFor(KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(VolumeKeyAction.LOWER, CoverVolume.actionFor(KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(VolumeKeyAction.TOGGLE_MUTE, CoverVolume.actionFor(KeyEvent.KEYCODE_VOLUME_MUTE))
        assertTrue(CoverVolume.isVolumeKey(KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(CoverVolume.isVolumeKey(KeyEvent.KEYCODE_POWER))
        assertTrue(CoverVolume.passesToSystem(KeyEvent.KEYCODE_POWER))
        for (key in listOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)) {
            assertFalse(KeyEvent.keyCodeToString(key), CoverVolume.passesToSystem(key))
        }
        for (key in listOf(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_APP_SWITCH)) {
            assertFalse(KeyEvent.keyCodeToString(key), CoverVolume.passesToSystem(key))
        }
    }

    @Test
    fun theLevelIsTheShareOfTheStreamsRangeAndNoneWhenMuted() {
        val volume = CoverVolume()
        volume.show(volume = 6, max = 15, muted = false)
        assertEquals(0.4f, volume.level, 1e-4f)
        volume.show(volume = 6, max = 15, muted = true)
        assertEquals(0f, volume.level)
        assertTrue(volume.muted)
        volume.show(volume = 20, max = 15, muted = false)
        assertEquals(1f, volume.level)
    }

    @Test
    fun theIndicatorShowsOnAChangeAndGoesAfterTheLastOne() {
        compose.mainClock.autoAdvance = false
        val volume = CoverVolume()
        compose.setContent {
            LumenTheme(settings = UiSettings(reducedMotion = true), reducedMotion = true) { CoverVolumeIndicator(volume) }
        }
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithTag(COVER_VOLUME_TAG).assertDoesNotExist()

        compose.runOnUiThread { volume.show(7, 15, false) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithTag(COVER_VOLUME_TAG).assertIsDisplayed()
        // a second press keeps it up for the full time again
        compose.mainClock.advanceTimeBy(1_000)
        compose.runOnUiThread { volume.show(8, 15, false) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(COVER_VOLUME_TAG).assertIsDisplayed()
        compose.mainClock.advanceTimeBy(CoverVolume.SHOWN_MS + CoverVolume.FADE_OUT_MS + 200)
        compose.onNodeWithTag(COVER_VOLUME_TAG).assertDoesNotExist()
    }
}
