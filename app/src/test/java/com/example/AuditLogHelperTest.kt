package com.example

import com.example.data.model.AuditLog
import com.example.util.AuditCategoryFilter
import com.example.util.AuditLogHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditLogHelperTest {

    @Test
    fun `filterMemberVisibleLogs hides admin auth, password, OTP, and loan logs`() {
        val logs = listOf(
            AuditLog(id = "1", action = "EDIT_MEAL", details = "Rahim — 2026-11-21 (সকাল: বন্ধ (০) ➔ ফুল (১))"),
            AuditLog(id = "2", action = "ADD_CASH_DEPOSIT", details = "Karim — টাকা জমা: +৳500"),
            AuditLog(id = "3", action = "ADMIN_CREDENTIALS_LOGIN", details = "Manager logged in"),
            AuditLog(id = "4", action = "CHANGE_ADMIN_PASSWORD", details = "Password updated"),
            AuditLog(id = "5", action = "ADMIN_OTP_VERIFIED", details = "OTP verified"),
            AuditLog(id = "6", action = "ADD_LOAN", details = "Secret loan to friend"),
            AuditLog(id = "7", action = "RECOVER_ADMIN_PASSWORD", details = "Recovery"),
            AuditLog(id = "8", action = "DELETE_MEMBER", details = "Sabbir — সদস্য তালিকা থেকে ডিলিট করা হয়েছে")
        )

        val visible = AuditLogHelper.filterMemberVisibleLogs(logs)
        assertEquals(listOf("1", "2", "8"), visible.map { it.id })
        assertFalse(visible.any { it.action.contains("PASSWORD") || it.action.contains("OTP") || it.action.contains("LOAN") })
    }

    @Test
    fun `filterLogs filters accurately by category and member name query`() {
        val logs = listOf(
            AuditLog(id = "1", action = "EDIT_MEAL", details = "Rahim Mia — 2026-11-21 (দুপুর: বন্ধ (০) ➔ ফুল (১))", performedBy = "Manager"),
            AuditLog(id = "2", action = "EDIT_MEAL", details = "Karim Uddin — 2026-11-21 (রাত: ফুল (১) ➔ বন্ধ (০))", performedBy = "Manager"),
            AuditLog(id = "3", action = "ADD_CASH_DEPOSIT", details = "Rahim Mia — টাকা জমা: +৳1000", performedBy = "Manager"),
            AuditLog(id = "4", action = "ADD_RICE_DEPOSIT", details = "Sabbir Ahmed — চাউল জমা: +5.0 পট", performedBy = "Manager"),
            AuditLog(id = "5", action = "ADD_EXPENSE", details = "Fish Bazaar ৳450 • বাজারকারী: Rahim Mia", performedBy = "Manager"),
            AuditLog(id = "6", action = "RESET_ALL_DATA", details = "Mess data reset & backed up", performedBy = "Manager")
        )

        val mealsOnly = AuditLogHelper.filterLogs(logs, AuditCategoryFilter.MEALS, "")
        assertEquals(listOf("1", "2"), mealsOnly.map { it.id })

        val rahimAll = AuditLogHelper.filterLogs(logs, AuditCategoryFilter.ALL, "rahim")
        assertEquals(listOf("1", "3", "5"), rahimAll.map { it.id })

        val rahimDeposits = AuditLogHelper.filterLogs(logs, AuditCategoryFilter.DEPOSITS, "Rahim")
        assertEquals(listOf("3"), rahimDeposits.map { it.id })

        val sabbirRice = AuditLogHelper.filterLogs(logs, AuditCategoryFilter.DEPOSITS, "sabbir")
        assertEquals(listOf("4"), sabbirRice.map { it.id })

        val systemLogs = AuditLogHelper.filterLogs(logs, AuditCategoryFilter.SYSTEM, "")
        assertEquals(listOf("6"), systemLogs.map { it.id })
    }

    @Test
    fun `meal count labels format cleanly in Bengali and English`() {
        assertEquals("বন্ধ (০)", AuditLogHelper.formatMealCountLabel(0.0, true))
        assertEquals("হাফ (০.৫)", AuditLogHelper.formatMealCountLabel(0.5, true))
        assertEquals("ফুল (১)", AuditLogHelper.formatMealCountLabel(1.0, true))
        assertEquals("Full (1)", AuditLogHelper.formatMealCountLabel(1.0, false))
        assertTrue(AuditLogHelper.actionDisplayLabel("EDIT_MEAL", true).isNotBlank())
    }
}
