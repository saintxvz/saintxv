package com.walletz.app.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches the launcher app icon between Light Mode (.MainActivityLight) and
 * WWDC25 Dark Mode (.MainActivityDark) silently in the background.
 *
 * Deferred pattern: [queueThemeIcon] only records the desired icon while the user
 * is actively using the app (zero force-close, zero kick-out, zero notification).
 * [applyPendingIfNeeded] is invoked in Activity.onStop() once the user backgrounds
 * the app, enabling the new alias BEFORE disabling the old one so Android never
 * momentarily sees zero launcher entries.
 */
object AppIconManager {

    private const val ALIAS_LIGHT = "com.walletz.app.MainActivityLight"
    private const val ALIAS_DARK = "com.walletz.app.MainActivityDark"

    @Volatile
    private var desiredDarkIcon: Boolean? = null

    fun queueThemeIcon(isDark: Boolean) {
        desiredDarkIcon = isDark
    }

    fun applyPendingIfNeeded(context: Context) {
        val targetDark = desiredDarkIcon ?: return
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName

        val lightComponent = ComponentName(pkg, ALIAS_LIGHT)
        val darkComponent = ComponentName(pkg, ALIAS_DARK)

        val darkState = pm.getComponentEnabledSetting(darkComponent)
        val lightState = pm.getComponentEnabledSetting(lightComponent)

        val isCurrentlyDark = darkState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED &&
            lightState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val isCurrentlyLight = (lightState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            lightState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) &&
            (darkState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                darkState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

        if (targetDark && isCurrentlyDark) return
        if (!targetDark && isCurrentlyLight) return

        val enableComponent = if (targetDark) darkComponent else lightComponent
        val disableComponent = if (targetDark) lightComponent else darkComponent

        runCatching {
            // Enable the target launcher alias first, then disable the previous one.
            pm.setComponentEnabledSetting(
                enableComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            pm.setComponentEnabledSetting(
                disableComponent,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
