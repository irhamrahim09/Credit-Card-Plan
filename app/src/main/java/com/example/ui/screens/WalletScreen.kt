package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CardSnapshot
import com.example.data.CatalogCard
import com.example.data.CreditMath
import com.example.data.PortfolioSummary
import com.example.ui.components.TopRightProfileChip
import com.example.ui.theme.LocalFoldCreditColors
import com.example.ui.theme.TabularNumberLarge
import com.example.ui.theme.TabularNumberMedium
import com.example.ui.theme.TabularNumberSmall

@Composable
fun WalletScreen(
    portfolio: PortfolioSummary,
    userDisplayName: String,
    onEditProfileClick: () -> Unit,
    onAddCardClick: () -> Unit,
    onLoadSampleClick: () -> Unit,
    onCardClick: (CardSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isExpandedTablet = maxWidth >= 840.dp

        if (isExpandedTablet) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1240.dp)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                WalletHeaderRow(
                    portfolio = portfolio,
                    userDisplayName = userDisplayName,
                    onEditProfileClick = onEditProfileClick
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    Column(
                        modifier = Modifier.width(340.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        PortfolioHeroCard(portfolio = portfolio)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (portfolio.cards.isEmpty()) {
                            item(key = "wallet_empty_tablet") {
                                WalletEmptyState(
                                    onAddCardClick = onAddCardClick,
                                    onLoadSampleClick = onLoadSampleClick
                                )
                            }
                        } else {
                            item(key = "cards_section_title_tablet") {
                                WalletCardsSectionHeader(portfolio = portfolio)
                            }
                            val pairedCards = portfolio.cards.chunked(2)
                            items(
                                items = pairedCards,
                                key = { pair -> pair.joinToString("_") { it.entity.id.toString() } }
                            ) { rowPair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    CreditCardTile(
                                        card = rowPair[0],
                                        targetCapPct = portfolio.targetCapPct,
                                        onClick = { onCardClick(rowPair[0]) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (rowPair.size > 1) {
                                        CreditCardTile(
                                            card = rowPair[1],
                                            targetCapPct = portfolio.targetCapPct,
                                            onClick = { onCardClick(rowPair[1]) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item(key = "wallet_header") {
                    WalletHeaderRow(
                        portfolio = portfolio,
                        userDisplayName = userDisplayName,
                        onEditProfileClick = onEditProfileClick
                    )
                }

                item(key = "portfolio_hero") {
                    PortfolioHeroCard(portfolio = portfolio)
                }

                if (portfolio.cards.isEmpty()) {
                    item(key = "wallet_empty") {
                        WalletEmptyState(
                            onAddCardClick = onAddCardClick,
                            onLoadSampleClick = onLoadSampleClick
                        )
                    }
                } else {
                    item(key = "cards_section_title") {
                        WalletCardsSectionHeader(portfolio = portfolio)
                    }

                    items(
                        items = portfolio.cards,
                        key = { it.entity.id }
                    ) { card ->
                        CreditCardTile(
                            card = card,
                            targetCapPct = portfolio.targetCapPct,
                            onClick = { onCardClick(card) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletHeaderRow(
    portfolio: PortfolioSummary,
    userDisplayName: String,
    onEditProfileClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.wallet_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (portfolio.cards.isEmpty()) {
                    "Target cap ${CreditMath.formatPercent(portfolio.targetCapPct)}"
                } else {
                    "${portfolio.cards.size} cards • Target cap ${CreditMath.formatPercent(portfolio.targetCapPct)}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TopRightProfileChip(
            displayName = userDisplayName,
            onClick = onEditProfileClick
        )
    }
}

@Composable
private fun WalletCardsSectionHeader(portfolio: PortfolioSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.wallet_cards_section),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (portfolio.overCapCount > 0) {
            val ext = LocalFoldCreditColors.current
            Text(
                text = "${portfolio.overCapCount} over cap",
                style = MaterialTheme.typography.labelMedium,
                color = ext.danger
            )
        }
    }
}

@Composable
private fun PortfolioHeroCard(portfolio: PortfolioSummary) {
    val ext = LocalFoldCreditColors.current
    val isOverCap = portfolio.portfolioUtilizationPct > portfolio.targetCapPct + 0.05
    val statusColor = if (isOverCap) ext.danger else ext.safe
    val statusContainer = if (isOverCap) ext.dangerContainer else ext.safeContainer
    val animatedProgress by animateFloatAsState(
        targetValue = (portfolio.portfolioUtilizationPct / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "portfolio_util_progress"
    )
    val capFraction = (portfolio.targetCapPct / 100.0).toFloat().coerceIn(0.05f, 0.95f)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.subtleBorder),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("portfolio_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.wallet_portfolio_utilization),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CreditMath.formatPercent(portfolio.portfolioUtilizationPct),
                        style = TabularNumberLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusContainer
                ) {
                    Text(
                        text = if (isOverCap) {
                            stringResource(R.string.wallet_status_over_cap)
                        } else {
                            stringResource(R.string.wallet_status_safe)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(statusColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(capFraction)
                        .height(10.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(10.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f))
                    )
                }
            }

            HorizontalDivider(color = ext.subtleBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HeroMetric(
                    label = stringResource(R.string.wallet_total_balance),
                    value = CreditMath.formatCurrency(portfolio.totalBalance),
                    modifier = Modifier.weight(1f)
                )
                HeroMetric(
                    label = stringResource(R.string.wallet_available_credit),
                    value = CreditMath.formatCurrency(portfolio.totalAvailableCredit),
                    accentColor = ext.safe,
                    modifier = Modifier.weight(1f)
                )
                HeroMetric(
                    label = stringResource(R.string.wallet_total_limit),
                    value = CreditMath.formatCurrency(portfolio.totalRevolvingLimit),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroMetric(
    label: String,
    value: String,
    accentColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = TabularNumberMedium,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MiniCardThumbnail(
    catalog: CatalogCard,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 56.dp, height = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(catalog.primaryColorHex),
                        Color(catalog.secondaryColorHex)
                    )
                )
            )
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 12.dp, height = 9.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFE2C675).copy(alpha = 0.85f))
                .align(Alignment.TopStart)
        )
        Text(
            text = catalog.network.displayName.take(4).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

@Composable
private fun CreditCardTile(
    card: CardSnapshot,
    targetCapPct: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalFoldCreditColors.current
    val statusColor = when {
        card.entity.isNpsl -> ext.aiAccent
        card.isOverCap -> ext.danger
        else -> ext.safe
    }
    val statusBg = when {
        card.entity.isNpsl -> ext.aiContainer
        card.isOverCap -> ext.dangerContainer
        else -> ext.safeContainer
    }
    val statusText = when {
        card.entity.isNpsl -> stringResource(R.string.wallet_status_npsl)
        card.isOverCap -> "${CreditMath.formatPercent(card.utilizationPct)} • Over"
        else -> CreditMath.formatPercent(card.utilizationPct)
    }
    val hasDistinctStatement = card.entity.statementBalance != null &&
        card.entity.statementBalance != card.entity.currentBalance

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (card.isOverCap) ext.danger.copy(alpha = 0.35f) else ext.subtleBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("wallet_card_item_${card.entity.id}")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniCardThumbnail(catalog = card.catalog)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = card.catalog.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${card.catalog.issuer} • ${card.catalog.network.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusBg
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Balance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CreditMath.formatCurrencyExact(card.entity.currentBalance),
                        style = TabularNumberMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (hasDistinctStatement) {
                        Text(
                            text = "Statement due: ${CreditMath.formatCurrencyExact(card.upcomingStatementBalance)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.warning
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (card.entity.isNpsl) "Limit Type" else "Available",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (card.entity.isNpsl) {
                            "No Preset Limit"
                        } else {
                            "${CreditMath.formatCurrency(card.availableBalance)} / ${CreditMath.formatCurrency(card.entity.creditLimit)}"
                        },
                        style = TabularNumberSmall,
                        color = if (card.entity.isNpsl) ext.aiAccent else ext.safe
                    )
                }
            }

            if (!card.entity.isNpsl && card.entity.creditLimit > 0.0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((card.utilizationPct / 100.0).toFloat().coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(statusColor)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DeadlineBadge(
                    icon = Icons.Rounded.EventAvailable,
                    label = "Due ${card.nextDueLabel} (${card.daysUntilDue}d)",
                    isUrgent = card.daysUntilDue <= 4,
                    modifier = Modifier.weight(1f)
                )
                DeadlineBadge(
                    icon = Icons.Rounded.CalendarMonth,
                    label = "Closes ${card.nextCloseLabel} (${card.daysUntilClose}d)",
                    isUrgent = card.daysUntilClose <= 3,
                    modifier = Modifier.weight(1f)
                )
            }

            if (card.isOverCap && card.excessOverCap > 0.0) {
                Text(
                    text = "Pay ${CreditMath.formatCurrencyExact(card.excessOverCap)} to reach ${CreditMath.formatPercent(targetCapPct)} target",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.danger
                )
            }
        }
    }
}

@Composable
private fun DeadlineBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isUrgent: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalFoldCreditColors.current
    val bgColor = if (isUrgent) ext.warningContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val contentColor = if (isUrgent) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WalletEmptyState(
    onAddCardClick: () -> Unit,
    onLoadSampleClick: () -> Unit
) {
    val ext = LocalFoldCreditColors.current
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
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ext.safeContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreditCard,
                    contentDescription = null,
                    tint = ext.safe,
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = stringResource(R.string.wallet_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = stringResource(R.string.wallet_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onAddCardClick,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("wallet_empty_add_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.welcome_add_first_card),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onLoadSampleClick,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ext.subtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("wallet_empty_sample_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = ext.aiAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Load Sample Portfolio (4 Cards)",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
