package it.cvto.diario.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.ocr.TppGridRect
import it.cvto.diario.data.ocr.TppSheetScanner
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.tpp.TppArea
import it.cvto.diario.data.tpp.TppCriterion
import it.cvto.diario.data.tpp.TppEvaluation
import it.cvto.diario.data.tpp.TppGrade
import it.cvto.diario.data.tpp.tppGradeKey
import it.cvto.diario.ui.theme.CvGreenSelected
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val tppDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale("it", "IT"))
private val tppAmberBorder = Color(0xFFF9A825)

fun tppGradeBgColor(grade: TppGrade): Color = when (grade) {
    TppGrade.I -> Color(0xFFC62828)
    TppGrade.A -> Color(0xFFF9A825)
    TppGrade.B -> Color(0xFF1565C0)
    TppGrade.O -> CvGreenSelected
}

fun tppGradeFgColor(grade: TppGrade): Color = when (grade) {
    TppGrade.A -> Color(0xFF1A1400)
    TppGrade.I, TppGrade.B, TppGrade.O -> Color.White
}

@Composable
fun TppGradeBadge(
    grade: TppGrade,
    label: String = grade.code,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = tppGradeBgColor(grade)
    ) {
        Text(
            text = label,
            color = tppGradeFgColor(grade),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun TppEvaluationSummaryChip(
    evaluation: TppEvaluation?,
    modifier: Modifier = Modifier
) {
    val grade = evaluation?.summaryGrade
    if (evaluation == null || evaluation.filledCount == 0 || grade == null) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = "Da valutare",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(999.dp),
            color = tppGradeBgColor(grade)
        ) {
            Text(
                text = evaluation.summaryBadgeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = tppGradeFgColor(grade),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun TppEvaluationMatrixPreview(
    evaluation: TppEvaluation,
    photoPath: String = "",
    onViewPhoto: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(1.35f))
            TppCriterion.entries.forEach { criterion ->
                Text(
                    text = criterion.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        TppArea.entries.forEach { area ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = area.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.35f)
                )
                TppCriterion.entries.forEach { criterion ->
                    val g = evaluation.gradeFor(area, criterion)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (g != null) tppGradeBgColor(g)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = g?.code ?: "—",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (g != null) tppGradeFgColor(g)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (evaluation.compactCountsText.isNotBlank()) {
            Text(
                text = evaluation.compactCountsText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (evaluation.notes.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = evaluation.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
        if (photoPath.isNotBlank()) {
            OutlinedButton(
                onClick = onViewPhoto,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Vedi scheda")
            }
        }
    }
}

@Composable
fun TppEvaluationEditorDialog(
    initialEvaluation: TppEvaluation?,
    shiftLabel: String,
    onDismiss: () -> Unit,
    onSave: (TppEvaluation?) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var draft by remember(initialEvaluation) {
        mutableStateOf(initialEvaluation ?: TppEvaluation())
    }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Valutazione TPP")
                if (shiftLabel.isNotBlank()) {
                    Text(
                        text = shiftLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "I = Insufficiente • A = Accettabile • B = Buono • O = Ottimo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TppArea.entries.forEachIndexed { areaIdx, area ->
                    if (areaIdx > 0) HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = area.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TppCriterion.entries.forEach { criterion ->
                            val selected = draft.gradeFor(area, criterion)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = criterion.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = criterion.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TppGrade.entries.forEach { grade ->
                                        val isSelected = selected == grade
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (isSelected) tppGradeBgColor(grade)
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .size(width = 32.dp, height = 32.dp)
                                                .clickable {
                                                    draft = draft.withGrade(
                                                        area,
                                                        criterion,
                                                        if (isSelected) null else grade
                                                    )
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = grade.code,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) tppGradeFgColor(grade)
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = draft.notes,
                    onValueChange = { if (it.length <= 500) draft = draft.copy(notes = it) },
                    label = { Text("Note tutor (opzionale)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (onDelete != null && initialEvaluation != null && !initialEvaluation.isEmpty) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Elimina valutazione")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(if (draft.isEmpty) null else draft) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CvGreenSelected,
                    contentColor = Color.White
                )
            ) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare valutazione?") },
            text = { Text("I voti inseriti per questa guardia verranno rimossi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Elimina")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Annulla")
                }
            }
        )
    }
}

@Composable
fun TppSheetPhotoViewerDialog(
    photoPath: String,
    onDismiss: () -> Unit,
    onDeletePhoto: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var bitmap by remember(photoPath) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(photoPath) {
        bitmap = withContext(Dispatchers.IO) {
            TppSheetScanner.decodePreviewBitmap(photoPath, 1400)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scheda TPP allegata") },
        text = {
            val bmp = bitmap
            if (bmp == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Foto non disponibile sul dispositivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Foto scheda TPP",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { confirmDelete = true },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Rimuovi foto")
            }
        }
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Rimuovere la foto?") },
            text = { Text("I 16 voti della valutazione resteranno salvati.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeletePhoto()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Rimuovi")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Annulla")
                }
            }
        )
    }
}

@Composable
fun TppSheetScannerDialog(
    fixedShift: ShiftWithDetails? = null,
    availableTppShifts: List<ShiftWithDetails> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (ShiftWithDetails, TppEvaluation, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var capturedPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var tempCreatedPaths by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }

    var isScanning by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var detectedDateIso by remember { mutableStateOf("") }
    var gridRect by remember { mutableStateOf(TppGridRect.DEFAULT_ALLEGATO_A) }
    var autoDetectedGrid by remember { mutableStateOf(false) }
    var showGridControls by remember { mutableStateOf(false) }
    var evaluation by remember { mutableStateOf(TppEvaluation()) }
    var lowConfKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCellKey by remember { mutableStateOf<String?>(null) }
    var savePhotoLocally by remember { mutableStateOf(true) }

    var selectedShiftId by rememberSaveable {
        mutableStateOf(
            fixedShift?.shift?.id
                ?: availableTppShifts.firstOrNull { it.tppEvaluation == null }?.shift?.id
                ?: availableTppShifts.firstOrNull()?.shift?.id
                ?: -1L
        )
    }
    var showShiftDropdown by remember { mutableStateOf(false) }

    var previewBitmap by remember(capturedPhotoPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var reanalyzeJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(capturedPhotoPath) {
        val p = capturedPhotoPath
        previewBitmap = if (p.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                TppSheetScanner.decodePreviewBitmap(p, 1400)
            }
        }
    }

    val targetShift = fixedShift ?: availableTppShifts.firstOrNull { it.shift.id == selectedShiftId }

    fun cleanupTempFiles(keepPath: String? = null) {
        val toDelete = tempCreatedPaths.filter { it != keepPath }
        if (toDelete.isNotEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                toDelete.forEach { p -> TppSheetScanner.deleteSheetPhoto(p) }
            }
        }
    }

    fun dismissAndCleanup() {
        cleanupTempFiles(keepPath = null)
        onDismiss()
    }

    suspend fun runFullScan(path: String) {
        isScanning = true
        statusMessage = "Analisi OCR e lettura caselle in corso..."
        val result = TppSheetScanner.scanSheetFile(path)
        detectedDateIso = result.detectedDateIso
        gridRect = result.gridRect
        autoDetectedGrid = result.autoDetectedGrid
        evaluation = result.evaluation
        lowConfKeys = result.lowConfidenceKeys
        selectedCellKey = null

        if (fixedShift == null && result.detectedDateIso.isNotBlank()) {
            val matched = TppSheetScanner.matchShiftForScannedDate(
                result.detectedDateIso,
                availableTppShifts
            )
            if (matched != null) {
                selectedShiftId = matched.shift.id
            }
        }

        statusMessage = when {
            result.autoDetectedGrid && result.lowConfidenceKeys.isEmpty() ->
                "Griglia riconosciuta — verifica i voti prima di salvare"
            result.autoDetectedGrid ->
                "Verifica le caselle evidenziate in giallo (${result.lowConfidenceKeys.size})"
            else ->
                "Griglia non rilevata con certezza: usa 'Allinea griglia' per centrare"
        }
        if (!result.autoDetectedGrid) {
            showGridControls = true
        }
        isScanning = false
    }

    fun rerunOmrWithGrid(nextRect: TppGridRect) {
        val norm = nextRect.normalized()
        gridRect = norm
        val p = capturedPhotoPath ?: return
        val cachedBmp = previewBitmap
        reanalyzeJob?.cancel()
        reanalyzeJob = scope.launch {
            delay(45L)
            val res = if (cachedBmp != null && !cachedBmp.isRecycled) {
                TppSheetScanner.reanalyzeBitmapWithGrid(cachedBmp, norm, detectedDateIso)
            } else {
                TppSheetScanner.reanalyzeWithGrid(p, norm, detectedDateIso)
            }
            evaluation = res.evaluation
            lowConfKeys = res.lowConfidenceKeys
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraPath
        pendingCameraPath = null
        if (success && path != null && File(path).exists()) {
            tempCreatedPaths = tempCreatedPaths + path
            scope.launch {
                TppSheetScanner.compressSheetPhotoInPlace(path)
                capturedPhotoPath = path
                runFullScan(path)
            }
        } else if (path != null) {
            scope.launch(Dispatchers.IO) { TppSheetScanner.deleteSheetPhoto(path) }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = TppSheetScanner.copyUriToLocalSheetPhoto(context, uri)
                if (saved != null) {
                    tempCreatedPaths = tempCreatedPaths + saved
                    capturedPhotoPath = saved
                    runFullScan(saved)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = ::dismissAndCleanup,
        title = { Text("Scansiona scheda TPP") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 490.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val dest = TppSheetScanner.createSheetPhotoFile(context)
                            pendingCameraPath = dest.absolutePath
                            val launch = runCatching {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    dest
                                )
                                cameraLauncher.launch(uri)
                            }
                            if (launch.isFailure) {
                                pendingCameraPath = null
                                scope.launch(Dispatchers.IO) {
                                    TppSheetScanner.deleteSheetPhoto(dest.absolutePath)
                                }
                                statusMessage = "Fotocamera non disponibile"
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scatta", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { galleryLauncher.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galleria", maxLines = 1)
                    }
                }

                if (isScanning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = statusMessage ?: "Analisi in corso...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (autoDetectedGrid && lowConfKeys.isEmpty()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                val currentPreview = previewBitmap
                if (currentPreview == null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Inquadra la scheda Allegato A ben illuminata e dritta. L'app legge la data del turno e le caselle I/A/B/O offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    val ratio = (currentPreview.width.toFloat() / currentPreview.height.toFloat())
                        .coerceIn(0.55f, 1.8f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    ) {
                        Image(
                            bitmap = currentPreview.asImageBitmap(),
                            contentDescription = "Anteprima scheda TPP",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val gx = gridRect.left * size.width
                            val gy = gridRect.top * size.height
                            val gw = (gridRect.right - gridRect.left) * size.width
                            val gh = (gridRect.bottom - gridRect.top) * size.height

                            drawRect(
                                color = CvGreenSelected.copy(alpha = 0.12f),
                                topLeft = Offset(gx, gy),
                                size = Size(gw, gh)
                            )
                            drawRect(
                                color = CvGreenSelected,
                                topLeft = Offset(gx, gy),
                                size = Size(gw, gh),
                                style = Stroke(width = 2.5f)
                            )
                            for (r in 1..3) {
                                val y = gy + gh * (r / 4f)
                                drawLine(
                                    color = CvGreenSelected.copy(alpha = 0.85f),
                                    start = Offset(gx, y),
                                    end = Offset(gx + gw, y),
                                    strokeWidth = 1.4f
                                )
                            }
                            for (c in 1..15) {
                                val x = gx + gw * (c / 16f)
                                val major = c % 4 == 0
                                drawLine(
                                    color = CvGreenSelected.copy(alpha = if (major) 0.95f else 0.45f),
                                    start = Offset(x, gy),
                                    end = Offset(x, gy + gh),
                                    strokeWidth = if (major) 2f else 0.9f
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = { showGridControls = !showGridControls },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showGridControls) "Nascondi allineamento" else "Allinea griglia")
                    }

                    AnimatedVisibility(visible = showGridControls) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            GridEdgeSlider("Alto", gridRect.top, 0.02f..0.88f) {
                                rerunOmrWithGrid(gridRect.copy(top = it))
                            }
                            GridEdgeSlider("Basso", gridRect.bottom, 0.12f..0.98f) {
                                rerunOmrWithGrid(gridRect.copy(bottom = it))
                            }
                            GridEdgeSlider("Sinistra", gridRect.left, 0.02f..0.85f) {
                                rerunOmrWithGrid(gridRect.copy(left = it))
                            }
                            GridEdgeSlider("Destra", gridRect.right, 0.15f..0.98f) {
                                rerunOmrWithGrid(gridRect.copy(right = it))
                            }
                        }
                    }

                    if (fixedShift == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val dateNote = if (detectedDateIso.isNotBlank()) {
                                val fmt = runCatching { LocalDate.parse(detectedDateIso).format(tppDateFmt) }
                                    .getOrDefault(detectedDateIso)
                                "Data rilevata: $fmt"
                            } else {
                                "Guardia di destinazione"
                            }
                            Text(
                                text = dateNote,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box {
                                OutlinedButton(
                                    onClick = { showShiftDropdown = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = targetShift?.let { formatShiftOptionLabel(it) }
                                            ?: "Nessuna guardia TPP disponibile",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                DropdownMenu(
                                    expanded = showShiftDropdown,
                                    onDismissRequest = { showShiftDropdown = false }
                                ) {
                                    availableTppShifts.forEach { s ->
                                        DropdownMenuItem(
                                            text = { Text(formatShiftOptionLabel(s)) },
                                            onClick = {
                                                selectedShiftId = s.shift.id
                                                showShiftDropdown = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Tocca una casella per correggerla (${evaluation.filledCount}/16)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.weight(1.3f))
                        TppCriterion.entries.forEach { criterion ->
                            Text(
                                text = criterion.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    TppArea.entries.forEach { area ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = area.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.3f)
                            )
                            TppCriterion.entries.forEach { criterion ->
                                val key = tppGradeKey(area, criterion)
                                val g = evaluation.gradeFor(area, criterion)
                                val isLowConf = key in lowConfKeys
                                val isSelectedCell = selectedCellKey == key
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (g != null) tppGradeBgColor(g)
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    border = when {
                                        isSelectedCell -> BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground)
                                        isLowConf -> BorderStroke(2.dp, tppAmberBorder)
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                        .clickable { selectedCellKey = if (isSelectedCell) null else key }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = g?.code ?: "?",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (g != null) tppGradeFgColor(g)
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    selectedCellKey?.let { activeKey ->
                        val parts = activeKey.split(".")
                        val area = TppArea.entries.firstOrNull { it.code == parts.getOrNull(0) }
                        val criterion = TppCriterion.entries.firstOrNull { it.code == parts.getOrNull(1) }
                        if (area != null && criterion != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${area.shortLabel} • ${criterion.shortLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        TppGrade.entries.forEach { g ->
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = tppGradeBgColor(g),
                                                modifier = Modifier
                                                    .size(width = 32.dp, height = 30.dp)
                                                    .clickable {
                                                        evaluation = evaluation.withGrade(area, criterion, g)
                                                        lowConfKeys = lowConfKeys - activeKey
                                                        selectedCellKey = null
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = g.code,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = tppGradeFgColor(g)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { savePhotoLocally = !savePhotoLocally },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = savePhotoLocally,
                            onCheckedChange = { savePhotoLocally = it },
                            colors = CheckboxDefaults.colors(checkedColor = CvGreenSelected)
                        )
                        Text(
                            text = "Salva anche foto della scheda (solo locale)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shift = targetShift ?: return@Button
                    val keepPath = if (savePhotoLocally) capturedPhotoPath else null
                    val mergedEval = evaluation.copy(notes = shift.tppEvaluation?.notes.orEmpty())
                    cleanupTempFiles(keepPath = keepPath)
                    onConfirm(shift, mergedEval, keepPath)
                },
                enabled = capturedPhotoPath != null && targetShift != null && !evaluation.isEmpty && !isScanning,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CvGreenSelected,
                    contentColor = Color.White
                )
            ) {
                Text("Salva valutazione")
            }
        },
        dismissButton = {
            TextButton(onClick = ::dismissAndCleanup) {
                Text("Annulla")
            }
        }
    )
}

@Composable
private fun GridEdgeSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CvGreenSelected,
                activeTrackColor = CvGreenSelected
            ),
            modifier = Modifier.weight(1f)
        )
    }
}

private fun formatShiftOptionLabel(bundle: ShiftWithDetails): String {
    val dateStr = runCatching { LocalDate.parse(bundle.shift.dateIso).format(tppDateFmt) }
        .getOrDefault(bundle.shift.dateIso)
    val kindStr = ShiftKind.fromCode(bundle.shift.kind).label
    val evalTag = if (bundle.tppEvaluation != null) " • valutata" else ""
    return "$dateStr — $kindStr$evalTag"
}
