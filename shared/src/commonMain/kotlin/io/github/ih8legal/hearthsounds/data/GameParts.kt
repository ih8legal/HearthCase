package io.github.ih8legal.hearthsounds.data

/** Where the game's textures and meshes are kept. The phone uses files. The website uses its cache. */
interface GameParts {
    /**
     * What [read] makes of a part, from what is already kept or else from the first server that has it.
     *
     * @param read throws an [IOException] if the bytes are damaged
     */
    suspend fun <T> load(
        place: GamePlace,
        from: List<String>,
        read: (ByteArray) -> T,
    ): T

    /** Drops parts that have not been used for a long time, when there is a limit. */
    fun makeRoom()
}
