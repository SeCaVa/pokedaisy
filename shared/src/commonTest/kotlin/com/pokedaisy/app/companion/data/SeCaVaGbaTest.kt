package com.pokedaisy.app.companion.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeCaVaGbaTest {
    // The English hacks the published translations stand on: the configs the companion already has.
    private val bases = setOf(
        TelemetrySampler.UNBOUND_V2_1_1_1_SHA1, TelemetrySampler.RADICAL_RED_V4_1_SHA1, TelemetrySampler.ODYSSEY_V4_1_1_SHA1,
        TelemetrySampler.GHOST_GREY_V1_0_4_SHA1, TelemetrySampler.LAZARUS_V2_0_SHA1, TelemetrySampler.EMERALD_ROGUE_V2_2_1_EX_SHA1,
        TelemetrySampler.SOULGOLD_V1_2_1_SHA1, TelemetrySampler.HYPER_EMERALD_V2_0_SHA1,
    )

    @Test
    fun everyPublishedDescriptorParsesToASupportedHack() {
        assertTrue(SECAVA_GBA_PUBLISHED.isNotEmpty())
        for ((sha1, _) in SECAVA_GBA_PUBLISHED) {
            val d = assertNotNull(SeCaVaGba.published(sha1), sha1)
            assertTrue(d.baseSha1 in bases, "$sha1 -> ${d.baseSha1}")
            assertTrue(d.baseSha1 in TelemetrySampler.SUPPORTED_HACK_SHA1S, d.baseSha1)
            assertTrue(d.tables.any { it.kind == SeCaVaGba.Kind.SPECIES.id }, sha1)
            assertTrue(d.version.isNotEmpty(), sha1)
        }
    }

    @Test
    fun unboundZaMovesItsItemDescriptions() {
        val za = assertNotNull(SeCaVaGba.published("dbe682edfd61e15c09da8ba10903c43d34f92e4e"))
        assertEquals(0x095FBC90L, za.overrides["itemDescs.base"])
        val sinZa = assertNotNull(SeCaVaGba.published("e05698fd8988f1427c43b669cac96c24cd611af5"))
        assertTrue(sinZa.overrides.isEmpty())
    }

    @Test
    fun theDescriptorIsFoundInAFileWhereverItIs() {
        val blob = SECAVA_GBA_PUBLISHED.values.first().chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val rom = ByteArray(0x300000)
        val at = 0x2345C0
        blob.copyInto(rom, at)
        val d = SeCaVaGba.descriptorOfFile("0".repeat(40), rom.size.toLong()) { off, len ->
            rom.copyOfRange(off.toInt(), minOf(rom.size, off.toInt() + len))
        }
        assertEquals(SeCaVaGba.published(SECAVA_GBA_PUBLISHED.keys.first())?.baseSha1, d?.baseSha1)
        assertEquals(at.toLong(), SeCaVaGba.findMagic(rom.copyOfRange(0x200000, 0x300000), 0x200000))
        // Not 4-aligned: not a descriptor.
        assertNull(SeCaVaGba.findMagic(ByteArray(3) + blob, 0))
    }
}
