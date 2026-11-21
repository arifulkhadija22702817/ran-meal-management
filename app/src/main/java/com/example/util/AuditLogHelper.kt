package com.example.util

import com.example.data.model.AuditLog

enum class AuditCategoryFilter(val bnLabel: String, val enLabel: String) {
    ALL("সব আপডেট", "All"),
    MEALS("মিল", "Meals"),
    DEPOSITS("জমা ও চাউল", "Cash & Rice"),
    MEMBERS("সদস্য", "Members"),
    BAZAAR("বাজার", "Bazaar"),
    UTILITY_EGG("ইউটিলিটি", "Utilities"),
    SYSTEM("রিসেট ও সিস্টেম", "Reset & Admin")
}

object AuditLogHelper {

    private val SENSITIVE_OR_INTERNAL_ACTIONS = setOf(
        "ADMIN_CREDENTIALS_LOGIN",
        "ADMIN_OTP_VERIFIED",
        "SET_INITIAL_ADMIN_PASSWORD",
        "CHANGE_ADMIN_PASSWORD",
        "RECOVER_ADMIN_PASSWORD",
        "CLAIM_INITIAL_ADMIN"
    )

    /**
     * Filters out private admin auth/password/OTP actions and any loan keywords so
     * regular members can transparently inspect mess updates (with member name & timestamp).
     */
    fun filterMemberVisibleLogs(logs: List<AuditLog>): List<AuditLog> {
        return logs.filter { log ->
            val act = log.action.trim().uppercase()
            act !in SENSITIVE_OR_INTERNAL_ACTIONS && !act.contains("LOAN")
        }
    }

    fun filterLogs(
        logs: List<AuditLog>,
        category: AuditCategoryFilter,
        query: String
    ): List<AuditLog> {
        val byCategory = when (category) {
            AuditCategoryFilter.ALL -> logs
            AuditCategoryFilter.MEALS -> logs.filter { it.action.contains("MEAL", ignoreCase = true) }
            AuditCategoryFilter.DEPOSITS -> logs.filter {
                it.action.contains("DEPOSIT", ignoreCase = true) ||
                    it.action.contains("CASH", ignoreCase = true) ||
                    it.action.contains("RICE", ignoreCase = true)
            }
            AuditCategoryFilter.MEMBERS -> logs.filter { it.action.contains("MEMBER", ignoreCase = true) }
            AuditCategoryFilter.BAZAAR -> logs.filter { it.action.contains("EXPENSE", ignoreCase = true) }
            AuditCategoryFilter.UTILITY_EGG -> logs.filter {
                it.action.contains("UTILITY", ignoreCase = true) || it.action.contains("EGG", ignoreCase = true)
            }
            AuditCategoryFilter.SYSTEM -> logs.filter {
                it.action.contains("RESET", ignoreCase = true) ||
                    it.action.contains("BACKUP", ignoreCase = true) ||
                    it.action.contains("ADMIN", ignoreCase = true) ||
                    it.action.contains("CALC", ignoreCase = true) ||
                    it.action.contains("TRANSFER", ignoreCase = true)
            }
        }

        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return byCategory

        return byCategory.filter { log ->
            log.details.contains(cleanQuery, ignoreCase = true) ||
                log.action.contains(cleanQuery, ignoreCase = true) ||
                log.performedBy.contains(cleanQuery, ignoreCase = true)
        }
    }

    fun actionDisplayLabel(action: String, isBengali: Boolean): String {
        return when (action.trim().uppercase()) {
            "EDIT_MEAL" -> if (isBengali) "মিল আপডেট" else "Meal Update"
            "COPY_MEALS" -> if (isBengali) "মিল কপি" else "Meals Copied"
            "ADD_CASH_DEPOSIT" -> if (isBengali) "টাকা জমা" else "Cash Deposit"
            "ADD_RICE_DEPOSIT" -> if (isBengali) "চাউল জমা" else "Rice Deposit"
            "ADD_MEMBER" -> if (isBengali) "নতুন সদস্য" else "New Member"
            "EDIT_MEMBER" -> if (isBengali) "সদস্য আপডেট" else "Member Edit"
            "DELETE_MEMBER" -> if (isBengali) "সদস্য ডিলিট" else "Member Deleted"
            "ADD_EXPENSE" -> if (isBengali) "নতুন বাজার" else "Bazaar Added"
            "EDIT_EXPENSE" -> if (isBengali) "বাজার আপডেট" else "Bazaar Edit"
            "DELETE_EXPENSE" -> if (isBengali) "বাজার ডিলিট" else "Bazaar Deleted"
            "ADD_UTILITY" -> if (isBengali) "ইউটিলিটি যোগ" else "Utility Added"
            "EDIT_UTILITY" -> if (isBengali) "ইউটিলিটি আপডেট" else "Utility Edit"
            "DELETE_UTILITY" -> if (isBengali) "ইউটিলিটি ডিলিট" else "Utility Deleted"
            "ADD_EGG_RECORD" -> if (isBengali) "ডিম যোগ" else "Egg Added"
            "EDIT_EGG_RECORD" -> if (isBengali) "ডিম আপডেট" else "Egg Edit"
            "DELETE_EGG_RECORD" -> if (isBengali) "ডিম ডিলিট" else "Egg Deleted"
            "UPDATE_CALC_MODE" -> if (isBengali) "হিসাব পদ্ধতি" else "Calc Mode"
            "UPDATE_CALC_RATES" -> if (isBengali) "মিল রেট" else "Meal Rates"
            "CREATE_BACKUP" -> if (isBengali) "ক্লাউড ব্যাকআপ" else "Cloud Backup"
            "RESET_ALL_DATA" -> if (isBengali) "ডাটা রিসেট" else "Data Reset"
            "RESTORE_BACKUP" -> if (isBengali) "ব্যাকআপ রিস্টোর" else "Restore Backup"
            "TRANSFER_ADMIN" -> if (isBengali) "ম্যানেজার হস্তান্তর" else "Admin Handover"
            else -> action
        }
    }

    fun formatMealCountLabel(value: Double, isBengali: Boolean): String {
        return when {
            value <= 0.0 -> if (isBengali) "বন্ধ (০)" else "OFF (0)"
            value <= 0.5 -> if (isBengali) "হাফ (০.৫)" else "Half (0.5)"
            else -> if (isBengali) "ফুল (১)" else "Full (1)"
        }
    }

    fun formatMealTypeLabel(mealType: String, isBengali: Boolean): String {
        return when (mealType.lowercase()) {
            "b" -> if (isBengali) "সকাল" else "Breakfast"
            "l" -> if (isBengali) "দুপুর" else "Lunch"
            "d" -> if (isBengali) "রাত" else "Dinner"
            else -> mealType
        }
    }
}
