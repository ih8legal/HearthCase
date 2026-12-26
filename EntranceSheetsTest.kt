package io.github.ih8legal.hearthsounds

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.media.ImageReader
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.entrances.EntranceStage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer

/** Scratch: many entrances with the app's own painter, moment by moment. */
@RunWith(AndroidJUnit4::class)
class EntranceSheetsTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
    private val json = Json { ignoreUnknownKeys = true }
    private val index = json.decodeFromString<CardIndex>(app.assets.open("index.json").use { it.readBytes().decodeToString() })

    private fun ImageReader.next(): Bitmap {
        val end = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < end) {
            val image = acquireNextImage()
            if (image == null) {
                Thread.sleep(5)
                continue
            }
            return image.use {
                val plane = it.planes.single()
                val all = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, height, Bitmap.Config.ARGB_8888)
                val pixels = ByteBuffer.allocate(plane.rowStride * height)
                pixels.duplicate().put(plane.buffer)
                all.copyPixelsFromBuffer(pixels)
                Bitmap.createBitmap(all, 0, 0, width, height)
            }
        }
        throw AssertionError("Nothing was drawn")
    }

    @Test
    fun all() =
        runBlocking {
            val cards = index.cards.filter { it.scene != null }.sortedBy { it.id }
            Phone.report("CARDS ${cards.size} ${cards.joinToString(" ") { it.id }}")
            val label = Paint().apply { color = Color.WHITE; textSize = 15f; setShadowLayer(3f, 0f, 0f, Color.BLACK) }
            for ((s, some) in cards.chunked(DOWN).withIndex()) {
                val sheet = Bitmap.createBitmap(ACROSS * WIDTH, DOWN * HEIGHT, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(sheet)
                canvas.drawColor(Color.rgb(150, 112, 60))
                for ((row, card) in some.withIndex()) {
                    val y = row * HEIGHT.toFloat()
                    try {
                        val start = SystemClock.uptimeMillis()
                        val scene = app.entrances.load(card, index)
                        val loaded = SystemClock.uptimeMillis()
                        val reader = ImageReader.newInstance(WIDTH * SHARP, HEIGHT * SHARP, PixelFormat.RGBA_8888, 2)
                        val stage = EntranceStage(reader.surface, scene)
                        reader.next().recycle() // It starts with an empty picture.
                        val ready = SystemClock.uptimeMillis()
                        val length = scene.entrance.isOver.toDouble()
                        val steps = (length / STEP).toInt()
                        val shown = List(ACROSS) { ((it + 1) * steps / (ACROSS + 0.25)).toInt() }
                        var longest = 0L
                        for (i in 0..steps) {
                            val before = System.nanoTime()
                            stage.draw(WIDTH * SHARP, HEIGHT * SHARP, 0.5f to 0.5f, i * STEP)
                            val picture = reader.next()
                            longest = maxOf(longest, System.nanoTime() - before)
                            val x = shown.indexOf(i)
                            if (x >= 0) {
                                val small = Bitmap.createScaledBitmap(picture, WIDTH, HEIGHT, true)
                                val shade = scene.entrance.shade?.at(i * STEP) ?: floatArrayOf(1f, 1f, 1f)
                                val dark = Paint().apply { color = Color.rgb((150 * shade[0]).toInt().coerceIn(0, 255), (112 * shade[1]).toInt().coerceIn(0, 255), (60 * shade[2]).toInt().coerceIn(0, 255)) }
                                canvas.drawRect(x * WIDTH.toFloat(), y, (x + 1) * WIDTH.toFloat(), y + HEIGHT, dark)
                                canvas.drawBitmap(small, x * WIDTH.toFloat(), y, null)
                                canvas.drawText("%.1f".format(i * STEP), x * WIDTH + 3f, y + 16, label)
                            }
                            picture.recycle()
                        }
                        stage.close()
                        reader.close()
                        Phone.report("${card.id} loaded in ${loaded - start} ms, ready in ${ready - loaded} ms, $steps pictures in ${SystemClock.uptimeMillis() - ready} ms, the longest took ${longest / 1_000_000} ms")
                    } catch (e: Exception) {
                        Phone.report("BAD ${card.id} $e ${e.stackTrace.take(3)}")
                    }
                    canvas.drawText("${card.id} ${card.name}", 3f, y + HEIGHT - 5, label)
                }
                Phone.save(sheet, "sheet-$s-large")
            }
        }

    private companion object {
        const val WIDTH = 200
        const val HEIGHT = 230
        const val SHARP = 2
        const val ACROSS = 6
        const val DOWN = 8
        const val STEP = 0.05
    }
}
