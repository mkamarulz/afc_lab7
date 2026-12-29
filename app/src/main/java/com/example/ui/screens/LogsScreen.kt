package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.gate.GateEngine
import com.example.model.GateOutcome
import com.example.model.JourneyLogEntity
import com.example.ui.PyGateUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StationCodeBadge
import com.example.ui.components.StationPickerDialog
import com.example.ui.theme.GateClosedRed
import com.example.ui.theme.GateOpenGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogOutcomeFilter { ALL, OPEN, CLOSED }

@Composable
fun LogsScreen(
    uiState: PyGateUiState,
    onStationFilterChange: (String?) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStationPicker by remember { mutableStateOf(false) }
    var outcomeFilter by remember { mutableStateOf(LogOutcomeFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val selectedStation = uiState.stations.firstOrNull { it.code == uiState.selectedLogStationCode }

    val filteredLogs = remember(uiState.logs, uiState.selectedLogStationCode, outcomeFilter) {
        uiState.logs.filter { log ->
            val matchesStation = uiState.selectedLogStationCode == null ||
                log.stationCode == uiState.selectedLogStationCode ||
                log.entryStationCode == uiState.selectedLogStationCode
            val matchesOutcome = when (outcomeFilter) {
                LogOutcomeFilter.ALL -> true
                LogOutcomeFilter.OPEN -> log.outcome == GateOutcome.OPEN.storageValue
                LogOutcomeFilter.CLOSED -> log.outcome == GateOutcome.CLOSED.storageValue
            }
            matchesStation && matchesOutcome
        }
    }

    val openCount = remember(filteredLogs) {
        filteredLogs.count { it.outcome == GateOutcome.OPEN.storageValue }
    }
    val closedCount = remember(filteredLogs) {
        filteredLogs.count { it.outcome == GateOutcome.CLOSED.storageValue }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.logs_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.demo_fare_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (uiState.logs.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.logs_clear_button),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "metrics") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LogMetricCard(
                        label = stringResource(R.string.logs_metric_total),
                        value = filteredLogs.size.toString(),
                        accent = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    LogMetricCard(
                        label = stringResource(R.string.logs_metric_open),
                        value = openCount.toString(),
                        accent = GateOpenGreen,
                        modifier = Modifier.weight(1f)
                    )
                    LogMetricCard(
                        label = stringResource(R.string.logs_metric_closed),
                        value = closedCount.toString(),
                        accent = GateClosedRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStationPicker = true }
                            .testTag("logs_station_filter_button"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            if (selectedStation != null) {
                                StationCodeBadge(code = selectedStation.code)
                                Text(
                                    text = selectedStation.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.logs_all_stations),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Filter by station",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = outcomeFilter == LogOutcomeFilter.ALL,
                            onClick = { outcomeFilter = LogOutcomeFilter.ALL },
                            label = { Text(stringResource(R.string.logs_filter_all)) },
                            modifier = Modifier.testTag("logs_filter_all")
                        )
                        FilterChip(
                            selected = outcomeFilter == LogOutcomeFilter.OPEN,
                            onClick = { outcomeFilter = LogOutcomeFilter.OPEN },
                            label = { Text(stringResource(R.string.logs_filter_open)) },
                            modifier = Modifier.testTag("logs_filter_open")
                        )
                        FilterChip(
                            selected = outcomeFilter == LogOutcomeFilter.CLOSED,
                            onClick = { outcomeFilter = LogOutcomeFilter.CLOSED },
                            label = { Text(stringResource(R.string.logs_filter_closed)) },
                            modifier = Modifier.testTag("logs_filter_closed")
                        )
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item(key = "empty") {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.logs_empty_title),
                        body = stringResource(R.string.logs_empty_body)
                    )
                }
            } else {
                items(filteredLogs, key = { it.id }) { log ->
                    JourneyLogCard(log = log)
                }
            }

            item(key = "bottom_space") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showStationPicker) {
        StationPickerDialog(
            title = "Filter log by station",
            stations = uiState.stations,
            selectedStationCode = uiState.selectedLogStationCode,
            includeAllOption = true,
            onSelect = { code ->
                onStationFilterChange(code)
                showStationPicker = false
            },
            onDismiss = { showStationPicker = false }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear journey log?") },
            text = { Text("This deletes all saved gate events and resets station counts to zero.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLogs()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.cards_cancel))
                }
            }
        )
    }
}

@Composable
private fun LogMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
        }
    }
}

@Composable
private fun JourneyLogCard(log: JourneyLogEntity) {
    val isOpen = log.outcome == GateOutcome.OPEN.storageValue
    val statusColor = if (isOpen) GateOpenGreen else GateClosedRed
    val timeText = remember(log.timestampMs) {
        SimpleDateFormat("HH:mm:ss • dd MMM", Locale.getDefault()).format(Date(log.timestampMs))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("log_item_${log.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isOpen) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = if (isOpen) "Open" else "Closed",
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor
                ) {
                    Text(
                        text = "${log.outcome} • ${log.gateMode}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StationCodeBadge(code = log.stationCode)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.stationName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = log.cardNumber,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (log.entryStationCode != null && log.gateMode == "EXIT") {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${log.entryStationCode}→${log.stationCode} (${log.stationsTravelled})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = GateEngine.formatRinggit(log.fareSen),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (log.fareSen > 0) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (log.balanceAfterSen != null) {
                        Text(
                            text = "Bal ${GateEngine.formatRinggit(log.balanceAfterSen)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = log.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
