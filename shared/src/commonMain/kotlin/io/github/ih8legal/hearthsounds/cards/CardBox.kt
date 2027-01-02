package io.github.ih8legal.hearthsounds.cards

/** The part of the game's space that a picture of a card shows. */
class CardBox private constructor(
    val left: Float,
    val bottom: Float,
    val width: Float,
    /** Its width compared with its height. */
    val ratio: Float = RATIO,
) {
    val height = width / ratio

    /** Whether something is in here that reaches from one place to another, to the right and up. */
    fun shows(
        from: Float,
        to: Float,
        low: Float,
        high: Float,
    ) = from < left + width && to > left && low < bottom + height && high > bottom

    companion object {
        /** The [ratio] of every picture of a card. */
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

        /** The same for the opponent's hero and weapon. */
        val FOES_SEAT = CardBox(-3.18f, 3.54f, 6.4f)
        val FOES_WEAPON_SEAT = CardBox(-5.09f, 3.54f, 6.4f)

        /** All of the board around the player's hero. Below it is as much of the table as every board has. */
        val BOARD = CardBox(-8.5f, -3.45f, 17f, ratio = 17 / 13f)

        fun of(kind: String): CardBox =
            when (kind) {
                CardFace.PORTRAIT -> PORTRAIT
                CardFace.TOKEN, CardFace.SITE, CardFace.WIELDED -> TOKEN
                else -> CARD
            }
    }
}
