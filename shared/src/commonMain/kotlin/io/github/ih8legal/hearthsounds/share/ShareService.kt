package io.github.ih8legal.hearthsounds.share

import io.github.ih8legal.hearthsounds.audio.SoundClip


/** @property load gets the sound again, because the phone may have thrown its file away since */
class ShareRequest(
    val cardName: String,
    val soundName: String,
    val artUrl: String,
    val sound: SoundClip,
    val load: suspend () -> SoundClip,
)

enum class ShareResult { SHARED, SAVED, DOWNLOADED, CANCELLED }
interface ShareService {
    val supportsClip: Boolean

    /** The phone keeps a copy in Music. The website only downloads the file. */
    val savesToPhone: Boolean
    suspend fun shareClip(request: ShareRequest): ShareResult
    suspend fun shareSound(request: ShareRequest): ShareResult
    suspend fun saveSound(request: ShareRequest): ShareResult
}
