package ch.rodriges17.steptrack

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.*
import java.time.*

@Composable fun BackupPanel(prefs: Preferences, setup: Boolean = false) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Snapshot?>(null) }
    var replace by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableIntStateOf(0) }
    fun perform(action: suspend () -> Snapshot?) {
        busy = true
        scope.launch {
            try {
                pending = withContext(Dispatchers.IO) { action() }
                status = if (pending == null) R.string.done else 0
                if (pending == null) password = ""
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { status = R.string.error }
            finally { busy = false }
        }
    }
    val save = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) perform { ctx.writeBackup(uri,password.toCharArray()); null }
    }
    val load = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) perform {
            val bytes = checkNotNull(ctx.contentResolver.openInputStream(uri)).use { it.readBytes() }
            decode(unseal(bytes,password.toCharArray()))
        }
    }
    Panel {
        Text(stringResource(if (setup) R.string.restore else R.string.backup),style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.risk))
        OutlinedTextField(password,{ password = it },enabled = !busy && pending == null, singleLine = true,
            label = { Text(stringResource(R.string.password)) },visualTransformation = PasswordVisualTransformation())
        val ready = !busy && password.isNotBlank() && pending == null
        if (!setup) OutlinedButton({ save.launch("StepTrack-${System.currentTimeMillis()}.stb") },enabled = ready) {
            Text(stringResource(R.string.backup))
        }
        OutlinedButton({ load.launch(arrayOf("*/*")) },enabled = ready) { Text(stringResource(R.string.restore)) }
        pending?.let { data ->
            Text(stringResource(R.string.preview,data.rows.minOfOrNull { it.day } ?: "–",
                data.rows.maxOfOrNull { it.day } ?: "–",data.rows.size,data.goals.size))
            fun apply(all: Boolean) = perform { ctx.restore(data,all,password.toCharArray()); null }
            Button({ apply(false) },enabled = !busy) { Text(stringResource(R.string.merge)) }
            TextButton({ replace = true },enabled = !busy) { Text(stringResource(R.string.replace)) }
            TextButton({ pending = null; password = "" },enabled = !busy) { Text(stringResource(android.R.string.cancel)) }
            if (replace) Confirm(R.string.replace,{ replace = false }) { apply(true) }
        }
        if (!setup && pending == null) Automatic(prefs,password) { password = "" }
        if (busy) LinearProgressIndicator()
        if (status != 0) Text(stringResource(status))
    }
}
