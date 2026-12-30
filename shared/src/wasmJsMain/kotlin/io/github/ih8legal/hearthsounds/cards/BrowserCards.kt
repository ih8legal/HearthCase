package io.github.ih8legal.hearthsounds.cards

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import io.github.ih8legal.hearthsounds.art.ArtVersion
import io.github.ih8legal.hearthsounds.art.TextureFormat
import io.github.ih8legal.hearthsounds.art.TextureSource
import io.github.ih8legal.hearthsounds.data.BrowserCache
import io.github.ih8legal.hearthsounds.data.BrowserDrawingLists
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.GamePlace
import io.github.ih8legal.hearthsounds.data.GameServers
import io.github.ih8legal.hearthsounds.data.IOException
import io.github.ih8legal.hearthsounds.data.browserArtBytes
import io.github.ih8legal.hearthsounds.data.browserFetch
import io.github.ih8legal.hearthsounds.data.browserSha1
import io.github.ih8legal.hearthsounds.landing.Ground
import io.github.ih8legal.hearthsounds.landing.LandingLight
import io.github.ih8legal.hearthsounds.landing.LandingPart
import io.github.ih8legal.hearthsounds.landing.LandingPixels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

/**
 * Whole cards for the website. The same [CardPainter] as the phone, on the page's one WebGL context.
 * What the phone keeps as bitmaps is a [Painted] picture here. [CardPictures] stays on the phone because it draws
 * on its own thread into Android bitmaps.
 */
class BrowserCards(
    private val lists: BrowserDrawingLists<FrameList> =
        BrowserDrawingLists({ Json { ignoreUnknownKeys = true }.decodeFromString<FrameList>(it) }),
    private val servers: GameServers = GameServers(),
    private val cache: BrowserCache = BrowserCache("hearthsounds-parts"),
) {
    private val lock = Mutex()
    private val pictures = LinkedHashMap<String, ImageBitmap>()
    private val golden = LinkedHashMap<String, BrowserGoldenFrame>()
    private var listMark: String? = null
    private var frames: FrameList? = null
    private var painter: CardPainter? = null
    private val textures = HashMap<Int, GlTexture>()
    private val textureOrder = ArrayDeque<Int>()
    private val meshes = HashMap<Int, GlMesh>()
    private val pieces = HashMap<Int, ByteArray>()
    private val letterPainters = HashMap<Int, BrowserLetterPainter>()
    private val landingPictures = LinkedHashMap<String, ImageBitmap>()

    /** A card that stands still. The library and a normal card's page use this. If it [isHollow], there is a hole where its art is. */
    suspend fun card(
        card: Card,
        index: CardIndex,
        width: Int,
        onBoard: Boolean = false,
        isHollow: Boolean = false,
    ): ImageBitmap {
        val key = "card ${card.id} ${index.built} $width $onBoard $isHollow"
        pictures[key]?.let { return it }
        return lock.withLock {
            pictures[key]?.let { return@withLock it }
            val image = paintCard(card, index, width, onBoard, isHollow).asImage()
            pictures[key] = image
            while (pictures.size > KEPT_PICTURES) pictures.remove(pictures.keys.first())
            image
        }
    }

    /** A golden card without its art, which moves behind the hole. */
    suspend fun goldenFrame(
        card: Card,
        index: CardIndex,
        width: Int,
    ): BrowserGoldenFrame {
        val key = "golden ${card.id} ${index.built} $width"
        golden[key]?.let { return it }
        return lock.withLock {
            golden[key]?.let { return@withLock it }
            val list = frameList(index)
            val face = card.face(list.look(card.id))
            val layers = list.layers(face, ArtVersion.GOLDEN)
            val artLayer = layers.first { it.first == CardLayer.ART }
            val box = CardBox.of(face.kind)
            val frame = paint(list, layers, texts(list, face, ArtVersion.GOLDEN), box, width, art = null).asImage()
            val opening = opening(list, artLayer, box, width / 2).asImage()
            val made = BrowserGoldenFrame(frame, opening, window(list, artLayer, box))
            golden[key] = made
            while (golden.size > KEPT_GOLDEN) golden.remove(golden.keys.first())
            made
        }
    }

    /** Clouds of dust. There are four, two by two. The same colors as on the phone. */
    suspend fun dust(index: CardIndex): ImageBitmap =
        landingPicture("dust ${index.frames}", index) { list ->
            val number = list.dust ?: throw IOException("The list has no dust")
            colored(list, number, LandingPixels.DUST)
        }

    /** Cracks that glow. This is light, so it is black where nothing is. */
    suspend fun cracks(index: CardIndex): ImageBitmap =
        landingPicture("cracks ${index.frames}", index) { list ->
            val number = list.cracks ?: throw IOException("The list has no cracks")
            colored(list, number, LandingPixels.GLOW)
        }

    /** The closed doors in front of a weapon, with some of what is around them. */
    suspend fun doors(index: CardIndex): ImageBitmap =
        landingPicture("doors ${index.frames}", index) { list ->
            val number = list.doors ?: throw IOException("The list has no doors")
            colored(list, number, LandingPixels.WHITE)
        }

    /** The ground for the cards on the board that came with a card set, or on the first board. */
    suspend fun board(
        set: String,
        index: CardIndex,
    ): ImageBitmap =
        landingPicture("board $set ${index.frames}", index) { list ->
            val number = list.board(set) ?: throw IOException("The list has no board")
            val source = list.texture(number)
            val rgba = pixels(list, source)
            val part = LandingPixels.BOARD
            val colors = LandingPixels.colors(source.width, source.height, rgba, LandingPixels.WHITE, part)
            argbImage(Ground.withoutLine(colors, part.width(), part.top), part.width())
        }

    /** The same board around the place of the hero or the weapon. */
    suspend fun seat(
        set: String,
        seat: Seat,
        index: CardIndex,
    ): ImageBitmap =
        board(set, seat.box, SEAT_WIDTH, index)

    /** All of that board, for when somebody looks at it from further away. */
    suspend fun wholeBoard(
        set: String,
        index: CardIndex,
    ): ImageBitmap = board(set, CardBox.BOARD, BOARD_WIDTH, index)

    private suspend fun board(
        set: String,
        box: CardBox,
        width: Int,
        index: CardIndex,
    ): ImageBitmap =
        landingPicture("board $set ${box.left} $width ${index.frames}", index) { list ->
            val layers = list.seat(set, box).ifEmpty { throw IOException("The list has no places for heroes") }
            paint(list, layers, emptyList(), box, width, art = null).asImage()
        }

    private suspend fun colored(
        list: FrameList,
        number: Int,
        light: LandingLight,
    ): ImageBitmap {
        val source = list.texture(number)
        val colors =
            LandingPixels.colors(
                source.width,
                source.height,
                pixels(list, source),
                light,
                LandingPart(0, 0, source.width, source.height),
            )
        return argbImage(colors, source.width)
    }

    private suspend fun pixels(
        list: FrameList,
        source: TextureSource,
    ): ByteArray = TextureFormat.decodePausing(part(source.place, list.servers), source.width, source.height, source.format)

    private suspend fun landingPicture(
        key: String,
        index: CardIndex,
        draw: suspend (FrameList) -> ImageBitmap,
    ): ImageBitmap {
        landingPictures[key]?.let { return it }
        return lock.withLock {
            landingPictures[key]?.let { return@withLock it }
            val image = draw(frameList(index))
            landingPictures[key] = image
            while (landingPictures.size > KEPT_LANDINGS) landingPictures.remove(landingPictures.keys.first())
            image
        }
    }

    /** HearthstoneJSON's finished picture, when the card can't be painted. The relay allows this path. */
    suspend fun fallback(card: Card): ImageBitmap {
        val response = browserFetch("/art/render/latest/enUS/512x/${card.id}.png")
        if (response.status != 200) throw IOException("The card picture answered ${response.status}")
        val bitmap = Bitmap.makeFromImage(Image.makeFromEncoded(response.bytes))
        return bitmap.setImmutable().asComposeImageBitmap()
    }

    private suspend fun paintCard(
        card: Card,
        index: CardIndex,
        width: Int,
        onBoard: Boolean,
        isHollow: Boolean,
    ): Painted {
        val list = frameList(index)
        val face = card.face(list.look(card.id), onBoard)
        val art = if (isHollow) null else straight(browserArtBytes(card.id, index))
        return paint(list, list.layers(face, ArtVersion.NORMAL), texts(list, face, ArtVersion.NORMAL), CardBox.of(face.kind), width, art)
    }

    /**
     * The two pictures around a diamond scene, and where that scene sits on them.
     * The same split as the phone's [io.github.ih8legal.hearthsounds.cards] diamond frame.
     */
    suspend fun diamondFrame(
        card: Card,
        index: CardIndex,
        width: Int,
        backdrop: LoadedPixels?,
        window: LoadedMesh?,
        wall: LoadedMesh?,
    ): BrowserDiamondFrame =
        lock.withLock {
            val list = frameList(index)
            val face = card.face(list.look(card.id))
            val box = CardBox.DIAMOND
            val own = mapOf(CardLayer.MODEL to window, CardLayer.BACKDROP to wall)
            val (inside, frame) = list.layers(face, ArtVersion.DIAMOND).partition { it.first in own }
            val (opening, behind) =
                own.map { (what, mesh) ->
                    inside.single { it.first == what }.let { layer -> if (mesh == null) layer else layer.copy(mesh = what, piece = 0) }
                }
            val back =
                paint(
                    list,
                    listOf(behind) + frame,
                    emptyList(),
                    box,
                    width,
                    art = null,
                    backdrop = backdrop,
                    own = own.mapNotNull { (key, mesh) -> mesh?.let { key to it } }.toMap(),
                )
            val front =
                paint(
                    list,
                    listOf(opening) + frame,
                    texts(list, face, ArtVersion.DIAMOND),
                    box,
                    width,
                    art = null,
                    own = own.mapNotNull { (key, mesh) -> mesh?.let { key to it } }.toMap(),
                )
            val hole = window ?: loadedMesh(list, opening.mesh)
            val places =
                hole.corners(opening.piece).flatMap { corner ->
                    fun moved(row: Int) = (0..2).map { opening.at[row * 4 + it] * corner[it] }.sum() + opening.at[row * 4 + 3]
                    fun uv(i: Int) = corner[3 + i] * opening.firstPart[i] + opening.firstPart[i + 2]
                    listOf((moved(0) - box.left) / box.width, (moved(2) - box.bottom) / box.height, uv(0), uv(1))
                }
            BrowserDiamondFrame(
                back.asImage(),
                front.asImage(),
                places.toFloatArray(),
                back.width,
                back.height,
                back.pixels,
                front.pixels,
            )
        }

    private suspend fun loadedMesh(
        list: FrameList,
        number: Int,
    ): LoadedMesh {
        val mesh = list.mesh(number)
        return LoadedMesh(mesh, piece(list, mesh.pointsPiece), piece(list, mesh.cornersPiece))
    }

    private suspend fun opening(
        list: FrameList,
        layer: CardLayer,
        box: CardBox,
        width: Int,
    ): Painted {
        val mesh = ensureMesh(list, layer.mesh)
        return PageGl.draw {
            val painter = painter()
            val shape = GlLayer(mesh, layer.piece, layer.at, Brush.SHAPE)
            checkNotNull(painter.paint(listOf(shape), box, width)) { "The opening could not be painted" }
        }
    }

    private suspend fun paint(
        list: FrameList,
        layers: List<CardLayer>,
        texts: List<Pair<FrameText, String>>,
        box: CardBox,
        width: Int,
        art: Painted?,
        backdrop: LoadedPixels? = null,
        own: Map<Int, LoadedMesh> = emptyMap(),
    ): Painted {
        val numbers = layers.map { it.mesh } + texts.map { (room) -> room.mesh ?: CardLayer.SQUARE }
        val textureNumbers = layers.flatMap { it.textures }.distinct()
        val readyTextures = prepareTextures(list, textureNumbers)
        val readyMeshes = prepareMeshes(list, numbers.distinct().filter { it >= 0 && it !in own })
        val density = width / box.width * SHARPER
        val written =
            texts.map { (room, text) ->
                room to letters(list, room.font).write(text, room, density, room.margin())
            }
        yield()
        return PageGl.draw {
            val painter = painter()
            for (ready in readyMeshes) {
                if (ready.number !in meshes) meshes[ready.number] = uploadMesh(painter, ready)
            }
            forgetTextures(painter, textureNumbers)
            for (ready in readyTextures) {
                if (textures[ready.number]?.isGone != false) {
                    textures.remove(ready.number)?.let { painter.delete(it) }
                    val made = painter.texture(ready.source, ready.pixels)
                    textures[ready.number] = made
                    textureOrder.remove(ready.number)
                    textureOrder.add(ready.number)
                }
            }
            val meshOf = meshes + (CardLayer.SQUARE to painter.square) + ownMeshes(painter, own, numbers)
            val pictures = mutableListOf<GlTexture>()
            try {
                val given =
                    mapOf(
                        CardLayer.ART to art?.let { painter.textureTop(it.width, it.height, it.pixels) }?.also { pictures += it },
                        CardLayer.BACKDROP to backdrop?.let { painter.texture(it.source, it.pixels) }?.also { pictures += it },
                    )
                val painted = layers.map { it.on(meshOf.getValue(it.mesh), textures[it.first] ?: given[it.first], textures) }
                val writing =
                    written.map { (room, picture) ->
                        val texture = painter.textureTop(picture.width, picture.height, premultiply(picture.pixels)).also { pictures += it }
                        GlLayer(meshOf.getValue(room.mesh ?: CardLayer.SQUARE), 0, room.place(), Brush.TEXT, texture)
                    }
                checkNotNull(painter.paint(painted + writing, box, width)) { "A texture was dropped before the card was painted" }
            } finally {
                pictures.forEach(painter::delete)
                ownGl.values.forEach(painter::delete)
                ownGl.clear()
            }
        }
    }

    /** Meshes a scene brings with it. They use the layer's number, and they are not kept. */
    private val ownGl = HashMap<LoadedMesh, GlMesh>()

    private fun ownMeshes(
        painter: CardPainter,
        own: Map<Int, LoadedMesh>,
        numbers: List<Int>,
    ): Map<Int, GlMesh> {
        ownGl.clear()
        return own.filterKeys(numbers::contains).mapValues { (_, loaded) ->
            with(loaded.mesh) {
                painter
                    .mesh(
                        source = this,
                        points = loaded.points.copyOfRange(pointsStart, pointsStart + pointCount * pointSize),
                        corners = loaded.corners.copyOfRange(cornersStart, cornersStart + cornerCount * cornerSize),
                    ).also { ownGl[loaded] = it }
            }
        }
    }

    private fun uploadMesh(
        painter: CardPainter,
        ready: ReadyMesh,
    ): GlMesh =
        with(ready.mesh) {
            painter.mesh(
                source = this,
                points = ready.points.copyOfRange(pointsStart, pointsStart + pointCount * pointSize),
                corners = ready.corners.copyOfRange(cornersStart, cornersStart + cornerCount * cornerSize),
            )
        }

    /** Drops textures that nobody on this card needs, once too many are kept. */
    private fun forgetTextures(
        painter: CardPainter,
        needed: List<Int>,
    ) {
        while (textureOrder.size > MOST_TEXTURES) {
            val oldest = textureOrder.first()
            if (oldest in needed) break
            textureOrder.removeFirst()
            textures.remove(oldest)?.let { painter.delete(it) }
        }
    }

    private suspend fun ensureMesh(
        list: FrameList,
        number: Int,
    ): GlMesh {
        meshes[number]?.let { return it }
        val ready = prepareMeshes(list, listOf(number)).single()
        return PageGl.draw {
            uploadMesh(painter(), ready).also { meshes[number] = it }
        }
    }

    private fun painter(): CardPainter = painter ?: CardPainter(PageSession).also { painter = it }

    private suspend fun frameList(index: CardIndex): FrameList {
        frames?.takeIf { listMark == index.frames }?.let { return it }
        val found = lists.get("frames", index.frames, index.schema)
        if (listMark != index.frames) dropGpu()
        listMark = index.frames
        return found.content.also { frames = it }
    }

    private fun dropGpu() {
        val old = painter
        painter = null
        textures.clear()
        textureOrder.clear()
        meshes.clear()
        pieces.clear()
        letterPainters.clear()
        if (old != null && PageGl.context != null) {
            runCatching { PageGl.draw { old.use() } }
        }
    }

    private suspend fun prepareTextures(
        list: FrameList,
        numbers: List<Int>,
    ): List<ReadyTexture> =
        numbers.filter { textures[it]?.isGone != false }.map { number ->
            val source = list.texture(number)
            val packed = part(source.place, list.servers)
            ReadyTexture(number, source, TextureFormat.decodePausing(packed, source.width, source.height, source.format))
        }

    private suspend fun prepareMeshes(
        list: FrameList,
        numbers: List<Int>,
    ): List<ReadyMesh> =
        numbers.filter { it != CardLayer.SQUARE && it !in meshes }.map { number ->
            val mesh = list.mesh(number)
            ReadyMesh(number, mesh, piece(list, mesh.pointsPiece), piece(list, mesh.cornersPiece))
        }

    private suspend fun letters(
        list: FrameList,
        number: Int,
    ): BrowserLetterPainter {
        letterPainters[number]?.let { return it }
        val font = list.font(number)
        return BrowserLetterPainter(font, piece(list, font.piece)).also { letterPainters[number] = it }
    }

    private suspend fun piece(
        list: FrameList,
        number: Int,
    ): ByteArray {
        pieces[number]?.let { return it }
        return part(list.piece(number), list.servers).also { pieces[number] = it }
    }

    private suspend fun part(
        place: GamePlace,
        from: List<String>,
    ): ByteArray {
        val key = "part-" + browserSha1(place.toString().encodeToByteArray())
        val saved =
            try {
                cache.get(key)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        if (saved != null) return saved
        val bytes = servers.fetch(from, place) { it }
        try {
            cache.put(key, bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The browser can refuse to keep it. The next card asks again.
        }
        return bytes
    }

    private suspend fun window(
        list: FrameList,
        layer: CardLayer,
        box: CardBox,
    ): ArtPlace {
        val mesh = list.mesh(layer.mesh)
        val points = piece(list, mesh.pointsPiece)
        val corners = piece(list, mesh.cornersPiece)
        val places = places(mesh, points, corners, layer)
        fun ends(
            texture: Int,
            card: Int,
        ): Pair<Float, Float> {
            val first = places.minBy { it[texture] }
            val last = places.maxBy { it[texture] }
            val whole = (last[card] - first[card]) / (last[texture] - first[texture])
            return (first[card] - first[texture] * whole).let { it to it + whole }
        }
        val (left, right) = ends(2, 0)
        val (bottom, top) = ends(3, 1)
        return ArtPlace(
            left = (left - box.left) / box.width,
            top = 1 - (top - box.bottom) / box.height,
            right = (right - box.left) / box.width,
            bottom = 1 - (bottom - box.bottom) / box.height,
        )
    }

    private fun places(
        mesh: Mesh,
        points: ByteArray,
        corners: ByteArray,
        layer: CardLayer,
    ): List<FloatArray> =
        meshCorners(mesh, points, corners, layer.piece).map { corner ->
            fun moved(row: Int) = (0..2).sumOf { (layer.at[row * 4 + it] * corner[it]).toDouble() }.toFloat() + layer.at[row * 4 + 3]

            fun uv(i: Int) = corner[3 + i] * layer.firstPart[i] + layer.firstPart[i + 2]
            floatArrayOf(moved(0), moved(2), uv(0), uv(1))
        }

    private fun texts(
        list: FrameList,
        face: CardFace,
        version: ArtVersion,
    ) = list.frame(face.kind, version).texts.mapNotNull { (name, room) -> face.texts[name]?.let { room to it } }

    private companion object {
        const val SHARPER = 2
        const val KEPT_PICTURES = 24
        const val KEPT_GOLDEN = 2
        const val KEPT_LANDINGS = 6

        /** The textures of the boards aren't sharper than this. */
        const val SEAT_WIDTH = 1080
        const val BOARD_WIDTH = 1200
        const val MOST_TEXTURES = 64
    }
}

/** Where the moving art sits, as shares of the golden frame. */
class ArtPlace(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width get() = right - left
    val height get() = bottom - top
}

/** A golden card's frame, the hole's shape, and where the art goes. */
class BrowserGoldenFrame(
    val frame: ImageBitmap,
    val opening: ImageBitmap,
    val art: ArtPlace,
)

private class ReadyTexture(
    val number: Int,
    val source: TextureSource,
    val pixels: ByteArray,
)

private class ReadyMesh(
    val number: Int,
    val mesh: Mesh,
    val points: ByteArray,
    val corners: ByteArray,
)

private fun CardLayer.on(
    mesh: GlMesh,
    texture: GlTexture?,
    textures: Map<Int, GlTexture>,
): GlLayer =
    GlLayer(
        mesh = mesh,
        piece = piece,
        at = at,
        brush =
            when {
                first == CardLayer.MODEL -> Brush.WINDOW
                first == CardLayer.ART && texture == null -> Brush.HOLE
                else -> Brush.entries[paint.ordinal]
            },
        first = texture,
        firstPart = firstPart,
        second = textures[second],
        secondPart = secondPart,
        right = right?.let(textures::get),
        color = if (first == CardLayer.BACKDROP && texture == null) BLACK else color,
        secondColor = secondColor,
        split = split,
        halves = right != null || paint == PartPaint.TINT,
    )

private val BLACK = listOf(0f, 0f, 0f, 1f)

/** The game rounds nothing here. A flat text is as large as its room and the margin around it. */
private fun FrameText.margin(): Float = if (mesh == null) 0.1f else 0f

private fun FrameText.place(): List<Float> {
    if (mesh != null) return at
    val size = listOf(width + 2 * margin(), height + 2 * margin(), 1f, 1f)
    return at.mapIndexed { i, number -> number * size[i % 4] }
}

/** Letters come back with the alpha separate. The phone's bitmap upload mixes it in, and so does this. */
private fun premultiply(pixels: ByteArray): ByteArray {
    val out = pixels.copyOf()
    var i = 0
    while (i + 3 < out.size) {
        val alpha = out[i + 3].toInt() and 255
        out[i] = ((out[i].toInt() and 255) * alpha / 255).toByte()
        out[i + 1] = ((out[i + 1].toInt() and 255) * alpha / 255).toByte()
        out[i + 2] = ((out[i + 2].toInt() and 255) * alpha / 255).toByte()
        i += 4
    }
    return out
}

/** A decoded picture, first row at the top, with the alpha already mixed in. */
private fun straight(bytes: ByteArray): Painted {
    val bitmap = Bitmap.makeFromImage(Image.makeFromEncoded(bytes))
    val wide = bitmap.width
    val high = bitmap.height
    val pixels = ByteArray(wide * high * 4)
    for (y in 0 until high) {
        for (x in 0 until wide) {
            val color = bitmap.getColor(x, y)
            val i = (y * wide + x) * 4
            val alpha = (color ushr 24) and 255
            pixels[i] = (((color ushr 16) and 255) * alpha / 255).toByte()
            pixels[i + 1] = (((color ushr 8) and 255) * alpha / 255).toByte()
            pixels[i + 2] = ((color and 255) * alpha / 255).toByte()
            pixels[i + 3] = alpha.toByte()
        }
    }
    bitmap.close()
    return Painted(wide, high, pixels)
}

/** What is around a diamond scene: the picture behind it, the picture in front, and where the scene is drawn. */
class BrowserDiamondFrame(
    val behind: ImageBitmap,
    val front: ImageBitmap,
    /** For each corner: its place on the card, then on the scene's picture. Both go from 0 to 1. */
    val window: FloatArray,
    val width: Int,
    val height: Int,
    /** The same pixels as [behind], first row at the top, alpha already mixed in. */
    val behindPixels: ByteArray,
    val frontPixels: ByteArray,
)

private fun Painted.asImage(): ImageBitmap {
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    val bitmap = Bitmap.makeFromImage(Image.makeRaster(info, pixels, width * 4))
    return bitmap.setImmutable().asComposeImageBitmap()
}

/** Highest row first, each color packed as alpha, red, green, blue, with the alpha still separate. */
private fun argbImage(
    colors: IntArray,
    width: Int,
): ImageBitmap {
    val height = colors.size / width
    val pixels = ByteArray(colors.size * 4)
    for (i in colors.indices) {
        val color = colors[i]
        val at = i * 4
        pixels[at] = (color ushr 16).toByte()
        pixels[at + 1] = (color ushr 8).toByte()
        pixels[at + 2] = color.toByte()
        pixels[at + 3] = (color ushr 24).toByte()
    }
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
    val bitmap = Bitmap.makeFromImage(Image.makeRaster(info, pixels, width * 4))
    return bitmap.setImmutable().asComposeImageBitmap()
}

/** The same corners the phone reads with [android.util.Half], without that class. */
private fun meshCorners(
    mesh: Mesh,
    points: ByteArray,
    corners: ByteArray,
    piece: Int,
): List<FloatArray> {
    val (uvStart, uvSize) = checkNotNull(mesh.uv)
    val (from, count) = mesh.piece(piece)
    return (from until from + count).map { corner ->
        val at = mesh.cornersStart + corner * mesh.cornerSize
        val number = if (mesh.cornerSize == 4) corners.i32(at) else corners.u16(at)
        val point = mesh.pointsStart + number * mesh.pointSize
        FloatArray(5) { i ->
            val here = if (i < 3) point + i * 4 else point + uvStart + (i - 3) * uvSize
            if (i < 3 || uvSize == 4) points.f32(here) else halfToFloat(points.u16(here))
        }
    }
}

private fun ByteArray.u8(at: Int) = this[at].toInt() and 255

private fun ByteArray.u16(at: Int) = u8(at) or (u8(at + 1) shl 8)

private fun ByteArray.i32(at: Int) = u8(at) or (u8(at + 1) shl 8) or (u8(at + 2) shl 16) or (u8(at + 3) shl 24)

private fun ByteArray.f32(at: Int) = Float.fromBits(i32(at))

/** IEEE 754 binary16, the same conversion Android's Half uses for a mesh. */
private fun halfToFloat(bits: Int): Float {
    val sign = (bits and 0x8000) shl 16
    val exp = (bits shr 10) and 0x1f
    val frac = bits and 0x3ff
    val out =
        when (exp) {
            0 ->
                if (frac == 0) {
                    sign
                } else {
                    var mantissa = frac
                    var exponent = -1
                    while (mantissa and 0x400 == 0) {
                        mantissa = mantissa shl 1
                        exponent--
                    }
                    sign or ((127 - 15 + exponent) shl 23) or ((mantissa and 0x3ff) shl 13)
                }
            31 -> sign or 0x7f800000 or (frac shl 13)
            else -> sign or ((exp + (127 - 15)) shl 23) or (frac shl 13)
        }
    return Float.fromBits(out)
}
