package com.pokedaisy.app.companion.data

/**
 * The randomizer of SeCaVa's Spanish translation of Boundless Black 2 (the Slowking's options, kept in the save). The
 * game never changes its files: it shuffles what it reads as it reads it (a personal record, a level-up list, an
 * evolution, a TM's move) from the save's seed and options. The companion reads the cart's files, so it shows them
 * through the same shuffles here, kept in step with the translation's code (its tables, read from its ARM9:
 * [BoundlessBlack2.Build.randomizerClasses] and the rest).
 *
 * The save's variables 0x41A7 .. 0x41AD ([update]): 0x41A7 the newer options (OP3_*), 0x41A8 the first ones (OP_*),
 * 0x41A9 the state (1 = chosen and fixed; anything else = off, the game as it is), 0x41AA / 0x41AB the seed, 0x41AC the
 * overworld spawns, 0x41AD the v0.6 options (OP2_*).
 */
object BoundlessRandomizer {
    /** The first variable [update] reads, and how many. */
    const val FIRST_VAR = 0x41A7
    /** 0x41A7 .. 0x41AE: the last is the game's options ([BoundlessNuzlocke.OPTIONS_VAR]), not the randomizer's. */
    const val VAR_COUNT = 8

    private const val SPECIES = 1086
    private const val MOVES = 920
    private const val OP_MIX = 0x10
    private const val OP2_MOVES = 0x01
    private const val OP2_ABILITIES = 0x02
    private const val OP2_MACHINES = 0x04
    private const val OP2_BASE_STATS = 0x200
    private const val OP2_TYPES = 0x400
    private const val OP3_EVOLUTIONS = 0x01
    /** The HMs' moves: their TMs aren't shuffled (the map needs them). */
    private val HM_MOVES = setOf(15, 19, 57, 70, 127, 291)

    /** Its tables (the translation's tablas.c): a species' class (4 bits each), the moves and abilities that may come out
     * (a bit each). */
    class Tables(val classes: ByteArray, val moveOk: ByteArray, val abilityOk: ByteArray)

    /** The save's options and seed, as the game reads them. [on] = the state is 1 (otherwise nothing is shuffled). */
    data class State(val options: Int, val options2: Int, val options3: Int, val seed: Int, val on: Boolean) {
        val mix: Boolean get() = options and OP_MIX != 0
        fun two(m: Int) = on && options2 and m != 0
        fun three(m: Int) = on && options3 and m != 0
        val shufflesAnything: Boolean get() = on && (two(OP2_MOVES or OP2_ABILITIES or OP2_MACHINES or OP2_BASE_STATS or OP2_TYPES) || three(OP3_EVOLUTIONS))
    }

    /** Tests set theirs here; otherwise the running cart's ([BoundlessBlack2.Data.randomizer]). */
    @Volatile var tablesOverride: Tables? = null
    val tables: Tables? get() = tablesOverride ?: BoundlessBlack2.data?.randomizer
    @Volatile var state: State? = null
        private set

    /** Reads the variables from [FIRST_VAR] ([VAR_COUNT] u16, little endian) of the running save. */
    fun update(vars: ByteArray?) {
        if (vars == null || vars.size < VAR_COUNT * 2) { state = null; return }
        fun v(i: Int) = (vars[i * 2].toInt() and 0xFF) or ((vars[i * 2 + 1].toInt() and 0xFF) shl 8)
        val s = State(options = v(1), options2 = v(6), options3 = v(0), seed = v(3) or (v(4) shl 16), on = v(2) == 1)
        if (s != state) state = s
    }

    fun reset() { state = null }

    /** The state that changes what the companion shows, or null (randomizer off, or not Boundless). */
    fun active(): Pair<State, Tables>? {
        val s = state?.takeIf { it.shufflesAnything } ?: return null
        val t = tables ?: return null
        return s to t
    }

    // ---- the game's functions (aleatorizador/src/nucleo.c), u32 maths on Int ----

    internal fun h(x0: Int): Int {
        var x = x0 * 0x2C1B3C6D
        x = x xor (x ushr 12)
        x *= 0x297A2D39
        x = x xor (x ushr 15)
        return x
    }

    private fun feistelRound(x: Int, seed: Int, i: Int): Int = (h(x xor (seed + i * -0x61c88647)) ushr 10) and 63

    internal fun speciesClass(t: Tables, s: Int, mix: Boolean): Int {
        if (s < 0 || s >= SPECIES) return 0
        val byte = (t.classes.getOrNull(s shr 1)?.toInt() ?: 0) and 0xFF
        val c = (byte shr ((s and 1) * 4)) and 15
        return if (mix && c != 0) 1 else c
    }

    private fun feistel(x: Int, seed: Int): Int {
        var l = (x shr 6) and 63
        var r = x and 63
        for (i in 0 until 4) { val t = l xor feistelRound(r, seed, i); l = r; r = t }
        return (l shl 6) or r
    }

    /** permuta: [s] to another species of its class (the same one when its class is 0). */
    internal fun permute(t: Tables, s: Int, seed: Int, mix: Boolean): Int {
        val c = speciesClass(t, s, mix)
        if (c == 0) return s
        var x = s
        var guard = 0
        do { x = feistel(x, seed); if (++guard > 8192) return s } while (speciesClass(t, x, mix) != c)
        return x
    }

    private fun bit(table: ByteArray, i: Int): Boolean = i >= 0 && (i shr 3) < table.size && ((table[i shr 3].toInt() shr (i and 7)) and 1) != 0

    private fun permBits(x: Int, sd: Int, b: Int): Int {
        val msk = (1 shl b) - 1
        var l = (x shr b) and msk
        var r = x and msk
        for (i in 0 until 4) { val t = l xor ((h(r xor (sd + i * -0x61c88647)) ushr 7) and msk); l = r; r = t }
        return (l shl b) or r
    }

    /** al_mov_f: move [m] under key [key] (a level-up list's file, 0x4D54 for the TMs). */
    internal fun move(t: Tables, seed: Int, m: Int, key: Int): Int {
        if (m < 0 || m >= MOVES || !bit(t.moveOk, m)) return m
        val sd = seed xor (key * 0x2C1B3C6D) xor 0x3A0F
        var x = m
        var guard = 0
        do { x = permBits(x, sd, 5); if (++guard > 4096) return m } while (x >= MOVES || !bit(t.moveOk, x))
        return x
    }

    /** hab_f: ability [a] under key [key] (species x 8 + form). Randomizer version 2 (v0.75 on, a 64-byte table) shuffles
     * the whole 9-bit id (the hack's abilities 256-413); version 1 only ids up to 255. */
    internal fun ability(t: Tables, seed: Int, a: Int, key: Int): Int {
        val wide = t.abilityOk.size >= 64
        val limit = if (wide) 512 else 256
        if (a < 0 || a >= limit || !bit(t.abilityOk, a)) return a
        val sd = seed xor (key * 0x297A2D39) xor 0x4AB1
        var x = a
        var guard = 0
        do { x = permBits(x, sd, if (wide) 5 else 4); if (++guard > 4096) return a } while (x >= limit || !bit(t.abilityOk, x))
        return x
    }

    /** The six base stats in the personal record's order (HP, ATTACK, DEFENSE, SPEED, SP. ATK, SP. DEF), shuffled. */
    internal fun baseStats(seed: Int, personalOrder: IntArray, key: Int): IntArray {
        val b = personalOrder.copyOf()
        var r = seed xor (key * -0x7a143595) xor 0xBA5E
        for (i in 5 downTo 1) {
            r = h(r + i)
            val j = ((((r ushr 8) and 0xFFFF).toLong() * (i + 1)) ushr 16).toInt()
            val tmp = b[i]; b[i] = b[j]; b[j] = tmp
        }
        return b
    }

    /** The two types (Gen 5's ids, 0..17) for [key]; [twoTypes] = the species had two different ones. */
    internal fun types(seed: Int, twoTypes: Boolean, key: Int): Pair<Int, Int> {
        val r = h(seed xor (key * -0x3d4d51cb) xor 0x71905)
        val t1 = (((r and 0xFFFF).toLong() * 18) ushr 16).toInt()
        var t2 = t1
        if (twoTypes) {
            t2 = (((r ushr 16).toLong() * 17) ushr 16).toInt()
            if (t2 >= t1) t2++
        }
        return t1 to t2
    }

    // ---- what the companion shows ----

    /** A level-up move of species file [species]. */
    fun levelUpMove(species: Int, m: Int): Int {
        val (s, t) = active() ?: return m
        return if (s.two(OP2_MOVES)) move(t, s.seed, m, species) else m
    }

    /** The move a TM teaches (an HM's stays). */
    fun machineMove(m: Int): Int {
        val (s, t) = active() ?: return m
        return if (s.two(OP2_MACHINES) && m != 0 && m !in HM_MOVES) move(t, s.seed, m, 0x4D54) else m
    }

    /** An evolution's target species id. */
    fun evolutionTarget(to: Int): Int {
        val (s, t) = active() ?: return to
        return if (s.three(OP3_EVOLUTIONS) && to in 1 until SPECIES) permute(t, to, s.seed xor 0xE70E701, s.mix) else to
    }

    /** An ability id of species [species] (form 0). */
    fun abilityOf(species: Int, a: Int): Int {
        val (s, t) = active() ?: return a
        return if (s.two(OP2_ABILITIES)) ability(t, s.seed, a, species * 8) else a
    }

    /** The base stats of species [species] in the personal record's order, or [stats] as they are. */
    fun baseStatsOf(species: Int, stats: IntArray): IntArray {
        val (s, _) = active() ?: return stats
        return if (s.two(OP2_BASE_STATS) && stats.size == 6) baseStats(s.seed, stats, species * 8) else stats
    }

    /** The types (Gen 5's ids) of species [species], or [gen5Types] as they are. */
    fun typesOf(species: Int, gen5Types: Pair<Int, Int>): Pair<Int, Int> {
        val (s, _) = active() ?: return gen5Types
        return if (s.two(OP2_TYPES)) types(s.seed, gen5Types.first != gen5Types.second, species * 8) else gen5Types
    }

    /** Whether [typesOf] changes anything now. */
    val shufflesTypes: Boolean get() = active()?.first?.two(OP2_TYPES) == true

    @Volatile private var typesCache: Triple<State, Map<Int, SpeciesTypes>, Map<Int, SpeciesTypes>>? = null

    /** The cart's species types ([base], the app's type ids, by species id) as the save's randomizer has them. */
    fun speciesTypes(base: Map<Int, SpeciesTypes>): Map<Int, SpeciesTypes> {
        val s = active()?.first?.takeIf { it.two(OP2_TYPES) } ?: return base
        typesCache?.let { (cs, cb, out) -> if (cs == s && cb === base) return out }
        val out = base.mapValues { (id, t) ->
            val (a, b) = types(s.seed, t.type1 != t.type2, id * 8)
            SpeciesTypes(gen5Type(a), gen5Type(b))
        }
        typesCache = Triple(s, base, out)
        return out
    }
}
