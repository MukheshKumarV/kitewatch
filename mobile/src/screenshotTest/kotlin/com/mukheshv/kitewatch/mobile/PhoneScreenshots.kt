// README screenshots for the phone app, rendered from made-up sample data.
// Regenerate with: ./gradlew :mobile:updateDebugScreenshotTest
package com.mukheshv.kitewatch.mobile

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.mukheshv.kitewatch.kite.KiteSession

@Composable
private fun Phone(state: PhoneState) = KiteTheme {
    PhoneScreen(state, remember { SnackbarHostState() }, { _, _ -> }, {}, {}, {})
}

@PreviewTest
@Preview(device = "id:pixel_8", showBackground = true)
@Composable
fun PhoneSetup() = Phone(PhoneState())

@PreviewTest
@Preview(device = "id:pixel_8", showBackground = true)
@Composable
fun PhoneLoginNeeded() = Phone(PhoneState(hasCreds = true))

@PreviewTest
@Preview(device = "id:pixel_8", showBackground = true)
@Composable
fun PhoneConnected() {
    // Logged in "now" so the session is never expired when rendered; synced at the same moment.
    val now = System.currentTimeMillis()
    Phone(PhoneState(hasCreds = true, session = KiteSession("demo", "demo", "AB1234", "Demo User", now), sentAt = now))
}
