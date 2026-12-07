package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CardCatalog
import com.example.data.CardSnapshot
import com.example.data.CatalogCard
import com.example.data.CreditMath
import com.example.ui.screens.MiniCardThumbnail
import com.example.ui.theme.LocalFoldCreditColors
import com.example.ui.theme.TabularNumberMedium

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardPickerAndEditorSheet(
    editingCard: CardSnapshot?,
    onDismiss: () -> Unit,
    onSaveNew: (
        catalogId: String,
        limit: Double,
        balance: Double,
        statementBalance: Double?,
        dueDay: Int,
        closeDay: Int,
        isNpsl: Boolean
    ) -> Unit,
    onUpdateExisting: (
        existing: CardSnapshot,
        limit: Double,
        balance: Double,
        statementBalance: Double?,
        dueDay: Int,
        closeDay: Int,
        isNpsl: Boolean
    ) -> Unit,
    onDeleteExisting: (cardId: Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCatalog by remember(editingCard) {
        mutableStateOf(editingCard?.catalog)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        val currentCatalog = selectedCatalog
        if (currentCatalog == null) {
            CatalogPickerStep(
                onSelectCard = { selectedCatalog = it },
                onClose = onDismiss
            )
        } else {
            CardDetailsFormStep(
                catalog = currentCatalog,
                editingCard = editingCard,
                onBack = if (editingCard == null) {
                    { selectedCatalog = null }
                } else {
                    null
                },
                onClose = onDismiss,
                onSave = { limit, balance, statementBalance, dueDay, closeDay, isNpsl ->
                    if (editingCard == null) {
                        onSaveNew(
                            currentCatalog.catalogId,
                            limit,
                            balance,
                            statementBalance,
                            dueDay,
                            closeDay,
                            isNpsl
                        )
                    } else {
                        onUpdateExisting(
                            editingCard,
                            limit,
                            balance,
                            statementBalance,
                            dueDay,
                            closeDay,
                            isNpsl
                        )
                    }
                    onDismiss()
                },
                onDelete = if (editingCard != null) {
                    {
                        onDeleteExisting(editingCard.entity.id)
                        onDismiss()
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun CatalogPickerStep(
    onSelectCard: (CatalogCard) -> Unit,
    onClose: () -> Unit
) {
    val ext = LocalFoldCreditColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedIssuer by remember { mutableStateOf<String?>(null) }

    val filteredCards = remember(searchQuery, selectedIssuer) {
        CardCatalog.filter(searchQuery, selectedIssuer)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${CardCatalog.allCards.size} U.S. personal cards",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("picker_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_close)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search"
                        )
                    }
                }
            },
            placeholder = {
                Text(text = stringResource(R.string.picker_search_placeholder))
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("catalog_search_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "issuer_all") {
                FilterChip(
                    selected = selectedIssuer == null,
                    onClick = { selectedIssuer = null },
                    label = { Text(stringResource(R.string.picker_all_issuers)) },
                    modifier = Modifier.testTag("issuer_chip_all")
                )
            }
            items(CardCatalog.issuers, key = { it }) { issuer ->
                FilterChip(
                    selected = selectedIssuer == issuer,
                    onClick = {
                        selectedIssuer = if (selectedIssuer == issuer) null else issuer
                    },
                    label = { Text(issuer) },
                    modifier = Modifier.testTag("issuer_chip_${issuer.lowercase().replace(" ", "_")}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = ext.subtleBorder)

        if (filteredCards.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.picker_no_results),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredCards, key = { it.catalogId }) { card ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, ext.subtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectCard(card) }
                            .testTag("catalog_card_${card.catalogId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            MiniCardThumbnail(catalog = card)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = card.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${card.issuer} • ${card.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = card.network.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardDetailsFormStep(
    catalog: CatalogCard,
    editingCard: CardSnapshot?,
    onBack: (() -> Unit)?,
    onClose: () -> Unit,
    onSave: (limit: Double, balance: Double, statementBalance: Double?, dueDay: Int, closeDay: Int, isNpsl: Boolean) -> Unit,
    onDelete: (() -> Unit)?
) {
    val ext = LocalFoldCreditColors.current
    var isNpsl by remember(editingCard, catalog) {
        mutableStateOf(editingCard?.entity?.isNpsl ?: catalog.supportsNpsl)
    }
    var limitInput by remember(editingCard) {
        mutableStateOf(
            editingCard?.entity?.creditLimit
                ?.takeIf { it > 0.0 }
                ?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
                ?: ""
        )
    }
    var balanceInput by remember(editingCard) {
        mutableStateOf(
            editingCard?.entity?.currentBalance
                ?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
                ?: ""
        )
    }
    var statementBalanceInput by remember(editingCard) {
        mutableStateOf(
            editingCard?.entity?.statementBalance
                ?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
                ?: ""
        )
    }
    var dueDayInput by remember(editingCard) {
        mutableStateOf(editingCard?.entity?.dueDay?.toString() ?: "15")
    }
    var closeDayInput by remember(editingCard) {
        mutableStateOf(
            editingCard?.entity?.closeDay?.toString()
                ?: CreditMath.suggestCloseDay(15).toString()
        )
    }
    var closeDayEditedManually by remember(editingCard) {
        mutableStateOf(editingCard != null)
    }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val parsedLimit = limitInput.replace(",", "").toDoubleOrNull() ?: 0.0
    val parsedBalance = balanceInput.replace(",", "").toDoubleOrNull() ?: 0.0
    val parsedStatementBalance = statementBalanceInput.replace(",", "").toDoubleOrNull()
    val parsedDueDay = dueDayInput.toIntOrNull()
    val parsedCloseDay = closeDayInput.toIntOrNull()

    val isLimitValid = isNpsl || parsedLimit > 0.0
    val isBalanceValid = balanceInput.isBlank() || parsedBalance >= 0.0
    val isDueValid = parsedDueDay != null && parsedDueDay in 1..31
    val isCloseValid = parsedCloseDay != null && parsedCloseDay in 1..31
    val canSave = isLimitValid && isBalanceValid && isDueValid && isCloseValid

    val availablePreview = if (isNpsl) 0.0 else (parsedLimit - parsedBalance).coerceAtLeast(0.0)
    val utilPreview = if (isNpsl || parsedLimit <= 0.0) 0.0 else (parsedBalance / parsedLimit) * 100.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
                Text(
                    text = if (editingCard == null) {
                        stringResource(R.string.editor_add_title)
                    } else {
                        stringResource(R.string.editor_edit_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("editor_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_close)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, ext.subtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MiniCardThumbnail(catalog = catalog)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = catalog.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${catalog.issuer} • ${catalog.reportingQuirk}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (catalog.supportsNpsl) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, ext.subtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.editor_npsl_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.editor_npsl_helper),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = isNpsl,
                        onCheckedChange = { isNpsl = it },
                        modifier = Modifier.testTag("editor_npsl_switch")
                    )
                }
            }
        }

        if (!isNpsl) {
            OutlinedTextField(
                value = limitInput,
                onValueChange = { input ->
                    limitInput = input.filter { it.isDigit() || it == '.' }
                },
                label = { Text(stringResource(R.string.editor_credit_limit)) },
                placeholder = { Text("e.g. 10000") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_limit_input")
            )
        }

        OutlinedTextField(
            value = balanceInput,
            onValueChange = { input ->
                balanceInput = input.filter { it.isDigit() || it == '.' }
            },
            label = { Text(stringResource(R.string.editor_current_balance)) },
            placeholder = { Text("e.g. 1850") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_balance_input")
        )

        OutlinedTextField(
            value = statementBalanceInput,
            onValueChange = { input ->
                statementBalanceInput = input.filter { it.isDigit() || it == '.' }
            },
            label = { Text("Upcoming Statement Balance ($)") },
            placeholder = { Text("Optional — defaults to Current Balance") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_statement_balance_input")
        )

        if (!isNpsl && parsedLimit > 0.0) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.safeContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.editor_available_preview),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${CreditMath.formatCurrencyExact(availablePreview)} (${CreditMath.formatPercent(utilPreview)} used)",
                        style = TabularNumberMedium,
                        color = ext.safe
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = dueDayInput,
                onValueChange = { input ->
                    val digits = input.filter { it.isDigit() }.take(2)
                    dueDayInput = digits
                    val parsed = digits.toIntOrNull()
                    if (!closeDayEditedManually && parsed != null && parsed in 1..31) {
                        closeDayInput = CreditMath.suggestCloseDay(parsed).toString()
                    }
                },
                label = { Text(stringResource(R.string.editor_due_day)) },
                singleLine = true,
                isError = dueDayInput.isNotEmpty() && !isDueValid,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_due_day_input")
            )

            OutlinedTextField(
                value = closeDayInput,
                onValueChange = { input ->
                    closeDayEditedManually = true
                    closeDayInput = input.filter { it.isDigit() }.take(2)
                },
                label = { Text(stringResource(R.string.editor_close_day)) },
                singleLine = true,
                isError = closeDayInput.isNotEmpty() && !isCloseValid,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_close_day_input")
            )
        }

        Text(
            text = stringResource(R.string.editor_close_day_helper),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = {
                if (canSave && parsedDueDay != null && parsedCloseDay != null) {
                    onSave(
                        parsedLimit,
                        parsedBalance,
                        parsedStatementBalance,
                        parsedDueDay,
                        parsedCloseDay,
                        isNpsl
                    )
                }
            },
            enabled = canSave,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("editor_save_button")
        ) {
            Text(
                text = if (editingCard == null) {
                    stringResource(R.string.editor_save_card)
                } else {
                    stringResource(R.string.editor_update_card)
                },
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (onDelete != null) {
            TextButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("editor_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = ext.danger,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.editor_delete_card),
                    color = ext.danger,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showDeleteDialog && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.editor_delete_confirm_title)) },
            text = { Text(stringResource(R.string.editor_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("confirm_delete_card_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = ext.danger
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
