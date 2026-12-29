package io.github.ih8legal.hearthsounds.models

import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.LoadedPixels
import io.github.ih8legal.hearthsounds.cards.checkGl

/** Paints a scene into whatever OpenGL draws to at the time. It belongs to the thread and the context that make it. */
class ModelPainter(
    private val model: Model,
    textures: Map<Int, LoadedPixels>,
    private val meshes: Map<Int, ModelPoints>,
) {
    private val gl = GlThings(textures, meshes)
    private val things = model.things.map(::PaintedThing)

    init {
        checkGl()
    }

    /** @param seconds how long it has been shown */
    fun paint(
        moment: Double,
        seconds: Double,
    ) {
        gl.begin()
        for (thing in things) if (thing.about.isThere(moment)) thing.paint(moment, seconds)
        gl.end()
    }

    /** Drops the textures, meshes and programs. The phone's context going away does this on its own. */
    fun close() = gl.release()

    private inner class PaintedThing(
        val about: ModelThing,
    ) {
        private val paints = gl.paints(about.paint)
        private val program = gl.program(paints)
        private val recording = about.recording?.let(model.recordings::get)
        private val mesh = meshes.getValue(about.mesh).mesh

        fun paint(
            moment: Double,
            seconds: Double,
        ) {
            program.use()
            val place = about.place(moment, seconds)
            for (row in 0 until 3) program.set("place$row", place.copyOfRange(row * 4, row * 4 + 4))
            val (middle, height, size) = model.view
            program.set("view", floatArrayOf(2 / size, -2 * middle / size, 2 / size, -2 * height / size))
            program.set("tone", WHITE)
            program.set("veil", WHITE)
            program.set("near", floatArrayOf(0f))
            program.set("deep", DEEP)
            gl.fill(program, paints, moment, seconds, recording?.texture)
            if (recording != null) {
                val source = gl.source(recording.texture)
                val rows = (recording.points * recording.frames + source.width - 1) / source.width
                Gl.glUniform4i(program.place("tape"), recording.points, source.width, source.height, rows + 1)
                val (frame, next, between) = recording.at(moment)
                Gl.glUniform2i(program.place("frames"), frame, next)
                program.set("between", floatArrayOf(between))
            }
            gl.mix(about.blend, about.cull, shows = !about.paint.cuts, isFlat = about.flat)
            gl.draw(about.mesh, mesh, about.piece)
        }
    }

    private companion object {
        val WHITE = floatArrayOf(1f, 1f, 1f, 1f)

        /** No scene is higher or deeper than this. */
        val DEEP = floatArrayOf(16f)
    }
}
