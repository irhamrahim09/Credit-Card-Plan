package com.example.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DonorEvaluation(
    val card: CardSnapshot,
    val isSameCard: Boolean,
    val isEligible: Boolean,
    val score: Int,
    val floatDays: Int,
    val netExtraDaysPastTargetDue: Int,
    val projectedUtilPct: Double,
    val remainingAvailableAfterCharge: Double,
    val badgeLabel: String,
    val headline: String,
    val reasons: List<String>,
    val cautionNote: String
)

data class DonorPlanSummary(
    val targetCard: CardSnapshot,
    val plannedAmount: Double,
    val bestPick: DonorEvaluation?,
    val rankedCandidates: List<DonorEvaluation>
)

/**
 * Research-backed deterministic donor-card selection engine (100% on-device, $0/month, offline).
 *
 * Evaluates EVERY card in the user's wallet — INCLUDING the target card itself — using:
 *  1. Available Credit & Feasibility (30 pts)
 *  2. Total Interest-Free Float Window from statement close + CARD Act grace period (30 pts)
 *  3. Net Extra Days gained past the target card's upcoming payment due date (15 pts)
 *  4. Post-Charge Utilization vs. real FICO utilization thresholds (15 pts)
 *  5. Remaining Safety Buffer after placing the charge (10 pts)
 *  Plus issuer reporting quirks & same-card cycle-recycling / grace-period safety checks.
 */
object DonorCardScoringEngine {

    fun evaluate(
        targetCard: CardSnapshot,
        allCards: List<CardSnapshot>,
        plannedAmount: Double,
        targetCapPct: Double
    ): DonorPlanSummary {
        val safeAmount = max(0.0, plannedAmount)
        val candidates = allCards.ifEmpty { listOf(targetCard) }

        val evaluations = candidates.map { candidate ->
            scoreCandidate(
                candidate = candidate,
                target = targetCard,
                plannedAmount = safeAmount,
                targetCapPct = targetCapPct
            )
        }.sortedWith(
            compareByDescending<DonorEvaluation> { it.isEligible }
                .thenByDescending { it.score }
                .thenByDescending { it.floatDays }
                .thenBy { it.projectedUtilPct }
        )

        return DonorPlanSummary(
            targetCard = targetCard,
            plannedAmount = safeAmount,
            bestPick = evaluations.firstOrNull(),
            rankedCandidates = evaluations
        )
    }

    private fun scoreCandidate(
        candidate: CardSnapshot,
        target: CardSnapshot,
        plannedAmount: Double,
        targetCapPct: Double
    ): DonorEvaluation {
        val isSameCard = candidate.entity.id == target.entity.id
        val isNpsl = candidate.entity.isNpsl
        val limit = candidate.entity.creditLimit
        val currentBalance = candidate.entity.currentBalance
        val available = candidate.availableBalance

        val isEligible = when {
            plannedAmount <= 0.0 -> true
            isNpsl -> true
            else -> available >= plannedAmount
        }

        // For same-card recycling, once the upcoming statement balance is paid, total peak exposure
        // before settlement is still bounded by available credit, while projected closing balance
        // reflects carrying the new plannedAmount on the next cycle.
        val remainingAfter = if (isNpsl) 0.0 else max(0.0, available - plannedAmount)
        val projectedBalance = if (isSameCard && candidate.isInPostCloseGraceWindow) {
            max(0.0, currentBalance - target.upcomingStatementBalance) + plannedAmount
        } else {
            currentBalance + plannedAmount
        }
        val projectedUtil = if (isNpsl || limit <= 0.0) {
            0.0
        } else {
            (projectedBalance / limit) * 100.0
        }

        // 1. Float window math: days until next statement close + CARD Act grace period (21-28d).
        val daysToClose = candidate.daysUntilClose
        val graceDays = candidate.gracePeriodDays
        val inBlackoutWindow = daysToClose <= 3
        val floatDays = daysToClose + graceDays
        val netExtraDays = floatDays - target.daysUntilDue

        // --- Factor 1: Available Credit & Feasibility (0..30 pts) ---
        val availabilityPts: Double = when {
            !isEligible -> {
                val coverageRatio = if (plannedAmount > 0.0) (available / plannedAmount).coerceIn(0.0, 1.0) else 0.0
                coverageRatio * 10.0
            }
            isNpsl -> 26.0 // Flexible spending limit, though full balance must still be paid at due date
            else -> {
                val ratio = if (plannedAmount > 0.0) available / plannedAmount else 5.0
                when {
                    ratio >= 3.0 -> 30.0
                    ratio >= 2.0 -> 28.0
                    ratio >= 1.5 -> 25.0
                    ratio >= 1.2 -> 21.0
                    else -> 16.0
                }
            }
        }

        // --- Factor 2: Total Float Window (0..30 pts) ---
        val floatPts: Double = when {
            inBlackoutWindow -> 6.0 // Statement cuts in <= 3 days -> short float & immediate reporting
            daysToClose <= 7 -> 14.0
            daysToClose <= 14 -> 21.0
            daysToClose <= 20 -> 26.0
            else -> 30.0 // Optimal Day 1-10 post-close zone (45-55 days float)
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
            isNpsl -> 13.0 // Excluded from standard FICO revolving utilization denominator
            projectedUtil <= 9.0 -> 15.0
            projectedUtil <= targetCapPct -> 13.0
            projectedUtil <= 29.9 -> 9.0
            projectedUtil <= 49.9 -> 5.0
            projectedUtil <= 75.0 -> 2.0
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

        // Same-card nuance modifier:
        //  - Post-close grace window + plenty of headroom -> valid & convenient cycle rollover
        //  - Pre-close window or high credit-cycling throughput (>90% of limit) -> slight penalty
        var modifier = 0.0
        val sameCardCyclingRisk = isSameCard && !isNpsl && limit > 0.0 && (currentBalance + plannedAmount) > limit * 0.90
        if (isSameCard) {
            modifier += if (candidate.isInPostCloseGraceWindow && !inBlackoutWindow) {
                2.0
            } else {
                -6.0
            }
            if (sameCardCyclingRisk) {
                modifier -= 8.0
            }
        }

        // Chase off-cycle $0 reporting bonus if this card is currently at $0
        if (candidate.catalog.issuer.equals("Chase", ignoreCase = true) && currentBalance == 0.0 && !inBlackoutWindow) {
            modifier += 1.0
        }

        val rawScore = (availabilityPts + floatPts + dueReliefPts + utilPts + bufferPts + modifier)
            .roundToInt()
            .coerceIn(0, 100)
        val finalScore = if (isEligible) rawScore else min(rawScore, 39)

        val badge = when {
            !isEligible -> "Insufficient Credit"
            isSameCard && candidate.isInPostCloseGraceWindow -> "Same-Card Cycle Option"
            isSameCard -> "Same Card (Tight Window)"
            isNpsl -> "NPSL Flexible Donor"
            else -> "Cross-Card Donor"
        }

        val headline = when {
            !isEligible -> "Short by ${CreditMath.formatCurrencyExact(plannedAmount - available)} of available credit."
            isSameCard && candidate.isInPostCloseGraceWindow ->
                "Same card works cleanly — you're past statement close with ~$floatDays days of fresh float."
            isSameCard ->
                "Same card can cover this, but closing is in ${daysToClose}d so another card may give longer float."
            else ->
                "Covers ${CreditMath.formatCurrencyExact(plannedAmount)} with ~$floatDays days of float (+${max(0, netExtraDays)}d past target due date)."
        }

        val reasons = buildList {
            if (isEligible) {
                if (isNpsl) {
                    add("No Preset Spending Limit (NPSL) charge card — avoids spiking standard revolving credit utilization.")
                } else {
                    add("Has ${CreditMath.formatCurrencyExact(available)} available credit — covers ${CreditMath.formatCurrencyExact(plannedAmount)} leaving ${CreditMath.formatCurrencyExact(remainingAfter)} buffer (${CreditMath.formatPercent(projectedUtil)} projected utilization).")
                }
            } else {
                add("Only ${CreditMath.formatCurrencyExact(available)} available credit, which is below the ${CreditMath.formatCurrencyExact(plannedAmount)} planned charge.")
            }

            if (inBlackoutWindow) {
                add("Statement closes in ${daysToClose}d (${candidate.nextCloseLabel}) — very close to cutoff, giving ~${floatDays}d total float and immediate bureau reporting.")
            } else {
                add("Next statement closes ${candidate.nextCloseLabel} (${daysToClose}d away) plus ~${graceDays}d grace period ≈ ${floatDays}d total interest-free float.")
            }

            if (isSameCard) {
                if (candidate.isInPostCloseGraceWindow) {
                    add("Same-card timing advantage: prior statement already closed (due ${candidate.nextDueLabel} in ${candidate.daysUntilDue}d), so new charges land on the next statement cycle.")
                } else {
                    add("Same-card caution: next closing date (${candidate.nextCloseLabel}) arrives before the payment due date, limiting fresh float.")
                }
            } else if (netExtraDays > 0) {
                add("Shifts repayment roughly +${netExtraDays} days past ${target.catalog.name}'s ${target.nextDueLabel} due date.")
            }
        }

        val cautionNote = when {
            !isEligible ->
                "Cannot cover the full amount alone—consider splitting across two cards or lowering the planned amount."
            sameCardCyclingRisk ->
                "Credit-cycling caution: placing ${CreditMath.formatCurrencyExact(plannedAmount)} while holding ${CreditMath.formatCurrencyExact(currentBalance)} approaches your credit limit. Wait for your payment to post and pay the prior statement balance in full to keep your 0% grace period."
            isSameCard ->
                "Pay ${target.catalog.name}'s full upcoming statement balance (${CreditMath.formatCurrencyExact(target.upcomingStatementBalance)}) before ${target.nextDueLabel} so your 0% grace period stays intact, and verify your payment method does not code as a cash advance."
            inBlackoutWindow ->
                "Statement closes within 3 days (${candidate.nextCloseLabel}). Waiting until the day after close unlocks ~30 extra days of float."
            !isNpsl && projectedUtil > targetCapPct ->
                "Projected utilization (${CreditMath.formatPercent(projectedUtil)}) exceeds your ${CreditMath.formatPercent(targetCapPct)} target cap—plan a partial paydown before ${candidate.nextCloseLabel} to protect your credit score."
            else ->
                "Avoid direct card-to-card cash advances (which incur immediate APR/fees); use standard purchase routing or 0% intro balance-transfer terms, and pay the full statement balance on time."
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
            badgeLabel = badge,
            headline = headline,
            reasons = reasons,
            cautionNote = cautionNote
        )
    }
}
