package com.example

import com.example.data.model.DEPOSIT_TYPE_CASH
import com.example.data.model.DEPOSIT_TYPE_RICE
import com.example.data.model.DailyMeal
import com.example.data.model.DepositHistoryRecord
import com.example.data.model.EggRecord
import com.example.data.model.Expense
import com.example.util.AntiCorruptionPolicy
import com.google.firebase.Timestamp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class AntiCorruptionPolicyTest {

    private val oneHourMs = 60 * 60 * 1000L
    private val twentyFourHoursMs = 24 * oneHourMs

    @Test
    fun `meal lock countdown starts from 1st update (createdAt) and is NOT reset by later updatedAt edits`() {
        val t0 = 1_700_000_000_000L
        val meal = DailyMeal(
            id = "2026-11-21",
            date = "2026-11-21",
            createdAt = Timestamp(Date(t0)),
            // Admin edited again 20 hours later — this must NOT reset the 24h lock timer
            updatedAt = Timestamp(Date(t0 + 20 * oneHourMs))
        )

        // At 23 hours after 1st update -> still unlocked
        assertFalse(AntiCorruptionPolicy.isMealLocked(meal, "2026-11-21", nowMs = t0 + 23 * oneHourMs))

        // At 24 hours after 1st update (even though updatedAt was only 4 hours ago!) -> LOCKED
        assertTrue(AntiCorruptionPolicy.isMealLocked(meal, "2026-11-21", nowMs = t0 + twentyFourHoursMs))
    }

    @Test
    fun `meal with no prior entry is unlocked`() {
        assertFalse(AntiCorruptionPolicy.isMealLocked(null, "2026-11-21"))
        val unpersisted = DailyMeal(id = "2026-11-21", date = "2026-11-21", createdAt = null, updatedAt = null)
        assertFalse(AntiCorruptionPolicy.isMealLocked(unpersisted, "2026-11-21"))
    }

    @Test
    fun `expense and egg record locks start from 1st update (createdAt)`() {
        val t0 = 1_700_000_000_000L
        val expense = Expense(
            id = "exp_1",
            title = "Fish",
            amount = 500.0,
            createdAt = Timestamp(Date(t0)),
            updatedAt = Timestamp(Date(t0 + 22 * oneHourMs))
        )
        assertFalse(AntiCorruptionPolicy.isExpenseLocked(expense, nowMs = t0 + 23 * oneHourMs))
        assertTrue(AntiCorruptionPolicy.isExpenseLocked(expense, nowMs = t0 + twentyFourHoursMs))

        val egg = EggRecord(
            id = "egg_1",
            purchasedCount = 30,
            createdAt = Timestamp(Date(t0)),
            updatedAt = Timestamp(Date(t0 + 22 * oneHourMs))
        )
        assertFalse(AntiCorruptionPolicy.isEggRecordLocked(egg, nowMs = t0 + 23 * oneHourMs))
        assertTrue(AntiCorruptionPolicy.isEggRecordLocked(egg, nowMs = t0 + twentyFourHoursMs))
    }

    @Test
    fun `cash and rice deposit records auto-lock 24h after 1st creation`() {
        val t0 = 1_700_000_000_000L
        val cashDep = DepositHistoryRecord(
            id = "dep_1",
            depositType = DEPOSIT_TYPE_CASH,
            amount = 1000.0,
            createdAt = Timestamp(Date(t0))
        )
        val riceDep = DepositHistoryRecord(
            id = "dep_2",
            depositType = DEPOSIT_TYPE_RICE,
            amount = 5.0,
            createdAt = Timestamp(Date(t0))
        )

        assertFalse(AntiCorruptionPolicy.isDepositRecordLocked(cashDep, nowMs = t0 + 23 * oneHourMs))
        assertTrue(AntiCorruptionPolicy.isDepositRecordLocked(cashDep, nowMs = t0 + twentyFourHoursMs))

        assertFalse(AntiCorruptionPolicy.isDepositRecordLocked(riceDep, nowMs = t0 + 23 * oneHourMs))
        assertTrue(AntiCorruptionPolicy.isDepositRecordLocked(riceDep, nowMs = t0 + twentyFourHoursMs))
    }
}
