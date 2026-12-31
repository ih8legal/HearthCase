package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.LoadedPixels
import io.github.ih8legal.hearthsounds.cards.glName
import io.github.ih8legal.hearthsounds.models.GlProgram
import io.github.ih8legal.hearthsounds.models.GlThings
import io.github.ih8legal.hearthsounds.models.ModelPoints
import io.github.ih8legal.hearthsounds.models.ModelProgram

/**
 * Paints how a card comes into play, which can be seen through where nothing is. The caller has already made the context
 * current. [screen] is the framebuffer that people see: 0 on a phone, a texture of the page's one context on the website.
 * It belongs to the thread that makes it.
 *
 * @param minion OpenGL's name of the picture of the card on the board
 * @param before the hero that lies there first, if this card replaces one
 */
class EntranceGl(
    private val entrance: Entrance,
    textures: Map<Int, LoadedPixels>,
    meshes: Map<Int, ModelPoints>,
    private val look: BoardLook,
    minion: Int,
    before: Int?,
    /** The framebuffer people see. The website changes this when the picture changes size. */
    var screen: Int = 0,
) {
    private val show = EntranceShow(entrance)
    private var films: List<HiddenCanvas> = emptyList()
    private var things: GlThings? = null
    private var painted: List<PaintedThing> = emptyList()
    private var squares: Squares? = null
    private var minionPicture: Minion? = null
    private var beforePicture: Minion? = null
    private val replaces = entrance.replaces
    private val veils = Veils(entrance)
    private var closed = false

    /** Everything from here on can be seen through, so the minion comes right before that. */
    private val firstClear =
        entrance.things.indexOfFirst { it.film == null && it.blend != null }.let { if (it < 0) entrance.things.size else it }

    /** For the picture that is painted now. */
    private var moment = 0.0
    private var size = 1 to 1
    private var board = floatArrayOf(1f, 0f, 1f, 0f).asLens()
    private var last: PaintedThing? = null

    /** The hidden picture that everything goes onto at the time, or null for the screen. */
    private var film: HiddenCanvas? = null
    private var hasMinion = false
    private var frame: BoardFrame? = null
    private var pose: Pose? = null
    private var corners: GlProgram? = null
    private val painter = Painter()

    init {
        try {
            films = entrance.films.map(::HiddenCanvas)
            things =
                GlThings(
                    textures,
                    meshes + UnityMeshes.all,
                    films.withIndex().associate { (i, film) -> -1 - i to film.texture },
                )
            painted = entrance.things.map(::PaintedThing)
            squares = Squares()
            corners = GlProgram(FLAT, CORNERS_LEFT_OUT)
            minionPicture = Minion(minion)
            beforePicture = before?.let(::Minion)
            rehearse()
        } catch (e: IllegalStateException) {
            close()
            throw e
        }
    }

    /** Paints everything once where nobody sees it. A phone needs longer for the first time, and this isn't the time for that. */
    private fun rehearse() {
        clear()
        things?.begin()
        minionPicture?.paint(HERE)
        beforePicture?.paint(HERE)
        for ((i, thing) in painted.withIndex()) {
            if (thing.mesh == null) painter.squares(i, FloatArray(4 * EntrancePainter.CORNER), 1) else painter.mesh(i, HERE, WHITE)
        }
        things?.end()
        Gl.glFinish()
        clear()
    }

    /** Makes everything empty, and lets the next things go onto the screen. */
    private fun clear() {
        // The website's canvas belongs to the page as well, which leaves these switched off. Then old depths would stay,
        // and everything painted later would have holes where something was before.
        Gl.glDepthMask(true)
        Gl.glColorMask(true, true, true, true)
        goAnywhere()
        films.forEach(HiddenCanvas::clean)
        useScreen()
        Gl.glClearColor(0f, 0f, 0f, 0f)
        Gl.glStencilMask(ALL_MARKS)
        Gl.glClear(Gl.GL_COLOR_BUFFER_BIT or Gl.GL_DEPTH_BUFFER_BIT or Gl.GL_STENCIL_BUFFER_BIT)
    }

    /** Marks where the board is. What comes after [stayOnBoard] is only painted there. */
    private fun mark(frame: BoardFrame) {
        val program = corners ?: return
        val top = 1 - 2f * frame.top / size.second
        val low = top - 2f * frame.high / size.second
        val (wide, high) = size.first.toFloat() to frame.high.toFloat()

        fun corner(
            right: Float,
            up: Float,
        ) = floatArrayOf(right * 2 - 1, low + (top - low) * up, 0f, right * wide, up * high, 1f, 1f, 1f, 1f)
        program.use()
        program.set("board", floatArrayOf(wide, high, frame.round))
        Gl.glEnable(Gl.GL_STENCIL_TEST)
        Gl.glStencilFunc(Gl.GL_ALWAYS, 1, ALL_MARKS)
        Gl.glStencilOp(Gl.GL_KEEP, Gl.GL_KEEP, Gl.GL_REPLACE)
        Gl.glColorMask(false, false, false, false)
        Gl.glDepthMask(false)
        Gl.glDisable(Gl.GL_DEPTH_TEST)
        Gl.glDisable(Gl.GL_CULL_FACE)
        squares?.draw(corner(0f, 0f) + corner(1f, 0f) + corner(0f, 1f) + corner(1f, 1f), 1)
        Gl.glEnable(Gl.GL_DEPTH_TEST)
        Gl.glStencilOp(Gl.GL_KEEP, Gl.GL_KEEP, Gl.GL_KEEP)
        Gl.glStencilFunc(Gl.GL_EQUAL, 1, ALL_MARKS)
        Gl.glDisable(Gl.GL_STENCIL_TEST)
    }

    /** The marks need something that not every canvas has. Without them, only the round corners are missing. */
    private fun stayOnBoard() {
        val frame = frame ?: return
        Gl.glEnable(Gl.GL_STENCIL_TEST)
        Gl.glEnable(Gl.GL_SCISSOR_TEST)
        Gl.glScissor(0, size.second - frame.top - frame.high, size.first, frame.high)
    }

    private fun goAnywhere() {
        Gl.glDisable(Gl.GL_STENCIL_TEST)
        Gl.glDisable(Gl.GL_SCISSOR_TEST)
    }

    private fun useScreen() {
        film = null
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, screen)
        Gl.glViewport(0, 0, size.first, size.second)
    }

    /**
     * Shows a moment. They have to come one after the other.
     *
     * @param width of the window, in pixels
     * @param middle where the minion lands in the window, both from 0 to 1 and from its lower left corner
     * @param wide how many units of the game's board fit next to each other
     * @param near one divided by how many units the eye is above the board
     * @param frame the part of the window with the board, if there is more. Only what lands there can be seen outside of it.
     * @param pose how to paint a minion now, if that isn't like in the game
     */
    fun draw(
        width: Int,
        height: Int,
        middle: Pair<Float, Float>,
        wide: Float,
        moment: Double,
        near: Float = 1 / Camera.HIGH,
        frame: BoardFrame? = null,
        pose: Pose? = null,
    ) {
        this.frame = frame
        this.pose = pose
        show.goTo(moment)
        this.moment = moment
        size = width to height
        board = floatArrayOf(2 / wide, middle.first * 2 - 1, 2 / wide * width / height, middle.second * 2 - 1).asLens(near, pose?.lean ?: NOWHERE)
        last = null
        hasMinion = false
        clear()
        things?.begin()
        frame?.let(::mark)
        show.paint(painter)
        paintMinion()
        goAnywhere()
        things?.end()
    }

    private fun paintMinion() {
        if (hasMinion) return
        hasMinion = true
        if (film != null) useScreen() // Nothing on the board may have come after the hidden pictures yet.
        goAnywhere()
        if (moment < replaces) beforePicture?.paint(HERE)
        if (entrance.card.isThere(moment)) minionPicture?.paint(pose?.place ?: entrance.card.place(moment), pose?.seen ?: 1f)
        last = null
    }

    /** Drops what this put on the graphics chip. Safe to call twice. The phone's context goes as well, afterwards. */
    fun close() {
        if (closed) return
        closed = true
        things?.release()
        things = null
        films.forEach { it.close() }
        films = emptyList()
        squares?.close()
        squares = null
        corners?.delete()
        corners = null
        minionPicture?.close()
        beforePicture?.close()
        minionPicture = null
        beforePicture = null
    }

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
            squares?.draw(corners, count)
        }

        private fun begin(thing: Int): PaintedThing {
            val next = painted[thing]
            if (next.film !== film) next.film?.use() ?: useScreen()
            film = next.film
            if (thing >= firstClear) paintMinion()
            if (film == null) stayOnBoard() else goAnywhere()
            // Particles that are meshes are painted one by one, but they only differ in their places and colors.
            if (last !== next) next.begin(veils.at(thing, moment))
            last = next
            return next
        }
    }

    private inner class PaintedThing(
        val about: EntranceThing,
    ) {
        val mesh = about.mesh
        val film = about.film?.let(films::get)
        private val paints = checkNotNull(things).paints(about.paint)
        private val program = checkNotNull(things).program(paints, hasBones = about.bones != null)
        private val points = mesh?.let { checkNotNull(things).mesh(it) }

        /** The other side of a square is the same one. */
        private val cull = if (mesh == null) 0 else about.cull

        fun begin(veil: FloatArray) {
            program.use()
            program.set("veil", veil)
            program.look(film?.lens ?: board)
            checkNotNull(things).fill(program, paints, moment, moment)
            about.bones?.let { bones ->
                val rows = FloatArray(bones.size * ROWS)
                bones.forEachIndexed { i, bone -> bone?.at(moment)?.copyInto(rows, i * ROWS) }
                program.set("bones", rows)
                Gl.glUniform1i(program.place("held"), points?.holders?.last() ?: 0)
            }
            checkNotNull(things).mix(about.blend, cull, shows = !about.paint.cuts, isFlat = about.flat)
        }

        fun place(
            place: FloatArray,
            tone: FloatArray,
        ) {
            for (row in 0 until 3) program.set("place$row", place.copyOfRange(row * 4, row * 4 + 4))
            program.set("tone", tone)
        }

        fun draw() {
            if (mesh != null && points != null) checkNotNull(things).draw(mesh, points, about.piece)
        }
    }

    /** All squares of a thing at once. They are other ones for each picture. */
    private inner class Squares {
        private val name = glName(Gl::glGenVertexArrays)
        private val points = glName(Gl::glGenBuffers)
        private val corners = glName(Gl::glGenBuffers)
        private var bytes = room(FEW)

        init {
            Gl.glBindVertexArray(name)
            Gl.glBindBuffer(Gl.GL_ARRAY_BUFFER, points)
            var start = 0
            for ((place, count) in listOf(GlThings.AT to 3, GlThings.UV to 2, GlThings.TINT to 4)) {
                Gl.glEnableVertexAttribArray(place)
                Gl.glVertexAttribPointer(place, count, Gl.GL_FLOAT, false, EntrancePainter.CORNER * 4, start)
                start += count * 4
            }
            Gl.glBindBuffer(Gl.GL_ELEMENT_ARRAY_BUFFER, corners)
            Gl.glBufferData(Gl.GL_ELEMENT_ARRAY_BUFFER, indexBytes(), Gl.GL_STATIC_DRAW)
            Gl.glBindVertexArray(0)
        }

        private fun room(squares: Int) = ByteArray(squares * 4 * EntrancePainter.CORNER * 4)

        fun draw(
            corners: FloatArray,
            count: Int,
        ) {
            val shown = count.coerceAtMost(MOST)
            val floats = shown * 4 * EntrancePainter.CORNER
            if (bytes.size < floats * 4) bytes = room((shown * 2).coerceAtMost(MOST))
            for (i in 0 until floats) putFloat(bytes, i * 4, corners[i])
            Gl.glBindVertexArray(name)
            Gl.glBindBuffer(Gl.GL_ARRAY_BUFFER, points)
            Gl.glBufferData(Gl.GL_ARRAY_BUFFER, bytes.copyOf(floats * 4), Gl.GL_STREAM_DRAW)
            Gl.glDrawElements(Gl.GL_TRIANGLES, shown * CORNERS.size, Gl.GL_UNSIGNED_SHORT, 0)
        }

        fun close() {
            Gl.glDeleteVertexArrays(1, intArrayOf(name), 0)
            Gl.glDeleteBuffers(2, intArrayOf(points, corners), 0)
        }
    }

    /** What the card looks like on the board. The picture is already on the graphics chip. */
    private inner class Minion(
        private val picture: Int,
    ) {
        private val program = GlProgram(ModelProgram.VERTEX, PICTURE)

        fun paint(
            place: FloatArray,
            seen: Float = 1f,
        ) {
            if (seen <= 0) return
            program.use()
            program.set("seen", floatArrayOf(seen))
            // The square is ten units wide and high, and its middle is where the picture's middle isn't.
            val box = look.box
            val size = look.inScenes
            val (right, up) = with(box) { (left + width / 2) * size + look.aside.first to (bottom + height / 2) * size + look.aside.second }
            for (row in 0 until 3) {
                val (x, y, z, there) = place.copyOfRange(row * 4, row * 4 + 4)
                val moved = there + x * right + z * up
                program.set("place$row", floatArrayOf(x * box.width / 10 * size, y, z * box.height / 10 * size, moved))
            }
            program.look(board)
            program.set("raised", TOP)
            program.set("tone", WHITE)
            program.texture("picture", 0, picture)
            Gl.glUniform4i(program.place("tape"), 0, 1, 1, 1)
            checkNotNull(things).mix(READY_COLORS, cull = 0, shows = true, isFlat = false)
            checkNotNull(things).draw(EntranceThing.FLAT_SQUARE, checkNotNull(things).mesh(EntranceThing.FLAT_SQUARE), 0)
        }

        fun close() = program.delete()
    }

    private fun GlProgram.look(lens: Lens) {
        set("view", lens.view)
        set("near", lens.near)
        set("raised", lens.raised)
        set("deep", lens.deep)
        set("lean", lens.lean)
    }

    private companion object {
        private fun FloatArray.asLens(
            near: Float = 1 / Camera.HIGH,
            lean: FloatArray = NOWHERE,
        ) = Lens(this, near = near, raised = 0f, deep = 40f, lean = lean)

        private val NOWHERE = floatArrayOf(0f, 0f)

        /** A minion isn't flat in the game. What lies on the board, such as cracks, is a bit lower than its picture. */
        private val TOP = floatArrayOf(0.1f)

        private const val ROWS = 12
        private const val ALL_MARKS = 0xFF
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
uniform float seen;
in vec2 a;
out vec4 o;
void main() {
    o = texture(picture, vec2(1.0 - a.x, a.y)) * seen;
    if (o.a < 0.02) discard;
}
"""

        private const val FLAT = """#version 300 es
layout(location = ${GlThings.AT}) in vec3 at;
layout(location = ${GlThings.UV}) in vec2 uv;
out vec2 a;
void main() {
    a = uv;
    gl_Position = vec4(at.xy, 0.0, 1.0);
}
"""

        /** The lower corners of the board are round. */
        private const val CORNERS_LEFT_OUT = """#version 300 es
precision highp float;
uniform vec3 board;
in vec2 a;
out vec4 o;
void main() {
    vec2 off = board.z - vec2(min(a.x, board.x - a.x), a.y);
    if (off.x > 0.0 && off.y > 0.0 && length(off) > board.z) discard;
    o = vec4(0.0);
}
"""

        private fun indexBytes(): ByteArray {
            val bytes = ByteArray(MOST * CORNERS.size * 2)
            var at = 0
            for (i in 0 until MOST) {
                for (corner in CORNERS) {
                    val value = i * 4 + corner
                    bytes[at] = value.toByte()
                    bytes[at + 1] = (value ushr 8).toByte()
                    at += 2
                }
            }
            return bytes
        }
    }
}

/**
 * The part of a window that shows the board. It is as wide as the window.
 *
 * @property top how many pixels there are above it
 * @property high how many pixels it goes down from there
 * @property round how round its lower corners are, in pixels
 */
class BoardFrame(
    val top: Int,
    val high: Int,
    val round: Float,
)

/** What a hidden picture is painted on. It belongs to the thread and the context that make it. */
private class HiddenCanvas(
    about: HiddenPicture,
) {
    val lens = about.lens
    private val clear = about.clear
    private val width = about.pixels.first
    private val height = about.pixels.second

    /** OpenGL's name of the texture that has the picture. */
    val texture = glName(Gl::glGenTextures)
    private val frame = glName(Gl::glGenFramebuffers)
    private val depths = glName(Gl::glGenRenderbuffers)

    init {
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, texture)
        // Without an alpha of its own, everything on it can be seen, and only the mask says how much.
        Gl.glTexStorage2D(Gl.GL_TEXTURE_2D, 1, if (clear.size > 3) Gl.GL_RGBA8 else Gl.GL_RGB8, width, height)
        for (side in listOf(Gl.GL_TEXTURE_WRAP_S, Gl.GL_TEXTURE_WRAP_T)) {
            Gl.glTexParameteri(Gl.GL_TEXTURE_2D, side, Gl.GL_CLAMP_TO_EDGE)
        }
        for (way in listOf(Gl.GL_TEXTURE_MIN_FILTER, Gl.GL_TEXTURE_MAG_FILTER)) {
            Gl.glTexParameteri(Gl.GL_TEXTURE_2D, way, Gl.GL_LINEAR)
        }
        Gl.glBindRenderbuffer(Gl.GL_RENDERBUFFER, depths)
        Gl.glRenderbufferStorage(Gl.GL_RENDERBUFFER, Gl.GL_DEPTH_COMPONENT16, width, height)
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, frame)
        Gl.glFramebufferTexture2D(Gl.GL_FRAMEBUFFER, Gl.GL_COLOR_ATTACHMENT0, Gl.GL_TEXTURE_2D, texture, 0)
        Gl.glFramebufferRenderbuffer(Gl.GL_FRAMEBUFFER, Gl.GL_DEPTH_ATTACHMENT, Gl.GL_RENDERBUFFER, depths)
        val state = Gl.glCheckFramebufferStatus(Gl.GL_FRAMEBUFFER)
        check(state == Gl.GL_FRAMEBUFFER_COMPLETE) { "Can't take a hidden picture of $width by $height: $state" }
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, 0)
    }

    /** Everything goes onto this one from now on. */
    fun use() {
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, frame)
        Gl.glViewport(0, 0, width, height)
    }

    /** Takes away what was painted before. Nothing may be switched off that keeps it from that. */
    fun clean() {
        use()
        Gl.glClearColor(clear[0], clear[1], clear[2], clear.getOrElse(3) { 1f })
        Gl.glClear(Gl.GL_COLOR_BUFFER_BIT or Gl.GL_DEPTH_BUFFER_BIT)
    }

    fun close() {
        Gl.glDeleteFramebuffers(1, intArrayOf(frame), 0)
        Gl.glDeleteRenderbuffers(1, intArrayOf(depths), 0)
        Gl.glDeleteTextures(1, intArrayOf(texture), 0)
    }
}

private fun putFloat(
    into: ByteArray,
    at: Int,
    value: Float,
) {
    val bits = value.toRawBits()
    into[at] = bits.toByte()
    into[at + 1] = (bits ushr 8).toByte()
    into[at + 2] = (bits ushr 16).toByte()
    into[at + 3] = (bits ushr 24).toByte()
}
