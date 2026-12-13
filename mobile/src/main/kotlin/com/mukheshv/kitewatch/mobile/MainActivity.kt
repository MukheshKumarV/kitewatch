// Phone app entry point: owns credentials, runs login, syncs the session to the watch.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.mobile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.mukheshv.kitewatch.kite.KiteApi
import com.mukheshv.kitewatch.kite.KiteSession
import com.mukheshv.kitewatch.kite.SecretStore
import com.mukheshv.kitewatch.kite.SessionStore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Phone side: holds the API key/secret, runs the daily Kite login, and pushes the
 * resulting session to the watch over the Wearable Data Layer.
 */
class MainActivity : ComponentActivity() {

    private val creds by lazy { SecretStore(this, "creds") }
    private val sessions by lazy { SessionStore(this) }
    private val syncPrefs by lazy { getSharedPreferences("sync", MODE_PRIVATE) }

    private var state by mutableStateOf(PhoneState())
    private val snackbar = SnackbarHostState()

    private val login = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val token = result.data?.getStringExtra(LoginActivity.EXTRA_REQUEST_TOKEN)
        if (token == null) notify("Login cancelled") else exchange(token)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
            navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
        )
        super.onCreate(savedInstanceState)
        setContent {
            KiteTheme {
                PhoneScreen(
                    state = state,
                    snackbar = snackbar,
                    onSaveCreds = ::saveCreds,
                    onLogin = ::startLogin,
                    onResend = { lifecycleScope.launch { sync(sessions.load()) } },
                    onForget = ::forget,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reload() // session may have expired while we were in the background
    }

    private fun reload() {
        state = PhoneState(
            hasCreds = creds.get(API_KEY) != null && creds.get(API_SECRET) != null,
            session = sessions.load(),
            sentAt = syncPrefs.getLong(SENT_AT, 0),
        )
    }

    private fun saveCreds(key: String, secret: String) {
        creds.put(API_KEY, key)
        creds.put(API_SECRET, secret)
        reload()
    }

    private fun startLogin() {
        val key = creds.get(API_KEY) ?: return
        login.launch(Intent(this, LoginActivity::class.java).putExtra(LoginActivity.EXTRA_API_KEY, key))
    }

    private fun exchange(requestToken: String) {
        val apiKey = creds.get(API_KEY) ?: return
        val apiSecret = creds.get(API_SECRET) ?: return
        state = state.copy(busy = true)
        lifecycleScope.launch {
            try {
                val session = KiteApi.createSession(apiKey, requestToken, apiSecret)
                sessions.save(session)
                sync(session)
            } catch (e: Exception) {
                notify("Login failed: ${e.message}")
            } finally {
                reload()
            }
        }
    }

    private fun forget() {
        creds.put(API_KEY, null)
        creds.put(API_SECRET, null)
        sessions.save(null)
        syncPrefs.edit().remove(SENT_AT).apply()
        lifecycleScope.launch { runCatching { pushToWatch(null) } }
        reload()
    }

    private suspend fun sync(session: KiteSession?) {
        runCatching { pushToWatch(session) }
            .onSuccess {
                syncPrefs.edit().putLong(SENT_AT, System.currentTimeMillis()).apply()
                reload()
                notify("Synced to watch")
            }
            .onFailure { notify("Couldn't reach watch: ${it.message}") }
    }

    private suspend fun pushToWatch(session: KiteSession?) {
        val req = PutDataMapRequest.create(SessionStore.DATA_PATH).apply {
            dataMap.putString(
                SessionStore.DATA_KEY,
                session?.let { KiteApi.json.encodeToString(KiteSession.serializer(), it) }.orEmpty(),
            )
            dataMap.putLong("sentAt", System.currentTimeMillis()) // forces a change event on resend
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(this).putDataItem(req).await()
    }

    private fun notify(message: String) {
        lifecycleScope.launch { snackbar.showSnackbar(message) }
    }

    private companion object {
        const val API_KEY = "api_key"
        const val API_SECRET = "api_secret"
        const val SENT_AT = "sent_at"
    }
}
