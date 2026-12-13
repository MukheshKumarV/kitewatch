// Watch app entry point: theme, scaffold, and refresh-on-resume.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AppScaffold {
                    val state by HoldingsRepo.state.collectAsStateWithLifecycle()
                    HoldingsScreen(state, onRefresh = { HoldingsRepo.refresh(this@MainActivity) })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        HoldingsRepo.onVisible(this)
    }
}
