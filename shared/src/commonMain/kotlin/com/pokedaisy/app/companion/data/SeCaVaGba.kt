package com.pokedaisy.app.companion.data

/**
 * SeCaVa's Spanish translations of GBA ROM hacks (github.com/SeCaVa): Unbound, Radical Red, Odyssey, Ghost Grey,
 * Lazarus, SoulGold, Emerald Rogue and Hyper Emerald. A translation is the English hack with its text in Spanish, so
 * the companion reads it as that hack - the same config, guide, art and features - with the names in the ROM's own
 * Spanish. It's told by a descriptor the translation carries (the [MAGIC] "SeCaVa-PokeDaisy", like Boundless Black 2's
 * in its ARM9: [BoundlessBlack2.DESCRIPTOR_MAGIC]), written by the translation's build after checking every table
 * against the English hack's, so every new release works without a new app; the releases out before it are told by
 * their SHA-1 ([PUBLISHED]).
 *
 * The descriptor (format [FORMAT], little-endian):
 *  - +0x00 the magic (16 bytes), +0x10 u32 format, +0x14 the English hack's SHA-1 (20 bytes: the build the
 *    translation stands on, as [Poller] masks it), +0x28 the translation's version (16 ASCII bytes), +0x38 u16 how
 *    many tables, u16 how many config overrides, u32 reserved.
 *  - +0x40 the tables, 16 bytes each ([Table]): u8 kind ([Kind]), u8 flags (1 the entry holds a pointer to the name,
 *    2 an inline name field may hold a pointer instead: the translation's longer names), u8 the name's offset in the
 *    entry, u8 its longest length, u32 entry 0's ROM address, u16 stride, u16 count, u16 the first id, u8 where a u16
 *    id sits in the entry (0xFF: ids by position from the first), u8 reserved.
 *  - then the overrides, 32 bytes each ([applyOverrides]): a config field's name (24 ASCII bytes) and its u32 value,
 *    u32 reserved - for a build that moved a table the English hack's config points at (Unbound's Z-A build moved gItems).
 */
object SeCaVaGba {
    val MAGIC = "SeCaVa-PokeDaisy".encodeToByteArray()
    const val FORMAT = 0x101
    private const val HEADER = 0x40
    private const val TABLE = 16
    private const val OVERRIDE = 32
    private const val MAX_TABLES = 32
    private const val MAX_OVERRIDES = 32
    // The most bytes a descriptor can take.
    private const val LONGEST = HEADER + MAX_TABLES * TABLE + MAX_OVERRIDES * OVERRIDE

    enum class Kind(val id: Int) { SPECIES(1), MOVES(2), ITEMS(3), NATURES(4), MAPSECS(5), ABILITIES(6) }

    class Table(
        val kind: Int, val flags: Int, val nameOff: Int, val maxLen: Int, val addr: Long, val stride: Int,
        val count: Int, val first: Int, val idOff: Int,
    )

    class Descriptor(val baseSha1: String, val version: String, val tables: List<Table>, val overrides: Map<String, Long>)

    /** The descriptor of the ROM running now, or null: set by [identify], cleared with the ROM. */
    @Volatile
    var active: Descriptor? = null
        private set

    /** The names read from the running translation ([active]), read once per ROM by [readText]. */
    @Volatile
    var text: GameText? = null
        private set

    fun clear() {
        active = null
        text = null
    }

    /**
     * The English hack's SHA-1 if the running ROM (its masked [sha1]; [magicAt] where the hashing pass saw [MAGIC], from
     * [findMagic]) is one of the translations, else null; it becomes [active]. A published release by its hash, else the
     * descriptor in the ROM.
     */
    fun identify(reader: MemoryReader, sha1: String, magicAt: Long?): String? {
        clear()
        val d = published(sha1) ?: magicAt?.let { at ->
            runCatching { reader.readCoreMemory(0x08000000L + at, LONGEST) }.getOrNull()?.let { parse(it, 0) }
        } ?: return null
        active = d
        return d.baseSha1
    }

    /** The published release's descriptor by its [sha1] (the file's or the masked one: both are listed). */
    fun published(sha1: String?): Descriptor? = sha1?.let { PUBLISHED[it.lowercase()] }?.let { parse(hexBytes(it), 0) }

    /**
     * Where [MAGIC] starts in [chunk] (4-aligned, at ROM offset [chunkOff] + the index), or null. The hashing pass
     * calls it on every chunk it reads, so finding the descriptor costs no extra read.
     */
    fun findMagic(chunk: ByteArray, chunkOff: Long): Long? {
        var i = ((4 - (chunkOff and 3).toInt()) and 3)
        while (i + MAGIC.size <= chunk.size) {
            if (chunk[i] == MAGIC[0] && matchesAt(chunk, i)) return chunkOff + i
            i += 4
        }
        return null
    }

    /**
     * The descriptor of a ROM file ([sha1] its whole-file hash, [readAt] a random read): the library's support check.
     * A published release by hash, else a scan of the file for [MAGIC].
     */
    fun descriptorOfFile(sha1: String?, size: Long, readAt: (Long, Int) -> ByteArray?): Descriptor? {
        published(sha1)?.let { return it }
        val chunk = 1 shl 20
        var off = 0L
        while (off < size) {
            val b = readAt(off, minOf(chunk.toLong(), size - off).toInt()) ?: return null
            findMagic(b, off)?.let { at -> return readAt(at, minOf(LONGEST.toLong(), size - at).toInt())?.let { parse(it, 0) } }
            off += chunk
        }
        return null
    }

    private fun matchesAt(b: ByteArray, at: Int): Boolean {
        if (at + MAGIC.size > b.size) return false
        for (j in MAGIC.indices) if (b[at + j] != MAGIC[j]) return false
        return true
    }

    /** The descriptor at [at] in [b], or null when it isn't a well-formed one of [FORMAT]. */
    fun parse(b: ByteArray, at: Int): Descriptor? {
        if (at + HEADER > b.size || !matchesAt(b, at) || u32(b, at + 0x10) != FORMAT.toLong()) return null
        val sha1 = (0 until 20).joinToString("") { (b[at + 0x14 + it].toInt() and 0xFF).toString(16).padStart(2, '0') }
        val version = b.copyOfRange(at + 0x28, at + 0x38).takeWhile { it != 0.toByte() }.toByteArray().decodeToString()
        val n = u16(b, at + 0x38)
        val m = u16(b, at + 0x3A)
        if (n !in 1..MAX_TABLES || m !in 0..MAX_OVERRIDES || at + HEADER + n * TABLE + m * OVERRIDE > b.size) return null
        val tables = (0 until n).map { k ->
            val o = at + HEADER + k * TABLE
            Table(
                kind = b[o].toInt() and 0xFF, flags = b[o + 1].toInt() and 0xFF, nameOff = b[o + 2].toInt() and 0xFF,
                maxLen = b[o + 3].toInt() and 0xFF, addr = u32(b, o + 4), stride = u16(b, o + 8), count = u16(b, o + 10),
                first = u16(b, o + 12), idOff = b[o + 14].toInt() and 0xFF,
            )
        }
        if (tables.any { it.addr !in 0x08000000L until 0x0A000000L || it.stride == 0 || it.maxLen == 0 }) return null
        val overrides = (0 until m).associate { k ->
            val o = at + HEADER + n * TABLE + k * OVERRIDE
            b.copyOfRange(o, o + 24).takeWhile { it != 0.toByte() }.toByteArray().decodeToString() to u32(b, o + 24)
        }
        return Descriptor(sha1, version, tables, overrides)
    }

    /** [cfg] with the [active] descriptor's overrides; [cfg] itself when it has none. */
    fun applyOverrides(cfg: NativeConfig): NativeConfig {
        val o = active?.overrides?.takeIf { it.isNotEmpty() } ?: return cfg
        var c = cfg
        for ((name, v) in o) c = when (name) {
            "itemDescs.base" -> c.itemDescs?.let { c.copy(itemDescs = it.copy(base = v)) } ?: c
            "itemDescs.next.base" -> c.itemDescs?.next?.let { n -> c.copy(itemDescs = c.itemDescs!!.copy(next = n.copy(base = v))) } ?: c
            "monIconTable" -> c.copy(monIconTable = v)
            "monIconPaletteIndices" -> c.copy(monIconPaletteIndices = v)
            "monIconPaletteTable" -> c.copy(monIconPaletteTable = v)
            "itemIconTable" -> c.copy(itemIconTable = v)
            "extraItemIconTable" -> c.copy(extraItemIconTable = v)
            // A translation built from the hack's source (Emerald Rogue) can move RAM and the Pokédex's ROM tables too.
            "saveBlock1Ptr" -> c.copy(saveBlock1Ptr = v)
            "saveBlock2Ptr" -> c.copy(saveBlock2Ptr = v)
            "pokedex.speciesInfo" -> c.pokedex?.let { c.copy(pokedex = it.copy(speciesInfo = v)) } ?: c
            "pokedex.abilityNames" -> c.pokedex?.let { c.copy(pokedex = it.copy(abilityNames = v)) } ?: c
            "pokedex.regionalOrder" -> c.pokedex?.let { c.copy(pokedex = it.copy(regionalOrder = v)) } ?: c
            // SoulGold: our English base is a third v1.2.1 build, its ROM data a few bytes from the config's.
            "monIconPalettes" -> c.copy(monIconPalettes = v)
            "guide.trainers" -> c.guideTables?.let { c.copy(guideTables = it.copy(trainers = v)) } ?: c
            "guide.altTrainers" -> c.guideTables?.let { g -> c.copy(guideTables = g.copy(altTrainers = listOf(v) + g.altTrainers.drop(1))) } ?: c
            "guide.wildHeaders" -> c.guideTables?.let { c.copy(guideTables = it.copy(wildHeaders = v)) } ?: c
            "guide.mapGroups" -> c.guideTables?.let { c.copy(guideTables = it.copy(mapGroups = v)) } ?: c
            else -> c
        }
        return c
    }

    /**
     * The running translation's names from its ROM ([active]'s tables) over the English hack's ([baseSpecies] ...,
     * read before the translation's text is in place: a name the ROM doesn't give keeps the hack's); [text] from then on.
     */
    fun readText(
        reader: MemoryReader, size: Long, baseSpecies: Map<Int, String>, baseMoves: Map<Int, MoveInfo>,
        baseItems: Map<Int, String>, baseMapSecs: Map<Int, MapSecInfo>,
    ): GameText? {
        val d = active ?: return null
        text?.let { return it }
        val byKind = HashMap<Int, MutableMap<Int, String>>()
        for (t in d.tables) byKind.getOrPut(t.kind) { HashMap() }.putAll(read(reader, size, t))
        // Hyper Emerald's font moved its glyphs: its 0x03 (the charset's Â) draws Á, which the translation writes there.
        if (d.baseSha1 == HyperEmerald.V2_0_SHA1) for (m in byKind.values) m.replaceAll { _, v -> v.replace('Â', 'Á') }
        val natures = byKind[Kind.NATURES.id]?.let { m -> (0 until 25).map { m[it] ?: "" } }?.takeIf { l -> l.all { it.isNotEmpty() } }
        val g = GameText(
            { baseSpecies + byKind[Kind.SPECIES.id].orEmpty() }, { byKind[Kind.MOVES.id].orEmpty() },
            { baseItems + byKind[Kind.ITEMS.id].orEmpty() },
            natures ?: SPANISH_NATURES, { byKind[Kind.MAPSECS.id].orEmpty() }, { IntArray(0) },
            englishMapSecs = { baseMapSecs }, englishMoves = { baseMoves },
        )
        text = g
        return g
    }

    /** One table's names by id: the entries that read as text. */
    private fun read(reader: MemoryReader, size: Long, t: Table): Map<Int, String> {
        val out = HashMap<Int, String>()
        val span = t.count.toLong() * t.stride
        val base = t.addr - 0x08000000L
        if (base < 0 || base + span > size) return out
        val all = runCatching { readChunked(reader, t.addr, span.toInt()) }.getOrNull() ?: return out
        // An id-keyed table (CFRU's gItems) can run into junk records past its end: the first record with an id wins.
        val seen = HashSet<Int>()
        for (i in 0 until t.count) {
            val e = i * t.stride
            val id = if (t.idOff != 0xFF) u16(all, e + t.idOff) else t.first + i
            if (t.idOff != 0xFF && !seen.add(id)) continue
            val nameAt = e + t.nameOff
            val pointer = when {
                t.flags and 1 != 0 -> u32(all, nameAt)
                t.flags and 2 != 0 && nameAt + 8 <= all.size && (all[nameAt + 3].toInt() and 0xFF) in 0x08..0x09 &&
                    (4 until 8).all { all[nameAt + it] == 0.toByte() } -> u32(all, nameAt)
                else -> -1L
            }
            val name = if (pointer >= 0) {
                if (pointer !in 0x08000000L until 0x08000000L + size) continue
                val raw = runCatching { reader.readCoreMemory(pointer, 40) }.getOrNull() ?: continue
                decode(raw, 0, 40)
            } else decode(all, nameAt, t.maxLen)
            if (!name.isNullOrBlank()) out[id] = name
        }
        return out
    }

    /** The name in [b] at [off], up to [max] bytes or its 0xFF; null when it isn't one (no end, or not text). */
    private fun decode(b: ByteArray, off: Int, max: Int): String? {
        if (off >= b.size) return null
        val end = minOf(b.size, off + max)
        val term = (off until end).firstOrNull { b[it] == 0xFF.toByte() }
        if (term == null && end - off < max) return null
        val s = Gen3Text.decode(b, off, (term ?: end) - off).trim()
        return s.takeIf { it.isNotEmpty() && Gen3Text.UNKNOWN !in it && it.any { c -> c.isLetter() } }
    }

    private fun readChunked(reader: MemoryReader, addr: Long, len: Int): ByteArray {
        val out = ByteArray(len)
        var off = 0
        while (off < len) {
            val n = minOf(1 shl 20, len - off)
            reader.readCoreMemory(addr + off, n).copyInto(out, off)
            off += n
        }
        return out
    }

    private val SPANISH_NATURES = listOf(
        "Fuerte", "Huraña", "Audaz", "Firme", "Pícara", "Osada", "Dócil", "Plácida", "Agitada", "Floja",
        "Miedosa", "Activa", "Seria", "Alegre", "Ingenua", "Modesta", "Afable", "Mansa", "Tímida", "Alocada",
        "Serena", "Amable", "Grosera", "Cauta", "Rara",
    )

    private fun u16(b: ByteArray, o: Int): Int = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    private fun u32(b: ByteArray, o: Int): Long = (u16(b, o).toLong()) or (u16(b, o + 2).toLong() shl 16)

    private fun hexBytes(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    /**
     * The releases out before their ROM carried the descriptor, by the ROM's masked SHA-1: their descriptor as the
     * translation's tool writes it (herramientas\pokedaisy\ficha.py, checked against each English hack). Generated:
     * SeCaVaGbaPublished.kt.
     */
    private val PUBLISHED: Map<String, String> get() = SECAVA_GBA_PUBLISHED
}

/** The running translation's names ([SeCaVaGba.text]): the code [gameText] answers it for. */
const val SECAVA_ES_TEXT = "SECAVA_ES"
