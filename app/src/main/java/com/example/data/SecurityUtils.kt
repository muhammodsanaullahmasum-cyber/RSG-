package com.example.data

import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SecurityUtils {
    private const val SALT = "RSG_RISING_STAR_GROUP_2026_VAULT"

    fun hashPassword(plainPassword: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("$SALT:${plainPassword.trim()}".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(plainPassword: String, storedHash: String): Boolean {
        return hashPassword(plainPassword) == storedHash
    }

    fun formatCurrency(amount: Double, symbol: String = "৳"): String {
        val formatter = DecimalFormat("#,##0.##")
        val prefix = if (amount < 0) "-$symbol" else symbol
        return "$prefix${formatter.format(kotlin.math.abs(amount))}"
    }

    fun formatPlainNumber(amount: Double): String {
        val formatter = DecimalFormat("0.##")
        return formatter.format(amount)
    }

    fun currentDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun currentTimeString(): String {
        return SimpleDateFormat("hh:mm a", Locale.US).format(Date())
    }
}
