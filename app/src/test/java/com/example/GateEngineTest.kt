package com.example

import com.example.data.StationParser
import com.example.gate.CardSnapshot
import com.example.gate.GateDecision
import com.example.gate.GateEngine
import com.example.gate.GateRejectReason
import com.example.model.CardState
import com.example.model.GateMode
import com.example.model.Station
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class GateEngineTest {

    private lateinit var stations: List<Station>
    private lateinit var engine: GateEngine

    @Before
    fun setUp() {
        val jsonFile = listOf(
            File("src/main/assets/stations.json"),
            File("app/src/main/assets/stations.json")
        ).first { it.exists() }
        stations = jsonFile.inputStream().use(StationParser::parse)
        engine = GateEngine(stations)
    }

    @Test
    fun `station list has 36 unique stations in exact order without gapped codes`() {
        val expected = listOf(
            Station("PY01", "Kwasa Damansara"),
            Station("PY03", "Kampung Selamat"),
            Station("PY04", "Sungai Buloh"),
            Station("PY05", "Damansara Damai"),
            Station("PY06", "Sri Damansara Barat"),
            Station("PY07", "Sri Damansara Sentral"),
            Station("PY08", "Sri Damansara Timur"),
            Station("PY09", "Metro Prima"),
            Station("PY10", "Kepong Baru"),
            Station("PY11", "Jinjang"),
            Station("PY12", "Sri Delima"),
            Station("PY13", "Kampung Batu"),
            Station("PY14", "Kentonmen"),
            Station("PY15", "Jalan Ipoh"),
            Station("PY16", "Sentul Barat"),
            Station("PY17", "Titiwangsa"),
            Station("PY18", "Hospital Kuala Lumpur"),
            Station("PY19", "Raja Uda"),
            Station("PY20", "Ampang Park"),
            Station("PY21", "Persiaran KLCC"),
            Station("PY22", "Conlay"),
            Station("PY23", "Tun Razak Exchange"),
            Station("PY24", "Chan Sow Lin"),
            Station("PY27", "Kuchai"),
            Station("PY28", "Taman Naga Emas"),
            Station("PY29", "Sungai Besi"),
            Station("PY31", "Serdang Raya Utara"),
            Station("PY32", "Serdang Raya Selatan"),
            Station("PY33", "Serdang Jaya"),
            Station("PY34", "UPM"),
            Station("PY36", "Taman Equine"),
            Station("PY37", "Putra Permai"),
            Station("PY38", "16 Sierra"),
            Station("PY39", "Cyberjaya Utara"),
            Station("PY40", "Cyberjaya City Centre"),
            Station("PY41", "Putrajaya Sentral")
        )

        assertEquals(36, stations.size)
        assertEquals(36, stations.map { it.code }.toSet().size)
        assertEquals(expected, stations)

        val excluded = setOf("PY02", "PY25", "PY26", "PY30", "PY35")
        assertTrue(stations.none { it.code in excluded })
    }

    @Test
    fun `entry succeeds with exact minimum RM 5_00 balance and records entry station`() {
        val card = CardSnapshot("PY-1001", "Test", balanceSen = 500, state = CardState.OUTSIDE, entryStationCode = null)
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.ENTRY, "PY01", nowMs = 1_000L)

        assertTrue(decision is GateDecision.Opened)
        val opened = decision as GateDecision.Opened
        assertEquals(CardState.INSIDE, opened.updatedCard.state)
        assertEquals("PY01", opened.updatedCard.entryStationCode)
        assertEquals(0, opened.fareSen)
        assertEquals(500, opened.balanceAfterSen)
    }

    @Test
    fun `entry rejected when balance is below RM 5_00`() {
        val card = CardSnapshot("PY-1002", "Low", balanceSen = 499, state = CardState.OUTSIDE, entryStationCode = null)
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.ENTRY, "PY04", nowMs = 1_000L)

        assertTrue(decision is GateDecision.Closed)
        val closed = decision as GateDecision.Closed
        assertEquals(GateRejectReason.INSUFFICIENT_BALANCE_ENTRY, closed.rejectReason)
        assertEquals(499, closed.balanceSen)
    }

    @Test
    fun `entry rejected on double tap-in`() {
        val card = CardSnapshot("PY-1003", "In", balanceSen = 1_000, state = CardState.INSIDE, entryStationCode = "PY01")
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.ENTRY, "PY23", nowMs = 1_000L)

        assertTrue(decision is GateDecision.Closed)
        val closed = decision as GateDecision.Closed
        assertEquals(GateRejectReason.DOUBLE_TAP_IN, closed.rejectReason)
        assertEquals("PY01", closed.entryStation?.code)
    }

    @Test
    fun `entry and exit rejected for unknown card`() {
        val entryDecision = engine.evaluateTap(null, "UNKNOWN-1", GateMode.ENTRY, "PY01", nowMs = 1_000L)
        assertTrue(entryDecision is GateDecision.Closed)
        assertEquals(GateRejectReason.UNKNOWN_CARD, (entryDecision as GateDecision.Closed).rejectReason)

        val exitDecision = engine.evaluateTap(null, "UNKNOWN-2", GateMode.EXIT, "PY41", nowMs = 1_000L)
        assertTrue(exitDecision is GateDecision.Closed)
        assertEquals(GateRejectReason.UNKNOWN_CARD, (exitDecision as GateDecision.Closed).rejectReason)
    }

    @Test
    fun `exit rejected without prior entry`() {
        val card = CardSnapshot("PY-1004", "Out", balanceSen = 1_000, state = CardState.OUTSIDE, entryStationCode = null)
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.EXIT, "PY23", nowMs = 1_000L)

        assertTrue(decision is GateDecision.Closed)
        assertEquals(GateRejectReason.EXIT_WITHOUT_ENTRY, (decision as GateDecision.Closed).rejectReason)
    }

    @Test
    fun `exit at same station charges RM 1_20 base fare once`() {
        val card = CardSnapshot("PY-1005", "Same", balanceSen = 500, state = CardState.INSIDE, entryStationCode = "PY23")
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.EXIT, "PY23", nowMs = 1_000L)

        assertTrue(decision is GateDecision.Opened)
        val opened = decision as GateDecision.Opened
        assertEquals(0, opened.stationsTravelled)
        assertEquals(120, opened.fareSen)
        assertEquals(380, opened.balanceAfterSen)
        assertEquals(CardState.OUTSIDE, opened.updatedCard.state)
        assertNull(opened.updatedCard.entryStationCode)
    }

    @Test
    fun `demo fare counts by list position across intentional code gaps`() {
        // PY01 (index 0) -> PY03 (index 1): 1 stop, NOT 2!
        assertEquals(1, engine.calculateStationsTravelled("PY01", "PY03"))
        assertEquals(135, engine.calculateFareSen("PY01", "PY03"))

        // PY24 (index 22) -> PY27 (index 23): 1 stop across PY25/PY26 gap
        assertEquals(1, engine.calculateStationsTravelled("PY24", "PY27"))
        assertEquals(135, engine.calculateFareSen("PY24", "PY27"))

        // Reverse direction yields identical fare
        assertEquals(engine.calculateFareSen("PY03", "PY17"), engine.calculateFareSen("PY17", "PY03"))
    }

    @Test
    fun `demo fare is capped at RM 6_00 on long journeys`() {
        // PY01 (index 0) -> PY41 (index 35): 35 stops -> 120 + 35*15 = 645 sen, capped at 600 sen
        assertEquals(35, engine.calculateStationsTravelled("PY01", "PY41"))
        assertEquals(600, engine.calculateFareSen("PY01", "PY41"))

        val card = CardSnapshot("PY-1006", "FullLine", balanceSen = 1_000, state = CardState.INSIDE, entryStationCode = "PY01")
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.EXIT, "PY41", nowMs = 1_000L)

        assertTrue(decision is GateDecision.Opened)
        val opened = decision as GateDecision.Opened
        assertEquals(600, opened.fareSen)
        assertEquals(400, opened.balanceAfterSen)
    }

    @Test
    fun `exit rejected when balance is less than computed demo fare`() {
        // PY01 -> PY41 costs 600 sen (capped), card only has 500 sen
        val card = CardSnapshot("PY-1007", "Short", balanceSen = 500, state = CardState.INSIDE, entryStationCode = "PY01")
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.EXIT, "PY41", nowMs = 1_000L)

        assertTrue(decision is GateDecision.Closed)
        val closed = decision as GateDecision.Closed
        assertEquals(GateRejectReason.INSUFFICIENT_BALANCE_EXIT, closed.rejectReason)
        assertEquals(600, closed.fareSen)
        assertEquals(500, closed.balanceSen)
    }

    @Test
    fun `duplicate read of same card within 3 seconds is ignored without extending cooldown`() {
        val card = CardSnapshot("PY-1008", "Tap", balanceSen = 1_000, state = CardState.OUTSIDE, entryStationCode = null)
        val otherCard = CardSnapshot("PY-1009", "Other", balanceSen = 1_000, state = CardState.OUTSIDE, entryStationCode = null)

        val first = engine.evaluateTap(card, card.cardNumber, GateMode.ENTRY, "PY01", nowMs = 10_000L)
        assertTrue(first is GateDecision.Opened)
        val updated = (first as GateDecision.Opened).updatedCard

        // Same card at +1500ms -> ignored
        val second = engine.evaluateTap(updated, updated.cardNumber, GateMode.ENTRY, "PY01", nowMs = 11_500L)
        assertTrue(second is GateDecision.Ignored)
        assertEquals(1_500L, (second as GateDecision.Ignored).remainingCooldownMs)

        // Different card at +1600ms -> NOT ignored
        val otherDecision = engine.evaluateTap(otherCard, otherCard.cardNumber, GateMode.ENTRY, "PY01", nowMs = 11_600L)
        assertTrue(otherDecision is GateDecision.Opened)

        // Same card at +2999ms -> still ignored
        val third = engine.evaluateTap(updated, updated.cardNumber, GateMode.ENTRY, "PY01", nowMs = 12_999L)
        assertTrue(third is GateDecision.Ignored)

        // Same card at +3000ms -> accepted again (now hits double tap-in rule!)
        val fourth = engine.evaluateTap(updated, updated.cardNumber, GateMode.ENTRY, "PY01", nowMs = 13_000L)
        assertTrue(fourth is GateDecision.Closed)
        assertEquals(GateRejectReason.DOUBLE_TAP_IN, (fourth as GateDecision.Closed).rejectReason)
    }

    @Test
    fun `exit deducts fare once and subsequent exit without re-entry is blocked`() {
        val card = CardSnapshot("PY-1010", "Once", balanceSen = 1_000, state = CardState.INSIDE, entryStationCode = "PY01")
        val firstExit = engine.evaluateTap(card, card.cardNumber, GateMode.EXIT, "PY03", nowMs = 1_000L)
        assertTrue(firstExit is GateDecision.Opened)
        val afterExit = (firstExit as GateDecision.Opened).updatedCard
        assertEquals(865, afterExit.balanceSen)
        assertEquals(CardState.OUTSIDE, afterExit.state)

        // Wait past cooldown, try exiting again -> blocked without deducting again
        val secondExit = engine.evaluateTap(afterExit, afterExit.cardNumber, GateMode.EXIT, "PY03", nowMs = 5_000L)
        assertTrue(secondExit is GateDecision.Closed)
        assertEquals(GateRejectReason.EXIT_WITHOUT_ENTRY, (secondExit as GateDecision.Closed).rejectReason)
        assertEquals(865, afterExit.balanceSen)
    }

    @Test
    fun `invalid station returns closed decision`() {
        val card = CardSnapshot("PY-1011", "BadStn", balanceSen = 1_000, state = CardState.OUTSIDE, entryStationCode = null)
        val decision = engine.evaluateTap(card, card.cardNumber, GateMode.ENTRY, "PY02", nowMs = 1_000L)
        assertTrue(decision is GateDecision.Closed)
        assertEquals(GateRejectReason.INVALID_STATION, (decision as GateDecision.Closed).rejectReason)
    }

    @Test
    fun `formatRinggit formats sen accurately`() {
        assertEquals("RM 0.00", GateEngine.formatRinggit(0))
        assertEquals("RM 1.20", GateEngine.formatRinggit(120))
        assertEquals("RM 5.05", GateEngine.formatRinggit(505))
        assertEquals("RM 12.50", GateEngine.formatRinggit(1250))
        assertEquals("-RM 0.75", GateEngine.formatRinggit(-75))
    }
}
