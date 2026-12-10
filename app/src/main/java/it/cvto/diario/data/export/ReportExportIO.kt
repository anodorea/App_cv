package it.cvto.diario.data.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ReportExportIO {

    suspend fun saveBytesToUri(
        context: Context,
        uri: Uri,
        bytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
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
                val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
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
