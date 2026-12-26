package com.arsh.keepby.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arsh.keepby.data.backup.VaultBackup
import kotlinx.coroutines.*

internal enum class Transfer(val label: String) { EXPORT("Create backup"), RESTORE("Restore") }

internal class BackupViewModel(
    private val archive: VaultBackup,
    private val resolver: ContentResolver,
    private val onRestored: () -> Unit,
) : ViewModel() {
    var dialog by mutableStateOf<Transfer?>(null)
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    private var pending: Pair<Transfer, CharArray>? = null

    fun chooseFile(action: Transfer, password: CharArray) {
        pending = action to password
        dialog = null
        busy = true
    }

    override fun onCleared() { pending?.second?.fill(0.toChar()) }

    fun fileChosen(uri: Uri?) {
        val (action, password) = pending ?: return
        pending = null
        if (uri == null || uri.scheme != ContentResolver.SCHEME_CONTENT) {
            password.fill(0.toChar())
            busy = false
            return
        }
        viewModelScope.launch {
            try {
                message = withContext(Dispatchers.IO) {
                    if (action == Transfer.EXPORT) {
                        val count = requireNotNull(resolver.openOutputStream(uri, "wt")).use { archive.export(it, password) }
                        "Backup created · $count entries"
                    } else {
                        val result = requireNotNull(resolver.openInputStream(uri)).use { archive.restore(it, password) }
                        if (result.added > 0) onRestored()
                        "Restored ${result.added} · ${result.skipped} already in Vault"
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = if (action == Transfer.EXPORT)
                    "Backup failed. Check storage and original files. Discard the incomplete backup."
                else "Couldn’t restore. Check your password, backup file and available space."
            } finally {
                password.fill(0.toChar())
                busy = false
            }
        }
    }
}
