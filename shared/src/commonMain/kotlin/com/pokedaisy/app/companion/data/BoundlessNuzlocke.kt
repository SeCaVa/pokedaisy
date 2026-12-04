package com.pokedaisy.app.companion.data

/**
 * The Nuzlocke of SeCaVa's Spanish translation of Boundless Black 2 (an option in the game's own menu, kept in the save).
 * Unlike the companion's NUZLOCKE tab, which only keeps score, the game's changes the game: the first wild Pokémon of
 * each zone uses the zone up (a ball there is given back), a species already caught can't be caught and doesn't use
 * one up, a shiny always can, fainted Pokémon go to the PC's last box, and, as an option, a level cap by badges (no
 * experience at the cap). While it's on, the companion shows the game's run instead of keeping one of its own.
 *
 * The save's variable 0x41AE: bit 1 ([NUZLOCKE]) the Nuzlocke, bit 2 ([LEVEL_CAP]) its level cap. The used-up zones are
 * a bit each, zone id n = bit n, in the translation's variables 0x51A0 .. 0x51EF: a static buffer of the hack's added
 * code ([Build.nuzlockeZones], saved with the game).
 */
object BoundlessNuzlocke {
    const val OPTIONS_VAR = 0x41AE
    const val NUZLOCKE = 0x02
    const val LEVEL_CAP = 0x04
    /** The zones' bits (1,280 zones). */
    const val ZONE_BYTES = 160

    /** The game's run: [zones] the used-up zone ids, [names] their places' names (several zones may share one). */
    data class State(val levelCap: Boolean, val zones: Set<Int>, val names: Map<Int, String> = emptyMap()) {
        /** The used-up places, by name, once each. */
        val places: List<String> get() = names.values.filter { it.isNotBlank() }.distinct().sorted()
    }

    @Volatile var state: State? = null
        private set

    /** The options variable and, with the Nuzlocke on, the zones' bits ([ZONE_BYTES]) and a zone's place name; null
     * options = not Boundless. */
    fun update(options: Int?, zoneBits: () -> ByteArray?, name: (Int) -> String? = { null }) {
        if (options == null || options and NUZLOCKE == 0) { state = null; return }
        val bits = zoneBits()
        val zones = HashSet<Int>()
        if (bits != null) for (i in 0 until minOf(bits.size, ZONE_BYTES)) {
            val b = bits[i].toInt() and 0xFF
            for (k in 0 until 8) if ((b shr k) and 1 != 0) zones += i * 8 + k
        }
        val levelCap = options and LEVEL_CAP != 0
        val old = state
        if (old != null && old.levelCap == levelCap && old.zones == zones) return
        state = State(levelCap, zones, zones.associateWith { name(it).orEmpty() })
    }

    fun reset() { state = null }
}
