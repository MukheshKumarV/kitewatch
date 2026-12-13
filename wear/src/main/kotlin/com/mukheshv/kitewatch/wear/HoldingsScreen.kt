// Watch UI: bezel ring, day P&L summary, session blocks, holdings list.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.wear

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.ui.tooling.preview.WearPreviewLargeRound
import com.mukheshv.kitewatch.kite.Fmt
import com.mukheshv.kitewatch.kite.Holding
import com.mukheshv.kitewatch.kite.Portfolio
import java.text.DateFormat
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

private val Gain = Color(0xFF4CAF50)
private val Loss = Color(0xFFEF5350)
private val Flat = Color(0xFF9E9E9E)
private fun tone(v: Double) = when {
    Fmt.isFlat(v) -> Flat
    v < 0 -> Loss
    else -> Gain
}

@Composable
fun HoldingsScreen(
    state: UiState,
    onRefresh: () -> Unit,
    now: ZonedDateTime = ZonedDateTime.now(Ist), // overridable so previews/screenshots are deterministic
    listState: TransformingLazyColumnState = rememberTransformingLazyColumnState(),
) {
    val portfolio = state.portfolio
    // Day-P&L ring hugging the bezel; drawn over the scaffold so it stays fixed while the list scrolls.
    val ring = portfolio?.dayPnl?.takeUnless { Fmt.isFlat(it) }?.let { tone(it) }
    ScreenScaffold(
        scrollState = listState,
        modifier = Modifier.drawWithContent {
            drawContent()
            if (ring != null) {
                val stroke = 3.dp.toPx()
                drawCircle(ring, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "summary") { Summary(portfolio, state.status, now) }
            if (portfolio != null) {
                items(portfolio.holdings, key = { it.key }) { HoldingRow(it) }
            }
            item(key = "refresh") {
                Button(onClick = onRefresh, modifier = Modifier.padding(top = 8.dp)) { Text("Refresh") }
            }
        }
    }
}

/** Landing view: fills the first screen. Day P&L dominates; overall P&L, invested and freshness sit below. */
@Composable
private fun Summary(p: Portfolio?, status: Status, now: ZonedDateTime) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    Column(
        Modifier
            .fillMaxWidth()
            .height(screenHeight * 0.8f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            (p?.let { dayLabel(it.dayPnl, now) } ?: "Today").uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = muted,
        )
        BasicText(
            text = p?.let { Fmt.signedRupees(it.dayPnl) } ?: "—",
            style = MaterialTheme.typography.displayLarge.copy(
                color = p?.let { tone(it.dayPnl) } ?: MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 44.sp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        if (p != null) {
            Text(Fmt.pct(p.dayPnlPct), style = MaterialTheme.typography.titleMedium, color = tone(p.dayPnl))
            SessionBlocks(sessionHoursElapsed(now), muted, Modifier.padding(vertical = 8.dp))
            Text(
                "Total ${Fmt.signedCompact(p.pnl)} · ${Fmt.pct(p.pnlPct)}",
                style = MaterialTheme.typography.bodyMedium,
                color = tone(p.pnl),
            )
            Text("Invested ${Fmt.compact(p.invested)}", style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        StatusLine(status, p?.updatedAt)
    }
}

internal val Ist: ZoneId = ZoneId.of("Asia/Kolkata")
private val MarketOpen: LocalTime = LocalTime.of(9, 15)
private val MarketClose: LocalTime = LocalTime.of(15, 30)

private const val SessionHours = 7 // 9, 10, 11, 12, 1, 2, 3 o'clock

/** Trading hours started so far: 0 before the bell, all 7 after close and on weekends. */
private fun sessionHoursElapsed(now: ZonedDateTime): Int {
    val t = now.toLocalTime()
    return when {
        now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY -> SessionHours
        t < MarketOpen -> 0
        t >= MarketClose -> SessionHours
        else -> (t.hour - 8).coerceIn(1, SessionHours)
    }
}

/** One block per trading hour, filling as the session progresses. Static: redrawn only on refresh. */
@Composable
private fun SessionBlocks(filled: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 84.dp, height = 4.dp)) {
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (SessionHours - 1)) / SessionHours
        val radius = CornerRadius(size.height / 2)
        repeat(SessionHours) { i ->
            drawRoundRect(
                color = if (i < filled) color else color.copy(alpha = 0.25f),
                topLeft = Offset(i * (w + gap), 0f),
                size = Size(w, size.height),
                cornerRadius = radius,
            )
        }
    }
}

/** Says which session the day figure belongs to, so ₹0 pre-open or a weekend number never looks wrong. */
private fun dayLabel(dayPnl: Double, now: ZonedDateTime): String {
    val t = now.toLocalTime()
    return when {
        now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY -> "Last session"
        t < MarketOpen -> if (Fmt.isFlat(dayPnl)) "Opens 9:15" else "Last session"
        t >= MarketClose -> "Today · closed"
        else -> "Today"
    }
}

@Composable
private fun StatusLine(status: Status, updatedAt: Long?) {
    val text = when (status) {
        Status.Loading -> "Updating…"
        is Status.NeedsLogin -> if (status.expired) "Session expired · log in on phone" else "Log in on phone"
        is Status.Error -> status.message + (updatedAt?.let { " · ${time(it)}" } ?: "")
        Status.Idle -> updatedAt?.let { "Updated ${time(it)}" } ?: ""
    }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (status is Status.Error || status is Status.NeedsLogin) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
    )
}

@Composable
private fun HoldingRow(h: Holding) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                h.tradingsymbol,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(Fmt.pct(h.dayChangePct), style = MaterialTheme.typography.labelMedium, color = tone(h.dayChange))
        }
        Row {
            Text(
                "${h.qty} × ${Fmt.price(h.lastPrice)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(Fmt.signedRupees(h.pnl), style = MaterialTheme.typography.bodySmall, color = tone(h.pnl))
        }
    }
}

private fun time(millis: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))

@WearPreviewLargeRound
@Composable
private fun HoldingsPreview() {
    val p = remember {
        Portfolio.of(
            listOf(
                Holding("RELIANCE", "NSE", 12, 0, 2410.0, 2875.4, 2850.0, 25.4, 0.89),
                Holding("TCS", "NSE", 5, 0, 3900.0, 3712.15, 3760.0, -47.85, -1.27),
                Holding("HDFCBANK", "NSE", 20, 0, 1520.0, 1688.0, 1680.5, 7.5, 0.45),
            ),
        )
    }
    MaterialTheme { HoldingsScreen(UiState(p), onRefresh = {}) }
}
