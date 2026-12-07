package com.example.ai

import android.util.Log
import com.example.data.CardSnapshot
import com.example.data.CreditMath
import com.example.data.DonorCardScoringEngine
import com.example.data.DonorPlanSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

private const val TAG = "GeminiDonorRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "prepayment",
    "credits are depleted",
)

data class AiTokenUsage(
    val promptTokens: Int = 0,
    val outputAndThoughtTokens: Int = 0,
    val totalTokens: Int = 0
)

data class DonorAlternative(
    val cardId: Long,
    val cardName: String,
    val reason: String
)

data class GeminiSplitLeg(
    val cardId: Long,
    val cardName: String,
    val principalAmount: Double,
    val totalChargeWithFee: Double,
    val chargeByNote: String
)

data class GeminiDonorRecommendation(
    val targetCardId: Long,
    val targetCardName: String,
    val recommendedDonorId: Long,
    val recommendedDonorName: String,
    val isSameCardRecommendation: Boolean,
    val suggestedCoverageAmount: Double,
    val projectedDonorUtilPct: Double,
    val chargeByDateNote: String,
    val headline: String,
    val reasoningBullets: List<String>,
    val riskNote: String,
    val splitAllocations: List<GeminiSplitLeg>,
    val alternatives: List<DonorAlternative>
)

data class GeminiDonorResult(
    val recommendation: GeminiDonorRecommendation,
    val tokenUsage: AiTokenUsage
)

class GeminiDonorRepository {

    private val responseSchema: Schema = Schema.obj(
        properties = mapOf(
            "recommendedDonorId" to Schema.integer(
                description = "The exact numeric cardId of the primary (#1) donor credit card from the candidate list."
            ),
            "recommendedDonorName" to Schema.string(
                description = "Full display name of the primary donor card."
            ),
            "suggestedCoverageAmount" to Schema.double(
                description = "Recommended total dollar charge (INCLUDING the fixed 3.5% processing fee) on the primary donor card."
            ),
            "projectedDonorUtilPct" to Schema.double(
                description = "Estimated primary donor card utilization percentage after placing the fee-inclusive charge (0.0 if NPSL)."
            ),
            "chargeByDateNote" to Schema.string(
                description = "Exact date to execute the donor charge(s), which MUST be 2 working days before the target card payment deadline."
            ),
            "headline" to Schema.string(
                description = "One concise, plain-English verdict sentence summarizing single-donor or multi-donor split execution (max 24 words)."
            ),
            "reasoningBullets" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 crisp, plain-English bullets explaining the donor split, fixed 3.5% processing fee impact, 2-working-day charge timing, strict cap compliance, and float days."
            ),
            "riskNote" to Schema.string(
                description = "One short practical safety reminder (uncovered remainder if strict caps limit coverage, grace-period protection, or avoiding cash-advance fees)."
            ),
            "splitAllocations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "cardId" to Schema.integer(description = "Exact numeric cardId of donor card in split"),
                        "cardName" to Schema.string(description = "Display name of donor card"),
                        "principalAmount" to Schema.double(description = "Target principal dollars covered by this donor"),
                        "totalChargeWithFee" to Schema.double(description = "Exact charge placed on this donor including fixed 3.5% fee"),
                        "chargeByNote" to Schema.string(description = "When to charge this donor (2 working days before target due date)")
                    )
                ),
                description = "Ordered list of 1 or more donor card legs forming the split payoff plan strictly under each card's utilization cap."
            ),
            "alternatives" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "cardId" to Schema.integer(description = "Numeric cardId of runner-up or skipped card"),
                        "cardName" to Schema.string(description = "Display name of runner-up or skipped card"),
                        "reason" to Schema.string(description = "Brief 1-sentence reason why this card ranked below or was capped/skipped")
                    )
                ),
                description = "Up to 2 runner-up or excluded candidate cards."
            )
        ),
        optionalProperties = listOf("splitAllocations", "alternatives", "chargeByDateNote")
    )

    private val systemPrompt = content {
        text(
            """
            You are FoldCredit's credit card billing-cycle and multi-donor payoff advisor.
            Follow these exact user rules:
            1. FIXED 3.5% PROCESSING FEE: Every donor card charge adds a fixed 3.5% processing fee on top of the principal it covers (totalCharge = principal * 1.035). The fee MUST fit inside each donor card's utilization cap.
            2. CHARGE TIMING: All donor charges should be executed 2 working days (Mon-Fri) before the target card's payment deadline so funds clear on time.
            3. MULTI-DONOR SPLITTING UNDER STRICT CAPS: You may split the target payment across 2 or more donor cards so every donor stays strictly under the user's target utilization cap. Do NOT push any donor over its cap; if total under-cap headroom across eligible cards is short, stop at the caps and call out the uncovered remainder.
            4. SAME-CARD ELIGIBILITY: The target card itself may participate as a donor ONLY if it has available credit AND has not crossed the 25-30% cap ceiling (specifically below min(targetCapPct, 30%)).
            5. Prioritize cards with the longest interest-free float (recently past statement close, avoiding <=3 day closing blackouts) and cleanest reporting quirks.
            Never invent card IDs—ONLY choose cardId values present in the candidate list.
            Keep advice calm, specific, concise, and free of jargon.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@GeminiDonorRepository.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; LOW provides fast, reliable reasoning.
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun recommendDonor(
        targetCard: CardSnapshot,
        allCandidates: List<CardSnapshot>,
        plannedAmount: Double,
        targetCapPct: Double,
        localPlan: DonorPlanSummary?
    ): GeminiDonorResult {
        val candidates = allCandidates.ifEmpty { listOf(targetCard) }
        val prompt = buildPrompt(targetCard, candidates, plannedAmount, targetCapPct, localPlan)

        val (jsonText, tokenUsage) = runWithFallback { model ->
            val buffer = StringBuilder()
            var promptTokens = 0
            var outputTokens = 0
            var totalTokens = 0
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
                val meta = chunk.usageMetadata
                if (meta != null) {
                    promptTokens = meta.promptTokenCount ?: promptTokens
                    val candidateTok = meta.candidatesTokenCount ?: 0
                    val thoughtTok = meta.thoughtsTokenCount ?: 0
                    outputTokens = candidateTok + thoughtTok
                    totalTokens = meta.totalTokenCount ?: totalTokens
                }
            }
            val text = buffer.toString()
            val estimatedPrompt = if (promptTokens > 0) promptTokens else (prompt.length / 4).coerceAtLeast(100)
            val estimatedOutput = if (outputTokens > 0) outputTokens else (text.length / 4).coerceAtLeast(80)
            val estimatedTotal = if (totalTokens > 0) totalTokens else (estimatedPrompt + estimatedOutput)
            text to AiTokenUsage(
                promptTokens = estimatedPrompt,
                outputAndThoughtTokens = estimatedOutput,
                totalTokens = estimatedTotal
            )
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty recommendation. Please try again.")
        }

        val recommendation = parseRecommendation(
            jsonString = jsonText,
            targetCard = targetCard,
            candidates = candidates,
            plannedAmount = plannedAmount
        )
        return GeminiDonorResult(recommendation = recommendation, tokenUsage = tokenUsage)
    }

    private fun buildPrompt(
        target: CardSnapshot,
        candidates: List<CardSnapshot>,
        plannedAmount: Double,
        targetCapPct: Double,
        localPlan: DonorPlanSummary?
    ): String {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val grossNeeded = ((plannedAmount * (1.0 + DonorCardScoringEngine.PROCESSING_FEE_RATE)) * 100.0).roundToLong() / 100.0
        val sb = StringBuilder()
        sb.appendLine("Today's Date: $today")
        sb.appendLine("Strict Target Utilization Cap: ${CreditMath.formatPercent(targetCapPct)} (NEVER exceed cap on any donor; show uncovered gap if short)")
        sb.appendLine("Fixed Processing Fee: 3.5% added on top of every donor charge")
        sb.appendLine("Target Principal to Cover: ${CreditMath.formatCurrencyExact(plannedAmount)}")
        sb.appendLine("Full Gross Charge Needed (with 3.5% fee): ${CreditMath.formatCurrencyExact(grossNeeded)}")
        sb.appendLine("Required Charge-By Date (2 working days before payment deadline): ${target.chargeByDateLabel} (Due ${target.nextDueLabel})")
        sb.appendLine()
        sb.appendLine("=== TARGET CARD WITH UPCOMING STATEMENT BALANCE ===")
        sb.appendLine("- cardId: ${target.entity.id}")
        sb.appendLine("- Name: ${target.catalog.displayTitle} (${target.catalog.network.displayName})")
        sb.appendLine("- Upcoming Statement Balance Due: ${CreditMath.formatCurrencyExact(target.upcomingStatementBalance)}")
        sb.appendLine("- Total Current Balance: ${CreditMath.formatCurrencyExact(target.entity.currentBalance)}")
        sb.appendLine("- Credit Limit: ${if (target.entity.isNpsl) "NPSL" else CreditMath.formatCurrencyExact(target.entity.creditLimit)}")
        sb.appendLine("- Current Utilization: ${if (target.entity.isNpsl) "NPSL" else CreditMath.formatPercent(target.utilizationPct)}")
        sb.appendLine("- Available Balance: ${if (target.entity.isNpsl) "NPSL" else CreditMath.formatCurrencyExact(target.availableBalance)}")
        sb.appendLine("- Next Payment Due: ${target.nextDueLabel} (${target.daysUntilDue} days away, day ${target.entity.dueDay})")
        sb.appendLine("- Charge-By Cutoff (2 working days prior): ${target.chargeByDateLabel} (urgent=${target.isChargeWindowUrgent})")
        sb.appendLine("- Next Statement Close: ${target.nextCloseLabel} (${target.daysUntilClose} days away, day ${target.entity.closeDay})")
        sb.appendLine("- In Post-Close Grace Window: ${target.isInPostCloseGraceWindow}")
        sb.appendLine()
        sb.appendLine("=== ALL CANDIDATE DONOR CARDS ===")
        candidates.forEach { c ->
            val isSame = c.entity.id == target.entity.id
            val localEval = localPlan?.rankedCandidates?.firstOrNull { it.card.entity.id == c.entity.id }
            sb.appendLine("* cardId: ${c.entity.id}${if (isSame) " [SAME CARD AS TARGET]" else ""}")
            sb.appendLine("  Name: ${c.catalog.displayTitle} (${c.catalog.network.displayName})")
            sb.appendLine("  Current Balance: ${CreditMath.formatCurrencyExact(c.entity.currentBalance)}")
            sb.appendLine("  Credit Limit: ${if (c.entity.isNpsl) "NPSL" else CreditMath.formatCurrencyExact(c.entity.creditLimit)}")
            sb.appendLine("  Available Balance: ${if (c.entity.isNpsl) "NPSL (Flexible)" else CreditMath.formatCurrencyExact(c.availableBalance)}")
            sb.appendLine("  Headroom Strictly Under Cap: ${if (c.entity.isNpsl) "NPSL" else CreditMath.formatCurrencyExact(c.headroomUnderCap)}")
            sb.appendLine("  Current Utilization: ${if (c.entity.isNpsl) "NPSL" else CreditMath.formatPercent(c.utilizationPct)}")
            sb.appendLine("  Next Payment Due: ${c.nextDueLabel} (${c.daysUntilDue} days away)")
            sb.appendLine("  Next Statement Close: ${c.nextCloseLabel} (${c.daysUntilClose} days away)")
            sb.appendLine("  Estimated Float Window: ~${c.daysUntilClose + c.gracePeriodDays} days")
            if (localEval != null) {
                sb.appendLine("  Local Score: ${localEval.score}/100 (EligibleUnderCap=${localEval.isEligible}, UsableCapHeadroom=${CreditMath.formatCurrencyExact(localEval.usableCapHeadroom)})")
            }
            sb.appendLine("  Reporting Note: ${c.catalog.reportingQuirk}")
        }
        val split = localPlan?.splitPlan
        if (split != null) {
            sb.appendLine()
            sb.appendLine("=== DETERMINISTIC MULTI-DONOR SPLIT BASELINE ===")
            sb.appendLine("- Total Principal Covered: ${CreditMath.formatCurrencyExact(split.totalPrincipalCovered)} / ${CreditMath.formatCurrencyExact(split.requestedPrincipal)}")
            sb.appendLine("- Total 3.5% Fee: ${CreditMath.formatCurrencyExact(split.totalProcessingFee)} -> Total Donor Charges: ${CreditMath.formatCurrencyExact(split.totalChargedAcrossDonors)}")
            sb.appendLine("- Uncovered Remainder: ${CreditMath.formatCurrencyExact(split.uncoveredPrincipal)}")
            split.allocations.forEachIndexed { idx, leg ->
                sb.appendLine("  Leg ${idx + 1}: cardId=${leg.card.entity.id} (${leg.card.catalog.displayTitle}) -> Charge ${CreditMath.formatCurrencyExact(leg.totalChargeAmount)} (covers ${CreditMath.formatCurrencyExact(leg.principalCovered)} + ${CreditMath.formatCurrencyExact(leg.processingFee)} fee) by ${leg.chargeByLabel}")
            }
        }
        sb.appendLine()
        sb.appendLine("Validate or refine the single-donor or multi-donor split plan (strictly under cap, including 3.5% fee and 2-working-day charge-by date) and return structured JSON.")
        return sb.toString()
    }

    private fun parseRecommendation(
        jsonString: String,
        targetCard: CardSnapshot,
        candidates: List<CardSnapshot>,
        plannedAmount: Double
    ): GeminiDonorRecommendation {
        val json = JSONObject(jsonString)
        val rawDonorId = json.optLong("recommendedDonorId", -1L)
        val matchedDonor = candidates.firstOrNull { it.entity.id == rawDonorId } ?: candidates.first()

        val donorName = json.optString("recommendedDonorName")
            .takeIf { it.isNotBlank() }
            ?: matchedDonor.catalog.displayTitle

        val defaultGross = ((plannedAmount * (1.0 + DonorCardScoringEngine.PROCESSING_FEE_RATE)) * 100.0).roundToLong() / 100.0
        val suggestedAmount = json.optDouble("suggestedCoverageAmount", defaultGross)
            .let { if (it.isFinite() && it >= 0.0) it else defaultGross }

        val computedProjectedUtil = if (matchedDonor.entity.isNpsl || matchedDonor.entity.creditLimit <= 0.0) {
            0.0
        } else {
            ((matchedDonor.entity.currentBalance + suggestedAmount) / matchedDonor.entity.creditLimit) * 100.0
        }
        val projectedUtil = json.optDouble("projectedDonorUtilPct", computedProjectedUtil)
            .let { if (it.isFinite() && it >= 0.0) it else computedProjectedUtil }

        val chargeByNote = json.optString("chargeByDateNote").trim().ifBlank {
            "Charge by ${targetCard.chargeByDateLabel} (2 working days before ${targetCard.nextDueLabel})"
        }

        val headline = json.optString("headline").takeIf { it.isNotBlank() }
            ?: "Charge ${CreditMath.formatCurrencyExact(suggestedAmount)} on $donorName by ${targetCard.chargeByDateLabel}."

        val bulletsJson = json.optJSONArray("reasoningBullets")
        val bullets = buildList {
            if (bulletsJson != null) {
                for (i in 0 until bulletsJson.length()) {
                    val item = bulletsJson.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        val riskNote = json.optString("riskNote").trim()

        val splitJson = json.optJSONArray("splitAllocations")
        val splitAllocations = buildList {
            if (splitJson != null) {
                for (i in 0 until splitJson.length()) {
                    val obj = splitJson.optJSONObject(i) ?: continue
                    val legId = obj.optLong("cardId", -1L)
                    val matched = candidates.firstOrNull { it.entity.id == legId }
                    val legName = obj.optString("cardName").takeIf { it.isNotBlank() }
                        ?: matched?.catalog?.displayTitle
                        ?: continue
                    val principal = obj.optDouble("principalAmount", 0.0).let { if (it.isFinite() && it >= 0.0) it else 0.0 }
                    val totalWithFee = obj.optDouble("totalChargeWithFee", principal * (1.0 + DonorCardScoringEngine.PROCESSING_FEE_RATE))
                        .let { if (it.isFinite() && it >= 0.0) it else principal * (1.0 + DonorCardScoringEngine.PROCESSING_FEE_RATE) }
                    val legChargeBy = obj.optString("chargeByNote").trim().ifBlank { targetCard.chargeByDateLabel }
                    if (totalWithFee > 0.0) {
                        add(
                            GeminiSplitLeg(
                                cardId = matched?.entity?.id ?: legId,
                                cardName = legName,
                                principalAmount = principal,
                                totalChargeWithFee = totalWithFee,
                                chargeByNote = legChargeBy
                            )
                        )
                    }
                }
            }
        }

        val altJson = json.optJSONArray("alternatives")
        val alternatives = buildList {
            if (altJson != null) {
                for (i in 0 until altJson.length()) {
                    val obj = altJson.optJSONObject(i) ?: continue
                    val altId = obj.optLong("cardId", -1L)
                    if (altId == matchedDonor.entity.id) continue
                    val altCard = candidates.firstOrNull { it.entity.id == altId }
                    val altName = obj.optString("cardName").takeIf { it.isNotBlank() }
                        ?: altCard?.catalog?.displayTitle
                        ?: continue
                    val altReason = obj.optString("reason").trim()
                    if (altReason.isNotEmpty()) {
                        add(DonorAlternative(cardId = altCard?.entity?.id ?: altId, cardName = altName, reason = altReason))
                    }
                }
            }
        }

        return GeminiDonorRecommendation(
            targetCardId = targetCard.entity.id,
            targetCardName = targetCard.catalog.displayTitle,
            recommendedDonorId = matchedDonor.entity.id,
            recommendedDonorName = donorName,
            isSameCardRecommendation = matchedDonor.entity.id == targetCard.entity.id,
            suggestedCoverageAmount = suggestedAmount,
            projectedDonorUtilPct = projectedUtil,
            chargeByDateNote = chargeByNote,
            headline = headline,
            reasoningBullets = bullets,
            riskNote = riskNote,
            splitAllocations = splitAllocations,
            alternatives = alternatives
        )
    }
}
