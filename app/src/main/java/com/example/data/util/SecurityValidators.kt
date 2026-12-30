package com.example.data.util

import com.example.data.model.MonthlyMenuLockState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object SecurityValidators {
    private val MOBILE_REGEX = Regex("^[6-9][0-9]{9}$")
    private val UPI_REGEX = Regex("^[a-zA-Z0-9._-]{2,256}@[a-zA-Z]{2,64}$")
    private val FSSAI_REGEX = Regex("^[0-9]{14}$")
    private val GST_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    private val UTR_REGEX = Regex("^[0-9]{12}$")

    fun isValidMobile(mobile: String): Boolean = MOBILE_REGEX.matches(mobile.trim())
    fun isValidUpi(upi: String): Boolean = UPI_REGEX.matches(upi.trim())
    fun isValidFssai(fssai: String): Boolean = FSSAI_REGEX.matches(fssai.trim())
    fun isValidGst(gst: String): Boolean = GST_REGEX.matches(gst.trim().uppercase(Locale.US))
    fun isValidIfsc(ifsc: String): Boolean = IFSC_REGEX.matches(ifsc.trim().uppercase(Locale.US))
    fun isValidUtr(utr: String): Boolean = UTR_REGEX.matches(utr.trim())

    fun maskAccountNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) digits.takeLast(4) else "0000"
    }

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun computeMonthlyMenuLockState(
        lastMenuChangeMonth: String,
        lastMenuChangeAction: String,
    ): MonthlyMenuLockState {
        val now = Calendar.getInstance()
        val currentKey = currentMonthKey()
        val monthFormatter = SimpleDateFormat("MMMM yyyy", Locale.US)
        val currentLabel = monthFormatter.format(now.time)

        val nextMonth = Calendar.getInstance().apply {
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val nextFormatter = SimpleDateFormat("d MMM yyyy", Locale.US)
        val nextWindow = nextFormatter.format(nextMonth.time)

        val canModify = lastMenuChangeMonth != currentKey
        return MonthlyMenuLockState(
            currentMonthKey = currentKey,
            currentMonthLabel = currentLabel,
            nextWindowDateLabel = nextWindow,
            canModifyThisMonth = canModify,
            lastActionSummary = if (lastMenuChangeAction.isBlank()) {
                "1 menu change available for $currentLabel"
            } else {
                lastMenuChangeAction
            },
        )
    }

    fun formatRupees(amount: Double): String = "₹${String.format(Locale.US, "%.2f", amount)}"

    fun formatTimeAgo(timestampMillis: Long): String {
        val diffSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60 -> "Just now"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            diffSec < 86400 -> "${diffSec / 3600}h ago"
            else -> "${diffSec / 86400}d ago"
        }
    }
}
