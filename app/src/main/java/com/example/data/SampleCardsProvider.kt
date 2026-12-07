package com.example.data

import java.util.Calendar

/**
 * Generates a realistic 4-card U.S. test portfolio with due/closing days anchored dynamically
 * to today's date so every cycle window (imminent due date, post-close float window, and NPSL)
 * can be tested immediately without overwriting any existing user-entered cards.
 */
object SampleCardsProvider {

    fun createSampleCards(nowMillis: Long = System.currentTimeMillis()): List<UserCardEntity> {
        fun dayOffset(daysFromToday: Int): Int {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_MONTH, daysFromToday)
            }
            return cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, 28)
        }

        val now = nowMillis
        return listOf(
            // 1. Over-cap target card due soon (in post-close grace window: due in 5d, next close in 10d)
            UserCardEntity(
                catalogId = "chase_sapphire_preferred",
                creditLimit = 10000.0,
                currentBalance = 4200.0,
                statementBalance = 3400.0,
                dueDay = dayOffset(5),
                closeDay = dayOffset(10),
                isNpsl = false,
                createdAt = now - 4000L
            ),
            // 2. Strong cross-card donor freshly past close (closes in 24d -> ~49 days float!)
            UserCardEntity(
                catalogId = "citi_double_cash",
                creditLimit = 12000.0,
                currentBalance = 650.0,
                statementBalance = 480.0,
                dueDay = dayOffset(20),
                closeDay = dayOffset(24),
                isNpsl = false,
                createdAt = now - 3000L
            ),
            // 3. High-limit runner-up donor (closes in 18d -> ~43 days float)
            UserCardEntity(
                catalogId = "cap1_venture_x",
                creditLimit = 15000.0,
                currentBalance = 1100.0,
                statementBalance = 850.0,
                dueDay = dayOffset(14),
                closeDay = dayOffset(18),
                isNpsl = false,
                createdAt = now - 2000L
            ),
            // 4. Amex Gold NPSL card demonstrating charge-card handling
            UserCardEntity(
                catalogId = "amex_gold",
                creditLimit = 0.0,
                currentBalance = 900.0,
                statementBalance = 620.0,
                dueDay = dayOffset(12),
                closeDay = dayOffset(16),
                isNpsl = true,
                createdAt = now - 1000L
            )
        )
    }
}
