package dev.odinportal.lumen.home.ui

import android.Manifest
import android.app.Application
import android.app.WallpaperManager
import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import dev.odinportal.lumen.home.AndroidSystemActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class LiveWallpaperTest {
    @Test
    fun wallpaperServiceIsDeclaredWithBindWallpaperPermission() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val component = ComponentName(app, LumenBackdropWallpaperService::class.java)
        val info = app.packageManager.getServiceInfo(component, 0)
        assertEquals(Manifest.permission.BIND_WALLPAPER, info.permission)
        assertTrue(info.exported)
    }

    @Test
    fun openLiveWallpaperPickerTargetsLumenBackdropService() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val actions = AndroidSystemActions(app)
        assertTrue(actions.openLiveWallpaperPicker())

        val started = shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER, started.action)
        val target = started.getParcelableExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName::class.java)
        assertEquals(ComponentName(app, LumenBackdropWallpaperService::class.java), target)
    }
}
