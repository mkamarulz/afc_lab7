package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CardActionResult
import com.example.data.PyGateRepository
import com.example.gate.GateDecision
import com.example.gate.GateEngine
import com.example.model.GateMode
import com.example.model.JourneyLogEntity
import com.example.model.MockCardEntity
import com.example.model.NfcStatus
import com.example.model.Station
import com.example.model.StationTrafficCount
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class AppTab(val route: String) {
    GATE("gate"),
    CARDS("cards"),
    LOGS("logs"),
    STATIONS("stations")
}

sealed interface NfcCaptureTarget {
    data object RegisterDialog : NfcCaptureTarget
    data class LinkExistingCard(val cardNumber: String) : NfcCaptureTarget
}

data class PyGateUiState(
    val stations: List<Station> = emptyList(),
    val gateMode: GateMode = GateMode.ENTRY,
    val activeStation: Station? = null,
    val cards: List<MockCardEntity> = emptyList(),
    val logs: List<JourneyLogEntity> = emptyList(),
    val stationCounts: Map<String, StationTrafficCount> = emptyMap(),
    val nfcStatus: NfcStatus = NfcStatus.UNAVAILABLE,
    val lastDecision: GateDecision? = null,
    val cooldownMessage: String? = null,
    val nfcCaptureTarget: NfcCaptureTarget? = null,
    val capturedNfcUid: String? = null,
    val snackbarMessage: String? = null,
    val selectedLogStationCode: String? = null,
    val lastTappedCardNumber: String? = null
)

private data class LocalGateState(
    val gateMode: GateMode,
    val activeStationCode: String,
    val nfcStatus: NfcStatus = NfcStatus.UNAVAILABLE,
    val lastDecision: GateDecision? = null,
    val cooldownMessage: String? = null,
    val nfcCaptureTarget: NfcCaptureTarget? = null,
    val capturedNfcUid: String? = null,
    val snackbarMessage: String? = null,
    val selectedLogStationCode: String? = null,
    val lastTappedCardNumber: String? = null
)

class PyGateViewModel(
    private val repository: PyGateRepository
) : ViewModel() {

    private val stations: List<Station> = repository.stations

    private val localState = MutableStateFlow(
        LocalGateState(
            gateMode = repository.loadInitialMode(),
            activeStationCode = repository.loadInitialStationCode()
        )
    )

    private var cooldownBannerJob: Job? = null

    val uiState: StateFlow<PyGateUiState> = combine(
        localState,
        repository.cardsFlow,
        repository.logsFlow,
        repository.stationCountsFlow
    ) { local, cards, logs, counts ->
        val activeStation = stations.firstOrNull { it.code == local.activeStationCode }
            ?: stations.firstOrNull()
        PyGateUiState(
            stations = stations,
            gateMode = local.gateMode,
            activeStation = activeStation,
            cards = cards,
            logs = logs,
            stationCounts = counts,
            nfcStatus = local.nfcStatus,
            lastDecision = local.lastDecision,
            cooldownMessage = local.cooldownMessage,
            nfcCaptureTarget = local.nfcCaptureTarget,
            capturedNfcUid = local.capturedNfcUid,
            snackbarMessage = local.snackbarMessage,
            selectedLogStationCode = local.selectedLogStationCode,
            lastTappedCardNumber = local.lastTappedCardNumber
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PyGateUiState(
            stations = stations,
            gateMode = repository.loadInitialMode(),
            activeStation = stations.firstOrNull { it.code == repository.loadInitialStationCode() }
                ?: stations.firstOrNull()
        )
    )

    init {
        viewModelScope.launch {
            repository.seedDemoCardsIfFirstRun()
        }
    }

    fun refreshNfcStatus(status: NfcStatus) {
        localState.update { it.copy(nfcStatus = status) }
    }

    fun setGateMode(mode: GateMode) {
        repository.saveMode(mode)
        localState.update { it.copy(gateMode = mode) }
    }

    fun setActiveStation(stationCode: String) {
        if (stations.none { it.code == stationCode }) return
        repository.saveStationCode(stationCode)
        localState.update { it.copy(activeStationCode = stationCode) }
    }

    fun setLogStationFilter(stationCode: String?) {
        localState.update { it.copy(selectedLogStationCode = stationCode) }
    }

    fun tapCard(cardNumber: String) {
        val current = localState.value
        viewModelScope.launch {
            val decision = repository.processCardTap(
                cardNumber = cardNumber,
                mode = current.gateMode,
                stationCode = current.activeStationCode
            )
            handleDecision(decision, cardNumber)
        }
    }

    fun tapUnknownCard() {
        val current = localState.value
        val demoUnknownId = "UNREG-9999"
        viewModelScope.launch {
            val decision = repository.processCardTap(
                cardNumber = demoUnknownId,
                mode = current.gateMode,
                stationCode = current.activeStationCode
            )
            handleDecision(decision, demoUnknownId)
        }
    }

    fun onNfcTagRead(uid: String) {
        val current = localState.value
        when (val target = current.nfcCaptureTarget) {
            is NfcCaptureTarget.RegisterDialog -> {
                localState.update {
                    it.copy(
                        capturedNfcUid = uid,
                        nfcCaptureTarget = null,
                        snackbarMessage = "Captured NFC tag UID: $uid"
                    )
                }
            }
            is NfcCaptureTarget.LinkExistingCard -> {
                viewModelScope.launch {
                    val result = repository.linkNfcUid(target.cardNumber, uid)
                    localState.update {
                        it.copy(
                            nfcCaptureTarget = null,
                            snackbarMessage = when (result) {
                                CardActionResult.Success -> "Linked tag $uid to ${target.cardNumber}"
                                is CardActionResult.Error -> result.message
                            }
                        )
                    }
                }
            }
            null -> {
                viewModelScope.launch {
                    val decision = repository.processNfcUidTap(
                        nfcUid = uid,
                        mode = current.gateMode,
                        stationCode = current.activeStationCode
                    )
                    handleDecision(decision, decision.cardIdentifier)
                }
            }
        }
    }

    private fun handleDecision(decision: GateDecision, tappedId: String) {
        when (decision) {
            is GateDecision.Ignored -> {
                val remainingSec = String.format(
                    Locale.ROOT,
                    "%.1f",
                    (decision.remainingCooldownMs / 1000.0).coerceAtLeast(0.1)
                )
                showCooldownMessage(
                    "Ignored duplicate read of ${decision.cardIdentifier} (wait ${remainingSec}s)."
                )
            }
            is GateDecision.Opened, is GateDecision.Closed -> {
                cooldownBannerJob?.cancel()
                localState.update {
                    it.copy(
                        lastDecision = decision,
                        cooldownMessage = null,
                        lastTappedCardNumber = tappedId
                    )
                }
            }
        }
    }

    private fun showCooldownMessage(message: String) {
        cooldownBannerJob?.cancel()
        localState.update { it.copy(cooldownMessage = message) }
        cooldownBannerJob = viewModelScope.launch {
            delay(2_600L)
            localState.update { it.copy(cooldownMessage = null) }
        }
    }

    fun dismissDecision() {
        localState.update { it.copy(lastDecision = null, cooldownMessage = null) }
    }

    fun startNfcCapture(target: NfcCaptureTarget) {
        val status = localState.value.nfcStatus
        if (status != NfcStatus.READY) {
            val message = when (status) {
                NfcStatus.DISABLED -> "Turn on NFC in device settings to scan a test tag."
                NfcStatus.UNAVAILABLE -> "NFC is not available on this device."
                NfcStatus.READY -> ""
            }
            localState.update { it.copy(snackbarMessage = message) }
            return
        }
        localState.update {
            it.copy(
                nfcCaptureTarget = target,
                capturedNfcUid = if (target is NfcCaptureTarget.RegisterDialog) null else it.capturedNfcUid
            )
        }
    }

    fun cancelNfcCapture() {
        localState.update { it.copy(nfcCaptureTarget = null) }
    }

    fun clearCapturedNfcUid() {
        localState.update { it.copy(capturedNfcUid = null) }
    }

    fun registerCard(
        cardNumber: String,
        label: String,
        startingBalanceSen: Int,
        nfcUid: String?,
        onResult: (CardActionResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.registerCard(
                rawCardNumber = cardNumber,
                rawLabel = label,
                startingBalanceSen = startingBalanceSen,
                rawNfcUid = nfcUid
            )
            if (result is CardActionResult.Success) {
                localState.update {
                    it.copy(
                        capturedNfcUid = null,
                        nfcCaptureTarget = null,
                        snackbarMessage = "Registered mock card ${cardNumber.trim().uppercase(Locale.ROOT)}"
                    )
                }
            }
            onResult(result)
        }
    }

    fun topUpCard(cardNumber: String, amountSen: Int) {
        viewModelScope.launch {
            when (val result = repository.topUpCard(cardNumber, amountSen)) {
                CardActionResult.Success -> {
                    localState.update {
                        it.copy(
                            snackbarMessage = "Added ${GateEngine.formatRinggit(amountSen)} to $cardNumber"
                        )
                    }
                }
                is CardActionResult.Error -> {
                    localState.update { it.copy(snackbarMessage = result.message) }
                }
            }
        }
    }

    fun clearCardNfcUid(cardNumber: String) {
        viewModelScope.launch {
            when (val result = repository.linkNfcUid(cardNumber, null)) {
                CardActionResult.Success -> {
                    localState.update { it.copy(snackbarMessage = "Cleared NFC tag from $cardNumber") }
                }
                is CardActionResult.Error -> {
                    localState.update { it.copy(snackbarMessage = result.message) }
                }
            }
        }
    }

    fun deleteCard(cardNumber: String) {
        viewModelScope.launch {
            repository.deleteCard(cardNumber)
            localState.update { it.copy(snackbarMessage = "Deleted $cardNumber") }
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            localState.update {
                it.copy(
                    lastDecision = null,
                    snackbarMessage = "Journey log cleared"
                )
            }
        }
    }

    fun consumeSnackbar() {
        localState.update { it.copy(snackbarMessage = null) }
    }

    class Factory(
        private val repository: PyGateRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PyGateViewModel(repository) as T
        }
    }
}
