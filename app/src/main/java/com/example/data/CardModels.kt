package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

@Entity(tableName = "user_cards")
data class UserCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val catalogId: String,
    val creditLimit: Double,
    val currentBalance: Double,
    val dueDay: Int,
    val closeDay: Int,
    val isNpsl: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val statementBalance: Double? = null
)

data class CardSnapshot(
    val entity: UserCardEntity,
    val catalog: CatalogCard,
    val availableBalance: Double,
    val upcomingStatementBalance: Double,
    val utilizationPct: Double,
    val targetLimitAmount: Double,
    val excessOverCap: Double,
    val headroomUnderCap: Double,
    val isOverCap: Boolean,
    val daysUntilDue: Int,
    val daysUntilClose: Int,
    val gracePeriodDays: Int,
    val isInPostCloseGraceWindow: Boolean,
    val nextDueLabel: String,
    val nextCloseLabel: String,
    val chargeByDateLabel: String,
    val daysUntilChargeBy: Int,
    val isChargeWindowUrgent: Boolean
)

data class PortfolioSummary(
    val cards: List<CardSnapshot>,
    val totalBalance: Double,
    val totalRevolvingBalance: Double,
    val totalRevolvingLimit: Double,
    val totalAvailableCredit: Double,
    val portfolioUtilizationPct: Double,
    val totalExcessOverCap: Double,
    val overCapCount: Int,
    val targetCapPct: Double,
    val nextDeadlineCard: CardSnapshot?
)

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class MonthlyAiUsage(
    val monthKey: String,
    val monthlyBudgetCapUsd: Double = 5.0,
    val estimatedSpendUsd: Double = 0.0,
    val requestCount: Int = 0,
    val totalTokens: Long = 0L
) {
    val remainingBudgetUsd: Double
        get() = (monthlyBudgetCapUsd - estimatedSpendUsd).coerceAtLeast(0.0)

    val usageFraction: Float
        get() = if (monthlyBudgetCapUsd <= 0.0) 1f else (estimatedSpendUsd / monthlyBudgetCapUsd).toFloat().coerceIn(0f, 1f)

    val isCapReached: Boolean
        get() = estimatedSpendUsd >= monthlyBudgetCapUsd
}

data class UserPreferences(
    val targetCapPct: Double = 25.0,
    val showWelcomeOnLaunch: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val aiUsage: MonthlyAiUsage = MonthlyAiUsage(monthKey = CreditMath.currentMonthKey()),
    val userDisplayName: String = ""
)

object CreditMath {
    private val dateFormatter = SimpleDateFormat("MMM d", Locale.US)
    private val weekdayDateFormatter = SimpleDateFormat("EEE, MMM d", Locale.US)
    private val monthKeyFormatter = SimpleDateFormat("yyyy-MM", Locale.US)

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String =
        synchronized(monthKeyFormatter) { monthKeyFormatter.format(nowMillis) }

    fun suggestCloseDay(dueDay: Int): Int {
        val clampedDue = dueDay.coerceIn(1, 31)
        val raw = clampedDue + 4
        return if (raw > 28) ((raw - 28).coerceIn(1, 28)) else raw
    }

    /**
     * Derives realistic U.S. CARD Act grace period (21-28 days) between statement close and due date.
     */
    fun estimateGracePeriodDays(closeDay: Int, dueDay: Int): Int {
        val rawGap = (dueDay - closeDay + 30) % 30
        return when {
            rawGap in 21..28 -> rawGap
            rawGap in 18..20 -> 21
            else -> 25
        }
    }

    fun buildSnapshot(
        entity: UserCardEntity,
        targetCapPct: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): CardSnapshot {
        val catalog = CardCatalog.findById(entity.catalogId)
        val safeLimit = max(0.0, entity.creditLimit)
        val safeBalance = max(0.0, entity.currentBalance)
        val statementBal = max(0.0, entity.statementBalance ?: safeBalance)
        val available = if (entity.isNpsl) 0.0 else max(0.0, safeLimit - safeBalance)
        val utilPct = if (entity.isNpsl || safeLimit <= 0.0) 0.0 else (safeBalance / safeLimit) * 100.0
        val capAmount = if (entity.isNpsl) 0.0 else safeLimit * (targetCapPct / 100.0)
        val excess = if (entity.isNpsl) 0.0 else max(0.0, safeBalance - capAmount)
        val headroom = if (entity.isNpsl) 0.0 else max(0.0, capAmount - safeBalance)
        val isOverCap = !entity.isNpsl && safeLimit > 0.0 && utilPct > targetCapPct + 0.05

        val (daysDue, dueCalendar, dueLabel) = nextOccurrenceInfo(entity.dueDay, nowMillis)
        val (daysClose, _, closeLabel) = nextOccurrenceInfo(entity.closeDay, nowMillis)
        val (daysChargeBy, chargeByLabel, isChargeUrgent) = computeChargeByWindow(
            dueCalendar = dueCalendar,
            nowMillis = nowMillis,
            workingDaysBefore = 2
        )
        val graceDays = estimateGracePeriodDays(entity.closeDay, entity.dueDay)
        // If due date arrives before the next closing date, the prior statement has already closed
        // and we are currently inside the fresh billing cycle's post-close grace window.
        val isPostCloseGraceWindow = daysDue < daysClose

        return CardSnapshot(
            entity = entity,
            catalog = catalog,
            availableBalance = available,
            upcomingStatementBalance = statementBal,
            utilizationPct = utilPct,
            targetLimitAmount = capAmount,
            excessOverCap = excess,
            headroomUnderCap = headroom,
            isOverCap = isOverCap,
            daysUntilDue = daysDue,
            daysUntilClose = daysClose,
            gracePeriodDays = graceDays,
            isInPostCloseGraceWindow = isPostCloseGraceWindow,
            nextDueLabel = dueLabel,
            nextCloseLabel = closeLabel,
            chargeByDateLabel = chargeByLabel,
            daysUntilChargeBy = daysChargeBy,
            isChargeWindowUrgent = isChargeUrgent
        )
    }

    fun buildPortfolio(entities: List<UserCardEntity>, targetCapPct: Double): PortfolioSummary {
        val now = System.currentTimeMillis()
        val snapshots = entities
            .map { buildSnapshot(it, targetCapPct, now) }
            .sortedWith(
                compareByDescending<CardSnapshot> { it.isOverCap }
                    .thenBy { min(it.daysUntilDue, it.daysUntilClose) }
                    .thenByDescending { it.utilizationPct }
            )

        val revolving = snapshots.filter { !it.entity.isNpsl && it.entity.creditLimit > 0.0 }
        val totalBalance = snapshots.sumOf { it.entity.currentBalance }
        val totalRevBalance = revolving.sumOf { it.entity.currentBalance }
        val totalRevLimit = revolving.sumOf { it.entity.creditLimit }
        val totalAvailable = revolving.sumOf { it.availableBalance }
        val portfolioUtil = if (totalRevLimit > 0.0) (totalRevBalance / totalRevLimit) * 100.0 else 0.0
        val totalExcess = snapshots.sumOf { it.excessOverCap }
        val overCapCount = snapshots.count { it.isOverCap }
        val nextDeadline = snapshots.minByOrNull { min(it.daysUntilDue, it.daysUntilClose) }

        return PortfolioSummary(
            cards = snapshots,
            totalBalance = totalBalance,
            totalRevolvingBalance = totalRevBalance,
            totalRevolvingLimit = totalRevLimit,
            totalAvailableCredit = totalAvailable,
            portfolioUtilizationPct = portfolioUtil,
            totalExcessOverCap = totalExcess,
            overCapCount = overCapCount,
            targetCapPct = targetCapPct,
            nextDeadlineCard = nextDeadline
        )
    }

    private fun startOfDayCalendar(millis: Long): Calendar =
        Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private fun nextOccurrenceInfo(dayOfMonth: Int, nowMillis: Long): Triple<Int, Calendar, String> {
        val targetDay = dayOfMonth.coerceIn(1, 31)
        val today = startOfDayCalendar(nowMillis)
        val candidate = Calendar.getInstance().apply {
            timeInMillis = today.timeInMillis
            val maxDayThisMonth = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, min(targetDay, maxDayThisMonth))
        }
        if (candidate.before(today)) {
            candidate.add(Calendar.MONTH, 1)
            val maxDayNextMonth = candidate.getActualMaximum(Calendar.DAY_OF_MONTH)
            candidate.set(Calendar.DAY_OF_MONTH, min(targetDay, maxDayNextMonth))
        }
        val diffMillis = candidate.timeInMillis - today.timeInMillis
        val diffDays = (diffMillis.toDouble() / 86_400_000.0).roundToLong().toInt().coerceAtLeast(0)
        val label = synchronized(dateFormatter) { dateFormatter.format(candidate.time) }
        return Triple(diffDays, candidate, label)
    }

    /**
     * Subtracts [workingDaysBefore] business days (Mon-Fri, skipping weekends) from [dueCalendar]
     * so donor charges clear before the payment deadline.
     */
    fun computeChargeByWindow(
        dueCalendar: Calendar,
        nowMillis: Long = System.currentTimeMillis(),
        workingDaysBefore: Int = 2
    ): Triple<Int, String, Boolean> {
        val today = startOfDayCalendar(nowMillis)
        val chargeCal = (dueCalendar.clone() as Calendar)
        var remaining = workingDaysBefore.coerceAtLeast(0)
        while (remaining > 0) {
            chargeCal.add(Calendar.DAY_OF_MONTH, -1)
            val dow = chargeCal.get(Calendar.DAY_OF_WEEK)
            if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) {
                remaining--
            }
        }
        val diffMillis = chargeCal.timeInMillis - today.timeInMillis
        val diffDays = (diffMillis.toDouble() / 86_400_000.0).roundToLong().toInt()
        val isUrgent = diffDays <= 0
        val label = if (isUrgent) {
            val todayFormatted = synchronized(weekdayDateFormatter) { weekdayDateFormatter.format(today.time) }
            "Today ($todayFormatted)"
        } else {
            synchronized(weekdayDateFormatter) { weekdayDateFormatter.format(chargeCal.time) }
        }
        return Triple(diffDays.coerceAtLeast(0), label, isUrgent)
    }

    fun formatCurrency(amount: Double): String {
        val safe = if (amount.isFinite()) amount else 0.0
        return String.format(Locale.US, "$%,.0f", safe)
    }

    fun formatCurrencyExact(amount: Double): String {
        val safe = if (amount.isFinite()) amount else 0.0
        return if (safe % 1.0 == 0.0) {
            String.format(Locale.US, "$%,.0f", safe)
        } else {
            String.format(Locale.US, "$%,.2f", safe)
        }
    }

    fun formatUsdPrecise(amount: Double): String {
        val safe = if (amount.isFinite()) amount.coerceAtLeast(0.0) else 0.0
        return if (safe > 0.0 && safe < 0.01) {
            String.format(Locale.US, "$%.3f", safe)
        } else {
            String.format(Locale.US, "$%.2f", safe)
        }
    }

    fun formatPercent(pct: Double): String {
        val safe = if (pct.isFinite()) pct else 0.0
        return String.format(Locale.US, "%.1f%%", safe)
    }
}
