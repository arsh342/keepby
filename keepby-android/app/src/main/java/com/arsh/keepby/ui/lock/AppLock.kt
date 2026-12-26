package com.arsh.keepby.ui.lock

import android.app.Application
import android.app.NotificationManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.ui.components.KeepByButton
import kotlinx.coroutines.launch

internal enum class Request(val title: String) {
    OPEN("Unlock KeepBy"), ENABLE("Turn on app lock"), DISABLE("Turn off app lock")
}

// Survives rotation but never restores authentication after process death.
internal class LockSession(application: Application) : AndroidViewModel(application) {
    var pending: Request? = null
    var unlocked by mutableStateOf(false)
        private set

    fun background() { unlocked = false }

    fun authenticated() {
        val request = pending ?: return
        pending = null
        unlocked = true
        if (request == Request.OPEN) return
        val app = getApplication<KeepByApp>()
        viewModelScope.launch {
            app.container.prefsStore.setAppLock(request == Request.ENABLE)
            if (request == Request.ENABLE) app.getSystemService(NotificationManager::class.java).cancelAll()
        }
    }
}

@Composable
internal fun LockedScreen(onUnlock: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("KeepBy is locked", style = MaterialTheme.typography.headlineLarge,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            KeepByButton(onClick = onUnlock) { Text("Unlock") }
        }
    }
}
