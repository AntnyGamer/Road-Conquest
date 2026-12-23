package com.roadconquest.app

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.roadconquest.app.util.Prefs
import com.roadconquest.app.util.UiTheme
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class SettingsNavigationDeviceTest {
    @get:org.junit.Rule val permissions: androidx.test.rule.GrantPermissionRule =
        androidx.test.rule.GrantPermissionRule.grant(*buildList {
            add(android.Manifest.permission.ACCESS_FINE_LOCATION)
            add(android.Manifest.permission.ACCESS_COARSE_LOCATION)
            if (android.os.Build.VERSION.SDK_INT >= 33) add(android.Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray())

    @Test fun settingsCategoriesSearchAndAppearanceRemainUsableOnDevice() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val previous = Prefs.uiTheme(context)
        Prefs.setManualOnly(context, true)
        try {
            for (theme in listOf(UiTheme.LIGHT, UiTheme.DARK)) {
                Prefs.setUiTheme(context, theme)
                ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                    scenario.onActivity {
                        assertEquals(7, it.findViewById<LinearLayout>(R.id.settingsCategories).childCount)
                        assertFalse(it.findViewById<EditText>(R.id.settingsSearch).hasFocus())
                    }
                    capture(scenario, "settings-${theme.name.lowercase()}")
                    scenario.onActivity {
                        it.findViewById<LinearLayout>(R.id.settingsCategories).getChildAt(4).performClick()
                        assertEquals(View.VISIBLE, it.findViewById<View>(R.id.backupSettingsCard).visibility)
                    }
                    capture(scenario, "backups-${theme.name.lowercase()}")
                    scenario.onActivity {
                        it.findViewById<View>(R.id.backNavButton).performClick()
                        assertEquals(View.VISIBLE, it.findViewById<View>(R.id.settingsCategories).visibility)
                        it.findViewById<EditText>(R.id.settingsSearch).setText("dark")
                        assertEquals(View.VISIBLE, it.findViewById<View>(R.id.mapSettingsCard).visibility)
                    }
                    capture(scenario, "search-${theme.name.lowercase()}")
                }
            }
        } finally { Prefs.setUiTheme(context, previous) }
    }

    private fun capture(scenario: ActivityScenario<SettingsActivity>, name: String) {
        val directory = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        val copied = CountDownLatch(1)
        var result = PixelCopy.ERROR_UNKNOWN
        var screenshot: Bitmap? = null
        // Wait for this screen's newly committed frame, then copy the actual app window.
        // An idle UI thread alone can still capture the launcher or a splash screen.
        scenario.onActivity { activity ->
            val decor = activity.window.decorView
            decor.viewTreeObserver.registerFrameCommitCallback {
                decor.post {
                    val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                    PixelCopy.request(activity.window, bitmap, { status ->
                        result = status
                        if (status == PixelCopy.SUCCESS) screenshot = bitmap else bitmap.recycle()
                        copied.countDown()
                    }, Handler(Looper.getMainLooper()))
                }
            }
            decor.postInvalidateOnAnimation()
        }
        assertTrue("Settings window must produce a frame for $name", copied.await(10, TimeUnit.SECONDS))
        assertEquals("Capture the committed settings frame", PixelCopy.SUCCESS, result)
        val bitmap = checkNotNull(screenshot)
        try {
            val output = File(directory, "$name.png")
            output.parentFile?.mkdirs()
            output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally { bitmap.recycle() }
    }
}
