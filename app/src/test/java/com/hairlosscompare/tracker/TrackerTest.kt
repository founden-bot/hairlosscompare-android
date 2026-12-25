package com.hairlosscompare.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

class TrackerTest {
    companion object {
        private lateinit var prices: PriceFile

        @BeforeClass @JvmStatic fun load() {
            Engine.load(File("src/main/assets/engine.js").inputStream())
            prices = PriceBook.decode(File("src/main/assets/prices.json").readText())!!
        }
    }

    private fun input(treatment: String, audience: String, started: String, votes: ReadingInput.Picks? = null, apart: String? = null) =
        ReadingInput(treatment, audience, "crown", started, votes, ReadingInput.Pair("2026-05-15", "2026-12-20"), apart)

    @Test fun `every treatment is read for everyone who can choose it`() {
        assertEquals(8, Engine.facts.treatments.size)
        for (t in Engine.facts.treatments) for (audience in t.audiences) for (started in listOf("2026-12", "2026-08", "2025-06")) {
            val reading = Engine.read(input(t.key, audience, started), "2026-12-25")
            assertTrue("${t.key} $audience $started", reading.title.isNotBlank() && reading.line.isNotBlank() && reading.reasons.isNotEmpty() && reading.stopping.isNotBlank())
            assertTrue(reading.judge >= reading.first)
        }
    }

    @Test fun `what others picked changes the reading`() {
        val none = Engine.read(input("minoxidil", "men", "2026-05"), "2026-12-25")
        val fuller = Engine.read(input("minoxidil", "men", "2026-05", ReadingInput.Picks(3, 0, 0)), "2026-12-25")
        assertEquals(7, none.month)
        assertTrue(none.title != fuller.title)
    }

    @Test fun `days are placed on the treatment`() {
        assertEquals("Start", Engine.place("2026-05", "2026-05-15"))
        assertEquals("Month 7", Engine.place("2026-05", "2026-12-20"))
        assertEquals("2 months before", Engine.place("2026-05", "2026-03-10"))
    }

    @Test fun `a dark photo is not compared with a light one`() {
        val grey = { shade: Float -> FloatArray(160 * 160) { shade + it % 7 } }
        val light = Engine.measure(grey(180f), grey(180f), 160)
        assertNull(Engine.apart(light, Engine.measure(grey(178f), grey(178f), 160)))
        assertNotNull(Engine.apart(light, Engine.measure(grey(60f), grey(60f), 160)))
    }

    @Test fun `prices are FDA-approved products and the pages they open are ours`() {
        val rows = prices.offers.values.flatten()
        assertTrue(rows.size > 12)
        for (row in rows) {
            assertTrue(row.page, row.page.startsWith("/android-app/offer?"))
            assertFalse(row.product, Regex("compound|spray|chew", RegexOption.IGNORE_CASE).containsMatchIn(row.product))
        }
        assertTrue(prices.caps.all { it.page.startsWith("/devices/") })
        assertNull(PriceBook.decode("""{"version":2,"checked":"2026-12-25","disclosure":"","offers":{"finasteride":[]}}"""))
        assertNull(PriceBook.decode("not a file"))
    }

    @Test fun `every treatment opens on prices, both medicines apart where one product is made to order`() {
        for (t in Engine.facts.treatments) for (audience in t.audiences) {
            val key = Engine.read(input(t.key, audience, "2026-05"), "2026-12-25").costKey ?: continue
            assertTrue("${t.key} $audience $key", ownLists(key, t.label, prices).isNotEmpty())
        }
        assertEquals(listOf("finasteride", "minoxidil:men"), ownLists("both", "Both", prices).map { it.second })
    }

    @Test fun `a seller that skips a state is not shown there`() {
        val offer = prices.offers.getValue("finasteride").first().copy(notIn = listOf("CA"), onlyIn = emptyList())
        assertFalse(offer.serves("CA"))
        assertTrue(offer.serves("TX") && offer.serves(null))
        assertFalse(offer.copy(notIn = emptyList(), onlyIn = listOf("NY")).serves("TX"))
    }

    @Test fun `reminders ring next at the right time`() {
        val now = LocalDateTime.of(2026, 12, 25, 21, 30)
        assertEquals(LocalDateTime.of(2026, 12, 26, 21, 0), Reminders.nextDaily(21 * 60, now))
        assertEquals(LocalDateTime.of(2026, 12, 25, 22, 15), Reminders.nextDaily(22 * 60 + 15, now))
        assertEquals(LocalDateTime.of(2027, 1, 25, 10, 0), Reminders.nextPhoto(25, now))
        assertEquals(LocalDateTime.of(2026, 12, 28, 10, 0), Reminders.nextPhoto(28, now))
    }
}
