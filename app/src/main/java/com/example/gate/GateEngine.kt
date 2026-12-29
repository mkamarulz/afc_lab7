package com.example.gate

import com.example.model.CardState
import com.example.model.GateMode
import com.example.model.Station
import java.util.Locale
import kotlin.math.abs

/**
 * Immutable snapshot of a card passed into [GateEngine] so gate rules remain
 * pure Kotlin with zero Android or database dependencies.
 */
data class CardSnapshot(
    val cardNumber: String,
    val label: String,
    val balanceSen: Int,
    val state: CardState,
    val entryStationCode: String?
)

enum class GateRejectReason {
    UNKNOWN_CARD,
    DOUBLE_TAP_IN,
    EXIT_WITHOUT_ENTRY,
    INSUFFICIENT_BALANCE_ENTRY,
    INSUFFICIENT_BALANCE_EXIT,
    INVALID_STATION
}

sealed interface GateDecision {
    val cardIdentifier: String
    val mode: GateMode
    val station: Station?

    data class Ignored(
        override val cardIdentifier: String,
        override val mode: GateMode,
        override val station: Station?,
        val remainingCooldownMs: Long
    ) : GateDecision

    data class Opened(
        override val cardIdentifier: String,
        override val mode: GateMode,
        override val station: Station,
        val updatedCard: CardSnapshot,
        val entryStation: Station?,
        val stationsTravelled: Int,
        val fareSen: Int,
        val balanceAfterSen: Int,
        val reason: String,
        val timestampMs: Long
    ) : GateDecision

    data class Closed(
        override val cardIdentifier: String,
        override val mode: GateMode,
        override val station: Station?,
        val rejectReason: GateRejectReason,
        val reason: String,
        val entryStation: Station?,
        val stationsTravelled: Int,
        val fareSen: Int,
        val balanceSen: Int?,
        val timestampMs: Long
    ) : GateDecision
}

/**
 * Teaching-demo fare gate rules engine for the MRT Putrajaya Line.
 *
 * Assumptions (explicitly non-official demo rules):
 * - Entry requires at least RM 5.00 (500 sen).
 * - Demo fare: RM 1.20 base (120 sen) + RM 0.15 (15 sen) per station travelled by list position,
 *   capped at RM 6.00 (600 sen).
 * - Exiting at the same station as entry charges the RM 1.20 base fare.
 * - Duplicate reads of the same card within 3,000 ms are ignored.
 */
class GateEngine(
    private val stations: List<Station>
) {
    private val stationIndexByCode: Map<String, Int> =
        stations.withIndex().associate { (index, station) -> station.code to index }

    private val stationByCode: Map<String, Station> =
        stations.associateBy { it.code }

    private val lastAcceptedReadMs = mutableMapOf<String, Long>()

    fun findStation(code: String?): Station? =
        if (code == null) null else stationByCode[code]

    fun calculateStationsTravelled(entryStationCode: String, exitStationCode: String): Int {
        val entryIndex = stationIndexByCode[entryStationCode]
            ?: throw IllegalArgumentException("Unknown entry station code: $entryStationCode")
        val exitIndex = stationIndexByCode[exitStationCode]
            ?: throw IllegalArgumentException("Unknown exit station code: $exitStationCode")
        return abs(exitIndex - entryIndex)
    }

    fun calculateFareSen(entryStationCode: String, exitStationCode: String): Int {
        val stops = calculateStationsTravelled(entryStationCode, exitStationCode)
        val rawFare = BASE_FARE_SEN + (stops * PER_STATION_FARE_SEN)
        return minOf(rawFare, MAX_FARE_SEN)
    }

    fun evaluateTap(
        card: CardSnapshot?,
        cardIdentifier: String,
        mode: GateMode,
        currentStationCode: String,
        nowMs: Long
    ): GateDecision {
        val normalizedId = (card?.cardNumber ?: cardIdentifier).trim().uppercase(Locale.ROOT)
        val station = findStation(currentStationCode)

        // Check duplicate-read cooldown first (do NOT refresh timestamp on ignored reads).
        val previousReadMs = lastAcceptedReadMs[normalizedId]
        if (previousReadMs != null) {
            val elapsedMs = nowMs - previousReadMs
            if (elapsedMs in 0 until COOLDOWN_MS) {
                return GateDecision.Ignored(
                    cardIdentifier = card?.cardNumber ?: cardIdentifier,
                    mode = mode,
                    station = station,
                    remainingCooldownMs = COOLDOWN_MS - elapsedMs
                )
            }
        }

        // Record accepted read timestamp so subsequent reads within 3 seconds are ignored.
        lastAcceptedReadMs[normalizedId] = nowMs

        if (station == null) {
            return GateDecision.Closed(
                cardIdentifier = card?.cardNumber ?: cardIdentifier,
                mode = mode,
                station = null,
                rejectReason = GateRejectReason.INVALID_STATION,
                reason = "Station $currentStationCode is not a valid operating Putrajaya Line station.",
                entryStation = null,
                stationsTravelled = 0,
                fareSen = 0,
                balanceSen = card?.balanceSen,
                timestampMs = nowMs
            )
        }

        if (card == null) {
            return GateDecision.Closed(
                cardIdentifier = cardIdentifier,
                mode = mode,
                station = station,
                rejectReason = GateRejectReason.UNKNOWN_CARD,
                reason = "Unknown card ($cardIdentifier). Register it in the Cards tab first.",
                entryStation = null,
                stationsTravelled = 0,
                fareSen = 0,
                balanceSen = null,
                timestampMs = nowMs
            )
        }

        return when (mode) {
            GateMode.ENTRY -> evaluateEntry(card, station, nowMs)
            GateMode.EXIT -> evaluateExit(card, station, nowMs)
        }
    }

    private fun evaluateEntry(
        card: CardSnapshot,
        station: Station,
        nowMs: Long
    ): GateDecision {
        if (card.state == CardState.INSIDE) {
            val recordedEntry = findStation(card.entryStationCode)
            val entryText = recordedEntry?.let { "${it.code} ${it.name}" }
                ?: (card.entryStationCode ?: "unknown station")
            return GateDecision.Closed(
                cardIdentifier = card.cardNumber,
                mode = GateMode.ENTRY,
                station = station,
                rejectReason = GateRejectReason.DOUBLE_TAP_IN,
                reason = "Already inside system (entered at $entryText). Double tap-in blocked.",
                entryStation = recordedEntry,
                stationsTravelled = 0,
                fareSen = 0,
                balanceSen = card.balanceSen,
                timestampMs = nowMs
            )
        }

        if (card.balanceSen < MIN_ENTRY_BALANCE_SEN) {
            return GateDecision.Closed(
                cardIdentifier = card.cardNumber,
                mode = GateMode.ENTRY,
                station = station,
                rejectReason = GateRejectReason.INSUFFICIENT_BALANCE_ENTRY,
                reason = "Insufficient balance (${formatRinggit(card.balanceSen)}). " +
                    "Entry requires at least ${formatRinggit(MIN_ENTRY_BALANCE_SEN)} (teaching assumption).",
                entryStation = null,
                stationsTravelled = 0,
                fareSen = 0,
                balanceSen = card.balanceSen,
                timestampMs = nowMs
            )
        }

        val updated = card.copy(
            state = CardState.INSIDE,
            entryStationCode = station.code
        )
        return GateDecision.Opened(
            cardIdentifier = card.cardNumber,
            mode = GateMode.ENTRY,
            station = station,
            updatedCard = updated,
            entryStation = station,
            stationsTravelled = 0,
            fareSen = 0,
            balanceAfterSen = updated.balanceSen,
            reason = "Entry recorded at ${station.code} ${station.name}. Proceed to platform.",
            timestampMs = nowMs
        )
    }

    private fun evaluateExit(
        card: CardSnapshot,
        station: Station,
        nowMs: Long
    ): GateDecision {
        val entryStationCode = card.entryStationCode
        val entryStation = findStation(entryStationCode)

        if (card.state != CardState.INSIDE || entryStationCode == null || entryStation == null) {
            return GateDecision.Closed(
                cardIdentifier = card.cardNumber,
                mode = GateMode.EXIT,
                station = station,
                rejectReason = GateRejectReason.EXIT_WITHOUT_ENTRY,
                reason = "Exit without valid entry tap. Please tap in at an Entry gate first.",
                entryStation = null,
                stationsTravelled = 0,
                fareSen = 0,
                balanceSen = card.balanceSen,
                timestampMs = nowMs
            )
        }

        val stops = calculateStationsTravelled(entryStation.code, station.code)
        val fareSen = calculateFareSen(entryStation.code, station.code)

        if (card.balanceSen < fareSen) {
            return GateDecision.Closed(
                cardIdentifier = card.cardNumber,
                mode = GateMode.EXIT,
                station = station,
                rejectReason = GateRejectReason.INSUFFICIENT_BALANCE_EXIT,
                reason = "Insufficient balance (${formatRinggit(card.balanceSen)}) to pay " +
                    "${formatRinggit(fareSen)} demo fare. Top up and retry exit.",
                entryStation = entryStation,
                stationsTravelled = stops,
                fareSen = fareSen,
                balanceSen = card.balanceSen,
                timestampMs = nowMs
            )
        }

        val newBalance = card.balanceSen - fareSen
        val updated = card.copy(
            balanceSen = newBalance,
            state = CardState.OUTSIDE,
            entryStationCode = null
        )
        val reason = if (stops == 0) {
            "Same-station exit at ${station.code} ${station.name}. Base demo fare charged once."
        } else {
            "Exited at ${station.code} ${station.name} from ${entryStation.code} ${entryStation.name} ($stops stops)."
        }

        return GateDecision.Opened(
            cardIdentifier = card.cardNumber,
            mode = GateMode.EXIT,
            station = station,
            updatedCard = updated,
            entryStation = entryStation,
            stationsTravelled = stops,
            fareSen = fareSen,
            balanceAfterSen = newBalance,
            reason = reason,
            timestampMs = nowMs
        )
    }

    fun resetCooldowns() {
        lastAcceptedReadMs.clear()
    }

    companion object {
        const val MIN_ENTRY_BALANCE_SEN = 500
        const val BASE_FARE_SEN = 120
        const val PER_STATION_FARE_SEN = 15
        const val MAX_FARE_SEN = 600
        const val COOLDOWN_MS = 3_000L

        fun formatRinggit(sen: Int): String {
            val absSen = abs(sen)
            val ringgit = absSen / 100
            val remainder = absSen % 100
            val sign = if (sen < 0) "-" else ""
            return String.format(Locale.ROOT, "%sRM %d.%02d", sign, ringgit, remainder)
        }
    }
}
