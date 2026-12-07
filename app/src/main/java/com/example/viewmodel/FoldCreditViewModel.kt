package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WidgetSummary
import com.example.WidgetSummaryStore
import com.example.ai.GeminiDonorRecommendation
import com.example.ai.GeminiDonorRepository
import com.example.data.CardRepository
import com.example.data.CardSnapshot
import com.example.data.CreditMath
import com.example.data.DonorCardScoringEngine
import com.example.data.DonorPlanSummary
import com.example.data.FoldCreditDatabase
import com.example.data.PortfolioSummary
import com.example.data.SampleCardsProvider
import com.example.data.ThemeMode
import com.example.data.UserCardEntity
import com.example.data.UserPreferences
import com.example.data.UserPreferencesStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.min

private const val TAG = "FoldCreditViewModel"

sealed interface DonorAdviceUiState {
    data object Idle : DonorAdviceUiState
    data class Loading(val targetCardName: String) : DonorAdviceUiState
    data class Success(val recommendation: GeminiDonorRecommendation) : DonorAdviceUiState
    data class Error(
        val message: String,
        val isBillingError: Boolean = false,
        val isBudgetCapReached: Boolean = false
    ) : DonorAdviceUiState
}

data class FoldCreditUiState(
    val portfolio: PortfolioSummary = CreditMath.buildPortfolio(emptyList(), 25.0),
    val preferences: UserPreferences = UserPreferences(),
    val selectedTargetCardId: Long? = null,
    val plannedAmount: Double = 0.0,
    val localDonorPlan: DonorPlanSummary? = null,
    val isLoaded: Boolean = false
)

class FoldCreditViewModel(application: Application) : AndroidViewModel(application) {

    private val database = FoldCreditDatabase.getInstance(application)
    private val cardRepository = CardRepository(database.userCardDao())
    private val preferencesStore = UserPreferencesStore(application)
    private val geminiDonorRepository = GeminiDonorRepository()

    private val selectedTargetIdFlow = MutableStateFlow<Long?>(null)
    private val plannedAmountOverrideFlow = MutableStateFlow<Double?>(null)

    private val _donorAdviceState = MutableStateFlow<DonorAdviceUiState>(DonorAdviceUiState.Idle)
    val donorAdviceState: StateFlow<DonorAdviceUiState> = _donorAdviceState.asStateFlow()

    val uiState: StateFlow<FoldCreditUiState> = combine(
        cardRepository.allCards,
        preferencesStore.preferences,
        selectedTargetIdFlow,
        plannedAmountOverrideFlow
    ) { entities, prefs, explicitTargetId, amountOverride ->
        val portfolio = CreditMath.buildPortfolio(entities, prefs.targetCapPct)
        val effectiveTarget = explicitTargetId?.let { id ->
            portfolio.cards.firstOrNull { it.entity.id == id }
        } ?: portfolio.cards.firstOrNull { it.isOverCap }
            ?: portfolio.cards.firstOrNull { it.upcomingStatementBalance > 0.0 }
            ?: portfolio.cards.firstOrNull()

        val defaultPlanned = effectiveTarget?.let { target ->
            when {
                target.upcomingStatementBalance > 0.0 -> target.upcomingStatementBalance
                target.entity.currentBalance > 0.0 -> target.entity.currentBalance
                else -> 500.0
            }
        } ?: 0.0

        val activePlannedAmount = (amountOverride ?: defaultPlanned).coerceAtLeast(0.0)

        val localPlan = effectiveTarget?.let { target ->
            DonorCardScoringEngine.evaluate(
                targetCard = target,
                allCards = portfolio.cards,
                plannedAmount = activePlannedAmount,
                targetCapPct = prefs.targetCapPct
            )
        }

        syncWidgets(portfolio, prefs.userDisplayName)

        FoldCreditUiState(
            portfolio = portfolio,
            preferences = prefs,
            selectedTargetCardId = effectiveTarget?.entity?.id,
            plannedAmount = activePlannedAmount,
            localDonorPlan = localPlan,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FoldCreditUiState(preferences = preferencesStore.preferences.value)
    )

    fun addCard(
        catalogId: String,
        creditLimit: Double,
        currentBalance: Double,
        statementBalance: Double?,
        dueDay: Int,
        closeDay: Int,
        isNpsl: Boolean
    ) {
        viewModelScope.launch {
            cardRepository.addCard(
                UserCardEntity(
                    catalogId = catalogId,
                    creditLimit = if (isNpsl) 0.0 else creditLimit.coerceAtLeast(0.0),
                    currentBalance = currentBalance.coerceAtLeast(0.0),
                    statementBalance = statementBalance?.coerceAtLeast(0.0),
                    dueDay = dueDay.coerceIn(1, 31),
                    closeDay = closeDay.coerceIn(1, 31),
                    isNpsl = isNpsl
                )
            )
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    fun updateCard(
        existing: UserCardEntity,
        creditLimit: Double,
        currentBalance: Double,
        statementBalance: Double?,
        dueDay: Int,
        closeDay: Int,
        isNpsl: Boolean
    ) {
        viewModelScope.launch {
            cardRepository.updateCard(
                existing.copy(
                    creditLimit = if (isNpsl) 0.0 else creditLimit.coerceAtLeast(0.0),
                    currentBalance = currentBalance.coerceAtLeast(0.0),
                    statementBalance = statementBalance?.coerceAtLeast(0.0),
                    dueDay = dueDay.coerceIn(1, 31),
                    closeDay = closeDay.coerceIn(1, 31),
                    isNpsl = isNpsl
                )
            )
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    fun deleteCard(cardId: Long) {
        viewModelScope.launch {
            cardRepository.deleteCard(cardId)
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    fun clearAllCards() {
        viewModelScope.launch {
            cardRepository.clearAllCards()
            clearLocalCaches()
            plannedAmountOverrideFlow.value = null
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    private fun clearLocalCaches() {
        val app = getApplication<Application>()
        runCatching { app.cacheDir?.listFiles()?.forEach { it.deleteRecursively() } }
        runCatching { app.codeCacheDir?.listFiles()?.forEach { it.deleteRecursively() } }
    }

    /**
     * Non-destructively appends 4 dynamically dated sample cards alongside any existing user cards.
     */
    fun loadSamplePortfolio() {
        viewModelScope.launch {
            val samples = SampleCardsProvider.createSampleCards()
            cardRepository.addCards(samples)
            plannedAmountOverrideFlow.value = null
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    fun selectTargetCard(cardId: Long) {
        if (selectedTargetIdFlow.value != cardId) {
            selectedTargetIdFlow.value = cardId
            plannedAmountOverrideFlow.value = null
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    fun updatePlannedAmount(amount: Double?) {
        plannedAmountOverrideFlow.value = amount?.coerceAtLeast(0.0)
        if (_donorAdviceState.value is DonorAdviceUiState.Success) {
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    fun setTargetCapPct(capPct: Double) {
        preferencesStore.setTargetCapPct(capPct)
        _donorAdviceState.value = DonorAdviceUiState.Idle
    }

    fun setMonthlyBudgetCapUsd(capUsd: Double) {
        preferencesStore.setMonthlyBudgetCapUsd(capUsd)
        if (_donorAdviceState.value is DonorAdviceUiState.Error) {
            _donorAdviceState.value = DonorAdviceUiState.Idle
        }
    }

    fun setShowWelcomeOnLaunch(show: Boolean) {
        preferencesStore.setShowWelcomeOnLaunch(show)
    }

    fun setThemeMode(mode: ThemeMode) {
        preferencesStore.setThemeMode(mode)
    }

    fun setUserDisplayName(name: String) {
        preferencesStore.setUserDisplayName(name)
    }

    fun askGeminiForDonor(targetCard: CardSnapshot, plannedAmount: Double) {
        val freshUsage = preferencesStore.getFreshAiUsage()
        if (freshUsage.isCapReached) {
            _donorAdviceState.value = DonorAdviceUiState.Error(
                message = "In-app monthly Gemini budget cap (${CreditMath.formatUsdPrecise(freshUsage.monthlyBudgetCapUsd)}) reached for ${freshUsage.monthKey}. Your instant local Donor Score above remains free to use, or adjust the monthly cap in Settings.",
                isBudgetCapReached = true
            )
            return
        }

        val currentState = uiState.value
        val allCandidates = currentState.portfolio.cards.ifEmpty { listOf(targetCard) }
        val localPlan = currentState.localDonorPlan

        viewModelScope.launch {
            _donorAdviceState.value = DonorAdviceUiState.Loading(
                targetCardName = targetCard.catalog.displayTitle
            )
            try {
                val result = geminiDonorRepository.recommendDonor(
                    targetCard = targetCard,
                    allCandidates = allCandidates,
                    plannedAmount = plannedAmount,
                    targetCapPct = currentState.preferences.targetCapPct,
                    localPlan = localPlan
                )
                preferencesStore.recordAiUsage(
                    promptTokens = result.tokenUsage.promptTokens,
                    outputAndThoughtTokens = result.tokenUsage.outputAndThoughtTokens,
                    totalTokens = result.tokenUsage.totalTokens
                )
                _donorAdviceState.value = DonorAdviceUiState.Success(result.recommendation)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini donor evaluation timed out after fallback attempt", e)
                _donorAdviceState.value = DonorAdviceUiState.Error(
                    message = "Gemini took too long to respond. Your instant local recommendation above is still ready, or tap Try Again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini donor evaluation failed", e)
                val rawMessage = e.localizedMessage.orEmpty()
                val lower = rawMessage.lowercase()
                val isBilling = "prepayment" in lower ||
                    "credits are depleted" in lower ||
                    "billing" in lower
                val userMessage = if (isBilling) {
                    "Your AI Studio project's prepayment credits are depleted. Your instant local Donor Score above still works offline at $0/month — top up credits or set a $5 budget at AI Studio to re-enable Gemini second opinions."
                } else {
                    rawMessage.ifBlank { "Unable to reach Gemini right now. Please try again." }
                }
                _donorAdviceState.value = DonorAdviceUiState.Error(
                    message = userMessage,
                    isBillingError = isBilling
                )
            }
        }
    }

    private fun syncWidgets(portfolio: PortfolioSummary, userDisplayName: String) {
        val appContext = getApplication<Application>()
        val isEmpty = portfolio.cards.isEmpty()
        val nextCard = portfolio.nextDeadlineCard
        val cutoffText = when {
            isEmpty -> "No cards added"
            nextCard != null -> {
                val nearestDays = min(nextCard.daysUntilDue, nextCard.daysUntilClose)
                val dateLabel = if (nextCard.daysUntilDue <= nextCard.daysUntilClose) {
                    "Due ${nextCard.nextDueLabel}"
                } else {
                    "Close ${nextCard.nextCloseLabel}"
                }
                "$dateLabel (${nearestDays}d)"
            }
            else -> "All clear"
        }
        val headline = when {
            isEmpty -> "Add cards to track utilization"
            portfolio.overCapCount > 0 -> {
                val lead = portfolio.cards.first { it.isOverCap }
                "Pay down ${lead.catalog.name} (${CreditMath.formatCurrency(lead.excessOverCap)})"
            }
            else -> "All ${portfolio.cards.size} cards under ${CreditMath.formatPercent(portfolio.targetCapPct)} cap"
        }
        val subText = if (isEmpty) {
            "65+ U.S. cards • Donor advisor"
        } else {
            "${CreditMath.formatCurrency(portfolio.totalAvailableCredit)} available credit"
        }

        WidgetSummaryStore.saveAndRefresh(
            context = appContext,
            summary = WidgetSummary(
                utilPct = portfolio.portfolioUtilizationPct.toFloat(),
                capPct = portfolio.targetCapPct.toFloat(),
                payoffNeeded = CreditMath.formatCurrency(portfolio.totalExcessOverCap),
                cutoffText = cutoffText,
                headlineText = headline,
                subText = subText,
                profileName = userDisplayName.ifBlank { "FoldCredit" },
                isOverCap = portfolio.overCapCount > 0 || portfolio.portfolioUtilizationPct > portfolio.targetCapPct,
                isLocked = false
            )
        )
    }
}
