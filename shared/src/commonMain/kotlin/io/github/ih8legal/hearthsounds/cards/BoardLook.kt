package io.github.ih8legal.hearthsounds.cards

import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex

/**
 * What cards look like once they were put on the board. They are shown larger there than in the game: about as large as the
 * card, which takes their place later. That goes unnoticed if both have the same art in the same place while they change.
 * Lengths are in the game's unit, see [CardBox].
 *
 * @property kind of the frame around it, see [CardFace]
 * @property box what a picture of it shows
 * @property wide how far it reaches from its middle, to the left and right
 * @property low the same for its lower edge, and [high] for the upper one
 * @property isRound if it is an oval
 * @property inScenes how large the game shows it in the scenes in which it comes into play, compared with what it is made of
 * @property aside how far it lies to the right of the middle of these scenes, and above it
 * @param size how much larger it is shown than the card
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
    private val size: Float,
    here: Art,
    onCard: Art,
) {
    MINION(CardFace.TOKEN, CardBox.TOKEN, 0.75f, -0.97f, 1.05f, true, 0.92f, 0f to 0f, 1.1f, Art(-0.889f, -0.877f, 1.839f), Art(-0.873f, -0.222f, 1.727f)),
    LOCATION(CardFace.SITE, CardBox.TOKEN, 0.8f, -0.97f, 0.97f, false, 1f, 0f to 0f, 1.15f, Art(-1.09f, -1.032f, 2.165f), Art(-0.947f, -0.127f, 1.868f)),

    /** In these scenes the frame around a hero is another one, a bit smaller and lower. */
    HERO(CardFace.PORTRAIT, CardBox.PORTRAIT, 0.95f, -0.77f, 1.35f, false, 0.908f, 0.019f to -0.245f, 0.8f, Art(-0.877f, -0.582f, 1.714f), Art(-0.66f, 0.064f, 1.302f)),
    WEAPON(CardFace.WIELDED, CardBox.TOKEN, 0.93f, -0.8f, 0.84f, true, 1f, 0f to 0f, 1.2f, Art(-0.681f, -0.667f, 1.385f), Art(-0.705f, -0.059f, 1.436f)),
    ;

    /** Where it has to be for its art to be right on top of the card's. */
    private val asCard = (onCard.width / here.width).let { Spot(it, onCard.left - here.left * it, onCard.bottom - here.bottom * it) }

    /** @param change 0 while it lies on the board, and 1 when it is where the card is */
    fun at(change: Float): Spot =
        Spot(
            size + (asCard.size - size) * change,
            asCard.right * change,
            MIDDLE + (asCard.up - MIDDLE) * change,
        )

    /** Where the card has to be then, so that both still have their art in the same place. */
    fun card(change: Float): Spot {
        val now = at(change)
        val larger = now.size / asCard.size
        return Spot(larger, now.right - asCard.right * larger, now.up - asCard.up * larger)
    }

    /**
     * @property size how large something is
     * @property right how far its middle is moved to the right of the card's, like [up]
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

    companion object {
        /** More of a card is above its middle than below. This is halfway between its edges. */
        val MIDDLE = with(CardBox.CARD) { bottom + height / 2 }
    }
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

/** The hero that someone usually starts with who plays this card, which makes them another one. */
fun CardIndex.heroBefore(card: Card): Card? {
    if (!card.becomesHero) return null
    val heroes = cards.filter { FIRST_HERO.matches(it.id) }
    // Some can be played by several classes, or by all.
    return card.classes.firstNotNullOfOrNull { name -> heroes.find { it.classes == listOf(name) } } ?: heroes.minByOrNull { it.id }
}

private val FIRST_HERO = Regex("HERO_\\d\\d")
