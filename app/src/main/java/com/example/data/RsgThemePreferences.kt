package com.example.data

import android.content.Context
import com.example.ui.theme.RsgAppTheme

object RsgThemePreferences {
    private const val PREFS_NAME = "rsg_app_theme_prefs"
    private const val KEY_SELECTED_THEME_ID = "selected_theme_id"

    private const val KEY_PD_ELIGIBLE_BASIS = "pd_eligible_investment_basis"

    fun getSelectedTheme(context: Context, memberId: String? = null): RsgAppTheme {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val userSpecificKey = if (!memberId.isNullOrBlank()) "selected_theme_id_${memberId.trim()}" else null
            val id = (userSpecificKey?.let { prefs.getString(it, null) })
                ?: prefs.getString(KEY_SELECTED_THEME_ID, RsgAppTheme.BLACK_VOID.id)
            RsgAppTheme.fromId(id)
        } catch (_: Exception) {
            RsgAppTheme.BLACK_VOID
        }
    }

    fun setSelectedTheme(context: Context, theme: RsgAppTheme, memberId: String? = null) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit().putString(KEY_SELECTED_THEME_ID, theme.id)
            if (!memberId.isNullOrBlank()) {
                editor.putString("selected_theme_id_${memberId.trim()}", theme.id)
            }
            editor.apply()
        } catch (_: Exception) {
        }
    }

    fun getPdEligibleBasis(context: Context): String {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString(KEY_PD_ELIGIBLE_BASIS, ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED)
                ?.takeIf { it.isNotBlank() }
                ?: ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED
        } catch (_: Exception) {
            ProfitDistributionConstants.BASIS_VERIFIED_DEPOSITED
        }
    }

    fun setPdEligibleBasis(context: Context, basis: String) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_PD_ELIGIBLE_BASIS, basis).apply()
        } catch (_: Exception) {
        }
    }
}
