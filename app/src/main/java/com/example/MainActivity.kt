package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppTab
import com.example.ui.NfcCaptureTarget
import com.example.ui.PyGateViewModel
import com.example.ui.screens.CardsScreen
import com.example.ui.screens.GateScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.StationsScreen
import com.example.ui.theme.PyGateTheme

class MainActivity : ComponentActivity() {

    private val appContainer by lazy { (application as PyGateApplication).container }

    private val viewModel: PyGateViewModel by viewModels {
        PyGateViewModel.Factory(appContainer.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.refreshNfcStatus(appContainer.nfcReaderController.getStatus())

        setContent {
            PyGateTheme {
                PyGateApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val status = appContainer.nfcReaderController.enableReaderMode(this) { uid ->
            viewModel.onNfcTagRead(uid)
        }
        viewModel.refreshNfcStatus(status)
    }

    override fun onPause() {
        appContainer.nfcReaderController.disableReaderMode(this)
        super.onPause()
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(
        tab = AppTab.GATE,
        labelRes = R.string.nav_gate,
        selectedIcon = Icons.Rounded.Sensors,
        unselectedIcon = Icons.Outlined.Sensors,
        testTag = "nav_gate"
    ),
    NavDestination(
        tab = AppTab.CARDS,
        labelRes = R.string.nav_cards,
        selectedIcon = Icons.Rounded.CreditCard,
        unselectedIcon = Icons.Outlined.CreditCard,
        testTag = "nav_cards"
    ),
    NavDestination(
        tab = AppTab.LOGS,
        labelRes = R.string.nav_logs,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_logs"
    ),
    NavDestination(
        tab = AppTab.STATIONS,
        labelRes = R.string.nav_stations,
        selectedIcon = Icons.Rounded.Train,
        unselectedIcon = Icons.Outlined.Train,
        testTag = "nav_stations"
    )
)

@Composable
private fun PyGateApp(viewModel: PyGateViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.GATE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
    }

    if (currentTab != AppTab.GATE) {
        BackHandler {
            currentTab = AppTab.GATE
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = currentTab,
                        label = "tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.GATE -> GateScreen(
                                uiState = uiState,
                                onModeChange = viewModel::setGateMode,
                                onStationSelected = viewModel::setActiveStation,
                                onTapCard = viewModel::tapCard,
                                onTapUnknownCard = viewModel::tapUnknownCard,
                                onDismissDecision = viewModel::dismissDecision,
                                onNavigateToCards = { currentTab = AppTab.CARDS }
                            )
                            AppTab.CARDS -> CardsScreen(
                                uiState = uiState,
                                onRegisterCard = viewModel::registerCard,
                                onTopUpCard = viewModel::topUpCard,
                                onStartNfcCapture = viewModel::startNfcCapture,
                                onClearCapturedNfcUid = viewModel::clearCapturedNfcUid,
                                onClearCardNfcUid = viewModel::clearCardNfcUid,
                                onDeleteCard = viewModel::deleteCard
                            )
                            AppTab.LOGS -> LogsScreen(
                                uiState = uiState,
                                onStationFilterChange = viewModel::setLogStationFilter,
                                onClearLogs = viewModel::clearLogs
                            )
                            AppTab.STATIONS -> StationsScreen(
                                uiState = uiState,
                                onSelectAsGateStation = { stationCode ->
                                    viewModel.setActiveStation(stationCode)
                                    currentTab = AppTab.GATE
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.nfcCaptureTarget?.let { target ->
        NfcCaptureDialog(
            target = target,
            onCancel = viewModel::cancelNfcCapture
        )
    }
}

@Composable
private fun NfcCaptureDialog(
    target: NfcCaptureTarget,
    onCancel: () -> Unit
) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Nfc,
                    contentDescription = "Scan NFC tag",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = when (target) {
                        NfcCaptureTarget.RegisterDialog -> "Scan Test NFC Tag"
                        is NfcCaptureTarget.LinkExistingCard -> "Link Tag to ${target.cardNumber}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.cards_waiting_for_nfc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_nfc_capture_button")
                ) {
                    Text(stringResource(R.string.cards_cancel))
                }
            }
        }
    }
}
