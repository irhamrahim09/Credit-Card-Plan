package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

@Dao
interface UserCardDao {
    @Query("SELECT * FROM user_cards ORDER BY createdAt DESC")
    fun observeAllCards(): Flow<List<UserCardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: UserCardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<UserCardEntity>)

    @Update
    suspend fun updateCard(card: UserCardEntity)

    @Query("DELETE FROM user_cards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: Long)

    @Query("DELETE FROM user_cards")
    suspend fun deleteAllCards()
}

@Database(entities = [UserCardEntity::class], version = 2, exportSchema = false)
abstract class FoldCreditDatabase : RoomDatabase() {
    abstract fun userCardDao(): UserCardDao

    companion object {
        /**
         * Safe non-destructive migration preserving all existing user cards from v1.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_cards ADD COLUMN statementBalance REAL")
            }
        }

        @Volatile
        private var instance: FoldCreditDatabase? = null

        fun getInstance(context: Context): FoldCreditDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FoldCreditDatabase::class.java,
                    "foldcredit_cards.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}

class CardRepository(private val userCardDao: UserCardDao) {
    val allCards: Flow<List<UserCardEntity>> = userCardDao.observeAllCards()

    suspend fun addCard(card: UserCardEntity): Long = userCardDao.insertCard(card)

    suspend fun addCards(cards: List<UserCardEntity>) = userCardDao.insertCards(cards)

    suspend fun updateCard(card: UserCardEntity) = userCardDao.updateCard(card)

    suspend fun deleteCard(cardId: Long) = userCardDao.deleteCardById(cardId)

    suspend fun clearAllCards() = userCardDao.deleteAllCards()
}

class UserPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(readPrefs())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private fun readPrefs(): UserPreferences {
        val activeMonth = CreditMath.currentMonthKey()
        val storedMonth = prefs.getString(KEY_AI_MONTH_KEY, activeMonth) ?: activeMonth
        val capUsd = prefs.getFloat(KEY_AI_BUDGET_CAP_USD, DEFAULT_AI_BUDGET_CAP_USD.toFloat()).toDouble()

        val usage = if (storedMonth == activeMonth) {
            MonthlyAiUsage(
                monthKey = activeMonth,
                monthlyBudgetCapUsd = capUsd,
                estimatedSpendUsd = prefs.getFloat(KEY_AI_SPEND_USD, 0f).toDouble(),
                requestCount = prefs.getInt(KEY_AI_REQUEST_COUNT, 0),
                totalTokens = prefs.getLong(KEY_AI_TOTAL_TOKENS, 0L)
            )
        } else {
            // New calendar month -> auto-reset monthly AI usage counters
            prefs.edit()
                .putString(KEY_AI_MONTH_KEY, activeMonth)
                .putFloat(KEY_AI_SPEND_USD, 0f)
                .putInt(KEY_AI_REQUEST_COUNT, 0)
                .putLong(KEY_AI_TOTAL_TOKENS, 0L)
                .apply()
            MonthlyAiUsage(
                monthKey = activeMonth,
                monthlyBudgetCapUsd = capUsd,
                estimatedSpendUsd = 0.0,
                requestCount = 0,
                totalTokens = 0L
            )
        }

        return UserPreferences(
            targetCapPct = prefs.getFloat(KEY_TARGET_CAP, 25f).toDouble(),
            showWelcomeOnLaunch = prefs.getBoolean(KEY_SHOW_WELCOME, true),
            themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.key)),
            aiUsage = usage,
            userDisplayName = prefs.getString(KEY_USER_DISPLAY_NAME, "")?.trim().orEmpty()
        )
    }

    fun setTargetCapPct(capPct: Double) {
        val clamped = capPct.coerceIn(5.0, 50.0)
        prefs.edit().putFloat(KEY_TARGET_CAP, clamped.toFloat()).apply()
        _preferences.value = _preferences.value.copy(targetCapPct = clamped)
    }

    fun setShowWelcomeOnLaunch(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_WELCOME, show).apply()
        _preferences.value = _preferences.value.copy(showWelcomeOnLaunch = show)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
        _preferences.value = _preferences.value.copy(themeMode = mode)
    }

    fun setUserDisplayName(name: String) {
        val cleaned = name.trim().take(32)
        prefs.edit().putString(KEY_USER_DISPLAY_NAME, cleaned).apply()
        _preferences.value = _preferences.value.copy(userDisplayName = cleaned)
    }

    fun setMonthlyBudgetCapUsd(capUsd: Double) {
        val clamped = capUsd.coerceIn(1.0, 25.0)
        prefs.edit().putFloat(KEY_AI_BUDGET_CAP_USD, clamped.toFloat()).apply()
        val current = ensureCurrentMonth(_preferences.value.aiUsage)
        _preferences.value = _preferences.value.copy(
            aiUsage = current.copy(monthlyBudgetCapUsd = clamped)
        )
    }

    /**
     * Records a completed Gemini request using conservative ceiling token pricing
     * ($1.25/1M input, $5.00/1M output+thought, minimum $0.002/call floor) so the
     * client-side $5/month guardrail always errs on the side of protecting budget.
     */
    fun recordAiUsage(promptTokens: Int, outputAndThoughtTokens: Int, totalTokens: Int) {
        val current = ensureCurrentMonth(_preferences.value.aiUsage)
        val safePrompt = max(0, promptTokens)
        val safeOutput = max(0, outputAndThoughtTokens)
        val safeTotal = max(totalTokens, safePrompt + safeOutput).coerceAtLeast(1)

        val tokenCost = (safePrompt * INPUT_COST_PER_TOKEN) + (safeOutput * OUTPUT_COST_PER_TOKEN)
        val callCost = max(MIN_CALL_COST_FLOOR_USD, tokenCost)

        val updated = current.copy(
            estimatedSpendUsd = current.estimatedSpendUsd + callCost,
            requestCount = current.requestCount + 1,
            totalTokens = current.totalTokens + safeTotal.toLong()
        )
        prefs.edit()
            .putString(KEY_AI_MONTH_KEY, updated.monthKey)
            .putFloat(KEY_AI_SPEND_USD, updated.estimatedSpendUsd.toFloat())
            .putInt(KEY_AI_REQUEST_COUNT, updated.requestCount)
            .putLong(KEY_AI_TOTAL_TOKENS, updated.totalTokens)
            .apply()
        _preferences.value = _preferences.value.copy(aiUsage = updated)
    }

    fun getFreshAiUsage(): MonthlyAiUsage {
        val fresh = ensureCurrentMonth(_preferences.value.aiUsage)
        if (fresh != _preferences.value.aiUsage) {
            _preferences.value = _preferences.value.copy(aiUsage = fresh)
        }
        return fresh
    }

    private fun ensureCurrentMonth(usage: MonthlyAiUsage): MonthlyAiUsage {
        val activeMonth = CreditMath.currentMonthKey()
        if (usage.monthKey == activeMonth) return usage
        prefs.edit()
            .putString(KEY_AI_MONTH_KEY, activeMonth)
            .putFloat(KEY_AI_SPEND_USD, 0f)
            .putInt(KEY_AI_REQUEST_COUNT, 0)
            .putLong(KEY_AI_TOTAL_TOKENS, 0L)
            .apply()
        return usage.copy(
            monthKey = activeMonth,
            estimatedSpendUsd = 0.0,
            requestCount = 0,
            totalTokens = 0L
        )
    }

    companion object {
        private const val PREFS_NAME = "foldcredit_user_prefs"
        private const val KEY_TARGET_CAP = "target_cap_pct"
        private const val KEY_SHOW_WELCOME = "show_welcome_on_launch"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AI_BUDGET_CAP_USD = "ai_budget_cap_usd"
        private const val KEY_AI_MONTH_KEY = "ai_month_key"
        private const val KEY_AI_SPEND_USD = "ai_spend_usd"
        private const val KEY_AI_REQUEST_COUNT = "ai_request_count"
        private const val KEY_AI_TOTAL_TOKENS = "ai_total_tokens"
        private const val KEY_USER_DISPLAY_NAME = "user_display_name"

        const val DEFAULT_AI_BUDGET_CAP_USD = 5.0
        private const val INPUT_COST_PER_TOKEN = 1.25 / 1_000_000.0
        private const val OUTPUT_COST_PER_TOKEN = 5.00 / 1_000_000.0
        private const val MIN_CALL_COST_FLOOR_USD = 0.002
    }
}
