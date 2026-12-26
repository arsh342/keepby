package com.arsh.keepby.ui.settings

import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.arsh.keepby.ui.components.*
import java.time.LocalDate

@Composable
internal fun BackupControls(vm: BackupViewModel) {
    if (Build.VERSION.SDK_INT < 26) {
        Text("Encrypted backup requires Android 8 or later.")
        return
    }
    Text("Save deadlines, notes and original files in a password-protected file on this device. Settings and cleanup history stay here.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Transfer.entries.forEach { action ->
            KeepBySecondaryButton(onClick = { vm.dialog = action }, modifier = Modifier.weight(1f), enabled = !vm.busy) {
                Text(action.label)
            }
        }
    }
    if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
internal fun BackupDialog(vm: BackupViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        vm.fileChosen(result.data?.data.takeIf { result.resultCode == Activity.RESULT_OK })
    }
    vm.message?.let { message ->
        AlertDialog(onDismissRequest = { vm.message = null }, title = { Text("Vault backup") },
            text = { Text(message) }, confirmButton = { KeepByButton({ vm.message = null }) { Text("Done") } })
    }
    val action = vm.dialog ?: return
    val exporting = action == Transfer.EXPORT
    // Never persist a password in the saved instance state.
    val password = remember { TextFieldState() }
    val confirm = remember { TextFieldState() }
    val matches = password.text.contentEquals(confirm.text)
    val valid = if (exporting) password.text.trim().length >= 12 && matches else password.text.isNotEmpty()
    AlertDialog(
        onDismissRequest = { vm.dialog = null },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text(action.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (exporting) "Choose at least 12 characters and keep your password somewhere safe. KeepBy can’t recover it."
                    else "Enter your backup password, then choose a KeepBy file. Only missing entries will be added. Existing entries stay unchanged.")
                OutlinedSecureTextField(password, Modifier.fillMaxWidth(), label = { Text("Backup password") },
                    shape = MaterialTheme.shapes.medium)
                if (exporting) {
                    OutlinedSecureTextField(confirm, Modifier.fillMaxWidth(), label = { Text("Confirm password") },
                        shape = MaterialTheme.shapes.medium, isError = confirm.text.isNotEmpty() && !matches)
                    if (confirm.text.isNotEmpty() && !matches) Text("Passwords don’t match", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            KeepByButton(enabled = valid, onClick = {
                val intent = Intent(if (exporting) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    .setType(if (exporting) "application/octet-stream" else "*/*")
                if (exporting) intent.putExtra(Intent.EXTRA_TITLE, "KeepBy-${LocalDate.now()}.keepby")
                vm.chooseFile(action, CharArray(password.text.length) { password.text[it] })
                try {
                    picker.launch(intent)
                } catch (_: android.content.ActivityNotFoundException) {
                    vm.fileChosen(null)
                    vm.message = "No file picker available."
                }
            }) { Text(if (exporting) "Choose location" else "Choose backup") }
        },
        dismissButton = { KeepBySecondaryButton({ vm.dialog = null }) { Text("Cancel") } },
    )
}
