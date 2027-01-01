package io.github.ih8legal.hearthsounds.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.boardLook
import io.github.ih8legal.hearthsounds.cards.isSkin
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.landing.Dust
import io.github.ih8legal.hearthsounds.landing.Flight
import io.github.ih8legal.hearthsounds.landing.Landing
import io.github.ih8legal.hearthsounds.landing.Puff
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** How far above the page the eye is, in the game's unit. A card grows on its way up because it comes closer. */
private const val EYE = 16f

/** How far a shadow moves away from its card for each unit of height, to the right and down. */
private val LIGHT = Offset(0.12f, 0.16f)

/** How wide the cracks are that an expensive card makes, in the same unit. */
private const val CRACKS = 6.6f

/** How much of their light is added to the board. With all of it, their middle would be a white spot around the minion. */
private const val LIGHT_OF_CRACKS = 0.6f

/**
 * A card that was just picked in the library. Like in the game, what is put on the board rises, turns into what it is there,
 * and comes down hard on its page. After a moment it turns back into the card. Other cards only go there, but they wait in
 * the air for their sound as well. The best minions and weapons, and heroes that replace another one, come into play in
 * their own way: they only fly to the board, and burn away there when that starts.
 *
 * @property from its place in the library, on the whole screen, or null if it should just be there
 * @param waits if its sound has to be loaded before it can land
 * @param hasBoard if there will be a board on its page. Nothing can land on that before it is there.
 */
@Stable
class Arrival(
    val card: Card,
    val from: Rect?,
    waits: Boolean = false,
    hasBoard: Boolean = false,
) {
    /** What it turns into on the board, if it is put there. */
    val look = card.boardLook.takeIf { from != null }

    /** Its own way to come into play, if it has one. This is gone when it is over, or if it couldn't be loaded in time. */
    var own by mutableStateOf(if (look != null) makeOwnEntrance.make(card) else null)

    /** Whether the card only goes to its page, and burns away there when its own entrance starts. */
    internal val burns = own != null

    /** Whether it is there. Only then it starts to burn. */
    var isInPlace by mutableStateOf(!burns)

    /**
     * For how many seconds it may wait for that entrance. Kept from the start, because the entrance can be given up
     * while the card is still waiting, and the wait has to stay the same.
     */
    internal val entrancePatience = own?.patience ?: 0f

    /** How much of it has burnt, from 0 to 1, and how much it glows before that. */
    var burnt by mutableFloatStateOf(0f)
    var heat by mutableFloatStateOf(0f)

    /** How it lands, if it does. */
    val landing =
        when {
            from == null || burns -> null
            // A hero that somebody starts with falls into the empty place.
            look == null -> Landing.MEDIUM.takeIf { card.isSkin }
            look == BoardLook.HERO -> Landing.HEAVY
            else -> Landing.of(card.type, card.cost)
        }

    /** Whether its sound belongs to a moment on the screen. It would seem odd much later than that. */
    val needsSoundInTime = landing != null || burns

    /** Whether the picture of what it turns into is there. */
    var hasToken by mutableStateOf(look == null)

    /** The same for a weapon's frame, which is in front of its doors. */
    var hasFrame by mutableStateOf(look != BoardLook.WEAPON || burns)

    /** How far that has turned back into the card since it has landed, from 0 to 1. */
    var back by mutableFloatStateOf(if (landing != null && look != null) 0f else 1f)

    /** Whether its sound can be played now, if there is any. An entrance of its own also starts without it after a moment. */
    var hasSound by mutableStateOf(!waits)

    /** Whether the board is there, or can't be loaded. */
    var hasGround by mutableStateOf(!hasBoard)

    /** Whether somebody doesn't want to wait. Then the card is just there, even if it could come into play in its own way. */
    var isHurried by mutableStateOf(false)

    /** Whether it may come down, or burn. Before that it hangs above its place, or glows there, but not for long. */
    val mayLand: Boolean get() = isHurried || (hasSound && hasGround && own?.run { isReady || isLoaded } != false && (landing == null || hasToken && hasFrame))

    /** Where the card is on its page. It isn't known before that is there. */
    var to by mutableStateOf<Rect?>(null)

    /** Whether it has come down, or its own way to come into play starts now. */
    var hasLanded by mutableStateOf(from == null)

    /** How much it is the card on its page, from 0 to 1. Before that it is what lies on the board. */
    val change: Float
        get() =
            when {
                hasLanded -> own?.change ?: back
                burns && isInPlace -> 1f
                else -> 0f
            }

    /** Whether it is on its page and about to come into play in its own way. */
    val isBurning: Boolean get() = burns && isInPlace && !hasLanded

    /** Whether nothing covers the card any longer, and nothing moves it. */
    val isOver: Boolean get() = hasLanded && own == null && back == 1f

    /** Somebody has seen enough. */
    fun skip() {
        isHurried = true
        own?.skip()
    }

    /** Whether it can be seen between the library and its page. */
    val isFlying: Boolean get() = !(burns && isInPlace) && !hasLanded && to != null

    /** Whether its place in the library is empty. When it has landed, the library can show it again. */
    val hasLeft: Boolean get() = hasTakenOff && !hasLanded

    /** Whether it covers its place in the library, so that it can go away there. */
    var hasTakenOff by mutableStateOf(false)

    /** The dust it stirs up, as long as there is some, and what that looks like. */
    var puffs by mutableStateOf<List<Puff>>(emptyList())
    var clouds by mutableStateOf<ImageBitmap?>(null)

    /** How far a weapon's doors are open, from 0 to 1, and what they look like. */
    var open by mutableFloatStateOf(0f)
    var doors by mutableStateOf<ImageBitmap?>(null)

    /** Whether there are doors in front of it, or there will be. They are open when a weapon comes into play in its own way. */
    val hasDoors by derivedStateOf { look == BoardLook.WEAPON && !burns && open < 1 }

    /** How much the cracks in the board still glow, from 1 to 0, and what they look like. */
    var glow by mutableFloatStateOf(0f)
    var cracks by mutableStateOf<ImageBitmap?>(null)

    /** How far the page is pushed away by the landing, in dp. */
    var shake by mutableStateOf(Offset.Zero)

    /** The most that it can be pushed away now. */
    var quake by mutableFloatStateOf(0f)

    /** Pushes the page somewhere else, but not farther than this, in dp. */
    fun pushAbout(most: Float) {
        quake = most
        shake = if (most > 0) Offset(Random.nextFloat() * 2 - 1, Random.nextFloat() * 2 - 1) * most else Offset.Zero
    }
}

/** The place of something on the whole screen, even if a part of it is cut off. */
fun LayoutCoordinates.place(): Rect? = if (isAttached) Rect(positionInRoot(), size.toSize()) else null

/**
 * Shows the card on its way. It has to cover the whole screen.
 *
 * @param card the card itself, already as large as this modifier
 * @param token what it is on the board, in the same way
 */
@Composable
fun FlyingCard(
    arrival: Arrival,
    card: @Composable (Modifier) -> Unit,
    token: @Composable (Modifier) -> Unit,
) {
    val from = arrival.from ?: return
    val to = arrival.to ?: return
    var now by remember(arrival) { mutableStateOf(Flight.START) }
    // 1 while it is still the card, like on its page
    var change by remember(arrival) { mutableFloatStateOf(1f) }
    LaunchedEffect(arrival) {
        withFrameNanos {} // Now it is on the screen, right above the one in the library.
        arrival.hasTakenOff = true
        if (arrival.burns) {
            pass(Flight.GLIDES) { now = Flight.glide(it) }
            arrival.isInPlace = true
            return@LaunchedEffect
        }
        if (arrival.landing == null && arrival.mayLand) {
            pass(Flight.GLIDES) { now = Flight.glide(it) }
        } else if (arrival.landing == null) {
            // It goes down when it can be heard.
            pass(Flight.RISES) { now = Flight.rise(it) }
            val hung = hang(arrival) { now = Flight.hang(it) }
            pass(Flight.SETTLES) { now = Flight.settle(it, hung) }
        } else {
            val turning =
                launch {
                    pass(STARTS) {}
                    snapshotFlow { arrival.hasToken }.first { it }
                    pass(TURNS) { change = 1 - it / TURNS }
                }
            pass(Flight.RISES) { now = Flight.rise(it) }
            val hung = hang(arrival) { now = Flight.hang(it) }
            if (arrival.hasToken) {
                turning.join()
            } else {
                turning.cancelAndJoin()
                arrival.back = 1f // It stays the card.
            }
            if (arrival.landing == Landing.SOFT) {
                pass(Flight.SETTLES) { now = Flight.settle(it, hung) }
            } else {
                pass(Flight.FALLS) { now = Flight.fall(it, hung) }
            }
        }
        arrival.hasLanded = true
    }
    val density = LocalDensity.current
    val unit = to.width / CardBox.CARD.width
    val look = arrival.look.takeIf { !arrival.burns }

    /** Moves something from the card's place on the page to where it is now. */
    fun GraphicsLayerScope.fly(aside: Offset) {
        val middle = lerp(from.center, to.center, now.way) + aside * (now.height * unit)
        translationX = middle.x - to.center.x
        translationY = middle.y - to.center.y
        scaleX = lerp(from.width / to.width, 1f, now.way)
        scaleY = scaleX
    }
    Box(
        Modifier
            .fillMaxSize()
            // The second of two quick taps isn't meant for the page that is there by then. It means that somebody is in a hurry.
            .pointerInput(arrival) {
                awaitPointerEventScope {
                    while (true) {
                        val changes = awaitPointerEvent().changes
                        if (changes.any { it.changedToDown() }) arrival.skip()
                        changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        Box(
            Modifier
                .absoluteOffset { to.topLeft.round() }
                // The card is higher than the screen when the phone lies on its side.
                .wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)
                .size(with(density) { to.size.toDpSize() })
                // Whoever listens to the screen only finds the card on its page.
                .clearAndSetSemantics { testTag = "flying card" },
        ) {
            if (!arrival.card.isSkin) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        fly(LIGHT)
                        // The more it is tilted, the less light it stops.
                        scaleX *= cos(now.roll * PI.toFloat() / 180)
                        scaleY *= cos(now.pitch * PI.toFloat() / 180)
                        alpha = SHADE * now.way
                    },
                ) {
                    Image(
                        cardShadow(),
                        null,
                        Modifier.fillMaxSize().turning(look) { asCard(change) },
                        contentScale = ContentScale.FillBounds,
                    )
                    if (look != null) {
                        Image(
                            look.tokenShadow(),
                            null,
                            Modifier.fillMaxSize().turning(look) { asToken(it, change) },
                            contentScale = ContentScale.FillBounds,
                        )
                    }
                }
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    fly(Offset.Zero)
                    scaleX *= EYE / (EYE - now.height)
                    scaleY = scaleX
                    rotationX = -now.pitch
                    rotationY = now.roll
                    cameraDistance = EYE * unit / 72 // Android counts it in 72 pixels.
                },
            ) {
                card(Modifier.fillMaxSize().turning(look) { asCard(change) })
                if (look != null) token(Modifier.fillMaxSize().turning(look) { asToken(it, change) })
            }
        }
    }
}

private fun Modifier.turning(
    look: BoardLook?,
    turn: GraphicsLayerScope.(BoardLook) -> Unit,
): Modifier = if (look == null) this else graphicsLayer { turn(look) }

/** Lets some seconds pass, and tells how many of them it is by now. */
private suspend fun pass(
    seconds: Float,
    onTime: (Float) -> Unit,
) = animate(0f, seconds, animationSpec = tween((seconds * 1000).toInt(), easing = LinearEasing)) { now, _ -> onTime(now) }

/** Waits until the card may land. Tells for how many seconds it has been waiting, and gives that at the end as well. */
private suspend fun hang(
    arrival: Arrival,
    onTime: (Float) -> Unit,
): Float {
    val start = withFrameNanos { it }
    var hung = 0f
    while (!arrival.mayLand && hung < Flight.HANGS) {
        withFrameNanos { hung = (it - start) / 1e9f }
        onTime(hung)
    }
    return hung
}

/** After how many seconds a card turns into what it is on the board, and how many it takes. */
private const val STARTS = 0.1f
private const val TURNS = 0.28f

/** For how many seconds that stays there. A hero is seen less often, and the doors in front of a weapon take a moment. */
private const val STAYS = 1f
private const val HERO_STAYS = 1.6f
private const val WEAPON_STAYS = 1.6f

/** The same length as the phone's own entrance takes to turn back into the card. */
private const val BACK_FOR = 0.9f

private const val LATE_MS = 150L

/** For so long something waits at most for the board that it lands on. */
private const val GROUND_MS = 1_500L

/** A card that burns on the board is there after this at the latest. */
private const val FLIES_MS = 1_500L

/** How many seconds it takes until the cracks in the board are dark again. */
private const val GLOWS = 2.5f

/**
 * Waits until the card has landed, and then makes its page shake and stirs up the dust. If it comes into play in its own way,
 * this lets it burn away instead when that can start. For other cards nothing happens.
 *
 * @param dust the clouds, if they can be loaded
 * @param crackPicture the glowing cracks, if this landing needs them
 * @param doorPicture the closed doors in front of a weapon
 */
suspend fun Arrival.land(
    dust: suspend () -> ImageBitmap?,
    crackPicture: suspend () -> ImageBitmap?,
    doorPicture: suspend () -> ImageBitmap?,
) = coroutineScope {
    launch {
        delay(GROUND_MS)
        hasGround = true
    }
    if (burns) {
        // If nothing can show it on its way, it is just there.
        withTimeoutOrNull(FLIES_MS) { snapshotFlow { isInPlace }.first { it } }
        isInPlace = true
        burnAway()
    }
    if (landing == null) return@coroutineScope
    // Doors that come too late would only show up for the moment in which they open.
    launch { if (landing == Landing.SOFT) doorPicture().let { if (!hasLanded) doors = it } else clouds = dust() }
    launch { if (landing == Landing.HEAVY) cracks = crackPicture() }
    snapshotFlow { hasLanded }.first { it }
    if (!hasFrame) doors = null
    launch {
        if (landing != Landing.SOFT) return@launch
        pass(DOORS_WAIT) {}
        pass(DOORS_OPEN) { open = soft(it / DOORS_OPEN) }
        open = 1f
    }
    launch {
        if (back == 1f) return@launch
        isHurried = false // That was about the waiting before.
        val stays =
            when (look) {
                BoardLook.HERO -> HERO_STAYS
                BoardLook.WEAPON -> WEAPON_STAYS
                else -> STAYS
            }
        withTimeoutOrNull((stays * 1000).toLong()) { snapshotFlow { isHurried }.first { it } }
        pass(BACK_FOR) { back = it / BACK_FOR }
        back = 1f
    }
    launch {
        if (landing.shake > 0) pass(landing.shakes) { pushAbout(landing.shake * (1 - it / landing.shakes)) }
        pushAbout(0f)
    }
    launch {
        if (isInTime { cracks }) pass(GLOWS) { glow = 1 - it / GLOWS }
    }
    if (isInTime { clouds }) {
        val stirred = Dust(landing)
        pass(stirred.lasts) { puffs = stirred.at(it) }
        puffs = emptyList()
    }
}

/**
 * Like in the game, the card glows and burns away before its entrance starts. It starts to smolder right away, and goes on
 * with that as long as something for the entrance is missing, so that nobody has to look at a card that does nothing.
 */
private suspend fun Arrival.burnAway() =
    coroutineScope {
        val glowing =
            launch {
                val start = withFrameNanos { it }
                while (true) {
                    withFrameNanos {
                        val waited = (it - start) / 1e9f
                        burnt = SMOLDERS * (1 - exp(-waited / SPREADS))
                        heat = (waited / HEATS).coerceAtMost(1f) * (1 - PULSE * (1 - cos(waited * 2 * PI.toFloat() / PULSES)) / 2)
                    }
                }
            }
        val end = TimeSource.Monotonic.markNow() + entrancePatience.toDouble().seconds
        withTimeoutOrNull(-end.elapsedNow()) { snapshotFlow { mayLand }.first { it } }
        glowing.cancelAndJoin()
        val (warm, gone) = heat to burnt
        if (own != null && mayLand && !isHurried) {
            pass(BURNS * (1 - gone)) {
                burnt = gone + it / BURNS
                val share = (burnt - gone) / (1 - gone)
                heat = lerp(warm, 1f, (share * 3).coerceAtMost(1f)) * (1 - share)
            }
            // The last bit of getting ready mostly takes less than that.
            withTimeoutOrNull(-end.elapsedNow()) { snapshotFlow { isHurried || own?.isReady != false }.first { it } }
            if (own?.isReady == false) own = null
        } else {
            own = null
            pass(COOLS) {
                heat = warm * (1 - it / COOLS)
                burnt = gone * (1 - it / COOLS)
            }
        }
        hasLanded = true
        burnt = 0f
        heat = 0f
    }

/** So many seconds pass until such a card glows, until it doesn't any more, and until nothing is left of it. */
private const val HEATS = 0.2f
private const val COOLS = 0.2f
private const val BURNS = 0.5f

/** How much of it is gone at most while it waits, and after how many seconds that is almost so. */
private const val SMOLDERS = 0.45f
private const val SPREADS = 0.7f

/** How much its light goes up and down meanwhile, and how many seconds that takes. */
private const val PULSE = 0.35f
private const val PULSES = 1.1f

/** Whether something is there by now, or almost. Dust that comes later than that would look odd. */
private suspend fun isInTime(what: () -> Any?): Boolean = withTimeoutOrNull(LATE_MS) { snapshotFlow(what).first { it != null } } != null

/**
 * Gives the card its place on the board, with a shadow. If it is just flying there, that is empty until it has landed, and
 * turned back into the card.
 *
 * @param isPortrait if this is a hero without a card around it, which has another shape
 * @param whileBurning what the phone draws around a card that burns away. Empty everywhere else.
 */
fun Modifier.landingPlace(
    arrival: Arrival?,
    isPortrait: Boolean,
    whileBurning: Modifier = Modifier,
): Modifier {
    val lying =
        if (isPortrait) {
            Modifier
        } else {
            Modifier.drawBehind { translate(top = 2.dp.toPx()) { drawImage(cardShadow(), dstSize = size.toIntSize(), alpha = SHADE) } }
        }
    if (arrival?.from == null) return this then lying
    return this
        .onGloballyPositioned { if (!arrival.hasLanded) arrival.to = it.place() }
        .drawBehind {
            arrival.cracks?.let { if (arrival.glow > 0) cracks(it, arrival.glow, arrival.look) }
            arrival.clouds?.let { dust(it, arrival.puffs, arrival.look) }
        }.graphicsLayer {
            if (arrival.look != null) asCard(arrival.change) else alpha = arrival.change
        }.then(whileBurning)
        .then(lying)
}

/** @param cracks they are black where they don't glow */
private fun DrawScope.cracks(
    cracks: ImageBitmap,
    glow: Float,
    look: BoardLook?,
) {
    val unit = size.width / CardBox.CARD.width
    val wide = (CRACKS * unit).roundToInt()
    val middle = placeOnBoard(size, look)
    drawImage(
        cracks,
        dstOffset = IntOffset((middle.x - wide * 0.52f).roundToInt(), (middle.y - wide * 0.48f).roundToInt()),
        dstSize = IntSize(wide, wide),
        alpha = glow * LIGHT_OF_CRACKS,
        blendMode = BlendMode.Plus,
    )
}

/** @param clouds four pictures of clouds, two by two */
private fun DrawScope.dust(
    clouds: ImageBitmap,
    puffs: List<Puff>,
    look: BoardLook?,
) {
    val unit = size.width / CardBox.CARD.width
    val middle = placeOnBoard(size, look)
    val part = IntSize(clouds.width / 2, clouds.height / 2)
    for (puff in puffs) {
        val wide = (puff.size * unit).roundToInt()
        withTransform({
            translate(middle.x + puff.right * unit, middle.y - puff.up * unit)
            rotate(puff.turn, Offset.Zero)
        }) {
            drawImage(
                clouds,
                srcOffset = IntOffset(puff.picture % 2 * part.width, puff.picture / 2 * part.height),
                srcSize = part,
                dstOffset = IntOffset(-wide / 2, -wide / 2),
                dstSize = IntSize(wide, wide),
                alpha = puff.alpha,
            )
        }
    }
}
