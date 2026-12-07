package com.example.data

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class DonorEvaluation(
    val card: CardSnapshot,
    val isSameCard: Boolean,
    val isEligible: Boolean,
    val score: Int,
    val floatDays: Int,
    val netExtraDaysPastTargetDue: Int,
    val projectedUtilPct: Double,
    val remainingAvailableAfterCharge: Double,
    val usableCapHeadroom: Double,
    val badgeLabel: String,
    val headline: String,
    val reasons: List<String>,
    val cautionNote: String
)

data class DonorAllocationLeg(
    val card: CardSnapshot,
    val isSameCard: Boolean,
    val score: Int,
    val principalCovered: Double,
    val processingFee: Double,
    val totalChargeAmount: Double,
    val availableBeforeCharge: Double,
    val usableCapHeadroom: Double,
    val currentUtilPct: Double,
    val projectedUtilPct: Double,
    val floatDays: Int,
    val chargeByLabel: String,
    val reasonSummary: String
)

data class MultiDonorSplitPlan(
    val targetCard: CardSnapshot,
    val requestedPrincipal: Double,
    val processingFeeRate: Double,
    val allocations: List<DonorAllocationLeg>,
    val totalPrincipalCovered: Double,
    val totalProcessingFee: Double,
    val totalChargedAcrossDonors: Double,
    val uncoveredPrincipal: Double,
    val chargeByDateLabel: String,
    val daysUntilChargeBy: Int,
    val isChargeWindowUrgent: Boolean,
    val skippedReasons: Map<Long, String>
) {
    val isFullyCovered: Boolean
        get() = requestedPrincipal <= 0.0 || uncoveredPrincipal <= 0.01

    val isMultiDonorSplit: Boolean
        get() = allocations.size > 1
}

data class DonorPlanSummary(
    val targetCard: CardSnapshot,
    val plannedAmount: Double,
    val bestPick: DonorEvaluation?,
    val rankedCandidates: List<DonorEvaluation>,
    val splitPlan: MultiDonorSplitPlan
)

/**
 * Research-backed deterministic donor-card & multi-donor split engine (100% on-device, $0/month, offline).
 *
 * Key rules enforced:
 *  1. Fixed 3.5% processing fee added on top of every donor card charge (counted INSIDE utilization caps).
 *  2. Charge-by date set to 2 working days (Mon–Fri) before the target card's payment deadline.
 *  3. Multi-donor split allocation strictly stays under each donor's utilization cap (`targetCapPct`),
 *     stopping cleanly at the cap and reporting any uncovered remainder.
 *  4. Same-card participation allowed ONLY if the target card has available credit AND has not crossed
 *     the 25–30% utilization ceiling (`min(targetCapPct, 30%)`).
 */
object DonorCardScoringEngine {

    const val PROCESSING_FEE_RATE: Double = 0.035
    const val SAME_CARD_MAX_CAP_PCT: Double = 30.0

    fun evaluate(
        targetCard: CardSnapshot,
        allCards: List<CardSnapshot>,
        plannedAmount: Double,
        targetCapPct: Double
    ): DonorPlanSummary {
        val safePrincipal = roundCents(max(0.0, plannedAmount))
        val grossWithFee = roundCents(safePrincipal * (1.0 + PROCESSING_FEE_RATE))
        val candidates = allCards.ifEmpty { listOf(targetCard) }

        val evaluations = candidates.map { candidate ->
            scoreCandidate(
                candidate = candidate,
                target = targetCard,
                plannedPrincipal = safePrincipal,
                grossAmountWithFee = grossWithFee,
                targetCapPct = targetCapPct
            )
        }.sortedWith(
            compareByDescending<DonorEvaluation> { it.isEligible }
                .thenByDescending { it.score }
                .thenByDescending { it.floatDays }
                .thenBy { it.projectedUtilPct }
        )

        val splitPlan = buildMultiDonorSplitPlan(
            targetCard = targetCard,
            evaluations = evaluations,
            requestedPrincipal = safePrincipal,
            targetCapPct = targetCapPct
        )

        return DonorPlanSummary(
            targetCard = targetCard,
            plannedAmount = safePrincipal,
            bestPick = evaluations.firstOrNull(),
            rankedCandidates = evaluations,
            splitPlan = splitPlan
        )
    }

    private fun buildMultiDonorSplitPlan(
        targetCard: CardSnapshot,
        evaluations: List<DonorEvaluation>,
        requestedPrincipal: Double,
        targetCapPct: Double
    ): MultiDonorSplitPlan {
        val skippedReasons = mutableMapOf<Long, String>()

        if (requestedPrincipal <= 0.0) {
            evaluations.forEach { eval ->
                skippedReasons[eval.card.entity.id] = "Enter an amount above $0 to calculate donor charges"
            }
            return MultiDonorSplitPlan(
                targetCard = targetCard,
                requestedPrincipal = 0.0,
                processingFeeRate = PROCESSING_FEE_RATE,
                allocations = emptyList(),
                totalPrincipalCovered = 0.0,
                totalProcessingFee = 0.0,
                totalChargedAcrossDonors = 0.0,
                uncoveredPrincipal = 0.0,
                chargeByDateLabel = targetCard.chargeByDateLabel,
                daysUntilChargeBy = targetCard.daysUntilChargeBy,
                isChargeWindowUrgent = targetCard.isChargeWindowUrgent,
                skippedReasons = skippedReasons
            )
        }

        val sameCardCapPct = min(targetCapPct, SAME_CARD_MAX_CAP_PCT)

        data class EligibleSplitCandidate(
            val eval: DonorEvaluation,
            val maxGrossUnderCap: Double,
            val isUnlimitedNpsl: Boolean
        )

        val eligibleCandidates = mutableListOf<EligibleSplitCandidate>()

        for (eval in evaluations) {
            val card = eval.card
            val id = card.entity.id
            val isNpsl = card.entity.isNpsl
            val isSame = eval.isSameCard

            if (isSame) {
                if (isNpsl) {
                    // NPSL same-card has no revolving cap, only use if past close grace window & fallback
                    if (card.isInPostCloseGraceWindow) {
                        eligibleCandidates.add(
                            EligibleSplitCandidate(
                                eval = eval,
                                maxGrossUnderCap = Double.POSITIVE_INFINITY,
                                isUnlimitedNpsl = true
                            )
                        )
                    } else {
                        skippedReasons[id] = "Target NPSL card closes before due date — excluded from same-card split"
                    }
                } else {
                    if (card.entity.creditLimit <= 0.0) {
                        skippedReasons[id] = "Target card has no credit limit configured"
                    } else if (card.utilizationPct >= sameCardCapPct - 0.01) {
                        skippedReasons[id] = "Target card is at ${CreditMath.formatPercent(card.utilizationPct)} (at/over ${CreditMath.formatPercent(sameCardCapPct)} cap) — excluded"
                    } else {
                        val capDollars = card.entity.creditLimit * (sameCardCapPct / 100.0)
                        val capHeadroom = max(0.0, capDollars - card.entity.currentBalance)
                        val usableGross = floorCents(min(card.availableBalance, capHeadroom))
                        if (usableGross < 1.0) {
                            skippedReasons[id] = "Target card has less than $1 headroom under ${CreditMath.formatPercent(sameCardCapPct)} cap"
                        } else {
                            eligibleCandidates.add(
                                EligibleSplitCandidate(
                                    eval = eval,
                                    maxGrossUnderCap = usableGross,
                                    isUnlimitedNpsl = false
                                )
                            )
                        }
                    }
                }
            } else {
                if (isNpsl) {
                    eligibleCandidates.add(
                        EligibleSplitCandidate(
                            eval = eval,
                            maxGrossUnderCap = Double.POSITIVE_INFINITY,
                            isUnlimitedNpsl = true
                        )
                    )
                } else {
                    if (card.entity.creditLimit <= 0.0) {
                        skippedReasons[id] = "No credit limit configured"
                    } else if (card.utilizationPct >= targetCapPct - 0.01) {
                        skippedReasons[id] = "Already at ${CreditMath.formatPercent(card.utilizationPct)} (at/over ${CreditMath.formatPercent(targetCapPct)} cap)"
                    } else {
                        val capDollars = card.entity.creditLimit * (targetCapPct / 100.0)
                        val capHeadroom = max(0.0, capDollars - card.entity.currentBalance)
                        val usableGross = floorCents(min(card.availableBalance, capHeadroom))
                        if (usableGross < 1.0) {
                            skippedReasons[id] = "Less than $1 headroom left under ${CreditMath.formatPercent(targetCapPct)} cap"
                        } else {
                            eligibleCandidates.add(
                                EligibleSplitCandidate(
                                    eval = eval,
                                    maxGrossUnderCap = usableGross,
                                    isUnlimitedNpsl = false
                                )
                            )
                        }
                    }
                }
            }
        }

        // Rank eligible split donors:
        //  - Cross-card donors or post-close same-card ahead of pre-close same-card
        //  - Highest deterministic Donor Score first (float + due-date relief + utilization safety)
        //  - Prefer cross-card over same-card on close ties
        val orderedDonors = eligibleCandidates.sortedWith(
            compareBy<EligibleSplitCandidate> { it.eval.isSameCard && !it.eval.card.isInPostCloseGraceWindow }
                .thenBy { it.eval.isSameCard && it.isUnlimitedNpsl }
                .thenByDescending { it.eval.score }
                .thenByDescending { it.eval.floatDays }
                .thenBy { it.eval.isSameCard }
                .thenByDescending { if (it.isUnlimitedNpsl) 0.0 else it.maxGrossUnderCap }
        )

        var remainingPrincipal = requestedPrincipal
        val allocations = mutableListOf<DonorAllocationLeg>()

        for (donor in orderedDonors) {
            val card = donor.eval.card
            if (remainingPrincipal <= 0.01) {
                skippedReasons[card.entity.id] = "Not needed — full amount already covered under cap"
                continue
            }

            val principalForLeg: Double
            val feeForLeg: Double
            val totalChargeForLeg: Double

            if (donor.isUnlimitedNpsl) {
                principalForLeg = roundCents(remainingPrincipal)
                feeForLeg = roundCents(principalForLeg * PROCESSING_FEE_RATE)
                totalChargeForLeg = roundCents(principalForLeg + feeForLeg)
            } else {
                val neededFee = roundCents(remainingPrincipal * PROCESSING_FEE_RATE)
                val neededGross = roundCents(remainingPrincipal + neededFee)

                if (neededGross <= donor.maxGrossUnderCap + 0.001) {
                    principalForLeg = roundCents(remainingPrincipal)
                    feeForLeg = neededFee
                    totalChargeForLeg = neededGross
                } else {
                    // Allocate up to donor's strict under-cap headroom, keeping principal + 3.5% fee <= maxGrossUnderCap
                    var maxPrincipal = floorCents(donor.maxGrossUnderCap / (1.0 + PROCESSING_FEE_RATE))
                    var computedFee = roundCents(maxPrincipal * PROCESSING_FEE_RATE)
                    while (maxPrincipal > 0.0 && roundCents(maxPrincipal + computedFee) > donor.maxGrossUnderCap) {
                        maxPrincipal = roundCents(maxPrincipal - 0.01)
                        computedFee = roundCents(maxPrincipal * PROCESSING_FEE_RATE)
                    }
                    if (maxPrincipal < 0.50) {
                        skippedReasons[card.entity.id] = "Remaining cap headroom too small after 3.5% fee"
                        continue
                    }
                    principalForLeg = maxPrincipal
                    feeForLeg = computedFee
                    totalChargeForLeg = roundCents(principalForLeg + feeForLeg)
                }
            }

            val projectedUtil = if (card.entity.isNpsl || card.entity.creditLimit <= 0.0) {
                0.0
            } else {
                ((card.entity.currentBalance + totalChargeForLeg) / card.entity.creditLimit) * 100.0
            }

            val reasonSummary = when {
                card.entity.isNpsl ->
                    "NPSL flexible charge card • ~${donor.eval.floatDays}d float • Closes ${card.nextCloseLabel}"
                donor.eval.isSameCard ->
                    "Same-card under ${CreditMath.formatPercent(sameCardCapPct)} cap • ~${donor.eval.floatDays}d float • Closes ${card.nextCloseLabel}"
                else ->
                    "~${donor.eval.floatDays}d float • Closes ${card.nextCloseLabel} • Stays under ${CreditMath.formatPercent(targetCapPct)} cap"
            }

            allocations.add(
                DonorAllocationLeg(
                    card = card,
                    isSameCard = donor.eval.isSameCard,
                    score = donor.eval.score,
                    principalCovered = principalForLeg,
                    processingFee = feeForLeg,
                    totalChargeAmount = totalChargeForLeg,
                    availableBeforeCharge = card.availableBalance,
                    usableCapHeadroom = if (donor.isUnlimitedNpsl) totalChargeForLeg else donor.maxGrossUnderCap,
                    currentUtilPct = card.utilizationPct,
                    projectedUtilPct = projectedUtil,
                    floatDays = donor.eval.floatDays,
                    chargeByLabel = targetCard.chargeByDateLabel,
                    reasonSummary = reasonSummary
                )
            )

            remainingPrincipal = roundCents(max(0.0, remainingPrincipal - principalForLeg))
        }

        val totalPrincipalCovered = roundCents(allocations.sumOf { it.principalCovered })
        val totalProcessingFee = roundCents(allocations.sumOf { it.processingFee })
        val totalCharged = roundCents(allocations.sumOf { it.totalChargeAmount })
        val uncovered = roundCents(max(0.0, requestedPrincipal - totalPrincipalCovered))

        return MultiDonorSplitPlan(
            targetCard = targetCard,
            requestedPrincipal = requestedPrincipal,
            processingFeeRate = PROCESSING_FEE_RATE,
            allocations = allocations,
            totalPrincipalCovered = totalPrincipalCovered,
            totalProcessingFee = totalProcessingFee,
            totalChargedAcrossDonors = totalCharged,
            uncoveredPrincipal = uncovered,
            chargeByDateLabel = targetCard.chargeByDateLabel,
            daysUntilChargeBy = targetCard.daysUntilChargeBy,
            isChargeWindowUrgent = targetCard.isChargeWindowUrgent,
            skippedReasons = skippedReasons
        )
    }

    private fun scoreCandidate(
        candidate: CardSnapshot,
        target: CardSnapshot,
        plannedPrincipal: Double,
        grossAmountWithFee: Double,
        targetCapPct: Double
    ): DonorEvaluation {
        val isSameCard = candidate.entity.id == target.entity.id
        val isNpsl = candidate.entity.isNpsl
        val limit = candidate.entity.creditLimit
        val currentBalance = candidate.entity.currentBalance
        val available = candidate.availableBalance
        val effectiveCapPct = if (isSameCard) min(targetCapPct, SAME_CARD_MAX_CAP_PCT) else targetCapPct
        val capLimitDollars = if (isNpsl || limit <= 0.0) 0.0 else limit * (effectiveCapPct / 100.0)
        val usableHeadroom = if (isNpsl) grossAmountWithFee else max(0.0, min(available, capLimitDollars - currentBalance))

        val isEligible = when {
            plannedPrincipal <= 0.0 -> true
            isNpsl -> !isSameCard || candidate.isInPostCloseGraceWindow
            isSameCard -> candidate.utilizationPct < effectiveCapPct - 0.01 && usableHeadroom >= 1.0
            else -> candidate.utilizationPct < effectiveCapPct - 0.01 && usableHeadroom >= 1.0
        }

        val coversFullUnderCap = when {
            plannedPrincipal <= 0.0 -> true
            isNpsl -> isEligible
            else -> isEligible && usableHeadroom >= grossAmountWithFee - 0.01
        }

        val simulatedGross = if (isNpsl) grossAmountWithFee else min(grossAmountWithFee, usableHeadroom)
        val remainingAfter = if (isNpsl) 0.0 else max(0.0, available - simulatedGross)
        val projectedBalance = currentBalance + simulatedGross
        val projectedUtil = if (isNpsl || limit <= 0.0) {
            0.0
        } else {
            (projectedBalance / limit) * 100.0
        }

        val daysToClose = candidate.daysUntilClose
        val graceDays = candidate.gracePeriodDays
        val inBlackoutWindow = daysToClose <= 3
        val floatDays = daysToClose + graceDays
        val netExtraDays = floatDays - target.daysUntilDue

        // --- Factor 1: Cap Headroom & Available Credit Feasibility (0..30 pts) ---
        val availabilityPts: Double = when {
            !isEligible -> {
                val coverageRatio = if (grossAmountWithFee > 0.0) (available / grossAmountWithFee).coerceIn(0.0, 1.0) else 0.0
                coverageRatio * 8.0
            }
            isNpsl -> 25.0
            coversFullUnderCap -> {
                val ratio = if (grossAmountWithFee > 0.0) usableHeadroom / grossAmountWithFee else 3.0
                when {
                    ratio >= 2.5 -> 30.0
                    ratio >= 1.5 -> 27.0
                    ratio >= 1.1 -> 24.0
                    else -> 21.0
                }
            }
            else -> {
                // Can contribute as a split leg under cap
                val shareRatio = if (grossAmountWithFee > 0.0) (usableHeadroom / grossAmountWithFee).coerceIn(0.0, 1.0) else 0.0
                12.0 + (shareRatio * 10.0)
            }
        }

        // --- Factor 2: Total Float Window (0..30 pts) ---
        val floatPts: Double = when {
            inBlackoutWindow -> 6.0
            daysToClose <= 7 -> 14.0
            daysToClose <= 14 -> 21.0
            daysToClose <= 20 -> 26.0
            else -> 30.0
        }

        // --- Factor 3: Net Extra Days Past Target Due Date (0..15 pts) ---
        val dueReliefPts: Double = when {
            netExtraDays >= 35 -> 15.0
            netExtraDays >= 25 -> 13.0
            netExtraDays >= 15 -> 10.0
            netExtraDays >= 5 -> 7.0
            else -> 3.0
        }

        // --- Factor 4: Post-Charge Utilization & FICO Cliffs (0..15 pts) ---
        val utilPts: Double = when {
            isNpsl -> 13.0
            projectedUtil <= 9.0 -> 15.0
            projectedUtil <= effectiveCapPct -> 13.0
            projectedUtil <= 29.9 -> 8.0
            projectedUtil <= 49.9 -> 4.0
            else -> 0.0
        }

        // --- Factor 5: Remaining Credit Cushion Buffer (0..10 pts) ---
        val bufferPts: Double = when {
            !isEligible -> 0.0
            isNpsl -> 8.0
            limit <= 0.0 -> 0.0
            else -> {
                val bufferPct = (remainingAfter / limit) * 100.0
                when {
                    bufferPct >= 60.0 -> 10.0
                    bufferPct >= 40.0 -> 8.0
                    bufferPct >= 25.0 -> 6.0
                    bufferPct >= 10.0 -> 3.0
                    else -> 1.0
                }
            }
        }

        var modifier = 0.0
        if (isSameCard) {
            modifier += if (candidate.isInPostCloseGraceWindow && !inBlackoutWindow) {
                1.0
            } else {
                -7.0
            }
        }

        if (candidate.catalog.issuer.equals("Chase", ignoreCase = true) && currentBalance == 0.0 && !inBlackoutWindow) {
            modifier += 1.0
        }

        val rawScore = (availabilityPts + floatPts + dueReliefPts + utilPts + bufferPts + modifier)
            .roundToInt()
            .coerceIn(0, 100)
        val finalScore = if (isEligible) rawScore else min(rawScore, 39)

        val badge = when {
            !isEligible -> "Over Cap / Ineligible"
            isSameCard && candidate.isInPostCloseGraceWindow -> "Same-Card Option"
            isSameCard -> "Same Card (Tight)"
            isNpsl -> "NPSL Flexible Donor"
            !coversFullUnderCap -> "Split Donor Eligible"
            else -> "Full Donor Eligible"
        }

        val headline = when {
            !isEligible -> "Currently at ${CreditMath.formatPercent(candidate.utilizationPct)} — cannot accept charges under ${CreditMath.formatPercent(effectiveCapPct)} cap."
            coversFullUnderCap -> "Can cover the full ${CreditMath.formatCurrencyExact(grossAmountWithFee)} (incl. 3.5% fee) with ~$floatDays days of float."
            else -> "Can contribute up to ${CreditMath.formatCurrencyExact(usableHeadroom)} under ${CreditMath.formatPercent(effectiveCapPct)} cap as a split donor."
        }

        val reasons = buildList {
            if (isEligible) {
                if (isNpsl) {
                    add("No Preset Spending Limit (NPSL) card — avoids standard revolving utilization spikes.")
                } else {
                    add("Has ${CreditMath.formatCurrencyExact(usableHeadroom)} safe headroom under ${CreditMath.formatPercent(effectiveCapPct)} cap (${CreditMath.formatCurrencyExact(available)} total available).")
                }
            } else {
                add("At ${CreditMath.formatPercent(candidate.utilizationPct)} utilization (cap is ${CreditMath.formatPercent(effectiveCapPct)}) with ${CreditMath.formatCurrencyExact(available)} available.")
            }

            if (inBlackoutWindow) {
                add("Statement closes in ${daysToClose}d (${candidate.nextCloseLabel}) — close to cutoff (~${floatDays}d float).")
            } else {
                add("Closes ${candidate.nextCloseLabel} (${daysToClose}d away) + ~${graceDays}d grace ≈ ${floatDays}d interest-free float.")
            }

            add("Charge on or before ${target.chargeByDateLabel} (2 working days before ${target.nextDueLabel} payment deadline).")
        }

        val cautionNote = when {
            !isEligible ->
                "Excluded from split allocation because adding a charge would exceed your ${CreditMath.formatPercent(effectiveCapPct)} cap."
            inBlackoutWindow ->
                "Statement closes within 3 days (${candidate.nextCloseLabel}). Charging right after close unlocks ~30 extra days of float."
            isSameCard ->
                "Pay ${target.catalog.name}'s full statement balance (${CreditMath.formatCurrencyExact(target.upcomingStatementBalance)}) before ${target.nextDueLabel} to preserve your 0% grace period."
            else ->
                "Includes the fixed 3.5% processing fee inside your ${CreditMath.formatPercent(effectiveCapPct)} cap. Avoid direct card-to-card cash advances."
        }

        return DonorEvaluation(
            card = candidate,
            isSameCard = isSameCard,
            isEligible = isEligible,
            score = finalScore,
            floatDays = floatDays,
            netExtraDaysPastTargetDue = netExtraDays,
            projectedUtilPct = projectedUtil,
            remainingAvailableAfterCharge = remainingAfter,
            usableCapHeadroom = usableHeadroom,
            badgeLabel = badge,
            headline = headline,
            reasons = reasons,
            cautionNote = cautionNote
        )
    }

    private fun roundCents(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    private fun floorCents(value: Double): Double =
        floor(value * 100.0 + 1e-9) / 100.0
}
