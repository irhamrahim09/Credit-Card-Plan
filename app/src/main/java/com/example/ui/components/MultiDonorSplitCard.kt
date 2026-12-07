package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CreditMath
import com.example.data.DonorAllocationLeg
import com.example.data.DonorPlanSummary
import com.example.ui.screens.MiniCardThumbnail
import com.example.ui.theme.LocalFoldCreditColors
import com.example.ui.theme.TabularNumberMedium
import com.example.ui.theme.TabularNumberSmall

@Composable
fun MultiDonorSplitCard(
    plan: DonorPlanSummary,
    targetCapPct: Double,
    modifier: Modifier = Modifier
) {
    val ext = LocalFoldCreditColors.current
    val split = plan.splitPlan
    val hasAllocations = split.allocations.isNotEmpty()
    val isPartial = !split.isFullyCovered && split.requestedPrincipal > 0.0

    val accentColor = when {
        !hasAllocations && split.requestedPrincipal > 0.0 -> ext.danger
        isPartial -> ext.warning
        split.isMultiDonorSplit -> ext.aiAccent
        else -> ext.safe
    }
    val accentBg = when {
        !hasAllocations && split.requestedPrincipal > 0.0 -> ext.dangerContainer
        isPartial -> ext.warningContainer
        split.isMultiDonorSplit -> ext.aiContainer
        else -> ext.safeContainer
    }
    val badgeTitle = when {
        split.requestedPrincipal <= 0.0 -> "ENTER AMOUNT TO PLAN"
        !hasAllocations -> "NO ELIGIBLE DONOR UNDER CAP"
        split.isMultiDonorSplit && isPartial -> "PARTIAL MULTI-DONOR SPLIT (${split.allocations.size} CARDS)"
        split.isMultiDonorSplit -> "MULTI-DONOR SPLIT (${split.allocations.size} CARDS)"
        isPartial -> "PARTIAL COVERAGE (CAPPED)"
        split.allocations.first().isSameCard -> "SAME-CARD DONOR PLAN"
        else -> "SINGLE-DONOR PLAN"
    }

    val allocatedIds = split.allocations.map { it.card.entity.id }.toSet()
    val nonAllocatedCandidates = plan.rankedCandidates.filter { it.card.entity.id !in allocatedIds }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("multi_donor_split_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header badges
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
                            text = badgeTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "+3.5% fee",
                        style = TabularNumberSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Charge-By Deadline Banner (2 working days before payment deadline)
            val timingBg = if (split.isChargeWindowUrgent) ext.warningContainer else ext.safeContainer.copy(alpha = 0.7f)
            val timingColor = if (split.isChargeWindowUrgent) ext.warning else ext.safe
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = timingBg,
                border = BorderStroke(1.dp, timingColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("charge_by_schedule_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (split.isChargeWindowUrgent) Icons.Rounded.WarningAmber else Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = timingColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Charge by ${split.chargeByDateLabel}",
                            style = MaterialTheme.typography.titleSmall,
                            color = timingColor
                        )
                        Text(
                            text = if (split.isChargeWindowUrgent) {
                                "Urgent: ${split.targetCard.nextDueLabel} payment deadline is within 2 working days (${split.targetCard.daysUntilDue}d left)."
                            } else {
                                "2 working days before ${split.targetCard.catalog.name}'s ${split.targetCard.nextDueLabel} deadline (${split.daysUntilChargeBy}d from today)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Summary Totals (Principal + 3.5% Fee = Total Donor Charge)
            if (split.requestedPrincipal > 0.0) {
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
                                text = "Principal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CreditMath.formatCurrencyExact(split.totalPrincipalCovered),
                                style = TabularNumberMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isPartial) {
                                Text(
                                    text = "of ${CreditMath.formatCurrencyExact(split.requestedPrincipal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.warning
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "3.5% Fee",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+${CreditMath.formatCurrencyExact(split.totalProcessingFee)}",
                                style = TabularNumberMedium,
                                color = ext.warning
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Total Charge",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CreditMath.formatCurrencyExact(split.totalChargedAcrossDonors),
                                style = TabularNumberMedium,
                                color = accentColor
                            )
                        }
                    }
                }
            }

            // Per-Donor Allocation Legs
            if (hasAllocations) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (split.isMultiDonorSplit) {
                            "Recommended Multi-Donor Charges (Strict ${CreditMath.formatPercent(targetCapPct)} Cap)"
                        } else {
                            "Recommended Donor Charge (Strict ${CreditMath.formatPercent(targetCapPct)} Cap)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    split.allocations.forEachIndexed { index, leg ->
                        DonorAllocationLegCard(
                            legIndex = index + 1,
                            leg = leg,
                            targetCapPct = targetCapPct
                        )
                    }
                }
            }

            // Strict Cap Uncovered Remainder Alert
            if (isPartial) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.dangerContainer.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("uncovered_remainder_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = ext.danger,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Uncovered Remainder: ${CreditMath.formatCurrencyExact(split.uncoveredPrincipal)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.danger
                            )
                            Text(
                                text = if (hasAllocations) {
                                    "All eligible donor cards reached your strict ${CreditMath.formatPercent(targetCapPct)} utilization cap (including the 3.5% processing fee). Cover the remaining ${CreditMath.formatCurrencyExact(split.uncoveredPrincipal)} from cash/checking or add another card."
                                } else {
                                    "None of your cards currently have usable headroom under your strict ${CreditMath.formatPercent(targetCapPct)} utilization cap (same-card participation also requires being under 25–30%)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Practical Grace-Period & Fee Reminder
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.warningContainer.copy(alpha = 0.55f),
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
                        text = "The 3.5% processing fee is already counted inside each donor's utilization cap. Execute charges by ${split.chargeByDateLabel} so funds clear before ${split.targetCard.nextDueLabel}, and avoid cash-advance transactions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Non-Allocated / Evaluated Wallet Cards Comparison
            if (nonAllocatedCandidates.isNotEmpty()) {
                HorizontalDivider(color = ext.subtleBorder)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Other Wallet Cards Evaluated",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    nonAllocatedCandidates.forEach { candidate ->
                        val skipReason = split.skippedReasons[candidate.card.entity.id]
                            ?: if (candidate.isEligible) {
                                "~${candidate.floatDays}d float • ${CreditMath.formatCurrency(candidate.usableCapHeadroom)} under cap"
                            } else {
                                "At ${CreditMath.formatPercent(candidate.card.utilizationPct)} (over cap)"
                            }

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
                                        text = "${candidate.card.catalog.displayTitle}${if (candidate.isSameCard) " (Target Card)" else ""}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = skipReason,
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
private fun DonorAllocationLegCard(
    legIndex: Int,
    leg: DonorAllocationLeg,
    targetCapPct: Double
) {
    val ext = LocalFoldCreditColors.current
    val legAccent = if (leg.isSameCard) ext.aiAccent else ext.safe
    val legBg = if (leg.isSameCard) ext.aiContainer else ext.safeContainer

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, legAccent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("donor_allocation_leg_${leg.card.entity.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiniCardThumbnail(catalog = leg.card.catalog)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = legBg
                        ) {
                            Text(
                                text = if (leg.isSameCard) "DONOR #$legIndex • SAME CARD" else "DONOR #$legIndex",
                                style = MaterialTheme.typography.labelSmall,
                                color = legAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = leg.card.catalog.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CreditMath.formatCurrencyExact(leg.totalChargeAmount),
                        style = TabularNumberMedium,
                        color = legAccent
                    )
                    Text(
                        text = "Charge amount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Breakdown line: Principal + 3.5% Fee + Charge-By Date
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Covers ${CreditMath.formatCurrencyExact(leg.principalCovered)} principal + ${CreditMath.formatCurrencyExact(leg.processingFee)} fee (3.5%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (leg.card.entity.isNpsl) {
                            "NPSL flexible limit • Charge by ${leg.chargeByLabel} • ~${leg.floatDays}d float"
                        } else {
                            "Using ${CreditMath.formatCurrencyExact(leg.totalChargeAmount)} of ${CreditMath.formatCurrencyExact(leg.availableBeforeCharge)} avail • Util ${CreditMath.formatPercent(leg.currentUtilPct)} → ${CreditMath.formatPercent(leg.projectedUtilPct)} (cap ${CreditMath.formatPercent(targetCapPct)})"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Visual utilization progress under cap for revolving donors
            if (!leg.card.entity.isNpsl && leg.card.entity.creditLimit > 0.0) {
                val capFraction = (targetCapPct / 100.0).toFloat().coerceIn(0.05f, 0.95f)
                val projectedFraction = (leg.projectedUtilPct / 100.0).toFloat().coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(projectedFraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(legAccent)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(capFraction)
                                .height(6.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 2.dp, height = 6.dp)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Charge on/before ${leg.chargeByLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "~${leg.floatDays}d float • Closes ${leg.card.nextCloseLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
