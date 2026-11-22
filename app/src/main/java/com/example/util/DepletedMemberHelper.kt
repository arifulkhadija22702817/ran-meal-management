package com.example.util

import com.example.data.model.MemberSummary
import com.example.data.model.MessSummary

data class DepletedMemberItem(
    val summary: MemberSummary,
    val isOutOfCash: Boolean,
    val isOutOfRice: Boolean
)

object DepletedMemberHelper {

    /**
     * Automatically detects members whose cash balance or rice pot stock
     * has reached 0 or gone negative so the admin can review and notify them via WhatsApp.
     */
    fun findDepletedMembers(summary: MessSummary?): List<DepletedMemberItem> {
        if (summary == null) return emptyList()

        return summary.memberSummaries.mapNotNull { memSummary ->
            val isOutOfCash = memSummary.netBalance <= 0.0 || memSummary.member.cashDeposits <= 0.0
            val isOutOfRice = memSummary.remainingPots <= 0.0 || memSummary.member.potDeposits <= 0.0
            val hasDebt = memSummary.netBalance < 0.0 || memSummary.remainingPots < 0.0
            val needsAttention = (memSummary.member.active && (isOutOfCash || isOutOfRice)) || hasDebt

            if (needsAttention) {
                DepletedMemberItem(
                    summary = memSummary,
                    isOutOfCash = isOutOfCash,
                    isOutOfRice = isOutOfRice
                )
            } else {
                null
            }
        }.sortedWith(
            compareByDescending<DepletedMemberItem> { it.isOutOfCash && it.isOutOfRice }
                .thenBy { it.summary.netBalance }
                .thenBy { it.summary.remainingPots }
                .thenBy { it.summary.member.name.lowercase() }
        )
    }
}
