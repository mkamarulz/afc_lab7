package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.CardActionResult
import com.example.gate.GateEngine
import com.example.model.CardState
import com.example.model.MockCardEntity
import com.example.model.NfcStatus
import com.example.model.Station
import com.example.ui.NfcCaptureTarget
import com.example.ui.PyGateUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.parseRinggitToSen
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSlate
import com.example.ui.theme.ConsoleSlateRaised
import com.example.ui.theme.ConsoleTextMuted
import com.example.ui.theme.ConsoleTextPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PyAmberBright

@Composable
fun CardsScreen(
    uiState: PyGateUiState,
    onRegisterCard: (
        cardNumber: String,
        label: String,
        startingBalanceSen: Int,
        nfcUid: String?,
        onResult: (CardActionResult) -> Unit
    ) -> Unit,
    onTopUpCard: (String, Int) -> Unit,
    onStartNfcCapture: (NfcCaptureTarget) -> Unit,
    onClearCapturedNfcUid: () -> Unit,
    onClearCardNfcUid: (String) -> Unit,
    onDeleteCard: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showRegisterDialog by remember { mutableStateOf(false) }
    var customTopUpCard by remember { mutableStateOf<MockCardEntity?>(null) }
    var cardToDelete by remember { mutableStateOf<MockCardEntity?>(null) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.cards_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.cards_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            onClearCapturedNfcUid()
                            showRegisterDialog = true
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_register_card_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New card")
                    }
                }
            }

            if (uiState.cards.isEmpty()) {
                item(key = "empty") {
                    EmptyStateCard(
                        icon = Icons.Rounded.CreditCard,
                        title = stringResource(R.string.cards_empty_title),
                        body = stringResource(R.string.cards_empty_body)
                    )
                }
            } else {
                items(uiState.cards, key = { it.cardNumber }) { card ->
                    val entryStation = uiState.stations.firstOrNull { it.code == card.entryStationCode }
                    MockTransitCard(
                        card = card,
                        entryStation = entryStation,
                        nfcStatus = uiState.nfcStatus,
                        onQuickTopUp = { amountSen -> onTopUpCard(card.cardNumber, amountSen) },
                        onOpenCustomTopUp = { customTopUpCard = card },
                        onLinkNfcTag = {
                            onStartNfcCapture(NfcCaptureTarget.LinkExistingCard(card.cardNumber))
                        },
                        onClearNfcTag = { onClearCardNfcUid(card.cardNumber) },
                        onDelete = { cardToDelete = card }
                    )
                }
            }

            item(key = "bottom_space") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showRegisterDialog) {
        RegisterCardDialog(
            suggestedNumber = "PY-DEMO-${1001 + uiState.cards.size}",
            capturedNfcUid = uiState.capturedNfcUid,
            nfcStatus = uiState.nfcStatus,
            onScanNfc = { onStartNfcCapture(NfcCaptureTarget.RegisterDialog) },
            onSave = { number, label, balanceSen, nfcUid, onError ->
                onRegisterCard(number, label, balanceSen, nfcUid) { result ->
                    when (result) {
                        CardActionResult.Success -> showRegisterDialog = false
                        is CardActionResult.Error -> onError(result.message)
                    }
                }
            },
            onDismiss = {
                onClearCapturedNfcUid()
                showRegisterDialog = false
            }
        )
    }

    customTopUpCard?.let { card ->
        CustomTopUpDialog(
            card = card,
            onApply = { amountSen ->
                onTopUpCard(card.cardNumber, amountSen)
                customTopUpCard = null
            },
            onDismiss = { customTopUpCard = null }
        )
    }

    cardToDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { cardToDelete = null },
            title = { Text("Delete mock card?") },
            text = {
                Text("Remove ${card.cardNumber} (${card.label}) from local Room storage?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCard(card.cardNumber)
                        cardToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { cardToDelete = null }) {
                    Text(stringResource(R.string.cards_cancel))
                }
            }
        )
    }
}

@Composable
private fun MockTransitCard(
    card: MockCardEntity,
    entryStation: Station?,
    nfcStatus: NfcStatus,
    onQuickTopUp: (Int) -> Unit,
    onOpenCustomTopUp: () -> Unit,
    onLinkNfcTag: () -> Unit,
    onClearNfcTag: () -> Unit,
    onDelete: () -> Unit
) {
    val isInside = card.cardState == CardState.INSIDE

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_item_${card.cardNumber}"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Styled mock transit pass header face
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(ConsoleSlateRaised, ConsoleSlate)
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MOCK TRANSIT CARD",
                                style = MaterialTheme.typography.labelSmall,
                                color = PyAmberBright
                            )
                            Text(
                                text = card.cardNumber,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ConsoleTextPrimary
                            )
                            Text(
                                text = card.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = ConsoleTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isInside) PyAmberBright else Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (isInside) {
                                    stringResource(R.string.cards_state_inside).uppercase()
                                } else {
                                    stringResource(R.string.cards_state_outside).uppercase()
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isInside) Color(0xFF1A1300) else ConsoleTextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "BALANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConsoleTextMuted
                            )
                            Text(
                                text = GateEngine.formatRinggit(card.balanceSen),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ConsoleTextPrimary
                            )
                        }
                        if (isInside) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ConsoleSlateRaised,
                                border = BorderStroke(1.dp, ConsoleBorder)
                            ) {
                                Text(
                                    text = "Entered: ${entryStation?.code ?: card.entryStationCode ?: "—"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PyAmberBright,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Action area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickAmountButton(
                        label = "+RM5",
                        onClick = { onQuickTopUp(500) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("topup_5_${card.cardNumber}")
                    )
                    QuickAmountButton(
                        label = "+RM10",
                        onClick = { onQuickTopUp(1000) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("topup_10_${card.cardNumber}")
                    )
                    QuickAmountButton(
                        label = "+RM20",
                        onClick = { onQuickTopUp(2000) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("topup_20_${card.cardNumber}")
                    )
                    OutlinedButton(
                        onClick = onOpenCustomTopUp,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("topup_custom_${card.cardNumber}"),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCard,
                            contentDescription = "Custom top up",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Nfc,
                        contentDescription = null,
                        tint = if (card.nfcUid != null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = card.nfcUid?.let { "Tag: $it" } ?: "No NFC test tag linked",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = if (card.nfcUid != null) JetBrainsMonoFontFamily
                            else MaterialTheme.typography.bodySmall.fontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (card.nfcUid != null) {
                        TextButton(onClick = onClearNfcTag) {
                            Text(stringResource(R.string.cards_unlink_nfc))
                        }
                    } else {
                        TextButton(
                            onClick = onLinkNfcTag,
                            enabled = nfcStatus == NfcStatus.READY,
                            modifier = Modifier.testTag("link_nfc_${card.cardNumber}")
                        ) {
                            Text(stringResource(R.string.cards_link_nfc))
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_card_${card.cardNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cards_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAmountButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
private fun RegisterCardDialog(
    suggestedNumber: String,
    capturedNfcUid: String?,
    nfcStatus: NfcStatus,
    onScanNfc: () -> Unit,
    onSave: (
        cardNumber: String,
        label: String,
        startingBalanceSen: Int,
        nfcUid: String?,
        onError: (String) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var cardNumber by remember { mutableStateOf(suggestedNumber) }
    var label by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("10.00") }
    var nfcUid by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(capturedNfcUid) {
        if (!capturedNfcUid.isNullOrBlank()) {
            nfcUid = capturedNfcUid
        }
    }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.cards_register_button),
                    style = MaterialTheme.typography.headlineSmall
                )

                OutlinedTextField(
                    value = cardNumber,
                    onValueChange = {
                        cardNumber = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.cards_field_number)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_card_number_input")
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.cards_field_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_card_label_input")
                )

                OutlinedTextField(
                    value = balanceText,
                    onValueChange = {
                        balanceText = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.cards_field_balance)) },
                    prefix = { Text("RM ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_card_balance_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = nfcUid,
                        onValueChange = {
                            nfcUid = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.cards_field_nfc_uid)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("register_card_nfc_input")
                    )
                    OutlinedButton(
                        onClick = onScanNfc,
                        enabled = nfcStatus == NfcStatus.READY,
                        modifier = Modifier.height(56.dp),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Nfc,
                            contentDescription = "Scan NFC test tag",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cards_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val balanceSen = parseRinggitToSen(balanceText)
                            if (balanceSen == null) {
                                errorMessage = "Enter a valid RM amount (e.g. 10.00)."
                                return@Button
                            }
                            onSave(
                                cardNumber,
                                label,
                                balanceSen,
                                nfcUid.takeIf { it.isNotBlank() }
                            ) { err -> errorMessage = err }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_registered_card_button")
                    ) {
                        Text(stringResource(R.string.cards_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomTopUpDialog(
    card: MockCardEntity,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember { mutableStateOf("15.00") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Top up ${card.cardNumber}",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Current balance: ${GateEngine.formatRinggit(card.balanceSen)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Top-up amount (RM)") },
                    prefix = { Text("RM ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cards_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val sen = parseRinggitToSen(amountText)
                            if (sen == null || sen <= 0) {
                                errorMessage = "Enter a valid amount above RM 0.00."
                            } else {
                                onApply(sen)
                            }
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(stringResource(R.string.cards_apply_top_up))
                    }
                }
            }
        }
    }
}
