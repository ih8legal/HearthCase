package io.github.ih8legal.hearthsounds.models

import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.LoadedPixels
import io.github.ih8legal.hearthsounds.cards.glName
import io.github.ih8legal.hearthsounds.cards.glProgram

/** The points and corners of a mesh. */
class ModelPoints(
    val mesh: ModelMesh,
    val points: ByteArray,
    val corners: ByteArray,
)

/**
 * What OpenGL keeps of a scene's textures and meshes, and the programs that paint with them. It belongs to the thread and
 * the context that make it.
 *
 * @param own OpenGL's names of textures that someone else paints. They have numbers of their own.
 */
class GlThings(
    private val textures: Map<Int, LoadedPixels>,
    private val meshes: Map<Int, ModelPoints>,
    own: Map<Int, Int> = emptyMap(),
) {
    private val uploaded = textures.mapValues { (_, texture) -> upload(texture) }
    private val pictures = uploaded + own
    private val buffers = mutableListOf<Int>()
    private val points = meshes.mapValues { (_, mesh) -> upload(mesh) }
    private val programs = HashMap<Pair<String, Boolean>, GlProgram>()
    private var released = false

    fun source(texture: Int) = textures.getValue(texture).source

    fun mesh(number: Int): ModelMesh = meshes.getValue(number).mesh

    /** What paints a thing. */
    fun paints(paint: ModelPaint) =
        ModelProgram(paint) { number -> textures[number]?.source.let { (it?.tilesAcross == true) to (it?.tilesUp == true) } }

    fun program(
        paints: ModelProgram,
        hasBones: Boolean = false,
    ): GlProgram =
        programs.getOrPut(paints.fragment to hasBones) {
            GlProgram(if (hasBones) ModelProgram.VERTEX_WITH_BONES else ModelProgram.VERTEX, paints.fragment)
        }

    /**
     * Gives a program the textures and numbers that its paint has at a moment.
     *
     * @param seconds how long the scene has been shown
     * @param recording the texture with where the points of the mesh are, if they were recorded
     */
    fun fill(
        program: GlProgram,
        paints: ModelProgram,
        moment: Double,
        seconds: Double,
        recording: Int? = null,
    ) {
        for ((name, numbers) in paints.numbers(moment, seconds)) program.set(name, numbers)
        var unit = 0
        for ((name, number) in paints.textures) program.texture(name, unit++, pictures.getValue(number))
        // The program always has this texture, so it needs one, even if it doesn't look there.
        program.texture("recording", unit, recording?.let(pictures::getValue) ?: 0)
        if (recording == null) Gl.glUniform4i(program.place("tape"), 0, 1, 1, 1)
    }

    fun draw(
        mesh: Int,
        about: ModelMesh,
        piece: Int,
    ) {
        val (first, count) = about.piece(piece)
        Gl.glBindVertexArray(points.getValue(mesh))
        val kind = if (about.cornerSize == 4) Gl.GL_UNSIGNED_INT else Gl.GL_UNSIGNED_SHORT
        Gl.glDrawElements(Gl.GL_TRIANGLES, count, kind, first * about.cornerSize)
    }

    /** Comes before the first thing of a picture. */
    fun begin() {
        Gl.glEnable(Gl.GL_DEPTH_TEST)
        Gl.glDepthFunc(Gl.GL_LEQUAL)
        Gl.glFrontFace(Gl.GL_CW)
        Gl.glVertexAttrib4f(TINT, 1f, 1f, 1f, 1f) // for meshes without colors
        Gl.glVertexAttrib4f(NORMAL, 0f, 1f, 0f, 0f) // for those that don't say which way they face
        Gl.glVertexAttrib4f(WEIGHTS, 1f, 0f, 0f, 0f) // and for those where each point has only one bone
    }

    /** What comes next doesn't expect any of this. */
    fun end() {
        Gl.glBindVertexArray(0)
        Gl.glColorMask(true, true, true, true)
        Gl.glDepthMask(true)
        Gl.glDisable(Gl.GL_CULL_FACE)
        Gl.glDisable(Gl.GL_DEPTH_TEST)
    }

    /** Drops what this put on the graphics chip. The phone closes the whole context instead. */
    fun release() {
        if (released) return
        released = true
        val textures = uploaded.values.toIntArray()
        if (textures.isNotEmpty()) Gl.glDeleteTextures(textures.size, textures, 0)
        val arrays = points.values.toIntArray()
        if (arrays.isNotEmpty()) Gl.glDeleteVertexArrays(arrays.size, arrays, 0)
        if (buffers.isNotEmpty()) Gl.glDeleteBuffers(buffers.size, buffers.toIntArray(), 0)
        programs.values.forEach { it.delete() }
        programs.clear()
    }

    /**
     * Says how the next thing goes over what is there.
     *
     * @param blend with Unity's numbers, or null if it covers everything
     * @param cull which side can't be seen, with Unity's numbers
     * @param shows whether it is painted at all, or only keeps others from being painted behind it
     * @param isFlat it can't hide what is painted later
     */
    fun mix(
        blend: List<Int>?,
        cull: Int,
        shows: Boolean,
        isFlat: Boolean,
    ) {
        Gl.glColorMask(shows, shows, shows, shows)
        Gl.glDepthMask(!isFlat)
        if (blend == null) {
            Gl.glDisable(Gl.GL_BLEND)
        } else {
            Gl.glEnable(Gl.GL_BLEND)
            val (source, target, sourceAlpha, targetAlpha) = blend.map(BLENDING::get)
            Gl.glBlendFuncSeparate(source, target, sourceAlpha, targetAlpha)
        }
        if (cull == ModelThing.BACK || cull == ModelThing.FRONT) {
            Gl.glEnable(Gl.GL_CULL_FACE)
            Gl.glCullFace(if (cull == ModelThing.FRONT) Gl.GL_FRONT else Gl.GL_BACK)
        } else {
            Gl.glDisable(Gl.GL_CULL_FACE)
        }
    }

    private fun upload(texture: LoadedPixels): Int {
        fun edge(tiles: Boolean) = if (tiles) Gl.GL_REPEAT else Gl.GL_CLAMP_TO_EDGE
        val name = glName(Gl::glGenTextures)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, name)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_S, edge(texture.source.tilesAcross))
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_T, edge(texture.source.tilesUp))
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MIN_FILTER, Gl.GL_LINEAR_MIPMAP_LINEAR)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MAG_FILTER, Gl.GL_LINEAR)
        Gl.glTexImage2D(
            Gl.GL_TEXTURE_2D,
            0,
            Gl.GL_RGBA8,
            texture.source.width,
            texture.source.height,
            0,
            Gl.GL_RGBA,
            Gl.GL_UNSIGNED_BYTE,
            texture.pixels,
        )
        Gl.glGenerateMipmap(Gl.GL_TEXTURE_2D)
        return name
    }

    private fun upload(points: ModelPoints): Int {
        val name = glName(Gl::glGenVertexArrays)
        Gl.glBindVertexArray(name)
        fill(Gl.GL_ARRAY_BUFFER, points.points)
        fill(Gl.GL_ELEMENT_ARRAY_BUFFER, points.corners)
        val mesh = points.mesh
        numbers(AT, 3, mesh.at)
        numbers(UV, 2, mesh.uv)
        numbers(UV2, 2, mesh.uv2)
        numbers(TINT, 4, mesh.tint)
        numbers(NUMBER, 1, mesh.number)
        numbers(NORMAL, 3, mesh.normal)
        numbers(WEIGHTS, mesh.weights?.last() ?: 0, mesh.weights)
        mesh.holders?.let { (start, size, next, count) ->
            Gl.glEnableVertexAttribArray(HOLDERS)
            Gl.glVertexAttribPointer(HOLDERS, count, WHOLE.getValue(size), false, next, start)
        }
        Gl.glBindVertexArray(0)
        return name
    }

    private fun fill(
        kind: Int,
        bytes: ByteArray,
    ) {
        val name = glName(Gl::glGenBuffers).also { buffers += it }
        Gl.glBindBuffer(kind, name)
        Gl.glBufferData(kind, bytes, Gl.GL_STATIC_DRAW)
    }

    private fun numbers(
        place: Int,
        count: Int,
        about: List<Int>?,
    ) {
        val (start, size, next) = about ?: return
        Gl.glEnableVertexAttribArray(place)
        when (size) {
            4 -> Gl.glVertexAttribPointer(place, count, Gl.GL_FLOAT, false, next, start)
            2 -> Gl.glVertexAttribPointer(place, count, Gl.GL_HALF_FLOAT, false, next, start)
            else -> Gl.glVertexAttribPointer(place, count, Gl.GL_UNSIGNED_BYTE, true, next, start)
        }
    }

    companion object {
        // Like in ModelProgram.VERTEX.
        const val AT = 0
        const val UV = 1
        private const val UV2 = 2
        const val TINT = 3
        private const val NUMBER = 4
        const val NORMAL = 5
        private const val WEIGHTS = 6
        private const val HOLDERS = 7

        /** The kinds of whole numbers, by how many bytes they have. */
        private val WHOLE = mapOf(1 to Gl.GL_UNSIGNED_BYTE, 2 to Gl.GL_UNSIGNED_SHORT, 4 to Gl.GL_UNSIGNED_INT)

        /** By Unity's numbers for them. */
        private val BLENDING =
            listOf(
                Gl.GL_ZERO,
                Gl.GL_ONE,
                Gl.GL_DST_COLOR,
                Gl.GL_SRC_COLOR,
                Gl.GL_ONE_MINUS_DST_COLOR,
                Gl.GL_SRC_ALPHA,
                Gl.GL_ONE_MINUS_SRC_COLOR,
                Gl.GL_DST_ALPHA,
                Gl.GL_ONE_MINUS_DST_ALPHA,
                Gl.GL_SRC_ALPHA_SATURATE,
                Gl.GL_ONE_MINUS_SRC_ALPHA,
            )
    }
}

/** A program with the places of its numbers. */
class GlProgram(
    vertex: String,
    fragment: String,
) {
    private val name = glProgram(vertex, fragment)

    /** By its name: where a number is, and what kind it has. */
    private val numbers: Map<String, Pair<Int, Int>>

    init {
        val count = IntArray(1)
        Gl.glGetProgramiv(name, Gl.GL_ACTIVE_UNIFORMS, count, 0)
        numbers =
            (0 until count[0]).associate { i ->
                val size = IntArray(1)
                val kind = IntArray(1) // Android can't put both into one array.
                val own = Gl.glGetActiveUniform(name, i, size, 0, kind, 0).removeSuffix("[0]")
                own to (Gl.glGetUniformLocation(name, own) to kind[0])
            }
    }

    fun use() = Gl.glUseProgram(name)

    /** OpenGL doesn't mind numbers for a place that isn't there. */
    fun place(what: String): Int = numbers[what]?.first ?: -1

    /** The program doesn't have to use all numbers that there are. */
    fun set(
        what: String,
        values: FloatArray,
    ) {
        val (place, kind) = numbers[what] ?: return
        when (kind) {
            Gl.GL_FLOAT_VEC4 -> Gl.glUniform4fv(place, values.size / 4, values, 0)
            Gl.GL_FLOAT_VEC3 -> Gl.glUniform3fv(place, values.size / 3, values, 0)
            Gl.GL_FLOAT_VEC2 -> Gl.glUniform2fv(place, values.size / 2, values, 0)
            else -> Gl.glUniform1fv(place, values.size, values, 0)
        }
    }

    fun texture(
        what: String,
        unit: Int,
        texture: Int,
    ) {
        Gl.glActiveTexture(Gl.GL_TEXTURE0 + unit)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, texture)
        Gl.glUniform1i(place(what), unit)
    }

    fun delete() = Gl.glDeleteProgram(name)
}
