package com.pokedaisy.app.companion.data

import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoundlessRandomizerTest {
    @AfterTest
    fun clear() {
        BoundlessRandomizer.tablesOverride = null
        BoundlessRandomizer.reset()
    }

    private fun vars(options3: Int, options: Int, on: Boolean, seed: Int, options2: Int): ByteArray {
        val v = intArrayOf(options3, options, if (on) 1 else 0, seed and 0xFFFF, seed ushr 16, 0, options2, 0)
        return ByteArray(v.size * 2) { i -> (v[i / 2] shr ((i and 1) * 8)).toByte() }
    }

    /** Tables where every move and ability may come out and every species is class 1. */
    private val open = BoundlessRandomizer.Tables(ByteArray(543) { 0x11 }, ByteArray(115) { -1 }, ByteArray(32) { -1 })

    /** Randomizer version 2 (v0.75 on): a 64-byte ability table, 9-bit ids (the hack's abilities 256-413 too). The values
     * come from the game's C (aleatorizador/src/nucleo.c hab_f) with every ability allowed. */
    @Test
    fun abilitiesWith9Bits() {
        val wide = BoundlessRandomizer.Tables(ByteArray(543) { 0x11 }, ByteArray(115) { -1 }, ByteArray(64) { -1 })
        assertEquals(307, BoundlessRandomizer.ability(wide, 0x2468ACE, 298, 859 * 8))
        assertEquals(261, BoundlessRandomizer.ability(wide, 0x2468ACE, 1, 8))
        assertEquals(27, BoundlessRandomizer.ability(wide, 12345, 413, 1010 * 8))
        val all = (0 until 512).map { BoundlessRandomizer.ability(wide, 99, it, 77) }
        assertEquals(512, all.toSet().size)
        assertEquals(298, BoundlessRandomizer.ability(open, 0x2468ACE, 298, 859 * 8))   // version 1 leaves ids over 255
    }

    @Test
    fun offOrNoTablesChangesNothing() {
        BoundlessRandomizer.update(vars(0x01, 0, on = false, seed = 1234, options2 = 0x607))
        BoundlessRandomizer.tablesOverride = open
        assertNull(BoundlessRandomizer.active())
        assertEquals(33, BoundlessRandomizer.levelUpMove(1, 33))
        assertEquals(400, BoundlessRandomizer.evolutionTarget(400))
    }

    @Test
    fun shufflesAreBijectionsAndKeepHms() {
        BoundlessRandomizer.tablesOverride = open
        BoundlessRandomizer.update(vars(0x01, 0, on = true, seed = 0x2468ACE, options2 = 0x607))
        val moves = (1 until 920).map { BoundlessRandomizer.levelUpMove(25, it) }
        assertEquals(moves.size, moves.toSet().size)
        assertTrue(moves.any { it != moves.indexOf(it) + 1 })
        for (hm in intArrayOf(15, 19, 57, 70, 127, 291)) assertEquals(hm, BoundlessRandomizer.machineMove(hm))
        val stats = BoundlessRandomizer.baseStatsOf(25, intArrayOf(35, 55, 40, 90, 50, 50))
        assertEquals(listOf(35, 40, 50, 50, 55, 90), stats.sorted())
        val (t1, t2) = BoundlessRandomizer.typesOf(25, 12 to 12)
        assertEquals(t1, t2)
        val (a, b) = BoundlessRandomizer.typesOf(1, 11 to 3)
        assertNotEquals(a, b)
    }

    /** Against the translation's own C (aleatorizador/src/nucleo.c built natively; its tables beside): a golden file of its
     * outputs, BOUNDLESS_RANDOMIZER_GOLDEN. Skipped without it (the C and its tables aren't in this repo). */
    @Test
    fun matchesTheGameCode() {
        val f = System.getenv("BOUNDLESS_RANDOMIZER_GOLDEN")?.let(::File)?.takeIf { it.isFile } ?: return
        val lines = f.readLines().map { it.split(' ') }
        fun table(name: String) = lines.first { it[0] == name }[1].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val t = BoundlessRandomizer.Tables(table("clases"), table("mov_ok"), table("hab_ok"))
        var checked = 0
        for (l in lines) {
            val n = l.drop(1).mapNotNull { it.toLongOrNull()?.toInt() }
            when (l[0]) {
                "evo" -> {
                    assertEquals(n[2], BoundlessRandomizer.permute(t, n[1], n[0] xor 0xE70E701, false), "evo ${l.joinToString(" ")}")
                    assertEquals(n[3], BoundlessRandomizer.permute(t, n[1], n[0] xor 0xE70E701, true), "evo mix ${l.joinToString(" ")}")
                }
                "mov" -> {
                    assertEquals(n[3], BoundlessRandomizer.move(t, n[0], n[1], n[2]), "mov ${l.joinToString(" ")}")
                    assertEquals(n[4], BoundlessRandomizer.move(t, n[0], n[1], 0x4D54), "mt ${l.joinToString(" ")}")
                }
                "hab" -> assertEquals(n[3], BoundlessRandomizer.ability(t, n[0], n[1], n[2]), "hab ${l.joinToString(" ")}")
                "per" -> {
                    val s = n[1]
                    val b = BoundlessRandomizer.baseStats(n[0], IntArray(6) { n[2 + it] }, s * 8)
                    assertEquals((10..15).map { n[it] }, b.toList(), "stats ${l.joinToString(" ")}")
                    val (t1, t2) = BoundlessRandomizer.types(n[0], n[8] != n[9], s * 8)
                    assertEquals(n[16], t1 * 100 + t2, "types ${l.joinToString(" ")}")
                }
                else -> continue
            }
            checked++
        }
        assertTrue(checked > 1000)
    }
}
