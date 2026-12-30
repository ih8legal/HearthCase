package io.github.ih8legal.hearthsounds.data

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Parts of the game's files, such as textures. They stay on the phone until newer ones need the room. */
class PartStore(
    private val folder: File,
    private val servers: GameServers,
) : GameParts {
    override suspend fun <T> load(
        place: GamePlace,
        from: List<String>,
        read: (ByteArray) -> T,
    ): T {
        val file = File(folder, sha1(place.toString().toByteArray()))
        if (file.length() > 0) {
            try {
                return read(file.readBytes()).also { file.setLastModified(System.currentTimeMillis()) }
            } catch (_: IOException) {
                file.delete() // It can't be read, so get it again.
            }
        }
        return servers.fetch(from, place) { bytes -> read(bytes).also { file.keep(bytes) } }
    }

    /** Loads a part that nobody needs yet, unless it is on the phone already. */
    suspend fun fetchAhead(
        place: GamePlace,
        from: List<String>,
    ) {
        val file = File(folder, sha1(place.toString().toByteArray()))
        if (file.length() == 0L) servers.fetch(from, place, file::keep)
    }

    override fun makeRoom() {
        // The times are read only once, because another load can change them.
        val files = folder.listFiles().orEmpty().map { it to it.lastModified() }.sortedByDescending { it.second }
        var size = 0L
        for ((file) in files) {
            size += file.length()
            if (size > MOST_KEPT) file.delete()
        }
    }

    private companion object {
        const val MOST_KEPT = 200_000_000L
    }
}

/** Writes a file so that nobody finds half of one. If the phone can't keep it, it is only downloaded again next time. */
fun File.keep(bytes: ByteArray) {
    val folder = checkNotNull(parentFile)
    folder.mkdirs()
    try {
        val new = File.createTempFile("new", null, folder)
        try {
            new.writeBytes(bytes)
            new.renameTo(this)
        } finally {
            new.delete()
        }
    } catch (_: IOException) {
        // The phone is full.
    }
}

fun sha1(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
