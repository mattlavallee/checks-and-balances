package io.github.mattlavallee.checksandbalances.core

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate

class Preferences(private val activity: Activity) {
    private val prefKey = "io.github.mattlavallee.checksandbalances.settings"
    private val defaultTheme = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    private val themeKey = "theme"
    private val accountSortField = "accountSort"
    private val transactionSortField = "transactionSort"
    private val fromCurrencyCodeKey = "fromCurrencyCode"
    private val toCurrencyCodeKey = "toCurrencyCode"
    private val defaultLightNegativeColor = "#BA1A1A"
    private val defaultDarkNegativeColor = "#FFB4AB"

    private val defaultLightPositiveColor = "#181C21"
    private val defaultDarkPositiveColor = "#E0E2EA"

    val preferences: SharedPreferences

    init {
        preferences = activity.getSharedPreferences(prefKey, Context.MODE_PRIVATE)
    }

    private fun isDarkMode(): Boolean {
        return when (this.getTheme()) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> {
                val nightModeFlags = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightModeFlags == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private fun getDefaultPositiveColor(): String {
        return if (isDarkMode()) this.defaultDarkPositiveColor else this.defaultLightPositiveColor
    }

    private fun getDefaultNegativeColor(): String {
        return if (isDarkMode()) this.defaultDarkNegativeColor else this.defaultLightNegativeColor
    }

    fun getTheme(): Int {
        return preferences.getInt(themeKey, defaultTheme)
    }

    fun setTheme(newTheme: Int) {
        with(preferences.edit()) {
            putInt(themeKey, newTheme)
            apply()
        }
    }

    fun getAccountSortField(): Int {
        return preferences.getInt(accountSortField, AccountSortFields.Name.id)
    }

    fun setAccountSortField(sortField: Int) {
        with(preferences.edit()) {
            putInt(accountSortField, sortField)
            apply()
        }
    }

    fun getTransactionSortField(): Int {
        return preferences.getInt(transactionSortField, TransactionSortFields.Date.id)
    }

    fun setTransactionSortField(sortField: Int) {
        with(preferences.edit()) {
            putInt(transactionSortField, sortField)
            apply()
        }
    }

    fun getPositiveColor(): String {
        val defaultPositive = this.getDefaultPositiveColor()
        return preferences.getString(Constants.positiveColorKey, defaultPositive) ?: defaultPositive
    }

    fun getNegativeColor(): String {
        val defaultNegative = this.getDefaultNegativeColor()
        val negColor = preferences.getString(Constants.negativeColorKey, defaultNegative) ?: defaultNegative
        if (negColor.equals(this.defaultDarkPositiveColor, ignoreCase = true) && !isDarkMode()) {
            return this.defaultLightPositiveColor
        } else if (negColor.equals(this.defaultLightPositiveColor, ignoreCase = true) && isDarkMode()) {
            return this.defaultDarkPositiveColor
        }
        return negColor
    }

    fun setColor(colorKey: String, color: String) {
        var savedColor: String? = color
        if (colorKey == Constants.positiveColorKey && savedColor.equals(this.getDefaultPositiveColor(), ignoreCase = true)) {
            savedColor = null
        } else if (colorKey == Constants.negativeColorKey && savedColor.equals(this.getDefaultNegativeColor(), ignoreCase = true)) {
            savedColor = null
        }
        with(preferences.edit()) {
            putString(colorKey, savedColor)
            apply()
        }
    }

    fun getFromCurrencyCode(): String? {
        return preferences.getString(fromCurrencyCodeKey, null)
    }

    fun setFromCurrencyCode(currencyCode: String) {
        with(preferences.edit()) {
            putString(fromCurrencyCodeKey, currencyCode)
            apply()
        }
    }

    fun getToCurrencyCode(): String? {
        return preferences.getString(toCurrencyCodeKey, null)
    }

    fun setToCurrencyCode(currencyCode: String) {
        with(preferences.edit()) {
            putString(toCurrencyCodeKey, currencyCode)
            apply()
        }
    }
}