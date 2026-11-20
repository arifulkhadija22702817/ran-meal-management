package com.example.util

import com.example.data.model.CALCULATION_MODE_BAZAAR_RATE
import com.example.data.model.CALCULATION_MODE_FIXED_DAILY
import com.example.data.model.DailyMeal
import com.example.data.model.Expense
import com.example.data.model.Member
import com.example.data.model.MemberSummary
import com.example.data.model.MessSummary
import com.example.data.model.Utility
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MessCalculator {

    /**
     * Calculates the daily meal charge for an individual member based on active meals.
     * Rule:
     * - Full meal (সকাল + দুপুর + রাত) OR (দুপুর + রাত) -> ৳৪০
     * - (সকাল + দুপুর) OR (রাত + সকাল) OR (শুধু দুপুর) OR (শুধু রাত) -> ৳২৫
     * - (শুধু সকাল) -> ৳০ (টাকা বিয়োগ হবে না)
     * - Absent (সব বন্ধ) -> ৳০
     */
    fun calculateDailyMemberCost(
        breakfast: Double,
        lunch: Double,
        dinner: Double,
        fullRate: Double = 0.0,
        partialRate: Double = 0.0,
        breakfastOnlyRate: Double = 0.0
    ): Double {
        val hasB = breakfast > 0.0
        val hasL = lunch > 0.0
        val hasD = dinner > 0.0

        return when {
            // 1. Full meal (সকাল + দুপুর + রাত) or Lunch + Dinner (দুপুর + রাত)
            (hasB && hasL && hasD) || (!hasB && hasL && hasD) -> fullRate
            // 2. সকাল + দুপুর, রাত + সকাল, শুধু দুপুর, অথবা শুধু রাত
            (hasB && hasL && !hasD) || (hasB && !hasL && hasD) || (!hasB && hasL && !hasD) || (!hasB && !hasL && hasD) -> partialRate
            // 3. শুধু সকাল -> ৳০ (সকালের মিল অন করাতে টাকা বিয়োগ হবে না)
            (hasB && !hasL && !hasD) -> breakfastOnlyRate
            // 4. কোনো মিল অন নেই -> ৳০
            else -> 0.0
        }
    }

    /**
     * Calculates the entire mess balance sheet for a specified month.
     * Supports toggling between FIXED_DAILY (admin-configured full/half rate, defaults to 0) and BAZAAR_RATE modes.
     */
    fun calculateSummary(
        members: List<Member>,
        dailyMeals: List<DailyMeal>,
        expenses: List<Expense>,
        utilities: List<Utility>,
        monthPrefix: String, // e.g. "2026-10"
        calculationMode: String = CALCULATION_MODE_BAZAAR_RATE, // default to maintain test compatibility
        fullMealRate: Double = 0.0,
        partialMealRate: Double = 0.0,
        selectedDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    ): MessSummary {
        // Filter meals and expenses for the active month
        val monthMeals = dailyMeals.filter { it.date.startsWith(monthPrefix) }
        val monthExpenses = expenses.filter { it.date.startsWith(monthPrefix) }
        val monthUtilities = utilities.filter { it.month.startsWith(monthPrefix) }

        // Total shared bazaar money spent
        val totalBazaarCost = monthExpenses.sumOf { it.amount }

        // Calculate member-wise meal statistics across the month
        val memberMealMap = mutableMapOf<String, Triple<Double, Double, Double>>() // memberId -> (breakfast, lunch, dinner)
        for (m in members) {
            memberMealMap[m.id] = Triple(0.0, 0.0, 0.0)
        }

        for (meal in monthMeals) {
            meal.memberMeals.forEach { (memberId, mealCounts) ->
                val b = mealCounts["b"] ?: 0.0
                val l = mealCounts["l"] ?: 0.0
                val d = mealCounts["d"] ?: 0.0
                val current = memberMealMap[memberId] ?: Triple(0.0, 0.0, 0.0)
                memberMealMap[memberId] = Triple(current.first + b, current.second + l, current.third + d)
            }
        }

        // Total meals in the mess
        var totalMessMeals = 0.0
        members.forEach { m ->
            val triple = memberMealMap[m.id] ?: Triple(0.0, 0.0, 0.0)
            totalMessMeals += (triple.first + triple.second + triple.third)
        }

        // Meal rate (BDT per meal) under dynamic bazaar mode
        val dynamicBazaarMealRate = if (totalMessMeals > 0.0) totalBazaarCost / totalMessMeals else 0.0

        // Total utilities and per-member utility share
        val totalUtilityCost = monthUtilities.sumOf { it.amount }
        val activeMemberCount = members.count { it.active }.coerceAtLeast(1)
        val perMemberUtility = totalUtilityCost / activeMemberCount

        var totalPotsDeposited = 0.0
        var totalPotsConsumed = 0.0
        var totalMessMealCharges = 0.0
        var totalTodayMealCharges = 0.0

        // Get today's DailyMeal record for instant daily cost calculation
        val todayDailyMeal = dailyMeals.firstOrNull { it.date == selectedDate }

        val summaries = members.map { member ->
            val (b, l, d) = memberMealMap[member.id] ?: Triple(0.0, 0.0, 0.0)
            val totalMeals = b + l + d

            // Rice pot calculation
            val consumedPots = totalMeals
            val remainingPots = member.potDeposits - consumedPots

            totalPotsDeposited += member.potDeposits
            totalPotsConsumed += consumedPots

            // Calculate meal cost based on selected mode
            val mealCost: Double
            if (calculationMode == CALCULATION_MODE_FIXED_DAILY) {
                // FIXED_DAILY: Sum daily fixed charges (40 Tk / 25 Tk) across the month
                mealCost = monthMeals.sumOf { dailyMeal ->
                    val mealCounts = dailyMeal.memberMeals[member.id] ?: emptyMap()
                    val bCount = mealCounts["b"] ?: 0.0
                    val lCount = mealCounts["l"] ?: 0.0
                    val dCount = mealCounts["d"] ?: 0.0
                    calculateDailyMemberCost(bCount, lCount, dCount, fullMealRate, partialMealRate)
                }
            } else {
                // BAZAAR_RATE: Traditional dynamic rate
                mealCost = totalMeals * dynamicBazaarMealRate
            }

            // Calculate today's instant meal cost for this member
            val todayMealCounts = todayDailyMeal?.memberMeals?.get(member.id) ?: emptyMap()
            val todayB = todayMealCounts["b"] ?: 0.0
            val todayL = todayMealCounts["l"] ?: 0.0
            val todayD = todayMealCounts["d"] ?: 0.0
            val todayCost = if (calculationMode == CALCULATION_MODE_FIXED_DAILY) {
                calculateDailyMemberCost(todayB, todayL, todayD, fullMealRate, partialMealRate)
            } else {
                (todayB + todayL + todayD) * dynamicBazaarMealRate
            }

            totalMessMealCharges += mealCost
            totalTodayMealCharges += todayCost

            val utilityShare = if (member.active) perMemberUtility else 0.0
            val totalCost = mealCost + utilityShare
            val netBalance = member.cashDeposits - totalCost // positive = refund/credit, negative = due

            MemberSummary(
                member = member,
                totalBreakfast = b,
                totalLunch = l,
                totalDinner = d,
                totalMeals = totalMeals,
                totalPotsConsumed = consumedPots,
                remainingPots = remainingPots,
                mealCost = mealCost,
                utilityShare = utilityShare,
                totalCost = totalCost,
                cashDeposited = member.cashDeposits,
                netBalance = netBalance,
                todayCost = todayCost
            )
        }

        val remainingMessPots = totalPotsDeposited - totalPotsConsumed

        // Effective display meal rate
        val effectiveMealRate = if (calculationMode == CALCULATION_MODE_FIXED_DAILY) {
            if (totalMessMeals > 0.0) totalMessMealCharges / totalMessMeals else 0.0
        } else {
            dynamicBazaarMealRate
        }

        return MessSummary(
            totalMeals = totalMessMeals,
            totalBazaarCost = totalBazaarCost,
            mealRate = effectiveMealRate,
            totalUtilityCost = totalUtilityCost,
            perMemberUtility = perMemberUtility,
            totalPotsDeposited = totalPotsDeposited,
            totalPotsConsumed = totalPotsConsumed,
            remainingMessPots = remainingMessPots,
            memberSummaries = summaries,
            calculationMode = calculationMode,
            fullMealRate = fullMealRate,
            partialMealRate = partialMealRate,
            totalMealCost = totalMessMealCharges,
            todayMealCost = totalTodayMealCharges
        )
    }

    data class MemberDailyMealLine(
        val date: String,
        val breakfast: Double,
        val lunch: Double,
        val dinner: Double,
        val totalMeals: Double,
        val dayCost: Double,
        val mealTypeTag: String
    )

    data class MemberFullStatement(
        val member: Member,
        val startDate: String,
        val endDate: String,
        val totalActiveDays: Int,
        val calculationMode: String,
        val fullMealRate: Double,
        val partialMealRate: Double,
        val effectiveMealRate: Double,
        val totalBreakfast: Double,
        val totalLunch: Double,
        val totalDinner: Double,
        val totalMeals: Double,
        val totalPotsConsumed: Double,
        val remainingPots: Double,
        val mealCost: Double,
        val utilityShare: Double,
        val totalCost: Double,
        val cashDeposited: Double,
        val netBalance: Double,
        val dailyLines: List<MemberDailyMealLine>,
        val utilities: List<Utility>
    )

    /**
     * Builds a complete statement covering ALL days the manager has logged meals
     * (across the entire active cycle since last reset).
     */
    fun buildMemberFullStatement(
        member: Member,
        allMembers: List<Member>,
        dailyMeals: List<DailyMeal>,
        expenses: List<Expense>,
        utilities: List<Utility>,
        calculationMode: String,
        fullMealRate: Double,
        partialMealRate: Double
    ): MemberFullStatement {
        val sortedMeals = dailyMeals.sortedBy { it.date }
        val startDate = sortedMeals.firstOrNull()?.date ?: "-"
        val endDate = sortedMeals.lastOrNull()?.date ?: "-"

        // Compute total mess meals across all active days for dynamic bazaar rate mode
        var totalMessMealsAllTime = 0.0
        for (dm in sortedMeals) {
            dm.memberMeals.values.forEach { mealCounts ->
                totalMessMealsAllTime += (mealCounts["b"] ?: 0.0) +
                    (mealCounts["l"] ?: 0.0) +
                    (mealCounts["d"] ?: 0.0)
            }
        }
        val totalBazaarAllTime = expenses.sumOf { it.amount }
        val dynamicBazaarRate = if (totalMessMealsAllTime > 0.0) totalBazaarAllTime / totalMessMealsAllTime else 0.0

        val isFixedDaily = calculationMode == CALCULATION_MODE_FIXED_DAILY

        var totalB = 0.0
        var totalL = 0.0
        var totalD = 0.0
        var accumulatedMealCost = 0.0

        val dailyLines = sortedMeals.map { dm ->
            val counts = dm.memberMeals[member.id] ?: emptyMap()
            val b = counts["b"] ?: 0.0
            val l = counts["l"] ?: 0.0
            val d = counts["d"] ?: 0.0
            val dayTotal = b + l + d

            totalB += b
            totalL += l
            totalD += d

            val hasB = b > 0.0
            val hasL = l > 0.0
            val hasD = d > 0.0
            val tag = when {
                (hasB && hasL && hasD) || (!hasB && hasL && hasD) -> "Full"
                (hasB && hasL && !hasD) || (hasB && !hasL && hasD) || (!hasB && hasL && !hasD) || (!hasB && !hasL && hasD) -> "Half"
                (hasB && !hasL && !hasD) -> "B-Only"
                else -> "Off"
            }

            val dayCost = if (isFixedDaily) {
                calculateDailyMemberCost(b, l, d, fullMealRate, partialMealRate)
            } else {
                dayTotal * dynamicBazaarRate
            }
            accumulatedMealCost += dayCost

            MemberDailyMealLine(
                date = dm.date,
                breakfast = b,
                lunch = l,
                dinner = d,
                totalMeals = dayTotal,
                dayCost = dayCost,
                mealTypeTag = tag
            )
        }

        val totalMemberMeals = totalB + totalL + totalD
        val consumedPots = totalMemberMeals
        val remainingPots = member.potDeposits - consumedPots

        val activeMemberCount = allMembers.count { it.active }.coerceAtLeast(1)
        val totalUtilitiesAllTime = utilities.sumOf { it.amount }
        val utilityShare = if (member.active) totalUtilitiesAllTime / activeMemberCount else 0.0

        val totalCost = accumulatedMealCost + utilityShare
        val netBalance = member.cashDeposits - totalCost

        val effectiveRate = if (isFixedDaily) {
            if (totalMemberMeals > 0.0) accumulatedMealCost / totalMemberMeals else 0.0
        } else {
            dynamicBazaarRate
        }

        return MemberFullStatement(
            member = member,
            startDate = startDate,
            endDate = endDate,
            totalActiveDays = sortedMeals.size,
            calculationMode = calculationMode,
            fullMealRate = fullMealRate,
            partialMealRate = partialMealRate,
            effectiveMealRate = effectiveRate,
            totalBreakfast = totalB,
            totalLunch = totalL,
            totalDinner = totalD,
            totalMeals = totalMemberMeals,
            totalPotsConsumed = consumedPots,
            remainingPots = remainingPots,
            mealCost = accumulatedMealCost,
            utilityShare = utilityShare,
            totalCost = totalCost,
            cashDeposited = member.cashDeposits,
            netBalance = netBalance,
            dailyLines = dailyLines,
            utilities = utilities.sortedBy { it.month }
        )
    }
}
