package dev.yuyuyuyuyu.djmini.spec.settings

import android.view.Window
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.yuyuyuyuyu.djmini.MainActivity

fun ActivityScenario<MainActivity>.colorsOnScreen(): Set<Int> {
    lateinit var window: Window
    onActivity { window = it.window }
    val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot(window) ?: return emptySet()
    val pixels = IntArray(screenshot.width * screenshot.height)
    screenshot.getPixels(pixels, 0, screenshot.width, 0, 0, screenshot.width, screenshot.height)
    return pixels.toHashSet()
}
