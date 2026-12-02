package com.example.util

import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CurrencyFormatter {
    private val decimalFormat = DecimalFormat("#,##0.##")
    private val exactFormat = DecimalFormat("#,##0.00")

    fun fromBdt(amountBdt: Double, target: CurrencyCode): Double =
        amountBdt * target.rateFromBdt

    fun toBdt(amountInCurrency: Double, source: CurrencyCode): Double =
        if (source.rateFromBdt == 0.0) amountInCurrency else amountInCurrency / source.rateFromBdt

    fun format(amountBdt: Double, currency: CurrencyCode, showDecimals: Boolean = false): String {
        val converted = fromBdt(amountBdt, currency)
        val absVal = kotlin.math.abs(converted)
        val formatted = if (showDecimals || (currency != CurrencyCode.BDT && absVal > 0 && absVal < 100)) {
            exactFormat.format(absVal)
        } else {
            decimalFormat.format(absVal)
        }
        val sign = if (converted < -0.001) "-" else ""
        return "$sign${currency.symbol} $formatted"
    }

    fun maskAmount(currency: CurrencyCode): String = "${currency.symbol} •••••"

    fun formatOrMask(
        amountBdt: Double,
        currency: CurrencyCode,
        masked: Boolean,
        showDecimals: Boolean = false
    ): String = if (masked) maskAmount(currency) else format(amountBdt, currency, showDecimals)

    fun formatRaw(amountInCurrency: Double, currency: CurrencyCode): String {
        val formatted = decimalFormat.format(kotlin.math.abs(amountInCurrency))
        val sign = if (amountInCurrency < -0.001) "-" else ""
        return "$sign${currency.symbol} $formatted"
    }

    fun formatDateTime(millis: Long, lang: AppLanguage): String {
        val locale = if (lang == AppLanguage.BN) Locale("bn", "BD") else Locale.ENGLISH
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", locale).format(Date(millis))
    }

    fun formatDate(millis: Long, lang: AppLanguage): String {
        val locale = if (lang == AppLanguage.BN) Locale("bn", "BD") else Locale.ENGLISH
        return SimpleDateFormat("dd MMM yyyy", locale).format(Date(millis))
    }
}
