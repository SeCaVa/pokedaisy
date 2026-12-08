package com.pokedaisy.app.companion.data

import com.pokedaisy.app.companion.kits.KitNames

/**
 * Pokémon Hyper Emerald: Lost Artifacts v5.7 with Nn-Exe's QoL patch v2.0, the English build SeCaVa's Spanish
 * translation stands on ([SeCaVaGba]). Retail Emerald edited in place: retail's RAM ([NATIVE_HYPER_EMERALD],
 * gamedata/gen3/hacks/hyper_emerald.toml), its own tables read from the ROM when it starts, as the official kit reads
 * Lost Artifacts v5.7's (kits/official/hyper-emerald/kit.toml, [KitText]) but at this build's addresses, plus what the
 * kit leaves out:
 *  - its type chart, a 19 x 19 byte matrix (10 = 1x) at [TYPE_MATRIX] in the order of gTypeNames but with FAIRY as row
 *    and column 18; FAIRY is type 23 everywhere else (gTypeNames' 23rd name, CLEFAIRY's types), so the chart's 18 is 23
 *    here. Retail's gTypeEffectiveness is blank (0xFF) in this build and in bugfix 2.
 *  - its map sections' names (gRegionMapEntries, retail's place: ROUTE 225, the LOST TOWER ...).
 */
object HyperEmerald {
    const val V2_0_SHA1 = TelemetrySampler.HYPER_EMERALD_V2_0_SHA1

    /** Its tables, as the kit's `[names]` (checked on the ROM: 1,394 species names to Gen 9, 985 moves, 512 items). */
    val NAMES = KitNames(
        species = 0x09AD6580L, speciesCount = 1408,
        baseStats = 0x09AC0000L,
        moves = 0x09AB2EC4L, moveCount = 986,
        battleMoves = 0x09D86419L,
        items = 0x08FC2C7CL, itemCount = 900,
        mixedCase = true,
    )
    const val TYPE_MATRIX = 0x09D76E88L
    private const val MATRIX_TYPES = 19
    private const val MATRIX_FAIRY = 18
    const val FAIRY = 23
    private const val REGION_MAP_ENTRIES = 0x085A147CL
    private const val MAPSECS = 0xD5
    private const val BASE_STATS = 28

    /** Its names and data, read from the running ROM ([KitText.read] + the chart and the map sections). */
    fun read(c: MemoryReader): HackText {
        val kit = KitText.read(c, NAMES)
        val m = c.readCoreMemory(TYPE_MATRIX, MATRIX_TYPES * MATRIX_TYPES)
        val chart = HashMap<Int, Int>()
        fun id(t: Int) = if (t == MATRIX_FAIRY) FAIRY else t
        for (atk in 0 until MATRIX_TYPES) for (def in 0 until MATRIX_TYPES) {
            val x = (m[atk * MATRIX_TYPES + def].toInt() and 0xFF) * 10
            if (x != 100) chart[id(atk) * 100 + id(def)] = x
        }
        val secs = HashMap<Int, String>()
        val entries = c.readCoreMemory(REGION_MAP_ENTRIES, MAPSECS * 8)
        for (k in 0 until MAPSECS) {
            val p = s32le(entries, k * 8 + 4).toLong() and 0xFFFFFFFFL
            if (p !in 0x08000000L..0x09FFFFFFL) continue
            val s = Gen3Text.decode(c.readCoreMemory(p, 24), 0, 24).trim()
            if (s.isNotEmpty() && Gen3Text.UNKNOWN !in s) secs[k] = s
        }
        // Its gender ratios (gBaseStats +0x10): its own species past Emerald's slots aren't Emerald's.
        val ratios = IntArray(NAMES.speciesCount)
        var s = 0
        while (s < NAMES.speciesCount) {
            val n = minOf(128, NAMES.speciesCount - s)
            val raw = c.readCoreMemory(NAMES.baseStats + s * BASE_STATS, n * BASE_STATS)
            for (i in 0 until n) ratios[s + i] = raw[i * BASE_STATS + 0x10].toInt() and 0xFF
            s += n
        }
        return HackText(
            species = kit.species, types = kit.types, moves = kit.moves, items = kit.items, mapSecs = secs,
            typeNames = mapOf(FAIRY to "Fairy"), typeChart = chart, genderRatios = ratios, ownCase = true,
            growthRates = kit.growthRates,
        )
    }
}
