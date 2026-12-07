package com.example.ai

import android.util.Log
import com.example.data.CardSnapshot
import com.example.data.CreditMath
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

data class GeminiDonorRecommendation(
    val targetCardId: Long,
    val targetCardName: String,
    val recommendedDonorId: Long,
    val recommendedDonorName: String,
    val isSameCardRecommendation: Boolean,
    val suggestedCoverageAmount: Double,
    val projectedDonorUtilPct: Double,
    val headline: String,
    val reasoningBullets: List<String>,
    val riskNote: String,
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
                description = "The exact numeric cardId of the #1 recommended donor credit card from the candidate list (MAY be the same cardId as the target card if same-card cycle timing is optimal)."
            ),
            "recommendedDonorName" to Schema.string(
                description = "Full display name of the #1 recommended donor card."
            ),
            "suggestedCoverageAmount" to Schema.double(
                description = "Recommended dollar amount to charge or cover safely on the selected donor card."
            ),
            "projectedDonorUtilPct" to Schema.double(
                description = "Estimated donor card utilization percentage after covering the suggested amount (0.0 if NPSL)."
            ),
            "headline" to Schema.string(
                description = "One concise, plain-English verdict sentence (max 20 words)."
            ),
            "reasoningBullets" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 crisp, plain-English bullet points comparing available credit, due date vs. statement close float days, same-card vs. cross-card trade-offs, and utilization impact."
            ),
            "riskNote" to Schema.string(
                description = "One short practical safety reminder (e.g., paying the prior statement balance in full to keep the 0% grace period, avoiding cash-advance fees, or watching closing blackout dates)."
            ),
            "alternatives" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "cardId" to Schema.integer(description = "Numeric cardId of runner-up donor card"),
                        "cardName" to Schema.string(description = "Display name of runner-up donor card"),
                        "reason" to Schema.string(description = "Brief 1-sentence reason why this card ranked below #1")
                    )
                ),
                description = "Up to 2 runner-up candidate donor cards ranked after the #1 pick."
            )
        ),
        optionalProperties = listOf("alternatives")
    )

    private val systemPrompt = content {
        text(
            """
            You are FoldCredit's credit card billing-cycle and donor-card advisor.
            Your goal is to identify the SINGLE BEST credit card to charge/use to help cover the user's planned payoff/statement balance.
            CRITICAL: The donor card CAN BE THE SAME CARD as the target card if its available credit and billing-cycle timing (e.g., already past statement closing date so new charges land on the next cycle with 35-55 days of float) make it safer or better than other cards!
            Evaluate every candidate card rigorously using:
            1. Available credit feasibility: Must have sufficient available credit for the planned amount (or be an Amex NPSL card).
            2. Float window & due-date clearance: Prefer cards freshly past their statement closing date (giving 40-55 days of interest-free float: daysUntilClose + grace period) and avoid cards whose statement closes within 3 days.
            3. Same-card cycle safety: If recommending the same card, confirm the prior statement already closed (post-close grace window) and warn about paying the upcoming statement balance in full to preserve the 0% grace period and avoid credit-cycling over-limit risk.
            4. Post-charge utilization & issuer reporting quirks (Chase off-cycle $0 update, Apple Card / U.S. Bank end-of-month, Amex NPSL).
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
        val sb = StringBuilder()
        sb.appendLine("Today's Date: $today")
        sb.appendLine("User Target Utilization Cap: ${CreditMath.formatPercent(targetCapPct)}")
        sb.appendLine("Planned Amount to Cover/Charge: ${CreditMath.formatCurrencyExact(plannedAmount)}")
        sb.appendLine()
        sb.appendLine("=== TARGET CARD WITH UPCOMING STATEMENT BALANCE ===")
        sb.appendLine("- cardId: ${target.entity.id}")
        sb.appendLine("- Name: ${target.catalog.issuer} ${target.catalog.name} (${target.catalog.network.displayName})")
        sb.appendLine("- Upcoming Statement Balance Due: ${CreditMath.formatCurrencyExact(target.upcomingStatementBalance)}")
        sb.appendLine("- Total Current Balance: ${CreditMath.formatCurrencyExact(target.entity.currentBalance)}")
        sb.appendLine("- Credit Limit: ${if (target.entity.isNpsl) "NPSL" else CreditMath.formatCurrencyExact(target.entity.creditLimit)}")
        sb.appendLine("- Available Balance: ${if (target.entity.isNpsl) "NPSL" else CreditMath.formatCurrencyExact(target.availableBalance)}")
        sb.appendLine("- Next Payment Due: ${target.nextDueLabel} (${target.daysUntilDue} days away, day ${target.entity.dueDay})")
        sb.appendLine("- Next Statement Close: ${target.nextCloseLabel} (${target.daysUntilClose} days away, day ${target.entity.closeDay})")
        sb.appendLine("- In Post-Close Grace Window (new charges hit NEXT cycle): ${target.isInPostCloseGraceWindow}")
        sb.appendLine()
        sb.appendLine("=== ALL CANDIDATE DONOR CARDS (INCLUDING SAME CARD) ===")
        candidates.forEach { c ->
            val isSame = c.entity.id == target.entity.id
            val localEval = localPlan?.rankedCandidates?.firstOrNull { it.card.entity.id == c.entity.id }
            sb.appendLine("* cardId: ${c.entity.id}${if (isSame) " [SAME CARD AS TARGET]" else ""}")
            sb.appendLine("  Name: ${c.catalog.issuer} ${c.catalog.name} (${c.catalog.network.displayName})")
            sb.appendLine("  Current Balance: ${CreditMath.formatCurrencyExact(c.entity.currentBalance)}")
            sb.appendLine("  Credit Limit: ${if (c.entity.isNpsl) "NPSL" else CreditMath.formatCurrencyExact(c.entity.creditLimit)}")
            sb.appendLine("  Available Balance: ${if (c.entity.isNpsl) "NPSL (Flexible)" else CreditMath.formatCurrencyExact(c.availableBalance)}")
            sb.appendLine("  Current Utilization: ${if (c.entity.isNpsl) "NPSL" else CreditMath.formatPercent(c.utilizationPct)}")
            sb.appendLine("  Next Payment Due: ${c.nextDueLabel} (${c.daysUntilDue} days away)")
            sb.appendLine("  Next Statement Close: ${c.nextCloseLabel} (${c.daysUntilClose} days away)")
            sb.appendLine("  Estimated Float Window (close + grace): ~${c.daysUntilClose + c.gracePeriodDays} days")
            if (localEval != null) {
                sb.appendLine("  Local Deterministic Score: ${localEval.score}/100 (Eligible=${localEval.isEligible}, ProjectedUtil=${CreditMath.formatPercent(localEval.projectedUtilPct)})")
            }
            sb.appendLine("  Reporting Note: ${c.catalog.reportingQuirk}")
        }
        sb.appendLine()
        sb.appendLine("Select the single best donor cardId (which MAY be the same card if it beats alternatives) and return the structured JSON recommendation.")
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
            ?: "${matchedDonor.catalog.issuer} ${matchedDonor.catalog.name}"

        val suggestedAmount = json.optDouble("suggestedCoverageAmount", plannedAmount)
            .let { if (it.isFinite() && it >= 0.0) it else plannedAmount }

        val computedProjectedUtil = if (matchedDonor.entity.isNpsl || matchedDonor.entity.creditLimit <= 0.0) {
            0.0
        } else {
            ((matchedDonor.entity.currentBalance + suggestedAmount) / matchedDonor.entity.creditLimit) * 100.0
        }
        val projectedUtil = json.optDouble("projectedDonorUtilPct", computedProjectedUtil)
            .let { if (it.isFinite() && it >= 0.0) it else computedProjectedUtil }

        val headline = json.optString("headline").takeIf { it.isNotBlank() }
            ?: "Use $donorName to cover ${CreditMath.formatCurrencyExact(suggestedAmount)}."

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

        val altJson = json.optJSONArray("alternatives")
        val alternatives = buildList {
            if (altJson != null) {
                for (i in 0 until altJson.length()) {
                    val obj = altJson.optJSONObject(i) ?: continue
                    val altId = obj.optLong("cardId", -1L)
                    if (altId == matchedDonor.entity.id) continue
                    val altCard = candidates.firstOrNull { it.entity.id == altId }
                    val altName = obj.optString("cardName").takeIf { it.isNotBlank() }
                        ?: altCard?.let { "${it.catalog.issuer} ${it.catalog.name}" }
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
            targetCardName = "${targetCard.catalog.issuer} ${targetCard.catalog.name}",
            recommendedDonorId = matchedDonor.entity.id,
            recommendedDonorName = donorName,
            isSameCardRecommendation = matchedDonor.entity.id == targetCard.entity.id,
            suggestedCoverageAmount = suggestedAmount,
            projectedDonorUtilPct = projectedUtil,
            headline = headline,
            reasoningBullets = bullets,
            riskNote = riskNote,
            alternatives = alternatives
        )
    }
}
