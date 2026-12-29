package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CreditCardOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.gate.GateDecision
import com.example.gate.GateEngine
import com.example.model.CardState
import com.example.model.GateMode
import com.example.model.MockCardEntity
import com.example.model.NfcStatus
import com.example.model.Station
import com.example.ui.PyGateUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StationCodeBadge
import com.example.ui.components.StationPickerDialog
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSlate
import com.example.ui.theme.ConsoleSlateRaised
import com.example.ui.theme.ConsoleTextMuted
import com.example.ui.theme.ConsoleTextPrimary
import com.example.ui.theme.GateClosedRed
import com.example.ui.theme.GateOpenGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PyAmberBright

@Composable
fun GateScreen(
    uiState: PyGateUiState,
    onModeChange: (GateMode) -> Unit,
    onStationSelected: (String) -> Unit,
    onTapCard: (String) -> Unit,
    onTapUnknownCard: () -> Unit,
    onDismissDecision: () -> Unit,
    onNavigateToCards: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showStationPicker by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val activeStation = uiState.activeStation

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                GateHeader(
                    onOpenSettings = { showSettingsDialog = true }
                )
            }

            item(key = "nfc_banner") {
                NfcStatusBanner(
                    status = uiState.nfcStatus,
                    onOpenNfcSettings = {
                        context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                    }
                )
            }

            item(key = "controls") {
                GateControlStrip(
                    mode = uiState.gateMode,
                    station = activeStation,
                    onModeChange = onModeChange,
                    onOpenStationPicker = { showStationPicker = true }
                )
            }

            item(key = "cooldown") {
                AnimatedVisibility(visible = uiState.cooldownMessage != null) {
                    uiState.cooldownMessage?.let { message ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cooldown_banner"),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, PyAmberBright)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = "Duplicate read ignored",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "terminal") {
                AnimatedContent(
                    targetState = uiState.lastDecision,
                    transitionSpec = {
                        (fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                            scaleIn(initialScale = 0.96f)) togetherWith fadeOut()
                    },
                    label = "gate_terminal_transition"
                ) { decision ->
                    when (decision) {
                        is GateDecision.Opened -> GateResultPanel(
                            isOpen = true,
                            mode = decision.mode,
                            cardId = decision.cardIdentifier,
                            station = decision.station,
                            entryStation = decision.entryStation,
                            stationsTravelled = decision.stationsTravelled,
                            fareSen = decision.fareSen,
                            balanceSen = decision.balanceAfterSen,
                            reason = decision.reason,
                            onDismiss = onDismissDecision,
                            onTapAgain = {
                                if (uiState.cards.any { it.cardNumber == decision.cardIdentifier }) {
                                    onTapCard(decision.cardIdentifier)
                                } else {
                                    onTapUnknownCard()
                                }
                            }
                        )
                        is GateDecision.Closed -> GateResultPanel(
                            isOpen = false,
                            mode = decision.mode,
                            cardId = decision.cardIdentifier,
                            station = decision.station ?: activeStation,
                            entryStation = decision.entryStation,
                            stationsTravelled = decision.stationsTravelled,
                            fareSen = decision.fareSen,
                            balanceSen = decision.balanceSen,
                            reason = decision.reason,
                            onDismiss = onDismissDecision,
                            onTapAgain = {
                                if (uiState.cards.any { it.cardNumber == decision.cardIdentifier }) {
                                    onTapCard(decision.cardIdentifier)
                                } else {
                                    onTapUnknownCard()
                                }
                            }
                        )
                        else -> GateReadyConsole(
                            mode = uiState.gateMode,
                            station = activeStation
                        )
                    }
                }
            }

            item(key = "cards_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tap a Mock Card",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.gate_tap_card_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onNavigateToCards,
                        modifier = Modifier.testTag("manage_cards_link")
                    ) {
                        Text("Manage")
                    }
                }
            }

            if (uiState.cards.isEmpty()) {
                item(key = "empty_cards") {
                    EmptyStateCard(
                        icon = Icons.Rounded.CreditCard,
                        title = stringResource(R.string.cards_empty_title),
                        body = stringResource(R.string.cards_empty_body)
                    )
                }
            } else {
                items(uiState.cards, key = { it.cardNumber }) { card ->
                    val entryStation = uiState.stations.firstOrNull { it.code == card.entryStationCode }
                    QuickTapCardRow(
                        card = card,
                        entryStation = entryStation,
                        mode = uiState.gateMode,
                        onTap = { onTapCard(card.cardNumber) }
                    )
                }
            }

            item(key = "unknown_card_button") {
                OutlinedButton(
                    onClick = onTapUnknownCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("tap_unknown_card_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreditCardOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.gate_tap_unknown),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            item(key = "footer_disclaimer") {
                Text(
                    text = stringResource(R.string.stations_no_official_logo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp)
                )
            }
        }
    }

    if (showStationPicker) {
        StationPickerDialog(
            title = stringResource(R.string.gate_select_station),
            stations = uiState.stations,
            selectedStationCode = activeStation?.code,
            onSelect = { code ->
                if (code != null) onStationSelected(code)
                showStationPicker = false
            },
            onDismiss = { showStationPicker = false }
        )
    }

    if (showSettingsDialog) {
        GateSettingsDialog(
            mode = uiState.gateMode,
            station = activeStation,
            onModeChange = onModeChange,
            onOpenStationPicker = {
                showSettingsDialog = false
                showStationPicker = true
            },
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
private fun GateHeader(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(ConsoleSlate, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "PY",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = PyAmberBright
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("gate_settings_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.gate_settings),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun NfcStatusBanner(
    status: NfcStatus,
    onOpenNfcSettings: () -> Unit
) {
    val (icon, text, containerColor, contentColor) = when (status) {
        NfcStatus.READY -> Quad(
            Icons.Rounded.Nfc,
            stringResource(R.string.gate_nfc_ready),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        NfcStatus.DISABLED -> Quad(
            Icons.Rounded.Warning,
            stringResource(R.string.gate_nfc_off),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        NfcStatus.UNAVAILABLE -> Quad(
            Icons.Rounded.Info,
            stringResource(R.string.gate_nfc_missing),
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nfc_status_banner"),
        shape = MaterialTheme.shapes.medium,
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            if (status == NfcStatus.DISABLED) {
                TextButton(
                    onClick = onOpenNfcSettings,
                    modifier = Modifier.testTag("open_nfc_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.gate_open_nfc_settings),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun GateControlStrip(
    mode: GateMode,
    station: Station?,
    onModeChange: (GateMode) -> Unit,
    onOpenStationPicker: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gate_mode_selector")
        ) {
            GateMode.entries.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = mode == item,
                    onClick = { onModeChange(item) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = GateMode.entries.size
                    ),
                    modifier = Modifier.testTag("gate_mode_${item.storageValue.lowercase()}"),
                    icon = {
                        Icon(
                            imageVector = if (item == GateMode.ENTRY) {
                                Icons.AutoMirrored.Rounded.Login
                            } else {
                                Icons.AutoMirrored.Rounded.Logout
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                ) {
                    Text(
                        text = if (item == GateMode.ENTRY) {
                            stringResource(R.string.gate_mode_entry)
                        } else {
                            stringResource(R.string.gate_mode_exit)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenStationPicker)
                .testTag("active_station_picker_button"),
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
                StationCodeBadge(code = station?.code ?: "PY--")
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.gate_station_caption),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = station?.name ?: "Select station",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Change station",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GateReadyConsole(
    mode: GateMode,
    station: Station?
) {
    val accentColor = PyAmberBright
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.verticalGradient(
                    colors = listOf(ConsoleSlateRaised, ConsoleSlate)
                )
            )
            .drawBehind {
                // Subtle architectural transit rail accent bar along top
                drawRect(
                    color = accentColor,
                    topLeft = Offset.Zero,
                    size = size.copy(height = 5.dp.toPx())
                )
                // Soft concentric contactless target rings
                val cx = size.width / 2f
                val cy = size.height * 0.42f
                drawCircle(
                    color = accentColor.copy(alpha = 0.08f),
                    radius = 96.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.14f),
                    radius = 66.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
            .padding(horizontal = 24.dp, vertical = 28.dp)
            .testTag("gate_ready_console")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ConsoleSlateRaised,
                border = BorderStroke(1.dp, ConsoleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (mode == GateMode.ENTRY) {
                            Icons.AutoMirrored.Rounded.Login
                        } else {
                            Icons.AutoMirrored.Rounded.Logout
                        },
                        contentDescription = null,
                        tint = PyAmberBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${mode.displayLabel.uppercase()} GATE • ${station?.code ?: "PY--"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = PyAmberBright
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(PyAmberBright.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Contactless,
                    contentDescription = "Ready to tap card",
                    tint = PyAmberBright,
                    modifier = Modifier.size(40.dp)
                )
            }

            Text(
                text = stringResource(R.string.gate_status_ready),
                style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 0.5.sp),
                color = ConsoleTextPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = station?.name ?: "Select station",
                style = MaterialTheme.typography.titleMedium,
                color = ConsoleTextMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = ConsoleSlateRaised.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, ConsoleBorder)
            ) {
                Text(
                    text = if (mode == GateMode.ENTRY) {
                        stringResource(R.string.gate_demo_rule_entry)
                    } else {
                        stringResource(R.string.gate_demo_rule_exit)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ConsoleTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun GateResultPanel(
    isOpen: Boolean,
    mode: GateMode,
    cardId: String,
    station: Station?,
    entryStation: Station?,
    stationsTravelled: Int,
    fareSen: Int,
    balanceSen: Int?,
    reason: String,
    onDismiss: () -> Unit,
    onTapAgain: () -> Unit
) {
    val bgColor = if (isOpen) GateOpenGreen else GateClosedRed
    val onBgColor = Color.White
    val chipBg = Color.White.copy(alpha = 0.18f)
    val statusIcon = if (isOpen) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel
    val statusLabel = if (isOpen) {
        stringResource(R.string.gate_status_open)
    } else {
        stringResource(R.string.gate_status_closed)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isOpen) "gate_result_open" else "gate_result_closed"),
        shape = MaterialTheme.shapes.extraLarge,
        color = bgColor,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = chipBg
                ) {
                    Text(
                        text = "${mode.displayLabel.uppercase()} GATE",
                        style = MaterialTheme.typography.labelMedium,
                        color = onBgColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = chipBg
                ) {
                    Text(
                        text = cardId,
                        style = MaterialTheme.typography.labelMedium,
                        color = onBgColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Icon(
                imageVector = statusIcon,
                contentDescription = statusLabel,
                tint = onBgColor,
                modifier = Modifier.size(72.dp)
            )

            Text(
                text = statusLabel,
                style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 2.sp),
                color = onBgColor,
                textAlign = TextAlign.Center
            )

            Text(
                text = station?.let { "${it.code}  ${it.name}" } ?: "Unknown Station",
                style = MaterialTheme.typography.titleLarge,
                color = onBgColor,
                textAlign = TextAlign.Center
            )

            if (entryStation != null && station != null && mode == GateMode.EXIT) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = chipBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entryStation.code,
                            style = MaterialTheme.typography.labelMedium,
                            color = onBgColor
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "to",
                            tint = onBgColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = station.code,
                            style = MaterialTheme.typography.labelMedium,
                            color = onBgColor
                        )
                        Text(
                            text = "• $stationsTravelled stop(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = onBgColor.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = Color.Black.copy(alpha = 0.2f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.gate_fare_caption,
                                    stringResource(R.string.demo_fare_label)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = onBgColor.copy(alpha = 0.85f)
                            )
                            Text(
                                text = GateEngine.formatRinggit(fareSen),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = onBgColor
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = stringResource(R.string.gate_balance_caption),
                                style = MaterialTheme.typography.bodySmall,
                                color = onBgColor.copy(alpha = 0.85f)
                            )
                            Text(
                                text = balanceSen?.let(GateEngine::formatRinggit) ?: "—",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = onBgColor
                            )
                        }
                    }

                    HorizontalDivider(color = onBgColor.copy(alpha = 0.22f))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.gate_reason_caption).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = onBgColor.copy(alpha = 0.8f)
                        )
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = onBgColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTapAgain,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tap_same_card_again_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, onBgColor.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = onBgColor)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tap again", maxLines = 1)
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dismiss_gate_result_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = bgColor
                    )
                ) {
                    Text(
                        text = stringResource(R.string.gate_dismiss_result),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTapCardRow(
    card: MockCardEntity,
    entryStation: Station?,
    mode: GateMode,
    onTap: () -> Unit
) {
    val isInside = card.cardState == CardState.INSIDE
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .testTag("quick_tap_card_${card.cardNumber}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (isInside) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreditCard,
                    contentDescription = null,
                    tint = if (isInside) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = card.cardNumber,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isInside) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = if (isInside) {
                                "IN ${entryStation?.code ?: card.entryStationCode.orEmpty()}"
                            } else {
                                "OUT"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isInside) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = card.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = GateEngine.formatRinggit(card.balanceSen),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Button(
                onClick = onTap,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("tap_button_${card.cardNumber}"),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Contactless,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (mode == GateMode.ENTRY) "Tap in" else "Tap out",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun GateSettingsDialog(
    mode: GateMode,
    station: Station?,
    onModeChange: (GateMode) -> Unit,
    onOpenStationPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.gate_settings),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                Text(
                    text = "Gate mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GateMode.entries.forEachIndexed { index, item ->
                        SegmentedButton(
                            selected = mode == item,
                            onClick = { onModeChange(item) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = GateMode.entries.size
                            )
                        ) {
                            Text(item.displayLabel)
                        }
                    }
                }

                Text(
                    text = "Active station",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onOpenStationPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    StationCodeBadge(code = station?.code ?: "PY--")
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = station?.name ?: "Choose station",
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Teaching demo rules (not official)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "• Entry requires at least RM 5.00 balance.\n" +
                                "• Exit demo fare: RM 1.20 + RM 0.15 per stop, capped at RM 6.00.\n" +
                                "• Same-station exit charges RM 1.20.\n" +
                                "• Second read of same card within 3 s is ignored.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
