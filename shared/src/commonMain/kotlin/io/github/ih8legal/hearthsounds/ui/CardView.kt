package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import io.github.ih8legal.hearthsounds.art.ArtVersion
import io.github.ih8legal.hearthsounds.art.canDrawLooks
import io.github.ih8legal.hearthsounds.cards.becomesHero
import io.github.ih8legal.hearthsounds.cards.isBoss
import io.github.ih8legal.hearthsounds.cards.isSkin
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.art
import io.github.ih8legal.hearthsounds.resources.diamond_card
import io.github.ih8legal.hearthsounds.resources.boss
import io.github.ih8legal.hearthsounds.resources.golden_art
import io.github.ih8legal.hearthsounds.resources.golden_card
import io.github.ih8legal.hearthsounds.resources.golden_hero
import io.github.ih8legal.hearthsounds.resources.hero
import io.github.ih8legal.hearthsounds.resources.signature_art
import io.github.ih8legal.hearthsounds.resources.whole_card
import org.jetbrains.compose.resources.StringResource
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The art is cropped to a little wider than it is high. Signature art is a tall picture, so it gets more height. */
internal const val WIDE_ART = 1.08f
internal const val TALL_ART = 0.8f

/** A whole card doesn't use the full width, so that the page still starts on the screen. */
internal const val WHOLE_ART = 0.87f

/** The ways to look at a card, in the order in which they are offered. */
enum class CardView(
    val version: ArtVersion,
    /** The card itself, or only its art. */
    val isWhole: Boolean,
    val label: StringResource,
) {
    CARD(ArtVersion.NORMAL, isWhole = true, Res.string.whole_card),
    GOLDEN_CARD(ArtVersion.GOLDEN, isWhole = true, Res.string.golden_card),
    DIAMOND_CARD(ArtVersion.DIAMOND, isWhole = true, Res.string.diamond_card),

    /** What someone who plays it looks like then. */
    HERO(ArtVersion.NORMAL, isWhole = true, Res.string.hero),
    ART(ArtVersion.NORMAL, isWhole = false, Res.string.art),
    GOLDEN_ART(ArtVersion.GOLDEN, isWhole = false, Res.string.golden_art),
    SIGNATURE_ART(ArtVersion.SIGNATURE, isWhole = false, Res.string.signature_art),
}

/** What a view of a card is called. Most heroes aren't on a card, but they come in the same two ways. */
fun Card.nameOf(view: CardView): StringResource =
    when (view) {
        CardView.CARD if isBoss -> Res.string.boss
        CardView.CARD if isSkin -> Res.string.hero
        CardView.GOLDEN_CARD if isSkin -> Res.string.golden_hero
        else -> view.label
    }

/** What there is to see of a card. Whole and diamond views stay out where nothing can draw them. */
fun Card.views(details: Boolean): List<CardView> {
    if (!details) return listOf(CardView.ART)
    val versions = ArtVersion.of(this).filter { canDrawLooks || it == ArtVersion.NORMAL || it == ArtVersion.DIAMOND }
    return CardView.entries.filter {
        when (it) {
            CardView.HERO -> becomesHero
            else -> it.version in versions
        }
    }
}

/** How wide the picture is for its height. */
internal val CardView.proportions: Float
    get() =
        when {
            isWhole -> WHOLE_ART
            version == ArtVersion.SIGNATURE -> TALL_ART
            else -> WIDE_ART
        }

/** What has to do with whole cards keeps its size while there is less room for it. */
fun Modifier.asHighAsForACard(): Modifier = wrapContentHeight(Alignment.Top, unbounded = true).fillMaxWidth().aspectRatio(WHOLE_ART)

/** Makes it as high as the picture that is shown needs it. On the way to the next one it gets there step by step. */
internal fun Modifier.fitting(
    views: List<CardView>,
    pager: PagerState,
): Modifier =
    layout { content, room ->
        val place = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, views.lastIndex.toFloat())
        val (before, after) = views[place.toInt()] to views[ceil(place).toInt()]
        val height = (room.maxWidth / lerp(before.proportions, after.proportions, place % 1)).roundToInt()
        val placed = content.measure(Constraints.fixed(room.maxWidth, height))
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }
