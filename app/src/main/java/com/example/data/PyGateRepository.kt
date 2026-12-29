package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.gate.CardSnapshot
import com.example.gate.GateDecision
import com.example.gate.GateEngine
import com.example.model.CardState
import com.example.model.GateMode
import com.example.model.GateOutcome
import com.example.model.JourneyLogEntity
import com.example.model.MockCardEntity
import com.example.model.Station
import com.example.model.StationTrafficCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

sealed interface CardActionResult {
    data object Success : CardActionResult
    data class Error(val message: String) : CardActionResult
}

class PyGateRepository(
    context: Context,
    private val database: PyGateDatabase,
    private val settingsStore: GateSettingsStore
) {
    val stations: List<Station> = context.assets.open("stations.json").use(StationParser::parse)
    val gateEngine: GateEngine = GateEngine(stations)

    private val cardDao = database.mockCardDao()
    private val logDao = database.journeyLogDao()

    val cardsFlow: Flow<List<MockCardEntity>> = cardDao.observeAllCards()
    val logsFlow: Flow<List<JourneyLogEntity>> = logDao.observeAllLogs()

    val stationCountsFlow: Flow<Map<String, StationTrafficCount>> = logsFlow.map { logs ->
        val entries = mutableMapOf<String, Int>()
        val exits = mutableMapOf<String, Int>()
        for (log in logs) {
            if (log.outcome == GateOutcome.OPEN.storageValue) {
                when (log.gateMode) {
                    GateMode.ENTRY.storageValue -> {
                        entries[log.stationCode] = (entries[log.stationCode] ?: 0) + 1
                    }
                    GateMode.EXIT.storageValue -> {
                        exits[log.stationCode] = (exits[log.stationCode] ?: 0) + 1
                    }
                }
            }
        }
        stations.associate { station ->
            station.code to StationTrafficCount(
                stationCode = station.code,
                entryCount = entries[station.code] ?: 0,
                exitCount = exits[station.code] ?: 0
            )
        }
    }

    fun loadInitialMode(): GateMode = settingsStore.gateMode

    fun loadInitialStationCode(): String {
        val saved = settingsStore.stationCode
        return if (stations.any { it.code == saved }) saved
        else stations.firstOrNull()?.code ?: GateSettingsStore.DEFAULT_STATION_CODE
    }

    fun saveMode(mode: GateMode) {
        settingsStore.gateMode = mode
    }

    fun saveStationCode(code: String) {
        settingsStore.stationCode = code
    }

    suspend fun seedDemoCardsIfFirstRun() {
        if (settingsStore.hasSeededDemoCards) return
        if (cardDao.countCards() == 0) {
            val now = System.currentTimeMillis()
            val demoCards = listOf(
                MockCardEntity(
                    cardNumber = "PY-DEMO-1001",
                    label = "Commuter Pass A",
                    balanceSen = 2000,
                    state = CardState.OUTSIDE.storageValue,
                    entryStationCode = null,
                    nfcUid = null,
                    createdAtMs = now
                ),
                MockCardEntity(
                    cardNumber = "PY-DEMO-1002",
                    label = "Low Balance Card",
                    balanceSen = 350,
                    state = CardState.OUTSIDE.storageValue,
                    entryStationCode = null,
                    nfcUid = null,
                    createdAtMs = now + 1
                ),
                MockCardEntity(
                    cardNumber = "PY-DEMO-1003",
                    label = "Inside Station Card",
                    balanceSen = 1200,
                    state = CardState.INSIDE.storageValue,
                    entryStationCode = "PY01",
                    nfcUid = null,
                    createdAtMs = now + 2
                )
            )
            cardDao.insertCardsIgnore(demoCards)
        }
        settingsStore.hasSeededDemoCards = true
    }

    suspend fun registerCard(
        rawCardNumber: String,
        rawLabel: String,
        startingBalanceSen: Int,
        rawNfcUid: String?
    ): CardActionResult {
        val cardNumber = rawCardNumber.trim().uppercase(Locale.ROOT)
        if (cardNumber.isBlank()) {
            return CardActionResult.Error("Enter a card number.")
        }
        if (startingBalanceSen < 0) {
            return CardActionResult.Error("Starting balance cannot be negative.")
        }
        if (cardDao.getCardByNumber(cardNumber) != null) {
            return CardActionResult.Error("That card number is already registered.")
        }
        val normalizedUid = rawNfcUid?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        if (normalizedUid != null && cardDao.getCardByNfcUid(normalizedUid) != null) {
            return CardActionResult.Error("That NFC tag UID is already linked to another card.")
        }
        val label = rawLabel.trim().ifBlank { "Mock Card" }
        cardDao.insertCard(
            MockCardEntity(
                cardNumber = cardNumber,
                label = label,
                balanceSen = startingBalanceSen,
                state = CardState.OUTSIDE.storageValue,
                entryStationCode = null,
                nfcUid = normalizedUid,
                createdAtMs = System.currentTimeMillis()
            )
        )
        return CardActionResult.Success
    }

    suspend fun topUpCard(cardNumber: String, amountSen: Int): CardActionResult {
        if (amountSen <= 0) {
            return CardActionResult.Error("Top-up amount must be greater than RM 0.00.")
        }
        val existing = cardDao.getCardByNumber(cardNumber)
            ?: return CardActionResult.Error("Card not found.")
        cardDao.updateCard(existing.copy(balanceSen = existing.balanceSen + amountSen))
        return CardActionResult.Success
    }

    suspend fun linkNfcUid(cardNumber: String, rawUid: String?): CardActionResult {
        val existing = cardDao.getCardByNumber(cardNumber)
            ?: return CardActionResult.Error("Card not found.")
        val normalizedUid = rawUid?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        if (normalizedUid != null) {
            val conflict = cardDao.getCardByNfcUid(normalizedUid)
            if (conflict != null && conflict.cardNumber != cardNumber) {
                return CardActionResult.Error(
                    "UID $normalizedUid is already linked to ${conflict.cardNumber}."
                )
            }
        }
        cardDao.updateCard(existing.copy(nfcUid = normalizedUid))
        return CardActionResult.Success
    }

    suspend fun deleteCard(cardNumber: String) {
        cardDao.deleteCardByNumber(cardNumber)
    }

    suspend fun clearLogs() {
        logDao.clearAllLogs()
    }

    suspend fun processCardTap(
        cardNumber: String,
        mode: GateMode,
        stationCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): GateDecision {
        return database.withTransaction {
            val entity = cardDao.getCardByNumber(cardNumber)
            val snapshot = entity?.toSnapshot()
            val decision = gateEngine.evaluateTap(
                card = snapshot,
                cardIdentifier = cardNumber,
                mode = mode,
                currentStationCode = stationCode,
                nowMs = nowMs
            )
            persistDecision(entity, decision)
            decision
        }
    }

    suspend fun processNfcUidTap(
        nfcUid: String,
        mode: GateMode,
        stationCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): GateDecision {
        val normalizedUid = nfcUid.trim().uppercase(Locale.ROOT)
        return database.withTransaction {
            val entity = cardDao.getCardByNfcUid(normalizedUid)
                ?: cardDao.getCardByNumber(normalizedUid)
            val snapshot = entity?.toSnapshot()
            val identifier = entity?.cardNumber ?: "NFC $normalizedUid"
            val decision = gateEngine.evaluateTap(
                card = snapshot,
                cardIdentifier = identifier,
                mode = mode,
                currentStationCode = stationCode,
                nowMs = nowMs
            )
            persistDecision(entity, decision)
            decision
        }
    }

    private suspend fun persistDecision(
        existingEntity: MockCardEntity?,
        decision: GateDecision
    ) {
        when (decision) {
            is GateDecision.Ignored -> Unit
            is GateDecision.Opened -> {
                if (existingEntity != null) {
                    cardDao.updateCard(
                        existingEntity.copy(
                            balanceSen = decision.updatedCard.balanceSen,
                            state = decision.updatedCard.state.storageValue,
                            entryStationCode = decision.updatedCard.entryStationCode
                        )
                    )
                }
                logDao.insertLog(
                    JourneyLogEntity(
                        cardNumber = decision.cardIdentifier,
                        gateMode = decision.mode.storageValue,
                        outcome = GateOutcome.OPEN.storageValue,
                        stationCode = decision.station.code,
                        stationName = decision.station.name,
                        entryStationCode = decision.entryStation?.code,
                        entryStationName = decision.entryStation?.name,
                        stationsTravelled = decision.stationsTravelled,
                        fareSen = decision.fareSen,
                        balanceAfterSen = decision.balanceAfterSen,
                        reason = decision.reason,
                        timestampMs = decision.timestampMs
                    )
                )
            }
            is GateDecision.Closed -> {
                logDao.insertLog(
                    JourneyLogEntity(
                        cardNumber = decision.cardIdentifier,
                        gateMode = decision.mode.storageValue,
                        outcome = GateOutcome.CLOSED.storageValue,
                        stationCode = decision.station?.code ?: "UNKNOWN",
                        stationName = decision.station?.name ?: "Unknown Station",
                        entryStationCode = decision.entryStation?.code,
                        entryStationName = decision.entryStation?.name,
                        stationsTravelled = decision.stationsTravelled,
                        fareSen = decision.fareSen,
                        balanceAfterSen = decision.balanceSen,
                        reason = decision.reason,
                        timestampMs = decision.timestampMs
                    )
                )
            }
        }
    }

    private fun MockCardEntity.toSnapshot(): CardSnapshot = CardSnapshot(
        cardNumber = cardNumber,
        label = label,
        balanceSen = balanceSen,
        state = cardState,
        entryStationCode = entryStationCode
    )
}
