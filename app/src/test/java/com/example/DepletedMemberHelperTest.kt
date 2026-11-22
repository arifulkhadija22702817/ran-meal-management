package com.example

import com.example.data.model.Member
import com.example.data.model.MemberSummary
import com.example.data.model.MessSummary
import com.example.util.DepletedMemberHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DepletedMemberHelperTest {

    private fun memberSummary(
        id: String,
        name: String,
        active: Boolean = true,
        cashDeposits: Double,
        netBalance: Double,
        potDeposits: Double,
        remainingPots: Double
    ): MemberSummary {
        return MemberSummary(
            member = Member(
                id = id,
                name = name,
                active = active,
                cashDeposits = cashDeposits,
                potDeposits = potDeposits
            ),
            totalBreakfast = 0.0,
            totalLunch = 0.0,
            totalDinner = 0.0,
            totalMeals = 0.0,
            totalPotsConsumed = 0.0,
            remainingPots = remainingPots,
            mealCost = 0.0,
            utilityShare = 0.0,
            totalCost = 0.0,
            cashDeposited = cashDeposits,
            netBalance = netBalance
        )
    }

    private fun wrapSummary(items: List<MemberSummary>): MessSummary {
        return MessSummary(
            totalMeals = 0.0,
            totalBazaarCost = 0.0,
            mealRate = 0.0,
            totalUtilityCost = 0.0,
            perMemberUtility = 0.0,
            totalPotsDeposited = 0.0,
            totalPotsConsumed = 0.0,
            remainingMessPots = 0.0,
            memberSummaries = items
        )
    }

    @Test
    fun `detects cash-out, rice-out, and both-out members while excluding healthy active members`() {
        val healthy = memberSummary("m1", "Healthy", cashDeposits = 1000.0, netBalance = 250.0, potDeposits = 5.0, remainingPots = 2.0)
        val cashOut = memberSummary("m2", "CashOut", cashDeposits = 500.0, netBalance = -120.0, potDeposits = 5.0, remainingPots = 1.5)
        val riceOut = memberSummary("m3", "RiceOut", cashDeposits = 800.0, netBalance = 300.0, potDeposits = 3.0, remainingPots = 0.0)
        val bothOut = memberSummary("m4", "BothOut", cashDeposits = 0.0, netBalance = -50.0, potDeposits = 2.0, remainingPots = -1.0)
        val inactiveSettled = memberSummary("m5", "InactiveSettled", active = false, cashDeposits = 0.0, netBalance = 0.0, potDeposits = 0.0, remainingPots = 0.0)
        val inactiveDebtor = memberSummary("m6", "InactiveDebtor", active = false, cashDeposits = 200.0, netBalance = -80.0, potDeposits = 2.0, remainingPots = 1.0)

        val result = DepletedMemberHelper.findDepletedMembers(
            wrapSummary(listOf(healthy, cashOut, riceOut, bothOut, inactiveSettled, inactiveDebtor))
        )

        assertEquals(listOf("m4", "m2", "m6", "m3"), result.map { it.summary.member.id })

        assertTrue(result[0].isOutOfCash && result[0].isOutOfRice)
        assertTrue(result[1].isOutOfCash)
        assertFalse(result[1].isOutOfRice)
        assertTrue(result[2].isOutOfCash)
        assertFalse(result[3].isOutOfCash)
        assertTrue(result[3].isOutOfRice)
    }

    @Test
    fun `returns empty list when summary is null`() {
        assertTrue(DepletedMemberHelper.findDepletedMembers(null).isEmpty())
    }
}
