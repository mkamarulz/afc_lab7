package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Station(
    val code: String,
    val name: String
)

enum class CardState(val storageValue: String, val displayLabel: String) {
    OUTSIDE("OUTSIDE", "Outside"),
    INSIDE("INSIDE", "Inside");

    companion object {
        fun fromStorage(value: String): CardState =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: OUTSIDE
    }
}

enum class GateMode(val storageValue: String, val displayLabel: String) {
    ENTRY("ENTRY", "Entry"),
    EXIT("EXIT", "Exit");

    companion object {
        fun fromStorage(value: String?): GateMode =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: ENTRY
    }
}

enum class GateOutcome(val storageValue: String) {
    OPEN("OPEN"),
    CLOSED("CLOSED")
}

@Entity(tableName = "mock_cards")
data class MockCardEntity(
    @PrimaryKey val cardNumber: String,
    val label: String,
    val balanceSen: Int,
    val state: String,
    val entryStationCode: String?,
    val nfcUid: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val cardState: CardState
        get() = CardState.fromStorage(state)
}

@Entity(tableName = "journey_logs")
data class JourneyLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardNumber: String,
    val gateMode: String,
    val outcome: String,
    val stationCode: String,
    val stationName: String,
    val entryStationCode: String?,
    val entryStationName: String?,
    val stationsTravelled: Int,
    val fareSen: Int,
    val balanceAfterSen: Int?,
    val reason: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class StationTrafficCount(
    val stationCode: String,
    val entryCount: Int,
    val exitCount: Int
)

enum class NfcStatus {
    READY,
    DISABLED,
    UNAVAILABLE
}
