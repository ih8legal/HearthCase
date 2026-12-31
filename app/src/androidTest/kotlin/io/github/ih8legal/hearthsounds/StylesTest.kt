package io.github.ih8legal.hearthsounds

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.GlContext
import io.github.ih8legal.hearthsounds.entrances.EntranceGl
import io.github.ih8legal.hearthsounds.entrances.EntranceScene
import io.github.ih8legal.hearthsounds.ui.AroundBoard
import io.github.ih8legal.hearthsounds.ui.EntranceStand
import io.github.ih8legal.hearthsounds.ui.TopBar
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max

/** Paints the same entrances with different cameras, to compare them. */
@RunWith(AndroidJUnit4::class)
class StylesTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as App
    private val folder = File(app.externalCacheDir, "styles").also { it.deleteRecursively() }

    /** On a phone that is 411 dp wide. */
    private val density = Density(WIDTH / 411f)
    private val clock = 40 * density.density

    /** What is compared: a bar, whether it dives, and the name. */
    private val ways = listOf(TopBar.BOARD to false, TopBar.DIMMED to false, TopBar.SOLID to false, TopBar.SOLID to true)

    @Test
    fun paintThemAll(): Unit =
        runBlocking {
            val index = app.repository.load().getOrThrow()
            for (id in listOf("EX1_298", "EX1_543", "NEW1_030")) {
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
        ground: Bitmap,
        whole: Bitmap,
        style: Int,
    ) {
        val (bar, dives) = ways[style]
        val gl = GlContext(null, isDeep = true)
        val top = if (bar == TopBar.SOLID) clock else 0f
        val board = Rect(0f, top, WIDTH.toFloat(), top + WIDTH / 0.87f)
        val within = if (bar == TopBar.SOLID) 0f else clock
        val high = board.height - within - 14 * density.density
        val wide = high * CardBox.RATIO
        val card = Rect((WIDTH - wide) / 2, top + within + 8 * density.density, (WIDTH + wide) / 2, top + within + 8 * density.density + high)
        val around = AroundBoard(with(density) { top.toDp() }, dives, rises = bar != TopBar.BOARD, isRound = true)
        val isLarger = around.isNeededFor(scene)
        val window = if (isLarger) Rect(0f, 0f, WIDTH.toFloat(), board.bottom + if (dives) WIDTH * 0.16f else 0f) else board
        val (w, h) = WIDTH * SHARP to (window.height * SHARP).toInt()
        val screen = canvas(w, h)
        val painter = EntranceGl(scene.entrance, scene.textures, scene.meshes, scene.look, upload(scene.minion), null, screen)
        val stand = EntranceStand(scene, window, board, card, around, density)
        val isOver = scene.entrance.isOver.toDouble()
        val times = generateSequence(0.0) { it + 1.0 / RATE }.takeWhile { it < isOver + CHANGES + HOLDS }.toList()
        val buffer = ByteBuffer.allocateDirect(w * h * 4)
        val pixels = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val upsideDown = Matrix().apply { setScale(1f / SHARP, -1f / SHARP); postTranslate(0f, window.bottom) }
        val page = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val into = File(folder, "$id-$style").also { it.mkdirs() }
        val shape = Path().apply { val r = 28 * density.density; addRoundRect(board.toAndroid(), floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r), Path.Direction.CW) }
        for ((number, moment) in times.withIndex()) {
            val change = ((moment - isOver) / CHANGES).coerceIn(0.0, 1.0).toFloat()
            val shot = stand.at(moment, change)
            painter.draw(w, h, shot.middle, shot.wide, moment, shot.near, stand.frame(w, 28 * density.density), shot.pose)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, screen)
            GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buffer.also { it.rewind() })
            pixels.copyPixelsFromBuffer(buffer.also { it.rewind() })
            with(Canvas(page)) {
                page(this, name, board.bottom)
                if (bar == TopBar.SOLID) drawRect(0f, 0f, WIDTH.toFloat(), clock, Paint().apply { color = Color.rgb(0x52, 0x10, 0x18) })
                save()
                clipPath(shape)
                val fits = max(board.width / ground.width, board.height / ground.height)
                val (pw, ph) = (board.width / fits).toInt() to (board.height / fits).toInt()
                drawBitmap(ground, android.graphics.Rect((ground.width - pw) / 2, (ground.height - ph) / 2, (ground.width + pw) / 2, (ground.height + ph) / 2), board.toAndroid(), Paint(Paint.FILTER_BITMAP_FLAG))
                scene.entrance.shade?.at(moment)?.let { (red, green, blue) ->
                    fun Float.share() = ((this + (1 - this) * change).coerceIn(0f, 1f) * 255).toInt()
                    drawRect(board.toAndroid(), Paint().apply { color = Color.rgb(red.share(), green.share(), blue.share()); xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) })
                }
                if (bar == TopBar.DIMMED) drawRect(0f, 0f, WIDTH.toFloat(), clock, Paint().apply { color = Color.argb(128, 0, 0, 0) })
                restore()
                save()
                if (!isLarger) clipPath(shape)
                drawBitmap(pixels, upsideDown, Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = ((1 - (change * 2 - 1).coerceAtLeast(0f)) * 255).toInt() })
                restore()
                if (change > 0) drawBitmap(whole, null, card.toAndroid(), Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = ((change * 2).coerceAtMost(1f) * 255).toInt() })
                clockAndButtons(this)
            }
            File(into, "%03d.jpg".format(number)).outputStream().use { page.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        painter.close()
        gl.close()
    }

    private fun Rect.toAndroid() = RectF(left, top, right, bottom)

    private fun paint(of: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = of }

    private fun clockAndButtons(canvas: Canvas) {
        val white = paint(Color.WHITE).apply { textSize = 15f; typeface = Typeface.DEFAULT_BOLD }
        canvas.drawText("12:17", 28f, clock / 2 + 7, white)
        canvas.drawRoundRect(WIDTH - 52f, clock / 2 - 5, WIDTH - 26f, clock / 2 + 7, 4f, 4f, white)
        for (x in listOf(34f, WIDTH - 34f)) canvas.drawCircle(x, clock + 34, 22f, paint(Color.rgb(0xFF, 0xF8, 0xEC)))
        val dark = paint(Color.rgb(0x33, 0x22, 0x18)).apply { textSize = 24f; textAlign = Paint.Align.CENTER }
        canvas.drawText("\u2190", 34f, clock + 42, dark)
        canvas.drawText("\u2661", WIDTH - 34f, clock + 42, dark)
    }

    /** What is below the board on a card's page. */
    private fun page(
        canvas: Canvas,
        name: String,
        from: Float,
    ) {
        canvas.drawColor(Color.rgb(0xF6, 0xE5, 0xC3))
        listOf(58f, 122f, 48f, 100f).fold(20f) { x, wide ->
            canvas.drawRoundRect(x, from + 16, x + wide, from + 46, 9f, 9f, paint(if (x == 20f) Color.rgb(0xFB, 0xCB, 0x5A) else Color.rgb(0xEE, 0xD9, 0xAE)))
            x + wide + 10
        }
        canvas.drawText(name, 20f, from + 92, paint(Color.rgb(0x22, 0x1A, 0x12)).apply { textSize = 29f })
        canvas.drawText("Sounds", 20f, from + 134, paint(Color.rgb(0x7A, 0x18, 0x20)).apply { textSize = 17f })
        canvas.drawRoundRect(16f, from + 148, WIDTH - 16f, from + 222, 20f, 20f, paint(Color.rgb(0xFF, 0xF8, 0xEC)))
        canvas.drawRoundRect(28f, from + 162, 74f, from + 208, 12f, 12f, paint(Color.rgb(0xFB, 0xCB, 0x5A)))
        canvas.drawText("Entrance", 88f, from + 181, paint(Color.rgb(0x22, 0x1A, 0x12)).apply { textSize = 17f })
        for (i in 0..38) canvas.drawRect(88f + i * 5, from + 197 - 2 - (i * 7 % 11), 91f + i * 5, from + 197 + 2 + (i * 7 % 11), paint(Color.rgb(0xDD, 0xC3, 0x8F)))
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
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH24_STENCIL8, width, height)
        GLES30.glGenFramebuffers(1, names, 2)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, names[2])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, names[0], 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_STENCIL_ATTACHMENT, GLES30.GL_RENDERBUFFER, names[1])
        check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE)
        return names[2]
    }

    private companion object {
        const val WIDTH = 432
        const val HEIGHT = 790
        const val SHARP = 2
        const val RATE = 30
        const val CHANGES = 0.9
        const val HOLDS = 0.5
    }
}
