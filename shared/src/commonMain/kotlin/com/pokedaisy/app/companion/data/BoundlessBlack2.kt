package com.pokedaisy.app.companion.data

import kotlin.concurrent.Volatile
import okio.Path

/**
 * Pokémon Boundless Black 2, in this fork SeCaVa's Spanish translation only ([BUILDS], [buildOf]); upstream reads v1.0 and v1.0.8: US / Europe Black 2 (IREO rev 0) edited in place under a game code of its own,
 * **IMWE** (the header's title is still `POKEMON B2`). Its ARM9 is retail's with about 440 words of hooks and 167 KB of
 * code added past its end (loaded at 0x021FD0C0), every overlay at retail's RAM address: the save pointer, the
 * GameSystem, the field and the battle read as Black 2's ([GEN5_BLACK2]'s addresses, a new game played headless: the
 * `boundless_black2*` fixtures), PC anywhere calls retail's functions and EXPAND counts as retail's does.
 *
 * It runs as [GameKind.BLACK2] with [boundlessBlack2] set and its own tables, all read from the player's cart by
 * [NdsArt.readBoundless] ([data]): 1,085 species ids (retail's 1..649, the egg 650, then 710..1085 for the species
 * added, in no Pokédex order: [Data.national] has each one's number), 919 moves, 1,178 items, an 18th type (Fairy, Gen
 * 5's id 17, the app's 9: [gen5Type]) and Gen 6's chart. Where the added code keeps what retail's tables can't
 * (offsets into the unpacked ARM9, found by reading each hooked function; each build's own, [Build]):
 * - [Build.chart]: 18 x 18 bytes, 4 = 1x;
 * - [Build.newSpecies]: a u16 for each of the [NEW_SPECIES_COUNT] species from [FIRST_NEW_SPECIES], its low 14 bits the
 *   National Dex number, its top 2 the party icon's palette (retail's species keep retail's byte table);
 * - [Build.itemIconGaps]: the item ids past retail's last (638) with no icon of their own, sorted; the others' icons follow
 *   retail's in `/a/0/2/5` as (graphics, palette) pairs from member [NEW_ITEM_ICONS], after two for items 534 and 535;
 * - [Build.newMachines]: records of [Build.newMachineSize] bytes (item u16, move u16, then the machine's number) for the
 *   machines past TM95: 6 bytes up to hack v1.0.10, 8 from v1.1.0 (TM96 .. TM199 and HM07).
 * Its DEX is a National Dex of 1,025 (the added species 650 .. 1025: [speciesOf] / [nationalOf]), their pages from the
 * cart ([categoryLine] & co.) and their seen / caught bits from a block of its own ([Build.dexData]); its Town Map one
 * map 512 wide, Unova and Johto ([TOWN_MAP_PICTURE]). Its save is 1 MB (Black 2's is 512 KB) and a retail Black 2 save is
 * erased as corrupted: it needs a new game (v1.0's save loads in v1.0.8). Another build fails [matches] and is not
 * supported: [buildOf] checks the ARM9 the header points at by its CRC32 ([Build.arm9Crc]), so a build whose code moved
 * is never read with another's offsets (its chart, species and machines read from the wrong place, its ITCM bytes put
 * back wrong after every job), while one that changed only the game's data, ARM9 untouched, still is.
 */
object BoundlessBlack2 {
    const val CODE = "IMWE"
    const val REV = 0
    const val V1_0_SHA1 = "1db491164c7d9475bfd19dfcf328a710489a1981"
    const val V1_0_8_SHA1 = "381dba947f2f8b9429ac31a816cd5e72313e2550"
    /** SeCaVa's Spanish translation v0.65 on hack v1.0.9 (the whole cart, CRC32 D62A1309). */
    const val ES_V0_65_SHA1 = "4d8288b4a3ca2983be43bf09da66c124d0dbc5b0"

    /** The header's ARM9 offset and size (0x20, 0x2C): the ARM9 was stored again at the cart's end, with its added code. */
    const val SIG_OFFSET = 0x20L
    const val SIG_ARM9_OFFSET = 0x1D0DA000L
    const val SIG_ARM9_SIZE = 0x900A4L
    private const val TITLE = "POKEMON B2"

    const val CHART_TYPES = 18
    const val FIRST_NEW_SPECIES = 710
    const val NEW_SPECIES_COUNT = 376
    const val LAST_SPECIES = FIRST_NEW_SPECIES + NEW_SPECIES_COUNT - 1
    const val LAST_RETAIL_ITEM = 638
    const val LAST_ITEM = 1178
    /** `/a/0/2/5`'s first added member (retail's archive has 1025). */
    const val NEW_ITEM_ICONS = 0x401
    const val NEW_MACHINE_COUNT = 25
    /** The most machines past TM95 a descriptor may give (the Definitive Edition has 31: up to TM125). */
    const val MAX_NEW_MACHINES = 128   // 105 on hack v1.1.0 (TM96 .. TM199 and HM07)

    /**
     * One build's code: its ARM9 by CRC32 ([arm9Crc]: the [SIG_ARM9_SIZE] bytes at [SIG_ARM9_OFFSET]), where its added
     * code keeps each table (offsets into the unpacked ARM9) and how far its static buffers sit past v1.0's ([ramShift]:
     * [dexHeader], [dexData], [flagBanks]). v1.0.8 rebuilt the added code over the same header and data: every table
     * byte for byte 0x74 / 0x78 later, the item icon list 0x7A later and one shorter (item 887 got an icon: the game's
     * loop counts 287), the buffers 0x74 later (each one's every reference in the code moved by that), its ITCM image
     * 0xD8 later (the unpacked ARM9 is 0xD8 longer).
     */
    class Build(
        val version: String,
        val sha1: String,
        val arm9Crc: Long,
        val chart: Int,
        val newSpecies: Int,
        val itemIconGaps: Int,
        val itemIconGapCount: Int,
        val newMachines: Int,
        /** Where 0x01FF8000 (the ITCM's image) sits in the unpacked ARM9 ([ITCM_KEEP_ADDR]). */
        val itcmInArm9: Int,
        val ramShift: Long,
        /** The translation's randomizer tables in the ARM9 ([BoundlessRandomizer.Tables]: species classes 543 bytes, the
         * moves 115 and abilities 32 that may come out), -1 where the build has none. */
        val randomizerClasses: Int = -1,
        val randomizerMoves: Int = -1,
        val randomizerAbilities: Int = -1,
        /** [randomizerAbilities]' size: 32 (randomizer version 1) or 64 (version 2, 9-bit abilities, v0.75 on). */
        val randomizerAbilityBytes: Int = RANDOMIZER_ABILITIES,
        /** How many records [newMachines] has: 25 (TM96 .. HM06), 31 on the Definitive Edition base (format 3). */
        val newMachineCount: Int = NEW_MACHINE_COUNT,
        /** Each [newMachines] record's size: 6, or 8 on hack v1.1.0 (format 4). */
        val newMachineSize: Int = 6,
    ) {
        /** "B2DEXEXT" as the game loaded its block: [dexData] - 0x100 ([Gen5ExtraDex]). Another copy 0x80 before the
         * bits is written only by its save code, so it's missing until the player saves in a session (both builds,
         * headless after CONTINUE): the reader checks this one. */
        val dexHeader: Long get() = 0x02208804L + ramShift
        /** Nine bit sets of [DEX_SET_BYTES], bit n = species id n (a static buffer of its added code; headless, a wild
         * battle with an added species). */
        val dexData: Long get() = 0x02208904L + ramShift
        /**
         * Its flags past the save's 3,064 (v1.0's flag lookup at 0x02203C1C): 0x3000 .. 0x33FF from 0x0220B680, 0x3400 ..
         * 0x3FFF from 0x0220B3E8 (v1.0's), a bit each, static buffers of its added code (saved in its own blocks).
         * Johto's arrival flags are 15801 on (headless: FLY's job to New Bark Town set 15803, byte 0x0220B51F bit 3).
         */
        /** The translation's Nuzlocke ([BoundlessNuzlocke]): its used-up zones' bits (its variables 0x51A0 .. 0x51EF,
         * 0x0220B35C in the translation on hack v1.0.9). */
        val nuzlockeZones: Long get() = 0x0220B2E8L + ramShift
        val flagBanks: List<Gen5FlagBank> = listOf(
            Gen5FlagBank(0x3000, 0x33FF, 0x0220B680L + ramShift), Gen5FlagBank(0x3400, 0x3FFF, 0x0220B3E8L + ramShift),
        )
    }

    val V1_0 = Build("v1.0", V1_0_SHA1, 0xA36811EFL, chart = 0xADCB2, newSpecies = 0xA3DD2, itemIconGaps = 0xB074A,
        itemIconGapCount = 288, newMachines = 0xB0ADA, itcmInArm9 = 0xBB8DC, ramShift = 0)
    val V1_0_8 = Build("v1.0.8", V1_0_8_SHA1, 0x5790C029L, chart = 0xADD26, newSpecies = 0xA3E46, itemIconGaps = 0xB07C4,
        itemIconGapCount = 287, newMachines = 0xB0B52, itcmInArm9 = 0xBB9B4, ramShift = 0x74)
    /**
     * This fork reads only SeCaVa's Spanish translation of Boundless Black 2 (github.com/SeCaVa/PokemonBoundlessBlack2-TraduccionCastellano):
     * the English hack's builds above are kept for the fixtures but are not in [BUILDS], so [buildOf] gives null for them.
     * The translation rebuilds the ARM9 (stored again, uncompressed, somewhere else in the cart, with code of its own added),
     * so its offsets change with every release and every update of the hack. From v0.66 on, each release carries a
     * descriptor in its ARM9 ([DESCRIPTOR_MAGIC], [fromDescriptor]) with that build's offsets, written by the
     * translation's build script after checking each table against the hack's; v0.65 (hack v1.0.9) came out before it,
     * so it is told by its ARM9's CRC32 ([ES_V0_65]).
     */
    val ES_V0_65 = Build("ES v0.65", ES_V0_65_SHA1, 0xFAD03BE6L, chart = 0xADD26, newSpecies = 0xA3E46, itemIconGaps = 0xB07C4,
        itemIconGapCount = 287, newMachines = 0xB0B52, itcmInArm9 = 0xBCC28, ramShift = 0x74,
        randomizerClasses = 0xCBB28, randomizerMoves = 0xCAB98, randomizerAbilities = 0xCAB78)
    val BUILDS = listOf(ES_V0_65)

    /** "SeCaVa-PokeDaisy": the descriptor's first 16 bytes, then format 1's fields ([fromDescriptor]). */
    val DESCRIPTOR_MAGIC = "SeCaVa-PokeDaisy".encodeToByteArray()
    const val DESCRIPTOR_SIZE = 0x40
    /** Format 2's (v0.66 on): 0x20 more bytes, the randomizer's version (1) and tables ([fromDescriptor]). */
    const val DESCRIPTOR_SIZE_2 = 0x60
    const val RANDOMIZER_CLASSES = 543
    const val RANDOMIZER_MOVES = 115
    const val RANDOMIZER_ABILITIES = 32
    const val RANDOMIZER_ABILITIES_2 = 64
    /** The largest ARM9 [buildOf] reads (the translation's is about 0xCC000 bytes). */
    private const val MAX_ARM9 = 0x200000

    /**
     * The build a descriptor at [at] in [arm9] describes, or null when it isn't one: format u32 (1) at +0x10, then u32
     * chart, new species, item icon gaps, gap count, new machines, ITCM image in the ARM9, s32 RAM shift, and 16 bytes of
     * the translation's version (ASCII). Offsets past the ARM9 or a gap count past the added items' make it null.
     */
    fun fromDescriptor(arm9: ByteArray, at: Int, crc: Long): Build? {
        val format = if (at >= 0 && at + DESCRIPTOR_SIZE <= arm9.size) u32le(arm9, at + 0x10) else 0L
        if (format != 1L && (format !in 2L..4L || at + DESCRIPTOR_SIZE_2 > arm9.size)) return null
        val f = IntArray(7) { u32le(arm9, at + 0x14 + it * 4).toInt() }
        val (chart, species, gaps, gapCount, machines) = f
        val itcm = f[5]
        val ramShift = f[6].toLong()
        val inArm9 = { o: Int, n: Int -> o >= 0 && o + n <= arm9.size }
        // Format 3 (v0.72 on, the Definitive Edition base): +0x50 how many machines past TM95 ([NEW_MACHINE_COUNT] if 0).
        val machineCount = if (format >= 3L) u32le(arm9, at + 0x50).toInt().takeIf { it != 0 } ?: NEW_MACHINE_COUNT
            else NEW_MACHINE_COUNT
        if (machineCount !in 1..MAX_NEW_MACHINES) return null
        // Format 4 (v0.76 on, hack v1.1.0): +0x54 each machine record's size (8 there; 6 before).
        val machineSize = if (format >= 4L) u32le(arm9, at + 0x54).toInt() else 6
        if (machineSize != 6 && machineSize != 8) return null
        if (!inArm9(chart, CHART_TYPES * CHART_TYPES) || !inArm9(species, NEW_SPECIES_COUNT * 2) ||
            gapCount !in 1..(LAST_ITEM - LAST_RETAIL_ITEM) || !inArm9(gaps, gapCount * 2) ||
            !inArm9(machines, machineCount * machineSize) || !inArm9(itcm + (ITCM_KEEP_ADDR - 0x01FF8000), ITCM_KEEP_LEN) ||
            ramShift !in -0x10000L..0x10000L) return null
        val version = asciiString(arm9, at + 0x30, 16).trimEnd('\u0000', ' ')
        // Format 2: +0x40 the randomizer's version (1: the one BoundlessRandomizer follows), +0x44 its species classes,
        // +0x48 its moves, +0x4C its abilities; another version leaves the companion showing the cart as it is.
        // Version 2 (v0.75 on): the same, with 9-bit abilities (a 64-byte table instead of 32).
        val rndVersion = if (format >= 2L) u32le(arm9, at + 0x40) else 0L
        val abilityBytes = if (rndVersion == 2L) RANDOMIZER_ABILITIES_2 else RANDOMIZER_ABILITIES
        val rnd = if (rndVersion == 1L || rndVersion == 2L) IntArray(3) { u32le(arm9, at + 0x44 + it * 4).toInt() }
            .takeIf { inArm9(it[0], RANDOMIZER_CLASSES) && inArm9(it[1], RANDOMIZER_MOVES) && inArm9(it[2], abilityBytes) }
            else null
        return Build("ES v$version", "", crc, chart = chart, newSpecies = species, itemIconGaps = gaps,
            itemIconGapCount = gapCount, newMachines = machines, itcmInArm9 = itcm, ramShift = ramShift,
            randomizerClasses = rnd?.get(0) ?: -1, randomizerMoves = rnd?.get(1) ?: -1, randomizerAbilities = rnd?.get(2) ?: -1,
            randomizerAbilityBytes = abilityBytes,
            newMachineCount = machineCount, newMachineSize = machineSize)
    }

    /** The build [read] (cart offset, length) is, or null for anything else: only the Spanish translation ([BUILDS]). */
    fun buildOf(read: (Long, Int) -> ByteArray?): Build? {
        val head = read(0, 0x30)?.takeIf { it.size == 0x30 } ?: return null
        if (asciiString(head, 0x0C, 4) != CODE || (head[0x1E].toInt() and 0xFF) != REV ||
            asciiString(head, 0, TITLE.length) != TITLE) return null
        val off = u32le(head, SIG_OFFSET.toInt())
        val size = u32le(head, 0x2C)
        if (size !in 0x1000L..MAX_ARM9.toLong()) return null
        val arm9 = read(off, size.toInt())?.takeIf { it.size == size.toInt() } ?: return null
        val crc = crc32(arm9)
        BUILDS.firstOrNull { it.arm9Crc == crc }?.let { return it }
        val at = indexOf(arm9, DESCRIPTOR_MAGIC)
        return if (at >= 0 && indexOf(arm9, DESCRIPTOR_MAGIC, at + 1) < 0) fromDescriptor(arm9, at, crc) else null
    }

    private fun indexOf(b: ByteArray, pat: ByteArray, from: Int = 0): Int {
        outer@ for (i in from..b.size - pat.size) {
            for (j in pat.indices) if (b[i + j] != pat[j]) continue@outer
            return i
        }
        return -1
    }

    /** Whether [read] (cart offset, length) is one of its builds ([buildOf]). */
    fun matches(read: (Long, Int) -> ByteArray?): Boolean = buildOf(read) != null

    /** A species' party icon in `/a/0/0/7` (member 8 + 2 x this): retail's species their own id, the added ones theirs
     * + [NEW_ICON_SHIFT] (the game's own function: member (species - 710 + 755) x 2); forms' icons come after. */
    fun iconNumber(species: Int): Int = if (species >= FIRST_NEW_SPECIES) species + NEW_ICON_SHIFT else species
    const val NEW_ICON_SHIFT = 41

    /** Where its cart keeps the added species' DEX pages: categories (a/0/0/2 bank 464) from line [NEW_CATEGORIES],
     * descriptions (bank 442) from [NEW_DESCRIPTIONS] (both past retail's lines, forms included), front pictures
     * (a/0/0/4, 20 members a species as retail's) from member [NEW_FRONTS], each in species id order. */
    const val NEW_CATEGORIES = 650
    const val NEW_DESCRIPTIONS = 733
    const val NEW_FRONTS = 15065
    fun categoryLine(species: Int): Int = if (species >= FIRST_NEW_SPECIES) NEW_CATEGORIES + species - FIRST_NEW_SPECIES else species
    fun descriptionLine(species: Int): Int = if (species >= FIRST_NEW_SPECIES) NEW_DESCRIPTIONS + species - FIRST_NEW_SPECIES else species
    fun frontMember(species: Int): Int = if (species >= FIRST_NEW_SPECIES) NEW_FRONTS + (species - FIRST_NEW_SPECIES) * 20 else species * 20

    /**
     * Its Town Map is one map 512 x 168 pixels wide, Unova on the left (Black 2's places, at Black 2's points) and the
     * region it added on the right, which the game scrolls to: in `/a/0/8/4` member [TOWN_MAP_PICTURE] the picture (a
     * 256-colour palette, then 512 x 256 8bpp pixels, one a byte), member [TOWN_MAP_SCREEN] the routes and places drawn
     * on it (a 64 x 21 screen over member [TOWN_MAP_TILES]'s 8bpp tiles in member [TOWN_MAP_PALETTE]'s palettes); its
     * places `/a/0/8/5` member [TOWN_MAP_PLACES] (Black 2's 54-byte records, Black 2's 85 then 53 of its own). Its
     * sprites are Black 2's (members 2, 8, 12 unchanged). Checked against the game's own Town Map headless.
     */
    const val TOWN_MAP_PICTURE = 23
    const val TOWN_MAP_SCREEN = 24
    const val TOWN_MAP_TILES = 22
    const val TOWN_MAP_PALETTE = 21
    const val TOWN_MAP_PLACES = 1
    const val TOWN_MAP_WIDTH = 512
    /**
     * Its own code fills the ITCM to 0x01FFFDA0 (retail Black 2's ends at 0x01FF9400), over where the PC and FLY jobs'
     * hook and arguments go (pk_nds_call_abi.h: from 0x01FFC000). The [ITCM_KEEP_LEN] bytes from [ITCM_KEEP_ADDR] as
     * its cart has them ([Data.itcm]) go to the core (pk_nds_call_keep_itcm), which puts them back after every job:
     * left written over, its battle bag and party screens jumped into our job's arguments (headless, a data abort and a
     * hung battle). The ITCM's image is the unpacked ARM9's from [Build.itcmInArm9] (0x01FF8000 there; v1.0: every byte
     * of 0x01FF9400 .. 0x01FFFDA0 checked against the running game's; v1.0.8: all but 12 bytes at 0x01FFFC54, past the
     * window, which the game changes as it runs).
     */
    const val ITCM_KEEP_ADDR = 0x01FFC000
    const val ITCM_KEEP_LEN = 0x2000

    /** The flags its Town Map marks places by, in [places]' order: a town's arrival flag (kinds 0, 3, 5), what shows a
     * kind 4 place (below 0xF000: a story flag). [Telemetry.townsVisited]'s bit n is the n-th. */
    fun markFlags(places: List<Gen5TownMapPlace>): List<Int> = places.mapNotNull { p ->
        when {
            p.kind == 4 -> p.shownBy.takeIf { it in 0 until 0xF000 }
            p.flag >= 0 && p.kind in intArrayOf(0, 3, 5) -> p.flag
            else -> null
        }
    }.distinct()

    /** [buildOf] on a plain ROM file. */
    fun buildOf(rom: Path): Build? = runCatching { withRomFile(rom) { buildOf(it.cartReader()) } }.getOrNull()

    /** [matches] on a plain ROM file. */
    fun matches(rom: Path): Boolean = buildOf(rom) != null

    /**
     * An added item's icon in `/a/0/2/5` as graphics shl 16 or palette, by the game's own rule ([gaps] = the cart's
     * [Build.itemIconGaps]): items 534 and 535 take the first two added pairs, an item past retail's last the next ones in
     * id order with the listed ids skipped (those draw item 0's). Null for a retail item (retail's table) or a skipped one.
     */
    fun newItemIcon(item: Int, gaps: IntArray): Int? {
        val index = when {
            item == 534 -> 0
            item == 535 -> 1
            item !in LAST_RETAIL_ITEM + 1..LAST_ITEM || item in gaps -> return null
            else -> item - LAST_RETAIL_ITEM + 1 - gaps.count { it < item }
        }
        return ((NEW_ITEM_ICONS + index * 2) shl 16) or (NEW_ITEM_ICONS + 1 + index * 2)
    }

    /** Its tables from the player's cart ([NdsArt.readBoundless]); null until read, or for another game. */
    class Data(
        /** The build they came from (its RAM: [Build.dexData], [Build.flagBanks]). */
        val build: Build,
        /** What the Redux hacks' carts give too: types, moves, categories, chart, retail's machines, icons, wild rates. */
        val tables: Black2Redux.Data,
        /** Each added species' National Dex number, by species id ([FIRST_NEW_SPECIES]..[LAST_SPECIES]). */
        val national: Map<Int, Int>,
        /** The machines past TM95: item id -> the move it teaches. */
        val newMachines: Map<Int, Int>,
        /** Each zone's place name line (the cart's zone table; the game has more than 255 places). */
        val zonePlaces: Map<Int, Int>,
        /** Its Town Map's places ([TOWN_MAP_PLACES]: Unova's as Black 2's, then the added region's, east of it) and each
         * zone's place among them (-1 none), as Black 2's [townMapZonesBlack2]. */
        val townMapPlaces: List<Gen5TownMapPlace> = emptyList(),
        val townMapZones: IntArray = IntArray(0),
        /** FLY's towns: its Town Map's places with an arrival flag (Black 2's 24, then Johto's 16), as [flySpotsBlack2]. */
        val flySpots: List<FlySpot> = emptyList(),
        /** Its own ITCM code under our jobs' hook ([ITCM_KEEP_ADDR], [ITCM_KEEP_LEN] bytes); empty if it didn't fit. */
        val itcm: ByteArray = ByteArray(0),
        /** The translation's randomizer tables ([BoundlessRandomizer]), null when the build doesn't say where they are. */
        val randomizer: BoundlessRandomizer.Tables? = null,
    ) {
        /** [national] the other way: the species id of each added National Dex number (650 .. 1025). */
        val speciesByNational: Map<Int, Int> = national.entries.associate { (species, n) -> n to species }
    }

    /** Its Pokédex for the species it added ([Gen5ExtraDex]): "B2DEXEXT" at [Build.dexHeader], nine bit sets of
     * [DEX_SET_BYTES] from [Build.dexData]. */
    const val DEX_SET_BYTES = 0x9A

    /** The last National Dex number: the added species are 650 .. 1025, one each. */
    const val LAST_NATIONAL = 1025

    /** A National Dex number's species id: retail's own to 649, the added ones' from the cart's table ([Data.national]). */
    fun speciesOf(national: Int): Int =
        if (national < RETAIL_SPECIES_END) national else data?.speciesByNational?.get(national) ?: 0

    /** A species id's National Dex number; 0 for the egg and retail's forms (650 .. 709). */
    fun nationalOf(species: Int): Int = when {
        species < RETAIL_SPECIES_END -> species
        species >= FIRST_NEW_SPECIES -> data?.national?.get(species) ?: 0
        else -> 0
    }
    private const val RETAIL_SPECIES_END = 650

    @Volatile var data: Data? = null

    /** The running cart's build (the Poller sets it when it finds the game); null before, or for another game. */
    @Volatile var build: Build? = null
}
