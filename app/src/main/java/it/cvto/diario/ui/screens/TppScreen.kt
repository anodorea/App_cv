package it.cvto.diario.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.db.ShiftEntity
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.export.ReportExportBuilder
import it.cvto.diario.data.export.ReportExportData
import it.cvto.diario.data.export.ReportScope
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.tpp.TppArea
import it.cvto.diario.data.tpp.TppEvaluation
import it.cvto.diario.data.tpp.TppGrade
import it.cvto.diario.data.tpp.computeTppEvaluationOverview
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.ExportFormat
import it.cvto.diario.ui.components.ExportReportDialog
import it.cvto.diario.ui.components.TppEvaluationSummaryChip
import it.cvto.diario.ui.components.TppGradeBadge
import it.cvto.diario.ui.components.TppSheetScannerDialog
import it.cvto.diario.ui.theme.CvGreenSelected
import it.cvto.diario.ui.theme.vehicleColorFromCode
import it.cvto.diario.ui.viewmodel.DiarioUiState
import it.cvto.diario.ui.viewmodel.DiarioViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TppScreen(
    state: DiarioUiState,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onOpenShift: (Long) -> Unit,
    onUpdateTppConfig: (Int, String) -> Unit,
    onSaveTppEvaluation: (ShiftEntity, TppEvaluation?, String?, Boolean) -> Unit
) {
    val tppShifts = remember(state.allShifts, state.settings.tppStartDateIso) {
        DiarioViewModel.filterTppShiftsForList(state.allShifts, state.settings.tppStartDateIso)
    }
    val overview = remember(tppShifts) {
        computeTppEvaluationOverview(tppShifts)
    }
    val tpp = state.tppProgress

    var showConfigDialog by remember { mutableStateOf(false) }
    var showScannerDialog by remember { mutableStateOf(false) }
    var exportData by remember { mutableStateOf<ReportExportData?>(null) }

    val italianLocale = remember { Locale("it", "IT") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE dd MMM yyyy", italianLocale) }

    val remH = tpp.remainingMinutes / 60L
    val remM = tpp.remainingMinutes % 60L
    val overH = tpp.overTargetMinutes / 60L
    val overM = tpp.overTargetMinutes % 60L
    val statusText = when {
        tpp.overTargetMinutes > 0L -> if (overM > 0L) {
            "Minimo 100h superato (+${overH}h ${overM}m)"
        } else {
            "Minimo 100h superato (+${overH}h)"
        }
        tpp.isCompleted -> "Minimo 100h raggiunto ✓"
        remM > 0L -> "Mancano ${remH}h ${remM}m"
        else -> "Mancano ${remH}h"
    }
    val extraNote = if (tpp.extraHours > 0) " + ${tpp.extraHours}h pregresse" else ""

    Column(modifier = Modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Indietro",
            title = "Tirocinio TPP",
            onBack = onBack,
            trailing = {
                TextButton(
                    onClick = { showConfigDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Imposta")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Progresso TPP — 100 ore",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${tpp.totalHoursFormatted} / ${tpp.targetHours}h",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { tpp.progressFraction },
                            color = CvGreenSelected,
                            trackColor = CvGreenSelected.copy(alpha = 0.18f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Text(
                            text = "${tpp.countedShifts} guardie$extraNote • $statusText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showScannerDialog = true },
                                enabled = tppShifts.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CvGreenSelected,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scansiona scheda", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    exportData = ReportExportBuilder.build(
                                        scope = ReportScope.Training,
                                        allShifts = state.allShifts,
                                        customEquipment = state.customEquipment,
                                        settings = state.settings,
                                        tppProgress = state.tppProgress
                                    )
                                },
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text("Esporta PDF", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (overview.evaluatedShifts > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Riepilogo valutazioni",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                val avg = overview.overallAverage
                                val sg = overview.overallSummaryGrade
                                if (avg != null && sg != null) {
                                    TppGradeBadge(
                                        grade = sg,
                                        label = "${sg.code} • ${String.format(Locale.ITALIAN, "%.1f", avg)}"
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${overview.evaluatedShifts} / ${overview.totalShifts} guardie valutate",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (overview.countO > 0) TppGradeBadge(TppGrade.O, "${overview.countO} O")
                                    if (overview.countB > 0) TppGradeBadge(TppGrade.B, "${overview.countB} B")
                                    if (overview.countA > 0) TppGradeBadge(TppGrade.A, "${overview.countA} A")
                                    if (overview.countI > 0) TppGradeBadge(TppGrade.I, "${overview.countI} I")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TppArea.entries.forEach { area ->
                                    val areaAvg = overview.areaAverages[area]
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = area.shortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = areaAvg?.let {
                                                    String.format(Locale.ITALIAN, "%.1f", it)
                                                } ?: "—",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Guardie TPP (${tppShifts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (tppShifts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Nessuna guardia TPP registrata",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Le guardie aggiunte mentre il profilo è impostato su TPP compaiono qui automaticamente con ore e valutazione.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(tppShifts, key = { it.shift.id }) { bundle ->
                    TppShiftListCard(
                        bundle = bundle,
                        dateFmt = dateFmt,
                        onClick = { onOpenShift(bundle.shift.id) }
                    )
                }
            }
        }
    }

    if (showConfigDialog) {
        TppConfigDialog(
            initialExtraHours = state.settings.tppExtraHours,
            initialStartDateIso = state.settings.tppStartDateIso,
            today = state.currentDate,
            onDismiss = { showConfigDialog = false },
            onConfirm = { extra, startIso ->
                onUpdateTppConfig(extra, startIso)
                showConfigDialog = false
            }
        )
    }

    if (showScannerDialog) {
        TppSheetScannerDialog(
            availableTppShifts = tppShifts,
            onDismiss = { showScannerDialog = false },
            onConfirm = { targetShift, evaluation, savedPhotoPath ->
                onSaveTppEvaluation(
                    targetShift.shift,
                    evaluation,
                    savedPhotoPath,
                    false
                )
                showScannerDialog = false
            }
        )
    }

    exportData?.let { data ->
        ExportReportDialog(
            data = data,
            initialDarkTheme = isDarkTheme,
            initialFormat = ExportFormat.PDF,
            onDismiss = { exportData = null }
        )
    }
}

@Composable
private fun TppShiftListCard(
    bundle: ShiftWithDetails,
    dateFmt: DateTimeFormatter,
    onClick: () -> Unit
) {
    val shift = bundle.shift
    val dateLabel = remember(shift.dateIso) {
        runCatching { LocalDate.parse(shift.dateIso).format(dateFmt).replaceFirstChar { it.uppercase() } }
            .getOrDefault(shift.dateIso)
    }
    val durationMin = remember(shift.dateIso, shift.startTime, shift.endTime) {
        ReportExportBuilder.computeShiftDurationMinutes(shift)
    }
    val durationLabel = ReportExportBuilder.formatDurationMinutes(durationMin)
    val eval = bundle.tppEvaluation
    val isSkipped = shift.status == ShiftStatus.SALTATA.code

    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${ShiftKind.fromCode(shift.kind).label} • ${shift.startTime}–${shift.endTime} • $durationLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isSkipped) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Assente",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (bundle.orderedStations.isNotEmpty()) {
                        bundle.orderedStations.take(2).forEach { st ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = vehicleColorFromCode(st.vehicleType)
                            ) {
                                Text(
                                    text = st.stationCode,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    TppEvaluationSummaryChip(evaluation = eval)
                    if (shift.tppSheetPhotoPath.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = "Foto allegata",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TppConfigDialog(
    initialExtraHours: Int,
    initialStartDateIso: String,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (extraHours: Int, startDateIso: String) -> Unit
) {
    var extraHoursText by remember { mutableStateOf(initialExtraHours.toString()) }
    var startDateText by remember { mutableStateOf(initialStartDateIso) }

    val parsedHours = extraHoursText.toIntOrNull()
    val dateValid = startDateText.isBlank() ||
        runCatching { LocalDate.parse(startDateText.trim()) }.isSuccess
    val isValid = parsedHours != null && parsedHours in 0..200 && dateValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Contatore 100h TPP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = extraHoursText,
                    onValueChange = { input ->
                        extraHoursText = input.filter { it.isDigit() }.take(3)
                    },
                    label = { Text("Ore già svolte fuori app") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startDateText,
                    onValueChange = { startDateText = it },
                    label = { Text("Data inizio TPP (AAAA-MM-GG, opzionale)") },
                    placeholder = { Text("Vuoto = conta tutte le guardie TPP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val allSelected = startDateText.isBlank()
                    val todayIso = today.toString()
                    val todaySelected = startDateText == todayIso
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (allSelected) CvGreenSelected else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable { startDateText = "" }
                    ) {
                        Text(
                            text = "Tutte",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (allSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (todaySelected) CvGreenSelected else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable { startDateText = todayIso }
                    ) {
                        Text(
                            text = "Da oggi",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (todaySelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (parsedHours != null && dateValid && parsedHours in 0..200) {
                        onConfirm(parsedHours, startDateText.trim())
                    }
                },
                enabled = isValid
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
}
