// Wakes when the phone publishes a session; stores it and triggers a refresh.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import com.mukheshv.kitewatch.kite.KiteApi
import com.mukheshv.kitewatch.kite.KiteSession
import com.mukheshv.kitewatch.kite.SessionStore

/** Receives the session the phone publishes after each daily login. */
class SessionListenerService : WearableListenerService() {

    override fun onDataChanged(events: DataEventBuffer) {
        val event = events.lastOrNull { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == SessionStore.DATA_PATH }
            ?: return
        val raw = DataMapItem.fromDataItem(event.dataItem).dataMap.getString(SessionStore.DATA_KEY).orEmpty()
        val session = raw.takeIf { it.isNotEmpty() }
            ?.let { runCatching { KiteApi.json.decodeFromString(KiteSession.serializer(), it) }.getOrNull() }
        SessionStore(this).save(session)
        HoldingsRepo.onSessionChanged(this)
    }
}
