package io.github.ih8legal.hearthsounds.cards

/** The part of the game's space that a picture of a card shows. */
class CardBox private constructor(
    val left: Float,
    val bottom: Float,
    val width: Float,
) {
    val height = width / RATIO

    companion object {
        /** The width of a picture compared with its height. */
        const val RATIO = 0.714f

        /** Every kind of card fits in here with everything that sticks out of it, except for diamond cards. */
        val CARD = CardBox(-1.2f, -1.5f, 2.42f)

        /** Their frame reaches further down, and what stands out of it not as far up. */
        val DIAMOND = CardBox(-1.2f, -1.61f, 2.42f)

        /** The frames around heroes on the board are smaller. */
        val PORTRAIT = CardBox(-1.03f, -1.13f, 2.02f)

        /** So are minions, locations and weapons on the board. */
        val TOKEN = CardBox(-1.1f, -1.5f, 2.2f)

        /** The board around the player's hero, with room for what comes from above, and around the weapon next to it. */
        val SEAT = CardBox(-3.2f, -3.6f, 6.4f)
        val WEAPON_SEAT = CardBox(-5.11f, -3.6f, 6.4f)

        fun of(kind: String): CardBox =
            when (kind) {
                CardFace.PORTRAIT -> PORTRAIT
                CardFace.TOKEN, CardFace.SITE, CardFace.WIELDED -> TOKEN
                else -> CARD
            }
    }
}
