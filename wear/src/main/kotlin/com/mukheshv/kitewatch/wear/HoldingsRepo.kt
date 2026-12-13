// Watch data source: cache-first holdings, refresh rules, session lookup.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.wear

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.mukheshv.kitewatch.kite.KiteApi
import com.mukheshv.kitewatch.kite.KiteException
import com.mukheshv.kitewatch.kite.KiteSession
import com.mukheshv.kitewatch.kite.Portfolio
import com.mukheshv.kitewatch.kite.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface Status {
    data object Idle : Status
    data object Loading : Status
    data class NeedsLogin(val expired: Boolean) : Status
    data class Error(val message: String) : Status
}

data class UiState(
    val portfolio: Portfolio? = null,
    val status: Status = Status.Idle,
)

/**
 * Cache-first holdings: the last fetch is read from disk and shown immediately,
 * then refreshed from Kite in the background.
 */
object HoldingsRepo {
    private const val STALE_MS = 60_000L

    private val scope = MainScope()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private var cacheLoaded = false
    private var refreshing = false

    fun onVisible(context: Context) {
        val app = context.applicationContext
        scope.launch {
            if (!cacheLoaded) {
                cacheLoaded = true
                readCache(app)?.let { cached -> _state.update { it.copy(portfolio = cached) } }
            }
            refresh(app, force = false)
        }
    }

    fun refresh(context: Context, force: Boolean = true) {
        val app = context.applicationContext
        if (refreshing) return
        val last = _state.value.portfolio?.updatedAt ?: 0
        if (!force && System.currentTimeMillis() - last < STALE_MS) return
        refreshing = true
        scope.launch {
            try {
                val session = withContext(Dispatchers.IO) { loadSession(app) }
                when {
                    session == null -> setStatus(Status.NeedsLogin(expired = false))
                    session.isExpired() -> setStatus(Status.NeedsLogin(expired = true))
                    else -> {
                        setStatus(Status.Loading)
                        val portfolio = Portfolio.of(KiteApi.holdings(session))
                        _state.value = UiState(portfolio, Status.Idle)
                        withContext(Dispatchers.IO) { writeCache(app, portfolio) }
                    }
                }
            } catch (e: KiteException) {
                setStatus(if (e.isSessionExpired) Status.NeedsLogin(expired = true) else Status.Error(e.message ?: "Kite error"))
            } catch (e: IOException) {
                setStatus(Status.Error("Offline"))
            } finally {
                refreshing = false
            }
        }
    }

    /** Called when the phone pushes a new (or cleared) session. */
    fun onSessionChanged(context: Context) {
        refresh(context, force = true)
    }

    private fun setStatus(status: Status) = _state.update { it.copy(status = status) }

    /** Local copy first; if absent (fresh install), ask the Data Layer for the phone's last push. */
    private suspend fun loadSession(context: Context): KiteSession? {
        val store = SessionStore(context)
        store.load()?.let { return it }
        val uri = Uri.Builder().scheme("wear").path(SessionStore.DATA_PATH).build()
        val items = runCatching { Wearable.getDataClient(context).getDataItems(uri).await() }.getOrNull() ?: return null
        val raw = try {
            items.firstOrNull()?.let { DataMapItem.fromDataItem(it).dataMap.getString(SessionStore.DATA_KEY) }
        } finally {
            items.release()
        }
        val session = raw?.takeIf { it.isNotEmpty() }
            ?.let { runCatching { KiteApi.json.decodeFromString(KiteSession.serializer(), it) }.getOrNull() }
        if (session != null) store.save(session)
        return session
    }

    private fun cacheFile(context: Context) = File(context.filesDir, "holdings.json")

    private suspend fun readCache(context: Context): Portfolio? = withContext(Dispatchers.IO) {
        runCatching { KiteApi.json.decodeFromString(Portfolio.serializer(), cacheFile(context).readText()) }.getOrNull()
    }

    private fun writeCache(context: Context, portfolio: Portfolio) {
        val tmp = File(context.filesDir, "holdings.json.tmp")
        tmp.writeText(KiteApi.json.encodeToString(Portfolio.serializer(), portfolio))
        tmp.renameTo(cacheFile(context))
    }
}
