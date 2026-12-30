package io.github.ih8legal.hearthsounds

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import androidx.compose.ui.geometry.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.GlContext
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.EntranceGl
import io.github.ih8legal.hearthsounds.entrances.EntranceScene
import io.github.ih8legal.hearthsounds.ui.BoardView
import io.github.ih8legal.hearthsounds.ui.EntranceStand
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max

/** Paints the same entrances with different cameras, to compare them. */
@RunWith(AndroidJUnit4::class)
class StylesTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as App
    private val folder = File(app.externalCacheDir, "styles").also { it.deleteRecursively() }

    private val frame = Rect(0f, 0f, WIDTH.toFloat(), WIDTH / 0.87f)
    private val place =
        (frame.height - 38 - 6).let { high ->
            val wide = high * CardBox.RATIO
            Rect((WIDTH - wide) / 2, 38f, (WIDTH + wide) / 2, 38 + high)
        }

    @Test
    fun paintThemAll(): Unit =
        runBlocking {
            val index = app.repository.load().getOrThrow()
            for (id in listOf("NEW1_030", "EX1_298", "EX1_543")) {
                val card = checkNotNull(index.card(id))
                val scene = app.entrances.load(card, index)
                val board = app.landings.board(card.set, index).copy(Bitmap.Config.ARGB_8888, false)
                val whole = app.cards.drawOnce(card, index, 900).copy(Bitmap.Config.ARGB_8888, false)
                for (style in 0..3) paint(id, card.name, scene, board, whole, style)
            }
            shell("mkdir -p /sdcard/Download/shots")
            shell("cp -r ${folder.path} /sdcard/Download/shots/")
            Unit
        }

    private fun shell(what: String) = instrumentation.uiAutomation.executeShellCommand(what).let { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes() }

    private fun paint(
        id: String,
        name: String,
        scene: EntranceScene,
        board: Bitmap,
        whole: Bitmap,
        style: Int,
    ) {
        val gl = GlContext(null, isDeep = true)
        val (wide, high) = WIDTH * SHARP to HEIGHT * SHARP
        val screen = canvas(wide, high)
        val painter = EntranceGl(scene.entrance, scene.textures, scene.meshes, scene.look, upload(scene.minion), null, screen)
        val stand = EntranceStand(scene, frame, place)
        val path = scene.entrance.card
        val isOver = scene.entrance.isOver.toDouble()
        val times = generateSequence(0.0) { it + 1.0 / RATE }.takeWhile { it < isOver + CHANGES + HOLDS }.toList()
        val there = times.filter { path.isThere(it) }
        val highest = there.maxOf { path.place(it)[7] }
        val near = if (style == 2) max(1 / Camera.HIGH, (1 - 1 / LARGE) / highest) else 1 / Camera.HIGH
        val first = there.first()
        val isFar = abs(path.place(first)[3]) > 3 || abs(path.place(first)[11]) > 3
        val buffer = ByteBuffer.allocateDirect(wide * high * 4)
        val pixels = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888)
        val upsideDown = Matrix().apply { setScale(1f / SHARP, -1f / SHARP); postTranslate(0f, HEIGHT.toFloat()) }
        val page = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val into = File(folder, "$id-$style").also { it.mkdirs() }
        // Where everything rests: the camera of today is there at the end.
        val rest = stand.at(times.last(), 1f)
        for ((number, moment) in times.withIndex()) {
            val change = ((moment - isOver) / CHANGES).coerceIn(0.0, 1.0).toFloat()
            val shot = if (style == 0) stand.at(moment, change) else rest
            var (right, up) = shot.middle.first * WIDTH to HEIGHT - frame.height + shot.middle.second * frame.height
            var larger = 1f
            if (style == 3 && path.isThere(moment)) {
                val at = path.place(moment)
                val close = 1 / (1 - at[7] * near) * WIDTH / shot.wide
                right -= at[3] * close
                up -= at[11] * close
                if (isFar) larger = 1 + 1.6f * (1 - soft(((moment - first) / 0.45).toFloat()))
            }
            painter.draw(
                wide,
                high,
                right / WIDTH to up / HEIGHT,
                shot.wide,
                moment,
                near,
                intArrayOf(0, high - (frame.height * SHARP).toInt(), wide, (frame.height * SHARP).toInt()),
            ) { at -> FloatArray(12) { if (it % 4 == 3) at[it] else at[it] * larger } }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, screen)
            GLES30.glReadPixels(0, 0, wide, high, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buffer.also { it.rewind() })
            pixels.copyPixelsFromBuffer(buffer.also { it.rewind() })
            with(Canvas(page)) {
                page(this, name)
                save()
                clipRect(RectF(0f, 0f, frame.width, frame.height))
                ground(board, shot.view)
                scene.entrance.shade?.at(moment)?.let { (red, green, blue) ->
                    fun Float.share() = ((this + (1 - this) * change).coerceIn(0f, 1f) * 255).toInt()
                    drawRect(RectF(0f, 0f, frame.width, frame.height), Paint().apply { color = Color.rgb(red.share(), green.share(), blue.share()); xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) })
                }
                restore()
                save()
                if (style == 0 || style == 3) clipRect(RectF(0f, 0f, frame.width, frame.height))
                val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
                drawBitmap(pixels, upsideDown, smooth.apply { alpha = ((1 - (change * 2 - 1).coerceAtLeast(0f)) * 255).toInt() })
                restore()
                if (change > 0) drawBitmap(whole, null, place.toAndroid(), Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = ((change * 2).coerceAtMost(1f) * 255).toInt() })
            }
            File(into, "%03d.jpg".format(number)).outputStream().use { page.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        painter.close()
        gl.close()
    }

    private fun soft(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    private fun Rect.toAndroid() = RectF(left, top, right, bottom)

    /** What is below the board on a card's page. */
    private fun page(
        canvas: Canvas,
        name: String,
    ) {
        canvas.drawColor(Color.rgb(0x1D, 0x16, 0x11))
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0xF3, 0xE3, 0xC3); textSize = 27f; typeface = Typeface.DEFAULT_BOLD }
        canvas.drawText(name, 22f, frame.height + 48, text)
        val row = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x33, 0x28, 0x1F) }
        for (i in 0..1) {
            val top = frame.height + 74 + i * 66
            canvas.drawRoundRect(18f, top, WIDTH - 18f, top + 54, 14f, 14f, row)
            canvas.drawCircle(48f, top + 27, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0xF8, 0xB7, 0x3E) })
            canvas.drawRoundRect(78f, top + 21, 230f + i * 40, top + 33, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x7A, 0x66, 0x50) })
        }
    }

    /** The same as in the app. */
    private fun Canvas.ground(
        picture: Bitmap,
        view: BoardView,
    ) {
        val middle = place.topLeft + io.github.ih8legal.hearthsounds.ui.placeOnBoard(place.size, io.github.ih8legal.hearthsounds.cards.BoardLook.MINION)
        val fits = max(frame.width / picture.width, frame.height / picture.height)
        val (partWide, partHigh) = (frame.width / fits).toInt() to (frame.height / fits).toInt()
        val part = android.graphics.Rect((picture.width - partWide) / 2, (picture.height - partHigh) / 2, (picture.width + partWide) / 2, (picture.height + partHigh) / 2)
        save()
        translate(view.moved.x * frame.width, view.moved.y * frame.width)
        scale(1 / view.wide, 1 / view.wide, middle.x, middle.y)
        for (column in -1..1) {
            for (row in -1..1) {
                save()
                translate(column * frame.width, row * frame.height)
                scale(if (column == 0) 1f else -1f, if (row == 0) 1f else -1f, frame.width / 2, frame.height / 2)
                drawBitmap(picture, part, RectF(0f, 0f, frame.width, frame.height), Paint(Paint.FILTER_BITMAP_FLAG))
                restore()
            }
        }
        restore()
    }

    private fun upload(bitmap: Bitmap): Int {
        val name = IntArray(1).also { GLES30.glGenTextures(1, it, 0) }[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, name)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return name
    }

    private fun canvas(
        width: Int,
        height: Int,
    ): Int {
        val names = IntArray(3)
        GLES30.glGenTextures(1, names, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, names[0])
        GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_RGBA8, width, height)
        GLES30.glGenRenderbuffers(1, names, 1)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, names[1])
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, width, height)
        GLES30.glGenFramebuffers(1, names, 2)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, names[2])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, names[0], 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, names[1])
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE)
        return names[2]
    }

    private companion object {
        const val WIDTH = 432
        const val HEIGHT = 720
        const val SHARP = 2
        const val RATE = 30
        const val CHANGES = 0.9
        const val HOLDS = 0.5

        /** How large the token looks at its highest when it jumps at whoever watches. */
        const val LARGE = 2.3f
    }
}
