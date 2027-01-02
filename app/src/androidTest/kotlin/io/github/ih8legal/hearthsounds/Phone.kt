package io.github.ih8legal.hearthsounds

import android.app.UiAutomation
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import java.io.File

/** Things a test does to the phone itself. */
object Phone {
    /** CI collects this folder and prints the pictures into its log. */
    private const val SHOTS = "/sdcard/Download/shots"

    /** How often it is turned at most, and how many milliseconds the app has for that. */
    private const val TURNS = 4
    private const val TURNED_MS = 5_000L

    /** How often it is asked for what is on its screen. */
    private const val ASKED = 20

    fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    /** Adds a line to a report that CI prints into its log too. */
    fun report(line: String) {
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.externalCacheDir, "report.txt")
        file.appendText(line + "\n")
        shell("mkdir -p $SHOTS")
        shell("cp ${file.path} $SHOTS/report.txt")
    }

    fun turn(rotation: Int) {
        InstrumentationRegistry.getInstrumentation().uiAutomation.setRotation(rotation)
    }

    /**
     * Lays the phone on its side while the app is open. Sometimes the app starts again for that, but never goes on, and then
     * nothing is painted any longer. This happens with any version of it, so the phone is turned once more then.
     */
    fun layOnItsSide() {
        repeat(TURNS) {
            turn(UiAutomation.ROTATION_FREEZE_90)
            val end = SystemClock.uptimeMillis() + TURNED_MS
            var good = 0
            while (SystemClock.uptimeMillis() < end) {
                Thread.sleep(300)
                good = if (isOnItsSide()) good + 1 else 0
                if (good == 3) return // It stays like that.
            }
            turn(UiAutomation.ROTATION_FREEZE_0)
            Thread.sleep(TURNED_MS / 2)
        }
        error("The app doesn't go on after the phone was turned")
    }

    private fun isOnItsSide(): Boolean {
        var found = false
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            found =
                ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).any {
                    it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                }
        }
        return found
    }

    /** What is on the screen. A phone that is busy sometimes doesn't say, so it is asked again. */
    fun picture(): Bitmap {
        val phone = InstrumentationRegistry.getInstrumentation().uiAutomation
        repeat(ASKED) {
            phone.takeScreenshot()?.let { return it.copy(Bitmap.Config.ARGB_8888, false) }
            Thread.sleep(200)
        }
        error("The phone doesn't say what is on its screen")
    }

    /** Puts a picture next to the screenshots. */
    fun save(
        picture: Bitmap,
        name: String,
    ) {
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.externalCacheDir, "$name.png")
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shell("mkdir -p $SHOTS")
        shell("cp ${file.path} $SHOTS/$name.png")
    }

    fun screenshot(name: String) {
        shell("mkdir -p $SHOTS")
        shell("screencap -p $SHOTS/$name.png")
    }
}
