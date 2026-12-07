package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.GeminiDonorRecommendation
import com.example.data.CardSnapshot
import com.example.data.CreditMath
import com.example.data.DonorEvaluation
import com.example.data.DonorPlanSummary
import com.example.data.MonthlyAiUsage
import com.example.data.PortfolioSummary
import com.example.ui.theme.LocalFoldCreditColors
import com.example.ui.theme.TabularNumberMedium
import com.example.ui.theme.TabularNumberSmall
import com.example.viewmodel.DonorAdviceUiState
import kotlin.math.max

@Composable
fun PayoffPlanScreen(
    portfolio: PortfolioSummary,
    selectedTargetCardId: Long?,
    plannedAmount: Double,
    localDonorPlan: DonorPlanSummary?,
    aiUsage: MonthlyAiUsage,
    donorAdviceState: DonorAdviceUiState,
    onSelectTargetCard: (Long) -> Unit,
    onUpdatePlannedAmount: (Double?) -> Unit,
    onAskGemini: (CardSnapshot, Double) -> Unit,
    onAddCardClick: () -> Unit,
    onLoadSampleClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalFoldCreditColors.current
    val selectedTarget = portfolio.cards.firstOrNull { it.entity.id == selectedTargetCardId }
        ?: portfolio.cards.firstOrNull()

    var amountText by remember(selectedTargetCardId) {
        mutableStateOf(
            if (plannedAmount > 0.0) {
                if (plannedAmount % 1.0 == 0.0) plannedAmount.toLong().toString() else plannedAmount.toString()
            } else {
                ""
            }
        )
    }

    LaunchedEffect(plannedAmount, selectedTargetCardId) {
        val currentParsed = amountText.toDoubleOrNull() ?: 0.0
        if (kotlin.math.abs(currentParsed - plannedAmount) > 0.01) {
            amountText = if (plannedAmount > 0.0) {
                if (plannedAmount % 1.0 == 0.0) plannedAmount.toLong().toString() else plannedAmount.toString()
            } else {
                ""
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "payoff_header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.payoff_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Compares every card—including the same card—by available credit, due date, and statement-close float.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (portfolio.cards.isEmpty()) {
                item(key = "payoff_empty") {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(ext.safeContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = ext.safe,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "Add cards to identify your best donor",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Add your own cards or load our 4-card sample portfolio to test instant cross-card and same-card donor recommendations.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onAddCardClick,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("payoff_add_card_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.wallet_add_card))
                            }
                            OutlinedButton(
                                onClick = onLoadSampleClick,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, ext.subtleBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("payoff_load_sample_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ext.aiAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Load Sample Portfolio (4 Cards)")
                            }
                        }
                    }
                }
            } else if (selectedTarget != null) {
                // 1. Target Card Selector
                item(key = "target_selector") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Upcoming Statement to Cover",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(portfolio.cards, key = { it.entity.id }) { card ->
                                TargetCardChoicePill(
                                    card = card,
                                    isSelected = card.entity.id == selectedTarget.entity.id,
                                    onClick = { onSelectTargetCard(card.entity.id) }
                                )
                            }
                        }
                    }
                }

                // 2. Planned Amount Control
                item(key = "planned_amount_card") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Amount to Charge / Cover",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Due ${selectedTarget.nextDueLabel} (${selectedTarget.daysUntilDue}d)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selectedTarget.daysUntilDue <= 5) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { input ->
                                    val filtered = input.filter { it.isDigit() || it == '.' }
                                    amountText = filtered
                                    onUpdatePlannedAmount(filtered.toDoubleOrNull() ?: 0.0)
                                },
                                label = { Text("Planned Amount ($)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payoff_planned_amount_input")
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (selectedTarget.upcomingStatementBalance > 0.0) {
                                    item(key = "preset_stmt") {
                                        FilterChip(
                                            selected = kotlin.math.abs(plannedAmount - selectedTarget.upcomingStatementBalance) < 0.01,
                                            onClick = { onUpdatePlannedAmount(selectedTarget.upcomingStatementBalance) },
                                            label = { Text("Statement (${CreditMath.formatCurrency(selectedTarget.upcomingStatementBalance)})") }
                                        )
                                    }
                                }
                                if (selectedTarget.excessOverCap > 0.0) {
                                    item(key = "preset_excess") {
                                        FilterChip(
                                            selected = kotlin.math.abs(plannedAmount - selectedTarget.excessOverCap) < 0.01,
                                            onClick = { onUpdatePlannedAmount(selectedTarget.excessOverCap) },
                                            label = { Text("Over Cap (${CreditMath.formatCurrency(selectedTarget.excessOverCap)})") }
                                        )
                                    }
                                }
                                if (selectedTarget.entity.currentBalance > 0.0 &&
                                    kotlin.math.abs(selectedTarget.entity.currentBalance - selectedTarget.upcomingStatementBalance) > 0.01
                                ) {
                                    item(key = "preset_full") {
                                        FilterChip(
                                            selected = kotlin.math.abs(plannedAmount - selectedTarget.entity.currentBalance) < 0.01,
                                            onClick = { onUpdatePlannedAmount(selectedTarget.entity.currentBalance) },
                                            label = { Text("Full Balance (${CreditMath.formatCurrency(selectedTarget.entity.currentBalance)})") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Instant On-Device Research-Backed Donor Recommendation ($0/mo, Always On!)
                if (localDonorPlan?.bestPick != null) {
                    item(key = "local_donor_winner") {
                        LocalDonorWinnerCard(
                            plan = localDonorPlan,
                            winner = localDonorPlan.bestPick
                        )
                    }
                }

                // 4. Optional On-Demand Gemini Second Opinion (Protected by $5/month Budget Cap)
                item(key = "gemini_second_opinion_header") {
                    GeminiBudgetAndCtaCard(
                        aiUsage = aiUsage,
                        isLoading = donorAdviceState is DonorAdviceUiState.Loading,
                        onAskGemini = { onAskGemini(selectedTarget, plannedAmount) },
                        onOpenSettings = onOpenSettingsClick
                    )
                }

                item(key = "gemini_result_area") {
                    AnimatedContent(
                        targetState = donorAdviceState,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "gemini_advisor_state"
                    ) { state ->
                        when (state) {
                            is DonorAdviceUiState.Idle -> Spacer(modifier = Modifier.height(1.dp))
                            is DonorAdviceUiState.Loading -> GeminiLoadingCard(targetCardName = state.targetCardName)
                            is DonorAdviceUiState.Success -> {
                                val donorCard = portfolio.cards.firstOrNull {
                                    it.entity.id == state.recommendation.recommendedDonorId
                                }
                                GeminiRecommendationCard(
                                    recommendation = state.recommendation,
                                    donorSnapshot = donorCard,
                                    onRefresh = { onAskGemini(selectedTarget, plannedAmount) }
                                )
                            }
                            is DonorAdviceUiState.Error -> {
                                GeminiErrorCard(
                                    message = state.message,
                                    isBillingError = state.isBillingError,
                                    isBudgetCapReached = state.isBudgetCapReached,
                                    onRetry = { onAskGemini(selectedTarget, plannedAmount) },
                                    onOpenSettings = onOpenSettingsClick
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
private fun LocalDonorWinnerCard(
    plan: DonorPlanSummary,
    winner: DonorEvaluation
) {
    val ext = LocalFoldCreditColors.current
    val accentColor = when {
        !winner.isEligible -> ext.danger
        winner.isSameCard -> ext.aiAccent
        else -> ext.safe
    }
    val accentBg = when {
        !winner.isEligible -> ext.dangerContainer
        winner.isSameCard -> ext.aiContainer
        else -> ext.safeContainer
    }
    val runnerUps = plan.rankedCandidates.drop(1)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("local_donor_winner_card")
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = winner.badgeLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "Score ${winner.score}/100",
                        style = TabularNumberSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MiniCardThumbnail(catalog = winner.card.catalog)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "${winner.card.catalog.issuer} ${winner.card.catalog.name}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = winner.headline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Key Float & Headroom Metrics
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Est. Float",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "~${winner.floatDays}d",
                            style = TabularNumberMedium,
                            color = ext.safe
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Extra Time",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "+${max(0, winner.netExtraDaysPastTargetDue)}d",
                            style = TabularNumberMedium,
                            color = ext.aiAccent
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "Projected Util",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (winner.card.entity.isNpsl) "NPSL" else CreditMath.formatPercent(winner.projectedUtilPct),
                            style = TabularNumberMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Why This Card Wins
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    text = "Why This Card Ranks #1 (Instant $0 Engine)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                winner.reasons.forEach { reason ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Practical Grace Period / Safety Note
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.warningContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = ext.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = winner.cautionNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // All Candidate Comparison (including Same Card if another card won)
            if (runnerUps.isNotEmpty()) {
                HorizontalDivider(color = ext.subtleBorder)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Other Candidates Compared (Including Same Card)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    runnerUps.forEachIndexed { idx, candidate ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "#${idx + 2} ${candidate.card.catalog.issuer} ${candidate.card.catalog.name}${if (candidate.isSameCard) " (Same Card)" else ""}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (candidate.isEligible) {
                                            "~${candidate.floatDays}d float • ${if (candidate.card.entity.isNpsl) "NPSL" else "${CreditMath.formatPercent(candidate.projectedUtilPct)} proj. util"} • Closes ${candidate.card.nextCloseLabel}"
                                        } else {
                                            "Insufficient credit (${CreditMath.formatCurrency(candidate.card.availableBalance)} available)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${candidate.score}/100",
                                    style = TabularNumberSmall,
                                    color = if (candidate.isEligible) MaterialTheme.colorScheme.onSurface else ext.danger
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
private fun GeminiBudgetAndCtaCard(
    aiUsage: MonthlyAiUsage,
    isLoading: Boolean,
    onAskGemini: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ext = LocalFoldCreditColors.current
    val budgetColor = when {
        aiUsage.isCapReached -> ext.danger
        aiUsage.usageFraction >= 0.75f -> ext.warning
        else -> ext.aiAccent
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Optional Gemini AI Second Opinion",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${CreditMath.formatUsdPrecise(aiUsage.estimatedSpendUsd)} / ${CreditMath.formatUsdPrecise(aiUsage.monthlyBudgetCapUsd)} est. this month • ${aiUsage.requestCount} call(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = budgetColor
                    )
                }

                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("payoff_budget_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cap")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(aiUsage.usageFraction)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(budgetColor)
                )
            }

            Button(
                onClick = onAskGemini,
                enabled = !isLoading && !aiUsage.isCapReached,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("ask_gemini_donor_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (aiUsage.isCapReached) {
                        "Monthly AI Budget Cap Reached"
                    } else {
                        "Ask Gemini for AI Second Opinion"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun TargetCardChoicePill(
    card: CardSnapshot,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalFoldCreditColors.current
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        card.isOverCap -> ext.danger.copy(alpha = 0.4f)
        else -> ext.subtleBorder
    }
    val containerColor = if (isSelected) {
        ext.safeContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(216.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("target_card_option_${card.entity.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniCardThumbnail(catalog = card.catalog)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.catalog.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Due ${card.nextDueLabel} (${card.daysUntilDue}d)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CreditMath.formatCurrency(card.upcomingStatementBalance),
                    style = TabularNumberSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (card.entity.isNpsl) "NPSL" else CreditMath.formatPercent(card.utilizationPct),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (card.isOverCap) ext.danger else ext.safe
                )
            }
        }
    }
}

@Composable
private fun GeminiLoadingCard(targetCardName: String) {
    val ext = LocalFoldCreditColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gemini_loading_card")
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = ext.aiAccent,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = stringResource(R.string.gemini_loading_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Evaluating cross-card and same-card donor options for $targetCardName…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun GeminiRecommendationCard(
    recommendation: GeminiDonorRecommendation,
    donorSnapshot: CardSnapshot?,
    onRefresh: () -> Unit
) {
    val ext = LocalFoldCreditColors.current
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, ext.aiAccent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gemini_recommendation_card")
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ext.aiContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = ext.aiAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (recommendation.isSameCardRecommendation) {
                                "GEMINI PICK • SAME CARD"
                            } else {
                                stringResource(R.string.gemini_best_pick_badge)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.aiAccent
                        )
                    }
                }

                TextButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("gemini_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.gemini_refresh))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (donorSnapshot != null) {
                    MiniCardThumbnail(catalog = donorSnapshot.catalog)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = recommendation.recommendedDonorName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = recommendation.headline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (recommendation.reasoningBullets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.gemini_why_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    recommendation.reasoningBullets.forEach { bullet ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ext.aiAccent)
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (recommendation.riskNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.warningContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ext.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.gemini_risk_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.warning
                            )
                            Text(
                                text = recommendation.riskNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (recommendation.alternatives.isNotEmpty()) {
                HorizontalDivider(color = ext.subtleBorder)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.gemini_alternatives_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    recommendation.alternatives.forEachIndexed { index, alt ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "#${index + 2} ${alt.cardName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = alt.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun GeminiErrorCard(
    message: String,
    isBillingError: Boolean,
    isBudgetCapReached: Boolean,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ext = LocalFoldCreditColors.current
    val uriHandler = LocalUriHandler.current
    val toneColor = if (isBudgetCapReached) ext.warning else ext.danger
    val toneBg = if (isBudgetCapReached) ext.warningContainer else ext.dangerContainer

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = toneBg.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, toneColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gemini_error_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = toneColor,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = when {
                        isBudgetCapReached -> "Monthly AI budget cap reached"
                        isBillingError -> "AI Studio credits depleted"
                        else -> "Couldn't get Gemini second opinion"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isBudgetCapReached) {
                    Button(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("gemini_open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Adjust Monthly Cap")
                    }
                } else {
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, toneColor.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("gemini_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = toneColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.gemini_retry),
                            color = toneColor
                        )
                    }
                }

                if (isBillingError) {
                    Button(
                        onClick = { uriHandler.openUri("https://ai.studio/projects") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("gemini_manage_billing_button")
                    ) {
                        Text(text = "Manage Billing")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
