package io.github.ih8legal.hearthsounds

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ih8legal.hearthsounds.art.loadArt
import io.github.ih8legal.hearthsounds.audio.SoundStore
import io.github.ih8legal.hearthsounds.cards.CardPictures
import io.github.ih8legal.hearthsounds.cards.FrameList
import io.github.ih8legal.hearthsounds.cards.Seat
import io.github.ih8legal.hearthsounds.cards.of
import io.github.ih8legal.hearthsounds.cards.seat
import io.github.ih8legal.hearthsounds.data.DrawingLists
import io.github.ih8legal.hearthsounds.data.GameServers
import io.github.ih8legal.hearthsounds.data.PartStore
import io.github.ih8legal.hearthsounds.data.unpacked
import io.github.ih8legal.hearthsounds.entrances.Entrance
import io.github.ih8legal.hearthsounds.entrances.Entrances
import io.github.ih8legal.hearthsounds.landing.LandingPictures
import io.github.ih8legal.hearthsounds.ui.opener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.time.measureTime

/** How long each part takes that a card waits for: from the internet, from the phone, and from the phone again. */
@RunWith(AndroidJUnit4::class)
class TimesTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient()
    private val report = StringBuilder()

    private inner class Everything(
        folder: File,
    ) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val servers = GameServers(client)
        val parts = PartStore(File(folder, "textures"), servers)
        val lists = DrawingLists(app.assets::open, File(folder, "art"), client) { json.decodeFromString<FrameList>(it) }
        val cards = CardPictures(lists, parts, { loadArt(app, it, whole = true) }, scope)
        val landings = LandingPictures(lists, parts, scope)
        val sounds = SoundStore(folder, servers, scope)
        val entrances = Entrances(app.assets::open, File(folder, "entrances"), client::unpacked, { json.decodeFromString<Entrance>(it) }, parts, cards, scope)
    }

    private suspend fun time(
        name: String,
        what: suspend () -> Unit,
    ) {
        report.append("  $name ${measureTime { runCatching { what() }.onFailure { report.append("  !! $it") } }.inWholeMilliseconds} ms\n")
    }

    @Test
    fun measure(): Unit =
        runBlocking {
            val index = app.repository.load().getOrThrow()
            val folder = File(app.cacheDir, "times").also { it.deleteRecursively() }
            val build = if (BuildConfig.DEBUG) "debug" else "release"
            for (round in listOf("internet", "phone", "phone again")) {
                for (id in listOf("OG_229", "NEW1_030", "EX1_411")) {
                    val card = checkNotNull(index.card(id))
                    val all = Everything(folder)
                    report.append("$build, $round: ${card.name}\n")
                    time("frames list") { all.lists.of(index) }
                    time("token") { all.cards.drawOnce(card, index, 1200, onBoard = true) }
                    time("card") { all.cards.drawOnce(card, index, 1200) }
                    if (card.scene != null) time("entrance") { all.entrances.load(card, index) }
                    if (card.seat == Seat.WEAPON) time("seat") { all.cards.seat(card.set, Seat.WEAPON, index) } else time("board") { all.landings.board(card.set, index) }
                    card.opener?.let { time("sound of ${it.files.size} files") { all.sounds.load(it, index).getOrThrow() } }
                }
            }
            val file = File(app.externalCacheDir, "times-$build.txt")
            file.writeText(report.toString())
            shell("mkdir -p /sdcard/Download/shots")
            shell("cp ${file.path} /sdcard/Download/shots/")
            Unit
        }

    private fun shell(what: String) =
        ParcelFileDescriptor
            .AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(what))
            .use { it.readBytes() }
}
