package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.data.GameFile
import io.github.ih8legal.hearthsounds.models.ModelMesh
import io.github.ih8legal.hearthsounds.models.ModelPaint
import io.github.ih8legal.hearthsounds.models.ModelParts
import io.github.ih8legal.hearthsounds.models.ModelThing
import io.github.ih8legal.hearthsounds.models.Numbers
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.hypot
import kotlin.math.min

/**
 * How one of the best minions comes into play, or a card that makes someone another hero. Made by tools/entrances.py, which explains what is in here. Its times are
 * in seconds, and its places are around the middle of the minion's place: to the right, up from the board, and away from
 * us.
 */
@Serializable
class Entrance(
    override val servers: List<String>,
    override val files: List<GameFile>,
    override val pieces: List<List<Int>>,
    override val textures: List<List<Int>>,
    override val meshes: List<ModelMesh>,
    /** After this, nothing is left of it. */
    val length: Float,
    /** When the minion is in its place, and nothing moves it any longer. */
    val lands: Float,
    val card: MinionPath,
    /** How far everything is moved about. */
    val shake: Numbers? = null,
    /** What everything around the minion is multiplied with: red, green and blue. */
    val shade: Numbers? = null,
    /** What to take pictures of before anything is painted. Things have them as textures: the first one is number -1. */
    val films: List<HiddenPicture> = emptyList(),
    /** What to paint, the first things first. Those that are on hidden pictures come before all others. */
    val things: List<EntranceThing>,
) : ModelParts {
    /** From then on there isn't much to see any longer, even if something is still burning out. */
    val isOver: Float get() = min(lands + STAYS, length - ENDS).coerceAtLeast(lands + LEAST)

    /** When a new hero is where the one before was, for good. Until then that one is still there. */
    val replaces: Double
        get() =
            generateSequence(0.0) { it + STEP }
                .takeWhile { it < length }
                .lastOrNull { !card.isThere(it) || card.place(it).let { place -> hypot(place[3], place[11]) } > ASIDE }
                ?.let { it + STEP } ?: 0.0

    val usedTextures: Set<Int> get() = things.flatMapTo(mutableSetOf()) { thing -> thing.paint.textures.filter { it >= 0 } }

    val usedMeshes: Set<Int> get() = things.mapNotNullTo(mutableSetOf()) { thing -> thing.mesh?.takeIf { it >= 0 } }
}

/** For so many seconds after it has landed, the minion stays, and so many are left then. It always stays for a moment. */
private const val STAYS = 2f
private const val LEAST = 0.8f
private const val ENDS = 0.4f

/** How far from its place a hero isn't there yet, and after how many seconds to look again. */
private const val ASIDE = 0.7f
private const val STEP = 1 / 30.0

/** What is loaded for one entrance. The phone and the website each keep their own pictures of the minion. */
interface PlayedEntrance {
    val entrance: Entrance
    val look: BoardLook
}

/** Where the minion is. */
@Serializable
class MinionPath(
    private val at: Numbers,
    @SerialName("when") private val times: List<List<Float>>? = null,
) {
    fun isThere(moment: Double): Boolean = times.has(moment)

    fun place(moment: Double): FloatArray = at.at(moment)
}

/** Something that an entrance paints: a mesh, or particles. */
@Serializable
class EntranceThing(
    /** If this is one of those below, it isn't in the list. Particles without one are squares. */
    val mesh: Int? = null,
    val piece: Int = 0,
    private val at: Numbers,
    val paint: ModelPaint,
    /** How it goes over what is there, with Unity's numbers: source, destination, and the same for alpha. */
    val blend: List<Int>? = null,
    /** Which side can't be seen, with Unity's numbers. */
    val cull: Int = ModelThing.BACK,
    /** It can't hide what is painted later. */
    val flat: Boolean = false,
    @SerialName("when") private val times: List<List<Float>>? = null,
    val system: ParticleSystem? = null,
    val face: ParticleFace? = null,
    /** From, until there are no new particles, and until all of them are gone. */
    val plays: List<Float?>? = null,
    /** The particles that begin where these ones do, or where they die. */
    val subs: List<SubSystem> = emptyList(),
    /** This is what the particles of another thing leave behind, and that is its number. */
    val follows: Int? = null,
    /** The matrices of the bones that hold the mesh, or null for the ones that hold nothing. */
    val bones: List<Numbers?>? = null,
    /** The number of the hidden picture that it is on, if it can't be seen otherwise. */
    val film: Int? = null,
) {
    fun isThere(moment: Double): Boolean = times.has(moment)

    fun place(moment: Double): FloatArray = at.at(moment)

    companion object {
        /** A square that stands on the board, one unit wide. */
        const val SQUARE = -1

        /** One that lies on it, ten units wide. */
        const val FLAT_SQUARE = -2

        /** A ball that is one unit wide. */
        const val BALL = -3
    }
}

private fun List<List<Float>>?.has(moment: Double) = this?.any { (from, to) -> moment >= from && moment < to } ?: true
