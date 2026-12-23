package com.roadconquest.app.util

import android.app.Activity
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

internal object ScreenInsets {
    /** Themed screens (unlike the main map) use their background for system-bar contrast. */
    fun enableThemedEdgeToEdge(activity: Activity) {
        val window = activity.window
        WindowCompat.enableEdgeToEdge(window)
        val lightSystemBars = !Appearance.isDark(activity)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightSystemBars
            isAppearanceLightNavigationBars = lightSystemBars
        }
    }

    fun applySystemBarPadding(
        root: View,
        preserveExistingPadding: Boolean = true,
        includeIme: Boolean = false
    ) {
        // Capture the base padding once so repeated inset dispatches never accumulate padding.
        val left = if (preserveExistingPadding) root.paddingLeft else 0
        val top = if (preserveExistingPadding) root.paddingTop else 0
        val right = if (preserveExistingPadding) root.paddingRight else 0
        val bottom = if (preserveExistingPadding) root.paddingBottom else 0
        val types = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
            (if (includeIme) WindowInsetsCompat.Type.ime() else 0)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(types)
            view.setPadding(left + safe.left, top + safe.top, right + safe.right, bottom + safe.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }
}
