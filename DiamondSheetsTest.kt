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
import io.github.ih8legal.hearthsounds.art.ArtVersion
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.models.DiamondStage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer

/** Scratch: every diamond card, to compare two versions of the app. */
@RunWith(AndroidJUnit4::class)
class DiamondSheetsTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
    private val json = Json { ignoreUnknownKeys = true }
    private val index = json.decodeFromString<CardIndex>(app.assets.open("index.json").use { it.readBytes().decodeToString() })

    private fun ImageReader.next(): Bitmap {
        val end = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < end) {
            val image = acquireNextImage()
            if (image == null) {
                Thread.sleep(10)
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
            val height = Math.round(WIDTH / CardBox.RATIO)
            val cards = index.cards.filter { ArtVersion.DIAMOND in ArtVersion.of(it) }.sortedBy { it.id }
            Phone.report("CARDS ${cards.joinToString(" ") { it.id }}")
            val label = Paint().apply { color = Color.WHITE; textSize = 18f; setShadowLayer(3f, 0f, 0f, Color.BLACK) }
            for ((s, some) in cards.chunked(ACROSS * DOWN).withIndex()) {
                val sheet = Bitmap.createBitmap(ACROSS * WIDTH, DOWN * height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(sheet)
                canvas.drawColor(Color.rgb(245, 230, 200))
                for ((i, card) in some.withIndex()) {
                    val (x, y) = i % ACROSS * WIDTH.toFloat() to i / ACROSS * height.toFloat()
                    try {
                        val scene = app.diamonds.load(card, index, 400)
                        val reader = ImageReader.newInstance(WIDTH, height, PixelFormat.RGBA_8888, 2)
                        val stage = DiamondStage(reader.surface, scene)
                        stage.draw(WIDTH, height, scene.model.length * 0.4, 2.0)
                        canvas.drawBitmap(reader.next(), x, y, null)
                        stage.close()
                        reader.close()
                    } catch (e: Exception) {
                        Phone.report("BAD ${card.id} $e")
                    }
                    canvas.drawText("${card.id} ${card.name}".take(22), x + 2, y + height - 4, label)
                }
                Phone.save(sheet, "sheet-$s-large")
            }
        }

    private companion object {
        const val WIDTH = 200
        const val ACROSS = 6
        const val DOWN = 5
    }
}
