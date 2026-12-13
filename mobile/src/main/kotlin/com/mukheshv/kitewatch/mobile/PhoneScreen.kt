// Phone UI in Compose: setup, session status, watch sync and logout.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mukheshv.kitewatch.kite.KiteSession
import java.text.DateFormat
import java.util.Date
import com.mukheshv.kitewatch.kite.R as KiteR

data class PhoneState(
    val hasCreds: Boolean = false,
    val session: KiteSession? = null,
    val sentAt: Long = 0,
    val busy: Boolean = false,
) {
    val loggedIn: Boolean get() = session?.isExpired() == false
}

@Composable
fun PhoneScreen(
    state: PhoneState,
    snackbar: SnackbarHostState,
    onSaveCreds: (key: String, secret: String) -> Unit,
    onLogin: () -> Unit,
    onResend: () -> Unit,
    onForget: () -> Unit,
) {
    Scaffold(
        containerColor = Color.White,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header()
            if (!state.hasCreds) {
                CredsCard(onSaveCreds)
            } else {
                SessionCard(state, onLogin)
                WatchCard(state, onResend)
                ForgetButton(onForget)
            }
        }
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Box(
            Modifier
                .size(44.dp)
                .background(KiteOrange, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(KiteR.drawable.ic_launcher_monochrome),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(64.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Kitewatch", style = MaterialTheme.typography.headlineSmall)
            Text("Your portfolio, on your wrist", style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
    }
}

@Composable
private fun KiteCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Hairline),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.1f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Canvas(Modifier.size(8.dp)) { drawCircle(color) }
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun PrimaryButton(text: String, busy: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = KiteOrange),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CredsCard(onSave: (String, String) -> Unit) {
    var key by rememberSaveable { mutableStateOf("") }
    var secret by rememberSaveable { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = KiteOrange,
        focusedLabelColor = KiteOrange,
        cursorColor = KiteOrange,
    )
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)

    KiteCard {
        Text("Connect your Kite app", style = MaterialTheme.typography.titleLarge)
        Text(
            "Paste the API key and secret from developers.kite.trade. They're stored encrypted on this phone only.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim() },
            label = { Text("API key") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            keyboardOptions = keyboard,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = secret,
            onValueChange = { secret = it.trim() },
            label = { Text("API secret") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            keyboardOptions = keyboard,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showSecret = !showSecret }) {
                    Text(if (showSecret) "Hide" else "Show", color = KiteOrange)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        PrimaryButton("Save", busy = false, enabled = key.isNotEmpty() && secret.isNotEmpty()) { onSave(key, secret) }
    }
}

@Composable
private fun SessionCard(state: PhoneState, onLogin: () -> Unit) {
    val s = state.session
    KiteCard {
        if (state.loggedIn && s != null) {
            StatusPill("Connected", Gain)
            Spacer(Modifier.height(4.dp))
            Text(s.userName.ifEmpty { s.userId }, style = MaterialTheme.typography.titleLarge)
            Text(
                "${s.userId} · logged in ${time(s.loginAt)} · valid till 6:00 AM",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onLogin,
                enabled = !state.busy,
                shape = CircleShape,
                border = BorderStroke(1.dp, KiteOrange.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("Log in again", color = KiteOrange, style = MaterialTheme.typography.labelLarge)
            }
        } else {
            StatusPill(if (s == null) "Not logged in" else "Session expired", KiteOrange)
            Spacer(Modifier.height(4.dp))
            Text("Log in for today", style = MaterialTheme.typography.titleLarge)
            Text(
                "Kite sessions end at 6:00 AM every day. Log in once each morning to keep your watch updated.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Log in to Kite", busy = state.busy, onClick = onLogin)
        }
    }
}

@Composable
private fun WatchCard(state: PhoneState, onResend: () -> Unit) {
    KiteCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Watch", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.sentAt == 0L) "Not synced yet" else "Last synced ${time(state.sentAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }
            val canResend = state.session != null
            TextButton(onClick = onResend, enabled = canResend) {
                Text("Resend", color = if (canResend) KiteOrange else Hairline, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ForgetButton(onForget: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    TextButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Forget API key & log out", color = MaterialTheme.colorScheme.error)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = Color.White,
            title = { Text("Forget API key?") },
            text = { Text("This logs you out on the phone and watch. You'll need to paste the key and secret again.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; onForget() }) {
                    Text("Forget", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("Cancel", color = Ink) }
            },
        )
    }
}

private fun time(millis: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))

@Preview(showBackground = true)
@Composable
private fun LoggedInPreview() = KiteTheme {
    PhoneScreen(
        PhoneState(hasCreds = true, session = KiteSession("k", "t", "AB1234", "Mukhesh", System.currentTimeMillis()), sentAt = System.currentTimeMillis()),
        remember { SnackbarHostState() }, { _, _ -> }, {}, {}, {},
    )
}

@Preview(showBackground = true)
@Composable
private fun SetupPreview() = KiteTheme {
    PhoneScreen(PhoneState(), remember { SnackbarHostState() }, { _, _ -> }, {}, {}, {})
}
