package com.manoj.nexus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.SettingsStore
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.NexusApp

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        state = AppState(this, NexusStore(applicationContext), SettingsStore(applicationContext))
        handle(intent)
        setContent { NexusApp(state) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Links opened from other apps, "search the web" requests and shared text. */
    private fun handle(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString?.let { state.go(it, newTab = true) }
            Intent.ACTION_WEB_SEARCH -> intent.getStringExtra("query")?.let { state.go(it, newTab = true) }
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                // A task handed over from another device opens the hand-off screen to import it.
                if (text.contains(com.manoj.nexus.ai.Handoff.HEADER)) { state.open(com.manoj.nexus.ui.Screen.Handoff(text)); return }
                state.store.addClip(text, "Shared")
                val url = Regex("https?://\\S+").find(text)?.value
                state.go(url ?: text, newTab = true)
            }
        }
    }

    override fun onPause() { super.onPause(); state.browser.onPause() }
    override fun onResume() { super.onResume(); state.browser.onResume() }
    override fun onDestroy() { super.onDestroy(); if (isFinishing) state.dispose() }
}
