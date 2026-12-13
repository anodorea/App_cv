package it.cvto.diario.data.export

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ReportExportIO {

    private val SAFE_FILENAME_REGEX = Regex("[^A-Za-z0-9._-]")

    suspend fun saveBytesToUri(
        context: Context,
        uri: Uri,
        bytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                ?: context.contentResolver.openOutputStream(uri)
            stream?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Impossibile aprire il file selezionato")
        }
    }

    suspend fun shareBytesViaFileProvider(
        context: Context,
        fileName: String,
        mimeType: String,
        chooserTitle: String,
        bytes: ByteArray
    ): Result<Unit> {
        val uriResult = withContext(Dispatchers.IO) {
            runCatching {
                val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                cleanOldExports(exportsDir)
                val safeName = fileName.replace(SAFE_FILENAME_REGEX, "_")
                val outFile = File(exportsDir, safeName)
                outFile.writeBytes(bytes)
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
            }
        }

        val shareUri = uriResult.getOrElse { return Result.failure(it) }

        return withContext(Dispatchers.Main) {
            runCatching {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                    clipData = ClipData.newRawUri(chooserTitle, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(chooser)
            }
        }
    }

    private fun cleanOldExports(dir: File) {
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.lastModified() < cutoff) {
                f.delete()
            }
        }
    }
}
