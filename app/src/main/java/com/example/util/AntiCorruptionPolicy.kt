package com.example.util

import com.example.data.model.DailyMeal
import com.example.data.model.DepositHistoryRecord
import com.example.data.model.EggRecord
import com.example.data.model.Expense
import com.google.firebase.Timestamp

/**
 * 24-Hour Anti-Corruption Auto-Block Policy:
 *
 * Rules:
 * 1. When an admin makes the 1st update to data (meal attendance, cash deposit, rice deposit,
 *    bazaar expense, egg record), a 24-hour active window begins strictly from that 1st update
 *    timestamp (`createdAt`).
 * 2. Subsequent edits made within those 24 hours do NOT reset or extend the 24-hour window.
 * 3. Exactly 24 hours after the 1st update (`createdAt`), the record is permanently AUTO-BLOCKED
 *    to prevent any retroactive tampering or corruption.
 * 4. If a date has no entry yet (`createdAt == null`), it is NOT blocked, allowing the admin to enter data.
 */
object AntiCorruptionPolicy {
    // 24 Hours in milliseconds
    const val LOCK_DURATION_MS: Long = 24 * 60 * 60 * 1000L

    /**
     * Timestamp check: Checks if 24 hours have passed since the 1st update timestamp.
     */
    fun isTimestampLocked(
        timestamp: Timestamp?,
        @Suppress("UNUSED_PARAMETER") fallbackDateStr: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (timestamp == null) return false
        val entryTime = timestamp.toDate().time
        return (nowMs - entryTime) >= LOCK_DURATION_MS
    }

    /**
     * DailyMeal Auto-Block Check:
     * - If no meal record has been created yet: NOT locked (admin can enter data).
     * - Auto-blocks strictly 24 hours after the 1st update timestamp (`createdAt ?: updatedAt`).
     */
    fun isMealLocked(
        dailyMeal: DailyMeal?,
        @Suppress("UNUSED_PARAMETER") selectedDate: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (dailyMeal == null) return false
        val firstUpdateTs = dailyMeal.createdAt ?: dailyMeal.updatedAt ?: return false
        val elapsed = nowMs - firstUpdateTs.toDate().time
        return elapsed >= LOCK_DURATION_MS
    }

    /**
     * Returns the anchor timestamp (1st update) used for the DailyMeal 24h auto-lock countdown.
     */
    fun getMealLockAnchorTimestamp(dailyMeal: DailyMeal?): Timestamp? {
        return dailyMeal?.createdAt ?: dailyMeal?.updatedAt
    }

    /**
     * Bazaar Expense Auto-Block Check:
     * - Auto-blocks strictly 24 hours after the expense was 1st created (`createdAt ?: updatedAt`).
     */
    fun isExpenseLocked(
        expense: Expense,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val firstUpdateTs = expense.createdAt ?: expense.updatedAt ?: return false
        val elapsed = nowMs - firstUpdateTs.toDate().time
        return elapsed >= LOCK_DURATION_MS
    }

    /**
     * Egg Record Auto-Block Check:
     * - Auto-blocks strictly 24 hours after the egg record was 1st created (`createdAt ?: updatedAt`).
     */
    fun isEggRecordLocked(
        record: EggRecord,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val firstUpdateTs = record.createdAt ?: record.updatedAt ?: return false
        val elapsed = nowMs - firstUpdateTs.toDate().time
        return elapsed >= LOCK_DURATION_MS
    }

    /**
     * Cash/Rice Deposit Record Auto-Block Check:
     * - Deposit history entries are always non-deletable, and officially auto-lock
     *   24 hours after the 1st update (`createdAt`).
     */
    fun isDepositRecordLocked(
        record: DepositHistoryRecord,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val firstUpdateTs = record.createdAt ?: return false
        val elapsed = nowMs - firstUpdateTs.toDate().time
        return elapsed >= LOCK_DURATION_MS
    }

    /**
     * Calculates remaining time in milliseconds before the 24h auto-lock expires from the 1st update.
     * Returns 0 if already locked.
     */
    fun getRemainingTimeMs(
        timestamp: Timestamp?,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        if (timestamp == null) return LOCK_DURATION_MS
        val elapsed = nowMs - timestamp.toDate().time
        return (LOCK_DURATION_MS - elapsed).coerceAtLeast(0L)
    }

    /**
     * Returns a human-friendly status badge showing exact remaining time from the 1st update
     * or permanently auto-blocked status.
     */
    fun getLockStatusMessage(
        timestamp: Timestamp?,
        @Suppress("UNUSED_PARAMETER") fallbackDateStr: String?,
        isBengali: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (timestamp == null) {
            return if (isBengali)
                "🟢 সক্রিয় (১ম আপডেট করার পর থেকে ২৪ ঘণ্টার অটো-ব্লক কাউন্টডাউন শুরু হবে)"
            else
                "🟢 Active (24h auto-lock countdown starts on 1st update)"
        }

        val elapsed = nowMs - timestamp.toDate().time

        if (elapsed >= LOCK_DURATION_MS) {
            return if (isBengali)
                "🔒 ১ম আপডেট থেকে ২৪ ঘণ্টা অতিক্রান্ত (স্থায়ীভাবে অটো-ব্লক)"
            else
                "🔒 24h Passed since 1st update (Permanently Auto-Locked)"
        }

        val remainingMs = LOCK_DURATION_MS - elapsed
        val remainingHours = remainingMs / (1000 * 60 * 60)
        val remainingMins = (remainingMs / (1000 * 60)) % 60

        return if (isBengali)
            "⏳ ১ম আপডেট থেকে ২৪ ঘণ্টার অটো-লক হতে বাকি: ${remainingHours} ঘণ্টা ${remainingMins} মিনিট"
        else
            "⏳ Auto-locks ${remainingHours}h ${remainingMins}m after 1st update"
    }
}
