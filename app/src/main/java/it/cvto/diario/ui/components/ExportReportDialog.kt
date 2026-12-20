package it.cvto.diario.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.export.ReportExportData
import it.cvto.diario.data.export.ReportExportIO
import it.cvto.diario.data.export.ReportPdfRenderer
import it.cvto.diario.data.export.ReportScope
import it.cvto.diario.data.export.WrappedPngRenderer
import it.cvto.diario.ui.theme.CvGreenSelected
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportFormat(val label: String) {
    PNG("Scheda PNG"),
    PDF("Report PDF")
}

private enum class PngThemeChoice(val label: String, val isDark: Boolean) {
    DARK("Tema scuro", true),
    LIGHT("Tema chiaro", false)
}

@Composable
fun ExportReportDialog(
    data: ReportExportData,
    initialDarkTheme: Boolean,
    initialFormat: ExportFormat = ExportFormat.PNG,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var format by remember(data) { mutableStateOf(initialFormat) }
    var themeChoice by remember(initialDarkTheme) {
        mutableStateOf(if (initialDarkTheme) PngThemeChoice.DARK else PngThemeChoice.LIGHT)
    }
    var isWorking by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, data, themeChoice, format) {
        if (format != ExportFormat.PNG) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            runCatching {
                WrappedPngRenderer.renderBitmap(
                    data = data,
                    isDarkTheme = themeChoice.isDark,
                    scale = 0.5f
                ).asImageBitmap()
            }.getOrNull()
        }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isWorking = true
                feedbackMessage = null
                val result = runCatching {
                    val bytes = withContext(Dispatchers.Default) {
                        WrappedPngRenderer.renderPngBytes(data, themeChoice.isDark)
                    }
                    ReportExportIO.saveBytesToUri(context, uri, bytes).getOrThrow()
                }
                isWorking = false
                feedbackMessage = result.fold(
                    onSuccess = { true to "Scheda PNG salvata correttamente." },
                    onFailure = { false to "Errore salvataggio PNG: ${it.message ?: "operazione fallita"}" }
                )
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isWorking = true
                feedbackMessage = null
                val result = runCatching {
                    val bytes = withContext(Dispatchers.Default) {
                        ReportPdfRenderer.renderPdfBytes(data)
                    }
                    ReportExportIO.saveBytesToUri(context, uri, bytes).getOrThrow()
                }
                isWorking = false
                feedbackMessage = result.fold(
                    onSuccess = { true to "Report PDF A4 salvato correttamente." },
                    onFailure = { false to "Errore salvataggio PDF: ${it.message ?: "operazione fallita"}" }
                )
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 700.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Esporta riepilogo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = data.periodLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isWorking,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Chiudi",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                val formatOptions = remember { ExportFormat.entries.map { it to it.label } }
                CvSegmentedTabs(
                    options = formatOptions,
                    selected = format,
                    onSelect = {
                        format = it
                        feedbackMessage = null
                    }
                )

                if (format == ExportFormat.PNG) {
                    val themeOptions = remember { PngThemeChoice.entries.map { it to it.label } }
                    CvSegmentedTabs(
                        options = themeOptions,
                        selected = themeChoice,
                        onSelect = {
                            themeChoice = it
                            feedbackMessage = null
                        }
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        color = if (themeChoice.isDark) Color(0xFF0A1610) else Color(0xFFF1F8F4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 330.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = previewBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Anteprima scheda grafica PNG",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 310.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                CircularProgressIndicator(
                                    color = CvGreenSelected,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { savePngLauncher.launch("${data.fileSlug}.png") },
                            enabled = !isWorking,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Salva PNG")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    isWorking = true
                                    feedbackMessage = null
                                    val result = runCatching {
                                        val bytes = withContext(Dispatchers.Default) {
                                            WrappedPngRenderer.renderPngBytes(data, themeChoice.isDark)
                                        }
                                        ReportExportIO.shareBytesViaFileProvider(
                                            context = context,
                                            fileName = "${data.fileSlug}.png",
                                            mimeType = "image/png",
                                            chooserTitle = "Condividi scheda ${data.periodLabel}",
                                            bytes = bytes
                                        ).getOrThrow()
                                    }
                                    isWorking = false
                                    if (result.isFailure) {
                                        feedbackMessage = false to (
                                            "Errore condivisione PNG: ${result.exceptionOrNull()?.message ?: "operazione fallita"}"
                                            )
                                    }
                                }
                            },
                            enabled = !isWorking,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CvGreenSelected,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Condividi")
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Report A4 multi-pagina",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (data.singleShift != null) {
                                Text(
                                    text = "• Riepilogo guardia, durata, postazione e codici chiamata/rientro",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Dettaglio completo interventi anonimi 118 (${data.singleShift.interventions.size}) e trasporti secondari",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (data.scope == ReportScope.Training) {
                                Text(
                                    text = "• Riepilogo avanzamento Tirocinio Pratico Protetto (TPP — 100h) e ore pregresse",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Tabella guardie conteggiate (${data.shiftRows.size}) con orario e ore per turno",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Elenco servizi per guardia con postazione e codici di andata e rientro",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (data.tppEvaluationOverview != null) {
                                    Text(
                                        text = "• Riepilogo valutazioni TPP (media, distribuzione O/B/A/I e tabella guardie)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Text(
                                    text = "• Riepilogo guardie, ore di servizio e ripartizione Base / Avanzata / Secondari / Assistenze",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Codici 118, presidi e prestazioni principali",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (data.role == VolontarioRole.TPP) {
                                    Text(
                                        text = "• Avanzamento Tirocinio Pratico Protetto (TPP 100h)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "• Elenco cronologico turni e ore (${data.shiftRows.size} righe)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { savePdfLauncher.launch("${data.fileSlug}.pdf") },
                            enabled = !isWorking,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Salva PDF")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    isWorking = true
                                    feedbackMessage = null
                                    val result = runCatching {
                                        val bytes = withContext(Dispatchers.Default) {
                                            ReportPdfRenderer.renderPdfBytes(data)
                                        }
                                        ReportExportIO.shareBytesViaFileProvider(
                                            context = context,
                                            fileName = "${data.fileSlug}.pdf",
                                            mimeType = "application/pdf",
                                            chooserTitle = "Condividi report PDF ${data.periodLabel}",
                                            bytes = bytes
                                        ).getOrThrow()
                                    }
                                    isWorking = false
                                    if (result.isFailure) {
                                        feedbackMessage = false to (
                                            "Errore condivisione PDF: ${result.exceptionOrNull()?.message ?: "operazione fallita"}"
                                            )
                                    }
                                }
                            },
                            enabled = !isWorking,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CvGreenSelected,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Condividi")
                        }
                    }
                }

                if (isWorking) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = CvGreenSelected,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Generazione in corso...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                feedbackMessage?.let { (ok, msg) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (ok) {
                            CvGreenSelected.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (ok) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
