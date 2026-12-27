package io.github.ih8legal.hearthsounds.entrances

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils
import android.view.Surface
import io.github.ih8legal.hearthsounds.cards.GlContext
import io.github.ih8legal.hearthsounds.cards.checkGl
import io.github.ih8legal.hearthsounds.cards.glName
import io.github.ih8legal.hearthsounds.models.GlProgram
import io.github.ih8legal.hearthsounds.models.GlThings
import io.github.ih8legal.hearthsounds.models.ModelProgram
import io.github.ih8legal.hearthsounds.models.ModelThing
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Paints how a card comes into play on a part of the screen, which can be seen through where nothing is. It belongs to the
 * thread that makes it.
 */
internal class EntranceStage(
    window: Surface,
    private val scene: EntranceScene,
) {
    private val gl = GlContext(window, isDeep = true)
    private val show = EntranceShow(scene.entrance)
    private val films: List<HiddenCanvas>
    private val things: GlThings
    private val painted: List<PaintedThing>
    private val squares: Squares
    private val minion: Minion
    private val before: Minion?
    private val replaces = scene.entrance.replaces

    /** Everything from here on can be seen through, so the minion comes right before that. */
    private val firstClear =
        scene.entrance.things.indexOfFirst { it.film == null && it.blend != null }.let { if (it < 0) scene.entrance.things.size else it }

    /** For the picture that is painted now. */
    private var moment = 0.0
    private var size = 1 to 1
    private var board = floatArrayOf(1f, 0f, 1f, 0f).asLens()
    private var last: PaintedThing? = null

    /** The hidden picture that everything goes onto at the time, or null for the screen. */
    private var film: HiddenCanvas? = null
    private var hasMinion = false
    private val painter = Painter()

    init {
        try {
            films = scene.entrance.films.map(::HiddenCanvas)
            things = GlThings(scene.textures, scene.meshes + UnityMeshes.all, films.withIndex().associate { (i, film) -> -1 - i to film.texture })
            painted = scene.entrance.things.map(::PaintedThing)
            squares = Squares()
            minion = Minion(scene.minion)
            before = scene.before?.let(::Minion)
            rehearse()
            checkGl()
        } catch (e: IllegalStateException) {
            gl.close()
            throw e
        }
    }

    /** Paints everything once where nobody sees it. A phone needs longer for the first time, and this isn't the time for that. */
    private fun rehearse() {
        clear()
        things.begin()
        minion.paint(HERE)
        before?.paint(HERE)
        for ((i, thing) in painted.withIndex()) {
            if (thing.mesh == null) painter.squares(i, FloatArray(4 * EntrancePainter.CORNER), 1) else painter.mesh(i, HERE, WHITE)
        }
        things.end()
        GLES30.glFinish()
        clear()
        gl.show()
    }

    /** Makes everything empty, and lets the next things go onto the screen. */
    private fun clear() {
        films.forEach(HiddenCanvas::clean)
        useScreen()
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
    }

    private fun useScreen() {
        film = null
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, size.first, size.second)
    }

    /**
     * Shows a moment. They have to come one after the other.
     *
     * @param width of the window, in pixels
     * @param middle where the minion lands in the window, both from 0 to 1 and from its lower left corner
     * @param wide how many units of the game's board fit next to each other
     */
    fun draw(
        width: Int,
        height: Int,
        middle: Pair<Float, Float>,
        wide: Float,
        moment: Double,
    ) {
        show.goTo(moment)
        this.moment = moment
        size = width to height
        board = floatArrayOf(2 / wide, middle.first * 2 - 1, 2 / wide * width / height, middle.second * 2 - 1).asLens()
        last = null
        hasMinion = false
        clear()
        things.begin()
        show.paint(painter)
        paintMinion()
        things.end()
        checkGl()
        gl.show()
    }

    private fun paintMinion() {
        if (hasMinion) return
        hasMinion = true
        if (film != null) useScreen() // Nothing on the board may have come after the hidden pictures yet.
        if (moment < replaces) before?.paint(HERE)
        if (scene.entrance.card.isThere(moment)) minion.paint(scene.entrance.card.place(moment))
        last = null
    }

    fun close() = gl.close()

    private inner class Painter : EntrancePainter {
        override fun mesh(
            thing: Int,
            place: FloatArray,
            tone: FloatArray,
        ) {
            val painted = begin(thing)
            painted.place(place, tone)
            painted.draw()
        }

        override fun squares(
            thing: Int,
            corners: FloatArray,
            count: Int,
        ) {
            begin(thing).place(HERE, WHITE)
            squares.draw(corners, count)
        }

        private fun begin(thing: Int): PaintedThing {
            val next = painted[thing]
            if (next.film !== film) next.film?.use() ?: useScreen()
            film = next.film
            if (thing >= firstClear) paintMinion()
            // Particles that are meshes are painted one by one, but they only differ in their places and colors.
            if (last !== next) next.begin()
            last = next
            return next
        }
    }

    private inner class PaintedThing(
        val about: EntranceThing,
    ) {
        val mesh = about.mesh
        val film = about.film?.let(films::get)
        private val paints = things.paints(about.paint)
        private val program = things.program(paints, hasBones = about.bones != null)
        private val points = mesh?.let { things.mesh(it) }

        /** The other side of a square is the same one. */
        private val cull = if (mesh == null) 0 else about.cull

        fun begin() {
            program.use()
            program.look(film?.lens ?: board)
            things.fill(program, paints, moment, moment)
            about.bones?.let { bones ->
                val rows = FloatArray(bones.size * ROWS)
                bones.forEachIndexed { i, bone -> bone?.at(moment)?.copyInto(rows, i * ROWS) }
                program.set("bones", rows)
                GLES30.glUniform1i(program.place("held"), points?.holders?.last() ?: 0)
            }
            things.mix(about.blend, cull, shows = !about.paint.cuts, isFlat = about.flat)
        }

        fun place(
            place: FloatArray,
            tone: FloatArray,
        ) {
            for (row in 0 until 3) program.set("place$row", place.copyOfRange(row * 4, row * 4 + 4))
            program.set("tone", tone)
        }

        fun draw() {
            if (mesh != null && points != null) things.draw(mesh, points, about.piece)
        }
    }

    /** All squares of a thing at once. They are other ones for each picture. */
    private inner class Squares {
        private val name = glName(GLES30::glGenVertexArrays)
        private val points = glName(GLES30::glGenBuffers)
        private var bytes = room(FEW)

        init {
            GLES30.glBindVertexArray(name)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, points)
            var start = 0
            for ((place, count) in listOf(GlThings.AT to 3, GlThings.UV to 2, GlThings.TINT to 4)) {
                GLES30.glEnableVertexAttribArray(place)
                GLES30.glVertexAttribPointer(place, count, GLES30.GL_FLOAT, false, EntrancePainter.CORNER * 4, start)
                start += count * 4
            }
            val corners = ByteBuffer.allocateDirect(MOST * CORNERS.size * 2).order(ByteOrder.nativeOrder())
            for (i in 0 until MOST) for (corner in CORNERS) corners.putShort((i * 4 + corner).toShort())
            corners.flip()
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, glName(GLES30::glGenBuffers))
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, corners.remaining(), corners, GLES30.GL_STATIC_DRAW)
            GLES30.glBindVertexArray(0)
        }

        private fun room(squares: Int) = ByteBuffer.allocateDirect(squares * 4 * EntrancePainter.CORNER * 4).order(ByteOrder.nativeOrder())

        fun draw(
            corners: FloatArray,
            count: Int,
        ) {
            val shown = count.coerceAtMost(MOST)
            val size = shown * 4 * EntrancePainter.CORNER
            if (bytes.capacity() < size * 4) bytes = room((shown * 2).coerceAtMost(MOST))
            bytes.asFloatBuffer().put(corners, 0, size)
            GLES30.glBindVertexArray(name)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, points)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, size * 4, bytes, GLES30.GL_STREAM_DRAW)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, shown * CORNERS.size, GLES30.GL_UNSIGNED_SHORT, 0)
        }
    }

    /** What the card looks like on the board. */
    private inner class Minion(
        bitmap: Bitmap,
    ) {
        private val program = GlProgram(ModelProgram.VERTEX, PICTURE)
        private val picture = glName(GLES30::glGenTextures)

        init {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, picture)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        }

        fun paint(place: FloatArray) {
            program.use()
            // The square is ten units wide and high, and its middle is where the picture's middle isn't.
            val box = scene.look.box
            val size = scene.look.inScenes
            val (right, up) = with(box) { left + width / 2 to bottom + height / 2 }
            for (row in 0 until 3) {
                val (x, y, z, there) = place.copyOfRange(row * 4, row * 4 + 4)
                val moved = there + (x * right + z * up) * size
                program.set("place$row", floatArrayOf(x * box.width / 10 * size, y, z * box.height / 10 * size, moved))
            }
            program.look(board)
            program.set("raised", TOP)
            program.set("tone", WHITE)
            program.texture("picture", 0, picture)
            GLES30.glUniform4i(program.place("tape"), 0, 1, 1, 1)
            things.mix(READY_COLORS, cull = 0, shows = true, isFlat = false)
            things.draw(EntranceThing.FLAT_SQUARE, things.mesh(EntranceThing.FLAT_SQUARE), 0)
        }
    }

    private fun GlProgram.look(lens: Lens) {
        set("view", lens.view)
        set("near", lens.near)
        set("raised", lens.raised)
        set("deep", lens.deep)
    }

    companion object {
        private fun FloatArray.asLens() = Lens(this, near = 1 / Camera.HIGH, raised = 0f, deep = 40f)

        /** A minion isn't flat in the game. What lies on the board, such as cracks, is a bit lower than its picture. */
        private val TOP = floatArrayOf(0.1f)

        private const val ROWS = 12
        private const val FEW = 256

        /** There are no larger numbers for the corners. */
        private const val MOST = 65536 / 4
        private val CORNERS = intArrayOf(0, 1, 2, 2, 1, 3)
        private val WHITE = floatArrayOf(1f, 1f, 1f, 1f)
        private val HERE = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f)

        /** How to paint what has its alpha in its colors already, with Unity's numbers. */
        private val READY_COLORS = listOf(1, 10, 1, 10)

        private const val PICTURE = """#version 300 es
precision highp float;
uniform sampler2D picture;
in vec2 a;
out vec4 o;
void main() {
    o = texture(picture, vec2(1.0 - a.x, a.y));
    if (o.a < 0.02) discard;
}
"""
    }
}
