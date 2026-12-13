// README screenshots for the watch, rendered from made-up sample data (never a real portfolio).
// Regenerate with: ./gradlew :wear:updateDebugScreenshotTest
package com.mukheshv.kitewatch.wear

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.MaterialTheme
import com.android.tools.screenshot.PreviewTest
import com.mukheshv.kitewatch.kite.Holding
import com.mukheshv.kitewatch.kite.Portfolio
import java.time.ZonedDateTime

private fun at(hour: Int, minute: Int): ZonedDateTime = ZonedDateTime.of(2026, 11, 24, hour, minute, 0, 0, Ist) // a Tuesday

private fun sample(dayScale: Double, updated: ZonedDateTime) = Portfolio.of(
    listOf(
        Holding("RELIANCE", "NSE", 40, 0, 2410.0, 2875.40, 2850.0, 25.40 * dayScale, 0.89 * dayScale),
        Holding("HDFCBANK", "NSE", 60, 0, 1520.0, 1688.00, 1680.5, 7.50 * dayScale, 0.45 * dayScale),
        Holding("TCS", "NSE", 15, 0, 3900.0, 3712.15, 3760.0, -47.85 * dayScale, -1.27 * dayScale),
        Holding("INFY", "NSE", 35, 0, 1410.0, 1562.30, 1540.0, 22.30 * dayScale, 1.45 * dayScale),
        Holding("ITC", "NSE", 120, 0, 402.0, 468.75, 466.1, 2.65 * dayScale, 0.57 * dayScale),
        Holding("TATAMOTORS", "NSE", 50, 0, 790.0, 742.10, 751.0, -8.90 * dayScale, -1.19 * dayScale),
        Holding("BHARTIARTL", "NSE", 25, 0, 1180.0, 1622.50, 1601.0, 21.50 * dayScale, 1.34 * dayScale),
    ),
    now = updated.toInstant().toEpochMilli(),
)

@Composable
private fun Watch(portfolio: Portfolio, now: ZonedDateTime, anchor: Int = 0) = MaterialTheme {
    HoldingsScreen(
        UiState(portfolio),
        onRefresh = {},
        now = now,
        listState = rememberTransformingLazyColumnState(initialAnchorItemIndex = anchor),
    )
}

@PreviewTest
@Preview(device = "id:wearos_large_round", showSystemUi = true, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun WatchGreenDay() = Watch(sample(1.0, at(11, 38)), at(11, 40))

@PreviewTest
@Preview(device = "id:wearos_large_round", showSystemUi = true, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun WatchRedDay() = Watch(sample(-1.6, at(14, 5)), at(14, 6))

@PreviewTest
@Preview(device = "id:wearos_large_round", showSystemUi = true, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun WatchPreOpen() = Watch(sample(0.0, at(8, 50)), at(8, 52))

@PreviewTest
@Preview(device = "id:wearos_large_round", showSystemUi = true, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun WatchHoldings() = Watch(sample(1.0, at(11, 38)), at(11, 40), anchor = 3)
