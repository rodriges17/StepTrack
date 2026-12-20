package ch.rodriges17.steptrack

import android.content.*
import android.net.Uri
import android.security.keystore.*
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.*
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

private const val WEEKLY = "steptrack-weekly"
val folderKey = stringPreferencesKey("backupFolder")
val wrappedKey = stringPreferencesKey("wrapped")
private val managed = stringPreferencesKey("managed")
private fun key(): SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(WEEKLY,null) as? SecretKey)?.let { return it }
    val spec = KeyGenParameterSpec.Builder(WEEKLY,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256).build()
    return KeyGenerator.getInstance("AES","AndroidKeyStore").apply { init(spec) }.generateKey()
}
private fun wrap(password: String): String {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE,key())
    return Base64.encodeToString(cipher.iv + cipher.doFinal(password.toByteArray()),Base64.NO_WRAP)
}
private fun unwrap(value: String): CharArray {
    val bytes = Base64.decode(value,Base64.NO_WRAP)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
    return String(cipher.doFinal(bytes,12,bytes.size-12),Charsets.UTF_8).toCharArray()
}
private fun Context.access(uri: String?) = contentResolver.persistedUriPermissions.any {
    it.uri.toString() == uri && it.isWritePermission && it.isReadPermission
}
@Composable fun Automatic(prefs: Preferences, password: String, done: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val folder = rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                ctx.store.edit { it[folderKey] = uri.toString(); it.remove(managed) }
            } catch (e: SecurityException) { ctx.store.edit { it[backupError] = e.javaClass.simpleName } }
        }
    }
    val enabled = prefs[wrappedKey] != null
    val access = ctx.access(prefs[folderKey])
    OutlinedButton({ folder.launch(null) },enabled = !enabled) { Text(stringResource(R.string.folder)) }
    if (prefs[folderKey] != null && !access) Text(stringResource(R.string.error))
    Row {
        Text(stringResource(R.string.auto),Modifier.weight(1f))
        Switch(enabled,{ on -> scope.launch {
            val manager = WorkManager.getInstance(ctx)
            if (on) {
                try {
                    val value = withContext(Dispatchers.IO) { wrap(password) }
                    ctx.store.edit { it[wrappedKey] = value }
                    manager.enqueueUniquePeriodicWork(WEEKLY,ExistingPeriodicWorkPolicy.KEEP,
                        PeriodicWorkRequestBuilder<BackupWorker>(7,TimeUnit.DAYS).build())
                    done()
                } catch (e: Exception) { ctx.store.edit { it[backupError] = e.javaClass.simpleName } }
            } else {
                manager.cancelUniqueWork(WEEKLY)
                ctx.store.edit { it.remove(wrappedKey) }
            }
        } },enabled = enabled || (access && password.isNotBlank()))
    }
}

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx,params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        val p = ctx.store.data.first()
        val secret = p[wrappedKey] ?: return@withContext Result.success()
        try {
            val uri = checkNotNull(p[folderKey])
            check(ctx.access(uri))
            val tree = checkNotNull(DocumentFile.fromTreeUri(ctx,Uri.parse(uri)))
            val file = checkNotNull(tree.createFile("application/octet-stream","StepTrack-auto-${System.currentTimeMillis()}.stb"))
            try { ctx.writeBackup(file.uri,unwrap(secret)) }
            catch (e: Exception) { file.delete(); throw e }
            val ids = p[managed].orEmpty().split('\n').filter { it.isNotEmpty() } + file.uri.toString()
            val removed = expired(ids,true).filter { old ->
                runCatching { android.provider.DocumentsContract.deleteDocument(ctx.contentResolver,Uri.parse(old)) }.getOrDefault(false)
            }
            ctx.store.edit { it[managed] = (ids - removed.toSet()).joinToString("\n") }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            ctx.store.edit { it[backupError] = e.javaClass.simpleName }
            ctx.sendNotice(4)
            Result.retry()
        }
    }
}
