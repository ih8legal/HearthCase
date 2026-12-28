package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.models.ModelMesh
import io.github.ih8legal.hearthsounds.models.ModelPoints
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The meshes that no file has, because everything that is made with Unity knows them. */
object UnityMeshes {
    val all: Map<Int, ModelPoints> by lazy {
        mapOf(
            EntranceThing.SQUARE to square(0.5f, isFlat = false),
            EntranceThing.FLAT_SQUARE to square(5f, isFlat = true),
            EntranceThing.BALL to ball(),
        )
    }

    private fun square(
        half: Float,
        isFlat: Boolean,
    ): ModelPoints {
        val points =
            (0..3).map {
                val (right, up) = it % 2 to it / 2
                val (x, y) = (right * 2 - 1) * half to (up * 2 - 1) * half
                if (isFlat) {
                    floatArrayOf(x, 0f, y, 1f - right, 1f - up, 0f, 1f, 0f)
                } else {
                    floatArrayOf(x, y, 0f, right.toFloat(), up.toFloat(), 0f, 0f, -1f)
                }
            }
        return mesh(points, listOf(0, 2, 1, 1, 2, 3))
    }

    /** It is one unit wide. Its texture goes once around it, and from its lowest point to its highest one. */
    private fun ball(): ModelPoints {
        val points =
            (0..ROWS).flatMap { row ->
                (0..COLUMNS).map { column ->
                    val (right, up) = column.toFloat() / COLUMNS to row.toFloat() / ROWS
                    val (around, high) = 2 * PI.toFloat() * right to PI.toFloat() * (up - 0.5f)
                    val (x, y, z) = Triple(cos(around) * cos(high), sin(high), sin(around) * cos(high))
                    floatArrayOf(x / 2, y / 2, z / 2, right, up, x, y, z)
                }
            }
        val corners =
            (0 until ROWS).flatMap { row ->
                (0 until COLUMNS).flatMap { column ->
                    val low = row * (COLUMNS + 1) + column
                    val high = low + COLUMNS + 1
                    listOf(low, high, low + 1, low + 1, high, high + 1)
                }
            }
        return mesh(points, corners)
    }

    /**
     * @param points each has its place, the one on the texture, and which way it faces
     * @param corners each three of them go around like a clock if they are seen from the front
     */
    private fun mesh(
        points: List<FloatArray>,
        corners: List<Int>,
    ): ModelPoints {
        val mesh =
            ModelMesh(
                points = listOf(0, 0, points.size * POINT, points.size),
                corners = listOf(0, 0, 2),
                pieces = listOf(listOf(0, corners.size)),
                at = listOf(0, 4, POINT),
                uv = listOf(12, 4, POINT),
                normal = listOf(20, 4, POINT),
            )
        return ModelPoints(mesh, littleEndian(points), shorts(corners))
    }

    /** The same order a phone's native buffer uses. */
    private fun littleEndian(points: List<FloatArray>): ByteArray {
        val bytes = ByteArray(points.sumOf { it.size } * 4)
        var at = 0
        for (point in points) {
            for (number in point) {
                val bits = number.toRawBits()
                bytes[at] = bits.toByte()
                bytes[at + 1] = (bits ushr 8).toByte()
                bytes[at + 2] = (bits ushr 16).toByte()
                bytes[at + 3] = (bits ushr 24).toByte()
                at += 4
            }
        }
        return bytes
    }

    private fun shorts(corners: List<Int>): ByteArray {
        val bytes = ByteArray(corners.size * 2)
        corners.forEachIndexed { i, corner ->
            bytes[i * 2] = corner.toByte()
            bytes[i * 2 + 1] = (corner ushr 8).toByte()
        }
        return bytes
    }

    private const val ROWS = 16
    private const val COLUMNS = 24

    /** The bytes for one point. */
    private const val POINT = 32
}
