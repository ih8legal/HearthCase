@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.share

import androidx.compose.runtime.mutableStateOf
import io.github.ih8legal.hearthsounds.audio.BrowserLoadedSound
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.app_name
import org.jetbrains.compose.resources.getString
import io.github.ih8legal.hearthsounds.data.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.await
import kotlinx.coroutines.launch
import kotlin.js.JsAny
import kotlin.js.Promise

private external interface BrowserShareOutcome : JsAny {
    val shared: Boolean
    val cancelled: Boolean
    val downloaded: Boolean
    val needsGesture: Boolean
}
@JsFun("(size) => new Uint8Array(size)")
private external fun newShareBytes(size: Int): JsAny
@JsFun("(bytes, index, value) => { bytes[index] = value; }")
private external fun setShareByte(bytes: JsAny, index: Int, value: Int)
@JsFun("""async (name, mime, bytes) => {
    const download = () => {
        const blob = new Blob([bytes], { type: mime });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = name;
        link.style.display = 'none';
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 30000);
    };
    const file = new File([bytes], name, { type: mime });
    if (!navigator.share || !navigator.canShare || !navigator.canShare({ files: [file] })) {
        download();
        return { shared: false, cancelled: false, downloaded: true, needsGesture: false };
    }
    try {
        await navigator.share({ files: [file] });
        return { shared: true, cancelled: false, downloaded: false, needsGesture: false };
    } catch (error) {
        if (error && error.name === 'AbortError') return { shared: false, cancelled: true, downloaded: false, needsGesture: false };
        if (error && error.name === 'NotAllowedError') return { shared: false, cancelled: false, downloaded: false, needsGesture: true };
        download();
        return { shared: false, cancelled: false, downloaded: true, needsGesture: false };
    }
}""")
private external fun shareFile(name: String, mime: String, bytes: JsAny): Promise<BrowserShareOutcome>
@JsFun("""(name, mime, bytes) => {
    const blob = new Blob([bytes], { type: mime });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = name;
    link.style.display = 'none';
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 30000);
}""")
private external fun downloadFile(name: String, mime: String, bytes: JsAny)

private external interface JsFlag : JsAny {
    val ok: Boolean
}

@JsFun(
    """async () => {
        if (typeof VideoEncoder === 'undefined') return { ok: false };
        try {
            const supported = await VideoEncoder.isConfigSupported({
                codec: 'avc1.42001f',
                width: 720,
                height: 720,
                bitrate: 1200000,
                framerate: 30,
                avc: { format: 'avc' },
                hardwareAcceleration: 'prefer-software',
            });
            return { ok: !!supported.supported };
        } catch (error) {
            return { ok: false };
        }
    }""",
)
private external fun clipsPossible(): Promise<JsFlag>

class BrowserSharing(scope: CoroutineScope) : ShareService {
    private val clip = mutableStateOf(false)
    private var made: Pair<String, JsAny>? = null
    override val supportsClip: Boolean get() = clip.value
    override val savesToPhone: Boolean = false

    init {
        scope.launch {
            clip.value = runCatching { clipsPossible().await().ok }.getOrDefault(false)
            println("CLIP-CODEC ${if (clip.value) "h264" else "none"}")
        }
    }

    override suspend fun shareClip(request: ShareRequest): ShareResult {
        println("CLIP-STEP asked")
        val loaded = sound(request)
        println("CLIP-STEP sound ${loaded.durationMs}")
        val key = "${request.cardName}\u0000${request.soundName}\u0000${loaded.durationMs}"
        val bytes =
            try {
                made?.takeIf { it.first == key }?.second ?: encodeClip(
                    drawClipPicture(clipArt(request.artUrl), request.cardName, request.soundName, loaded.peaks),
                    loaded.pcm,
                    loaded.durationMs,
                ).also { made = key to it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // The sheet only says that it didn't work.
                println("CLIP-FAIL ${request.cardName}: $e")
                throw e
            }
        println("CLIP-STEP made")
        val name = FileNames.of(request.cardName, request.soundName, "mp4")
        val outcome = try {
            shareFile(name, "video/mp4", bytes).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        return when {
            outcome?.shared == true -> ShareResult.SHARED
            outcome?.cancelled == true -> ShareResult.CANCELLED
            outcome?.needsGesture == true -> ShareResult.READY
            outcome?.downloaded == true -> ShareResult.DOWNLOADED
            outcome == null -> {
                downloadFile(name, "video/mp4", bytes)
                ShareResult.DOWNLOADED
            }
            else -> ShareResult.DOWNLOADED
        }
    }
    override suspend fun shareSound(request: ShareRequest): ShareResult {
        val input = wav(request.sound).toJsBytes()
        val name = fileName(request.cardName, request.soundName)
        val outcome = try {
            shareFile(name, "audio/wav", input).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        return when {
            outcome?.shared == true -> ShareResult.SHARED
            outcome?.cancelled == true -> ShareResult.CANCELLED
            outcome?.downloaded == true -> ShareResult.DOWNLOADED
            outcome == null -> {
                downloadFile(name, "audio/wav", input)
                ShareResult.DOWNLOADED
            }
            else -> ShareResult.DOWNLOADED
        }
    }
    override suspend fun saveSound(request: ShareRequest): ShareResult {
        downloadFile(fileName(request.cardName, request.soundName), "audio/wav", wav(request.sound).toJsBytes())
        return ShareResult.DOWNLOADED
    }
    private suspend fun sound(request: ShareRequest): BrowserLoadedSound {
        val again = try {
            request.load()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            request.sound
        }
        return again as? BrowserLoadedSound ?: throw IOException("This sound isn't ready to share")
    }
    private fun wav(sound: io.github.ih8legal.hearthsounds.audio.SoundClip): ByteArray {
        val loaded = sound as? BrowserLoadedSound ?: throw IOException("This sound isn't ready to save")
        return io.github.ih8legal.hearthsounds.audio.WavWriter.bytes(loaded.pcm)
    }
    private suspend fun fileName(cardName: String, soundName: String) =
        "${safe(cardName)} - ${safe(soundName)}.wav"
    private suspend fun safe(value: String) =
        value.replace(Regex("[^A-Za-z0-9 ._-]"), "_").trim().ifEmpty { getString(Res.string.app_name) }
    private fun ByteArray.toJsBytes(): JsAny {
        val result = newShareBytes(size)
        forEachIndexed { index, byte -> setShareByte(result, index, byte.toInt() and 0xFF) }
        return result
    }
}
