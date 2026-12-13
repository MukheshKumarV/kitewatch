// Rupee and percentage formatting for the UI (Indian grouping, lakh/crore short form).
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.kite

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Indian-grouped money formatting (₹1,23,456). Main-thread use only; NumberFormat isn't thread-safe. */
object Fmt {
    private val inr = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).apply {
        maximumFractionDigits = 0
    }
    private val price = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    fun rupees(v: Double) = "₹" + inr.format(v)

    fun signedRupees(v: Double) = sign(v) + "₹" + inr.format(abs(v))

    /** Lakh/crore short form for narrow lines: ₹12,345 · ₹11.23L · ₹1.05Cr. */
    fun compact(v: Double): String {
        val a = abs(v)
        return when {
            a >= 1e7 -> "₹" + String.format(Locale.US, "%.2fCr", a / 1e7)
            a >= 1e5 -> "₹" + String.format(Locale.US, "%.2fL", a / 1e5)
            else -> "₹" + inr.format(a)
        }
    }

    fun signedCompact(v: Double) = sign(v) + compact(v)

    fun price(v: Double): String = price.format(v)

    fun pct(v: Double) = sign(v, epsilon = 0.005) + String.format(Locale.US, "%.2f%%", abs(v))

    /** Under half a rupee counts as flat: no sign, so ₹0 never reads as a gain. */
    fun isFlat(v: Double) = abs(v) < 0.5

    private fun sign(v: Double, epsilon: Double = 0.5) = when {
        v <= -epsilon -> "−"
        v >= epsilon -> "+"
        else -> ""
    }
}
