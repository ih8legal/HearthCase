package io.github.ih8legal.hearthsounds.cards

import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex

/**
 * What cards look like once they were put on the board. What lies there has its art in the same place as the card, and as
 * large, so that nothing has to move when one turns into the other. Lengths are in the game's unit, see [CardBox].
 *
 * @property kind of the frame around it, see [CardFace]
 * @property box what a picture of it shows
 * @property wide how far it reaches from its middle, to the left and right
 * @property low the same for its lower edge, and [high] for the upper one
 * @property isRound if it is an oval
 * @property inScenes how large the game shows it in the scenes in which it comes into play, compared with what it is made of
 * @property aside how far it lies to the right of the middle of these scenes, and above it
 * @param here where its art is, if all of that were to be seen
 * @param onCard the same for the card
 */
enum class BoardLook(
    val kind: String,
    val box: CardBox,
    val wide: Float,
    val low: Float,
    val high: Float,
    val isRound: Boolean,
    val inScenes: Float,
    val aside: Pair<Float, Float>,
    here: Art,
    onCard: Art,
) {
    MINION(CardFace.TOKEN, CardBox.TOKEN, 0.75f, -0.97f, 1.05f, true, 0.92f, 0f to 0f, Art(-0.889f, -0.877f, 1.839f), Art(-0.873f, -0.222f, 1.727f)),
    LOCATION(CardFace.SITE, CardBox.TOKEN, 0.8f, -0.97f, 0.97f, false, 1f, 0f to 0f, Art(-1.09f, -1.032f, 2.165f), Art(-0.947f, -0.127f, 1.868f)),

    /** In these scenes the frame around a hero is another one, a bit smaller and lower. */
    HERO(CardFace.PORTRAIT, CardBox.PORTRAIT, 0.95f, -0.77f, 1.35f, false, 0.908f, 0.019f to -0.245f, Art(-0.877f, -0.582f, 1.714f), Art(-0.66f, 0.064f, 1.302f)),
    WEAPON(CardFace.WIELDED, CardBox.TOKEN, 0.93f, -0.8f, 0.84f, true, 1f, 0f to 0f, Art(-0.681f, -0.667f, 1.385f), Art(-0.705f, -0.059f, 1.436f)),
    ;

    /** Where it lies on the page, for its art to be right on top of the card's. */
    val spot = (onCard.width / here.width).let { Spot(it, onCard.left - here.left * it, onCard.bottom - here.bottom * it) }

    /**
     * @property size how large it is, compared with the card
     * @property right how far its middle is to the right of the card's, like [up]
     */
    class Spot(
        val size: Float,
        val right: Float,
        val up: Float,
    )

    /** It is as high as it is wide. */
    private class Art(
        val left: Float,
        val bottom: Float,
        val width: Float,
    )
}

/** What this turns into once it is put on the board, or null if it isn't, such as a spell. */
val Card.boardLook: BoardLook?
    get() =
        when {
            type == "MINION" -> BoardLook.MINION
            type == "LOCATION" -> BoardLook.LOCATION
            type == "WEAPON" -> BoardLook.WEAPON
            becomesHero -> BoardLook.HERO
            else -> null
        }

/** The hero that someone usually starts with who plays this card. */
private fun CardIndex.firstHero(card: Card): Card? = card.classes.firstNotNullOfOrNull { name -> firstHeroes.find { it.classes == listOf(name) } }

private fun CardIndex.owner(weapon: Card): Card? = weapon.owner?.let(::card)

/** The weapons of a hero, or the hero who has a weapon. */
fun CardIndex.belongingTo(card: Card): List<Card> = if (card.type == "HERO") cards.filter { it.owner == card.id } else listOfNotNull(owner(card))

private val CardIndex.firstHeroes get() = cards.filter { FIRST_HERO.matches(it.id) }

/** The one that a hero card makes another one. Some can be played by all classes. */
fun CardIndex.heroBefore(card: Card): Card? = if (card.becomesHero) firstHero(card) ?: firstHeroes.minByOrNull { it.id } else null

private val FIRST_HERO = Regex("HERO_\\d\\d")

/**
 * The places of the game's board that aren't for minions. There are pictures of the board around them.
 *
 * @property box what these show. Where the hero or the weapon goes is in the middle of the game's space.
 * @property fromHero how far to the right of the player's hero it is
 * @property above how far it is above that
 */
enum class Seat(
    val box: CardBox,
    val fromHero: Float,
    val above: Float = 0f,
) {
    HERO(CardBox.SEAT, 0f),
    WEAPON(CardBox.WEAPON_SEAT, -WEAPON_FROM_HERO),

    /** Those of the opponent, which is who all NPCs are. */
    FOES_HERO(CardBox.FOES_SEAT, 0.02f, 7.14f),
    FOES_WEAPON(CardBox.FOES_WEAPON_SEAT, 0.02f - WEAPON_FROM_HERO, 7.14f),
}

/** How far to the right of a weapon its hero is, on both sides. */
private const val WEAPON_FROM_HERO = 1.91f

/** Heroes and weapons have their own places on the board. All others lie where the minions do. */
val Card.seat: Seat?
    get() =
        when (type) {
            "HERO" -> if (place != null) Seat.FOES_HERO else Seat.HERO
            "WEAPON" -> if (place != null) Seat.FOES_WEAPON else Seat.WEAPON
            else -> null
        }

/**
 * Something that is on the board already when a card gets there.
 *
 * @property right how far to the right of the card's own place it is, in the game's unit
 * @property leaves if the card takes its place
 */
class Standing(
    val card: Card,
    val look: BoardLook,
    val right: Float,
    val leaves: Boolean,
)

/**
 * Cards of a class find its usual hero there, and an NPC's weapon finds the one who has it. A weapon has an empty place, and so
 * has a hero that somebody starts with.
 */
fun CardIndex.standing(card: Card): List<Standing> =
    when (card.boardLook) {
        BoardLook.HERO -> listOfNotNull(heroBefore(card)?.let { Standing(it, BoardLook.HERO, 0f, leaves = true) })
        BoardLook.WEAPON ->
            listOfNotNull((owner(card) ?: firstHero(card))?.let { Standing(it, BoardLook.HERO, WEAPON_FROM_HERO, leaves = false) })
        else -> emptyList()
    }
