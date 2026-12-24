package dev.yuyuyuyuyu.djmini.spec.settings

import android.Manifest
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

class DeviceWallpaperColors {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settingBeforeTheTest = readSetting()
    private val primaryColorBeforeTheTest = primaryColor()

    fun changeTo(wallpaper: Wallpaper) {
        val setting =
            JSONObject()
                .put("android.theme.customization.system_palette", wallpaper.mainColor)
                .put("android.theme.customization.accent_color", wallpaper.mainColor)
                .put("android.theme.customization.color_source", "preset")
                .put("android.theme.customization.theme_style", "TONAL_SPOT")
                .toString()
        if (setting == readSetting()) return
        val previousPrimaryColor = primaryColor()
        writeSetting(setting)
        waitUntilPrimaryColor { it != previousPrimaryColor }
    }

    fun restore() {
        writeSetting(settingBeforeTheTest)
        waitUntilPrimaryColor { it == primaryColorBeforeTheTest }
    }

    fun current(): Set<Int> {
        val colorResources =
            if (context.resources.configuration.isNightModeActive) {
                listOf(
                    android.R.color.system_background_dark,
                    android.R.color.system_surface_container_dark,
                    android.R.color.system_primary_dark,
                )
            } else {
                listOf(
                    android.R.color.system_background_light,
                    android.R.color.system_surface_container_light,
                    android.R.color.system_primary_light,
                )
            }
        return colorResources.map(context::getColor).toSet()
    }

    private fun primaryColor(): Int = context.getColor(android.R.color.system_primary_light)

    private fun waitUntilPrimaryColor(isReady: (Int) -> Boolean) {
        val deadline = TimeSource.Monotonic.markNow() + 1.minutes
        while (!isReady(primaryColor())) {
            check(!deadline.hasPassedNow()) { "Android did not change the wallpaper colors in 1 minute" }
            Thread.sleep(100.milliseconds.inWholeMilliseconds)
        }
    }

    private fun readSetting(): String? =
        withPermissionToChangeSettings { Settings.Secure.getString(context.contentResolver, WALLPAPER_COLORS_SETTING) }

    private fun writeSetting(value: String?) {
        withPermissionToChangeSettings { Settings.Secure.putString(context.contentResolver, WALLPAPER_COLORS_SETTING, value) }
    }

    private fun <T> withPermissionToChangeSettings(block: () -> T): T {
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        uiAutomation.adoptShellPermissionIdentity(Manifest.permission.WRITE_SECURE_SETTINGS)
        return try {
            block()
        } finally {
            uiAutomation.dropShellPermissionIdentity()
        }
    }

    enum class Wallpaper(
        val mainColor: String,
    ) {
        Red(mainColor = "FFB3261E"),
        Green(mainColor = "FF1B6E2A"),
    }

    private companion object {
        const val WALLPAPER_COLORS_SETTING = "theme_customization_overlay_packages"
    }
}
