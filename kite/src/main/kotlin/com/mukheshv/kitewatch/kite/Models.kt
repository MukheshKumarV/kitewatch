// Data shapes shared by phone and watch: Holding, Portfolio (also the cache format), KiteSession.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.kite

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.Instant
import java.time.ZoneId

/** Envelope every Kite Connect v3 response comes wrapped in. */
@Serializable
internal data class KiteResponse<T>(
    val status: String,
    val data: T? = null,
    val message: String? = null,
    @SerialName("error_type") val errorType: String? = null,
)

@Serializable
internal data class SessionData(
    @SerialName("access_token") val accessToken: String,
    @SerialName("user_id") val userId: String,
    @SerialName("user_name") val userName: String = "",
)

@Serializable
data class Holding(
    val tradingsymbol: String,
    val exchange: String,
    val quantity: Long = 0,
    @SerialName("t1_quantity") val t1Quantity: Long = 0,
    @SerialName("average_price") val averagePrice: Double = 0.0,
    @SerialName("last_price") val lastPrice: Double = 0.0,
    @SerialName("close_price") val closePrice: Double = 0.0,
    @SerialName("day_change") val dayChange: Double = 0.0,
    @SerialName("day_change_percentage") val dayChangePct: Double = 0.0,
) {
    /** Settled + T1 shares, matching what Kite shows as the holding quantity. */
    val qty: Long get() = quantity + t1Quantity
    val value: Double get() = qty * lastPrice
    val invested: Double get() = qty * averagePrice
    val pnl: Double get() = value - invested
    val pnlPct: Double get() = if (invested == 0.0) 0.0 else pnl / invested * 100
    val dayPnl: Double get() = qty * dayChange
    val key: String get() = "$exchange:$tradingsymbol"
}

/** Holdings plus totals, computed once per fetch so the UI never recomputes them. */
@Serializable
data class Portfolio(
    val holdings: List<Holding>,
    val updatedAt: Long,
) {
    @Transient val value: Double = holdings.sumOf { it.value }
    @Transient val invested: Double = holdings.sumOf { it.invested }
    @Transient val pnl: Double = value - invested
    @Transient val pnlPct: Double = if (invested == 0.0) 0.0 else pnl / invested * 100
    @Transient val dayPnl: Double = holdings.sumOf { it.dayPnl }
    @Transient val dayPnlPct: Double = (value - dayPnl).let { prev -> if (prev == 0.0) 0.0 else dayPnl / prev * 100 }

    companion object {
        fun of(holdings: List<Holding>, now: Long = System.currentTimeMillis()) =
            Portfolio(holdings.filter { it.qty > 0 }.sortedByDescending { it.value }, now)
    }
}

@Serializable
data class KiteSession(
    val apiKey: String,
    val accessToken: String,
    val userId: String,
    val userName: String,
    val loginAt: Long,
) {
    /** Kite access tokens die at 6 AM IST on the day after login. */
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean {
        val ist = ZoneId.of("Asia/Kolkata")
        val login = Instant.ofEpochMilli(loginAt).atZone(ist)
        var expiry = login.toLocalDate().atTime(6, 0).atZone(ist)
        if (!login.isBefore(expiry)) expiry = expiry.plusDays(1)
        return now >= expiry.toInstant().toEpochMilli()
    }
}
