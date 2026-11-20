package com.example

import com.example.data.model.DailyMeal
import com.example.data.model.Expense
import com.example.data.model.Member
import com.example.data.model.Utility
import com.example.util.MessCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class MessCalculatorTest {

    @Test
    fun calculateSummary_correctlyComputesMealRateAndPotBalances() {
        val members = listOf(
            Member(id = "m1", name = "Arif", phone = "+8801700", potDeposits = 20.0, cashDeposits = 2000.0, active = true),
            Member(id = "m2", name = "Khadija", phone = "+8801800", potDeposits = 25.0, cashDeposits = 2000.0, active = true)
        )

        // Day 1: Arif eats 0.5 breakfast, 1.0 lunch, 1.0 dinner (2.5 meals)
        // Khadija eats 1.0 breakfast, 1.0 lunch, 1.0 dinner (3.0 meals)
        // Total meals = 5.5
        val meals = listOf(
            DailyMeal(
                id = "2026-10-01",
                messId = "main",
                date = "2026-10-01",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 0.5, "l" to 1.0, "d" to 1.0),
                    "m2" to mapOf("b" to 1.0, "l" to 1.0, "d" to 1.0)
                )
            )
        )

        // Total bazaar = 550 BDT
        val expenses = listOf(
            Expense(id = "e1", title = "Chicken & Veg", amount = 550.0, date = "2026-10-01")
        )

        // Shared Utility = 200 BDT (100 each for 2 members)
        val utilities = listOf(
            Utility(id = "u1", title = "Wi-Fi", amount = 200.0, month = "2026-10")
        )

        val summary = MessCalculator.calculateSummary(members, meals, expenses, utilities, "2026-10")

        // Assertions
        assertEquals(5.5, summary.totalMeals, 0.01)
        assertEquals(550.0, summary.totalBazaarCost, 0.01)
        assertEquals(100.0, summary.mealRate, 0.01) // 550 / 5.5 = 100 BDT/meal
        assertEquals(200.0, summary.totalUtilityCost, 0.01)
        assertEquals(100.0, summary.perMemberUtility, 0.01)

        val arif = summary.memberSummaries.first { it.member.id == "m1" }
        assertEquals(2.5, arif.totalMeals, 0.01)
        assertEquals(2.5, arif.totalPotsConsumed, 0.01)
        assertEquals(17.5, arif.remainingPots, 0.01) // 20 - 2.5 = 17.5
        assertEquals(250.0, arif.mealCost, 0.01) // 2.5 * 100 = 250
        assertEquals(100.0, arif.utilityShare, 0.01)
        assertEquals(350.0, arif.totalCost, 0.01) // 250 + 100 = 350
        assertEquals(1650.0, arif.netBalance, 0.01) // 2000 - 350 = 1650 refund
    }

    @Test
    fun calculateDailyMemberCost_defaultsToZeroWhenAdminHasNotSetRates() {
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(1.0, 1.0, 1.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(0.0, 1.0, 1.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(1.0, 1.0, 0.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(0.0, 1.0, 0.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(0.0, 0.0, 1.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(1.0, 0.0, 1.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(1.0, 0.0, 0.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(0.0, 0.0, 0.0), 0.001)
    }

    @Test
    fun calculateDailyMemberCost_matchesUserExactRules() {
        // 1. Full meal (সকাল + দুপুর + রাত) -> fullRate (40 Tk)
        assertEquals(40.0, MessCalculator.calculateDailyMemberCost(1.0, 1.0, 1.0, fullRate = 40.0, partialRate = 25.0), 0.001)

        // 2. দুপুর + রাত -> fullRate (40 Tk)
        assertEquals(40.0, MessCalculator.calculateDailyMemberCost(0.0, 1.0, 1.0, fullRate = 40.0, partialRate = 25.0), 0.001)

        // 3. সকাল + দুপুর -> partialRate (25 Tk)
        assertEquals(25.0, MessCalculator.calculateDailyMemberCost(1.0, 1.0, 0.0, fullRate = 40.0, partialRate = 25.0), 0.001)

        // 4. রাত + সকাল -> partialRate (25 Tk)
        assertEquals(25.0, MessCalculator.calculateDailyMemberCost(1.0, 0.0, 1.0, fullRate = 40.0, partialRate = 25.0), 0.001)

        // 5. শুধু দুপুর -> partialRate (25 Tk)
        assertEquals(25.0, MessCalculator.calculateDailyMemberCost(0.0, 1.0, 0.0, fullRate = 40.0, partialRate = 25.0), 0.001)

        // 6. শুধু রাত -> partialRate (25 Tk)
        assertEquals(25.0, MessCalculator.calculateDailyMemberCost(0.0, 0.0, 1.0, fullRate = 40.0, partialRate = 25.0), 0.001)

        // 7. শুধু সকাল -> 0 Tk (সকালের মিল অন করাতে টাকা বিয়োগ হবে না)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(1.0, 0.0, 0.0, fullRate = 40.0, partialRate = 25.0), 0.001)

        // 8. সব বন্ধ (Absent) -> 0 Tk
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(0.0, 0.0, 0.0, fullRate = 40.0, partialRate = 25.0), 0.001)
    }

    @Test
    fun calculateDailyMemberCost_supportsCustomManualRates() {
        // Custom rates set by admin: full = 55, half = 35
        assertEquals(55.0, MessCalculator.calculateDailyMemberCost(1.0, 1.0, 1.0, fullRate = 55.0, partialRate = 35.0), 0.001)
        assertEquals(55.0, MessCalculator.calculateDailyMemberCost(0.0, 1.0, 1.0, fullRate = 55.0, partialRate = 35.0), 0.001)
        assertEquals(35.0, MessCalculator.calculateDailyMemberCost(1.0, 1.0, 0.0, fullRate = 55.0, partialRate = 35.0), 0.001)
        assertEquals(35.0, MessCalculator.calculateDailyMemberCost(1.0, 0.0, 1.0, fullRate = 55.0, partialRate = 35.0), 0.001)
        assertEquals(35.0, MessCalculator.calculateDailyMemberCost(0.0, 1.0, 0.0, fullRate = 55.0, partialRate = 35.0), 0.001)
        assertEquals(35.0, MessCalculator.calculateDailyMemberCost(0.0, 0.0, 1.0, fullRate = 55.0, partialRate = 35.0), 0.001)
        assertEquals(0.0, MessCalculator.calculateDailyMemberCost(1.0, 0.0, 0.0, fullRate = 55.0, partialRate = 35.0), 0.001)
    }

    @Test
    fun calculateSummary_fixedDailyModeDefaultsToZeroUntilRatesSet() {
        val members = listOf(
            Member(id = "m1", name = "Arif", potDeposits = 20.0, cashDeposits = 1000.0, active = true)
        )
        val meals = listOf(
            DailyMeal(
                id = "2026-10-01",
                date = "2026-10-01",
                memberMeals = mapOf("m1" to mapOf("b" to 1.0, "l" to 1.0, "d" to 1.0))
            )
        )

        val summary = MessCalculator.calculateSummary(
            members = members,
            dailyMeals = meals,
            expenses = emptyList(),
            utilities = emptyList(),
            monthPrefix = "2026-10",
            calculationMode = com.example.data.model.CALCULATION_MODE_FIXED_DAILY,
            selectedDate = "2026-10-01"
        )

        val arif = summary.memberSummaries.first()
        assertEquals(0.0, summary.fullMealRate, 0.001)
        assertEquals(0.0, summary.partialMealRate, 0.001)
        assertEquals(0.0, arif.mealCost, 0.001)
        assertEquals(0.0, summary.todayMealCost, 0.001)
        assertEquals(1000.0, arif.netBalance, 0.001)
    }

    @Test
    fun calculateSummary_fixedDailyModeCalculatesAccurately() {
        val members = listOf(
            Member(id = "m1", name = "Arif", potDeposits = 20.0, cashDeposits = 1000.0, active = true),
            Member(id = "m2", name = "Sabbir", potDeposits = 20.0, cashDeposits = 1000.0, active = true)
        )

        // Day 1: Arif takes full meal (B+L+D = 40 Tk), Sabbir takes Lunch only (L = 25 Tk)
        // Day 2: Arif takes Lunch+Dinner (L+D = 40 Tk), Sabbir takes Breakfast+Lunch (B+L = 25 Tk)
        val meals = listOf(
            DailyMeal(
                id = "2026-10-01",
                date = "2026-10-01",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 1.0, "l" to 1.0, "d" to 1.0),
                    "m2" to mapOf("b" to 0.0, "l" to 1.0, "d" to 0.0)
                )
            ),
            DailyMeal(
                id = "2026-10-02",
                date = "2026-10-02",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 0.0, "l" to 1.0, "d" to 1.0),
                    "m2" to mapOf("b" to 1.0, "l" to 1.0, "d" to 0.0)
                )
            )
        )

        val summary = MessCalculator.calculateSummary(
            members = members,
            dailyMeals = meals,
            expenses = emptyList(),
            utilities = emptyList(),
            monthPrefix = "2026-10",
            calculationMode = com.example.data.model.CALCULATION_MODE_FIXED_DAILY,
            fullMealRate = 40.0,
            partialMealRate = 25.0,
            selectedDate = "2026-10-01"
        )

        val arif = summary.memberSummaries.first { it.member.id == "m1" }
        val sabbir = summary.memberSummaries.first { it.member.id == "m2" }

        // Arif: Day 1 (40) + Day 2 (40) = 80 Tk
        assertEquals(80.0, arif.mealCost, 0.01)
        assertEquals(920.0, arif.netBalance, 0.01) // 1000 - 80 = 920 refund
        assertEquals(40.0, arif.todayCost, 0.01) // Day 1 cost

        // Sabbir: Day 1 (25) + Day 2 (25) = 50 Tk
        assertEquals(50.0, sabbir.mealCost, 0.01)
        assertEquals(950.0, sabbir.netBalance, 0.01) // 1000 - 50 = 950 refund
        assertEquals(25.0, sabbir.todayCost, 0.01) // Day 1 cost

        // Total mess today meal cost on Day 1: 40 + 25 = 65 Tk
        assertEquals(65.0, summary.todayMealCost, 0.01)
        // Total monthly billed meal cost: 80 + 50 = 130 Tk
        assertEquals(130.0, summary.totalMealCost, 0.01)
    }

    @Test
    fun buildMemberFullStatement_coversAllActiveDaysAcrossMultipleMonths_fixedMode() {
        val arif = Member(id = "m1", name = "Arif", potDeposits = 30.0, cashDeposits = 500.0, active = true)
        val sabbir = Member(id = "m2", name = "Sabbir", potDeposits = 20.0, cashDeposits = 400.0, active = true)
        val members = listOf(arif, sabbir)

        // Span across two different months (October -> November)
        val dailyMeals = listOf(
            DailyMeal(
                id = "2026-10-30",
                date = "2026-10-30",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 1.0, "l" to 1.0, "d" to 1.0), // Full (40 Tk), 3 meals
                    "m2" to mapOf("b" to 0.0, "l" to 1.0, "d" to 1.0)
                )
            ),
            DailyMeal(
                id = "2026-10-31",
                date = "2026-10-31",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 0.5, "l" to 1.0, "d" to 0.0), // Half (25 Tk), 1.5 meals
                    "m2" to mapOf("b" to 0.0, "l" to 0.0, "d" to 0.0)
                )
            ),
            DailyMeal(
                id = "2026-11-01",
                date = "2026-11-01",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 1.0, "l" to 0.0, "d" to 0.0), // B-Only (0 Tk), 1 meal
                    "m2" to mapOf("b" to 0.0, "l" to 1.0, "d" to 0.0)
                )
            )
        )

        val utilities = listOf(
            Utility(id = "u1", title = "Wi-Fi", amount = 100.0, month = "2026-10"),
            Utility(id = "u2", title = "Cook", amount = 200.0, month = "2026-11")
        )

        val statement = MessCalculator.buildMemberFullStatement(
            member = arif,
            allMembers = members,
            dailyMeals = dailyMeals,
            expenses = emptyList(),
            utilities = utilities,
            calculationMode = com.example.data.model.CALCULATION_MODE_FIXED_DAILY,
            fullMealRate = 40.0,
            partialMealRate = 25.0
        )

        assertEquals(3, statement.totalActiveDays)
        assertEquals("2026-10-30", statement.startDate)
        assertEquals("2026-11-01", statement.endDate)
        assertEquals(5.5, statement.totalMeals, 0.01) // 3 + 1.5 + 1 = 5.5
        assertEquals(5.5, statement.totalPotsConsumed, 0.01)
        assertEquals(24.5, statement.remainingPots, 0.01) // 30 - 5.5
        assertEquals(65.0, statement.mealCost, 0.01) // 40 + 25 + 0 = 65
        assertEquals(150.0, statement.utilityShare, 0.01) // (100 + 200) / 2 = 150
        assertEquals(215.0, statement.totalCost, 0.01) // 65 + 150 = 215
        assertEquals(285.0, statement.netBalance, 0.01) // 500 - 215 = 285 refund
        assertEquals("Full", statement.dailyLines[0].mealTypeTag)
        assertEquals("Half", statement.dailyLines[1].mealTypeTag)
        assertEquals("B-Only", statement.dailyLines[2].mealTypeTag)
    }

    @Test
    fun buildMemberFullStatement_bazaarModeComputesFullPeriodRate() {
        val arif = Member(id = "m1", name = "Arif", potDeposits = 10.0, cashDeposits = 1000.0, active = true)
        val sabbir = Member(id = "m2", name = "Sabbir", potDeposits = 10.0, cashDeposits = 1000.0, active = true)
        val members = listOf(arif, sabbir)

        val dailyMeals = listOf(
            DailyMeal(
                id = "2026-10-31",
                date = "2026-10-31",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 0.0, "l" to 1.0, "d" to 1.0), // 2 meals
                    "m2" to mapOf("b" to 0.0, "l" to 1.0, "d" to 1.0)  // 2 meals
                )
            ),
            DailyMeal(
                id = "2026-11-01",
                date = "2026-11-01",
                memberMeals = mapOf(
                    "m1" to mapOf("b" to 0.0, "l" to 1.0, "d" to 0.0), // 1 meal
                    "m2" to mapOf("b" to 0.0, "l" to 1.0, "d" to 1.0)  // 2 meals
                )
            )
        )
        // Total mess meals across cycle = 7.0; Total bazaar = 700 -> Rate = 100/meal
        val expenses = listOf(
            Expense(id = "e1", title = "Oct Bazaar", amount = 400.0, date = "2026-10-31"),
            Expense(id = "e2", title = "Nov Bazaar", amount = 300.0, date = "2026-11-01")
        )

        val statement = MessCalculator.buildMemberFullStatement(
            member = arif,
            allMembers = members,
            dailyMeals = dailyMeals,
            expenses = expenses,
            utilities = emptyList(),
            calculationMode = com.example.data.model.CALCULATION_MODE_BAZAAR_RATE,
            fullMealRate = 0.0,
            partialMealRate = 0.0
        )

        assertEquals(2, statement.totalActiveDays)
        assertEquals(100.0, statement.effectiveMealRate, 0.01)
        assertEquals(3.0, statement.totalMeals, 0.01)
        assertEquals(300.0, statement.mealCost, 0.01)
        assertEquals(700.0, statement.netBalance, 0.01)
    }
}
