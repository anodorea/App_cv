package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.Codici118Catalog
import it.cvto.diario.data.catalog.CvTorinoCatalog
import it.cvto.diario.data.catalog.LocationCode
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.InterventionEntity
import it.cvto.diario.data.db.ShiftStationEntity
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.export.ReportExportBuilder
import it.cvto.diario.data.export.ReportExportData
import it.cvto.diario.data.export.ReportScope
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.data.tpp.TppEvaluation
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.ExportReportDialog
import it.cvto.diario.ui.components.TppEvaluationEditorDialog
import it.cvto.diario.ui.components.TppEvaluationMatrixPreview
import it.cvto.diario.ui.components.TppEvaluationSummaryChip
import it.cvto.diario.ui.components.TppSheetPhotoViewerDialog
import it.cvto.diario.ui.components.TppSheetScannerDialog
import it.cvto.diario.ui.components.cvSpring
import it.cvto.diario.ui.theme.ColorAssistenzaViolet
import it.cvto.diario.ui.theme.ColorSecondariGreen
import it.cvto.diario.ui.theme.CvGreenSelected
import it.cvto.diario.ui.theme.returnCodeBgColor
import it.cvto.diario.ui.theme.returnCodeContentColor
import it.cvto.diario.ui.theme.severityBgColor
import it.cvto.diario.ui.theme.severityContentColor
import it.cvto.diario.ui.theme.vehicleColorFromCode
import it.cvto.diario.ui.viewmodel.AppSettings
import it.cvto.diario.ui.viewmodel.TppProgressUi
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftDetailScreen(
    bundle: ShiftWithDetails?,
    onBack: () -> Unit,
    onUpdateShift: (it.cvto.diario.data.db.ShiftEntity) -> Unit,
    onUpdateAssistenza: (it.cvto.diario.data.db.ShiftEntity, ShiftStationEntity?, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteShift: (it.cvto.diario.data.db.ShiftEntity) -> Unit,
    onAddPresetStation: (it.cvto.diario.data.catalog.StationPreset, String, String, Boolean) -> Unit,
    onToggleStationChecklist: (ShiftStationEntity) -> Unit,
    onDeleteStation: (ShiftStationEntity) -> Unit,
    onNewIntervention: () -> Unit,
    onAddSecondaryTrip: () -> Unit,
    onEditIntervention: (Long) -> Unit,
    onDeleteIntervention: (InterventionEntity) -> Unit,
    onSaveTppEvaluation: (it.cvto.diario.data.db.ShiftEntity, TppEvaluation?, String?, Boolean) -> Unit = { _, _, _, _ -> },
    settings: AppSettings = AppSettings(),
    tppProgress: TppProgressUi = TppProgressUi(),
    customEquipment: List<CustomEquipmentEntity> = emptyList(),
    isDarkTheme: Boolean = false
) {
    var showDeleteShiftConfirm by remember { mutableStateOf(false) }
    var showTppEditor by remember { mutableStateOf(false) }
    var showTppScanner by remember { mutableStateOf(false) }
    var showTppPhotoViewer by remember { mutableStateOf(false) }
    var exportData by remember { mutableStateOf<ReportExportData?>(null) }

    if (bundle == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            CvCompactTopBar(
                backLabel = "Indietro",
                title = "Dettaglio guardia",
                onBack = onBack
            )
            Text(
                text = "Caricamento guardia...",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val shift = bundle.shift
    val currentAssistenzaStation = bundle.orderedStations.firstOrNull()
    var startTime by remember(shift.id) { mutableStateOf(shift.startTime) }
    var endTime by remember(shift.id) { mutableStateOf(shift.endTime) }
    var status by remember(shift.id) { mutableStateOf(shift.status) }
    var notes by remember(shift.id) { mutableStateOf(shift.notes) }
    var eventName by remember(shift.id) { mutableStateOf(shift.supportSquad) }
    var eventLocation by remember(shift.id) { mutableStateOf(bundle.eventLocation) }
    var assStationCode by remember(shift.id) {
        mutableStateOf(currentAssistenzaStation?.stationCode ?: CvTorinoCatalog.assistenzaStations.first())
    }
    var assistValidationError by remember(shift.id) { mutableStateOf<String?>(null) }
    var assistSavedNotice by remember(shift.id) { mutableStateOf(false) }

    LaunchedEffect(shift.startTime, shift.endTime, shift.status, shift.notes, shift.supportSquad, currentAssistenzaStation?.stationCode, currentAssistenzaStation?.location) {
        startTime = shift.startTime
        endTime = shift.endTime
        status = shift.status
        notes = shift.notes
        eventName = shift.supportSquad
        eventLocation = bundle.eventLocation
        if (currentAssistenzaStation != null) {
            assStationCode = currentAssistenzaStation.stationCode
        }
    }

    val isPastShift = remember(shift.dateIso, shift.startTime, shift.endTime, shift.kind) {
        val d = runCatching { LocalDate.parse(shift.dateIso) }.getOrNull()
        d != null && NextShiftResolver.isShiftEnded(
            date = d,
            startTime = shift.startTime,
            endTime = shift.endTime,
            kind = ShiftKind.fromCode(shift.kind)
        )
    }

    val italianLocale = remember { Locale("it", "IT") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE dd MMM yyyy", italianLocale) }
    val formattedDate = remember(shift.dateIso) {
        runCatching { LocalDate.parse(shift.dateIso).format(dateFmt).replaceFirstChar { it.uppercase() } }
            .getOrElse { shift.dateIso }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Indietro",
            title = formattedDate,
            onBack = onBack,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            exportData = ReportExportBuilder.build(
                                scope = ReportScope.SingleShift(bundle),
                                allShifts = listOf(bundle),
                                customEquipment = customEquipment,
                                settings = settings,
                                tppProgress = tppProgress
                            )
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Esporta scheda",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { showDeleteShiftConfirm = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Elimina",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (bundle.isAssistenza) {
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ColorAssistenzaViolet
                                ) {
                                    Text(
                                        text = "Assistenza sanitaria",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = eventName,
                                onValueChange = {
                                    eventName = it
                                    assistValidationError = null
                                    assistSavedNotice = false
                                },
                                label = { Text("Evento") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = eventLocation,
                                onValueChange = {
                                    eventLocation = it
                                    assistSavedNotice = false
                                },
                                label = { Text("Luogo (opzionale)") },
                                placeholder = { Text("es. Stadio Olimpico, Piazza Castello") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("Postazione", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CvTorinoCatalog.assistenzaStations.forEach { stCode ->
                                    FilterChip(
                                        selected = assStationCode == stCode,
                                        onClick = {
                                            assStationCode = stCode
                                            assistSavedNotice = false
                                        },
                                        label = { Text(stCode) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = startTime,
                                    onValueChange = {
                                        startTime = it
                                        assistValidationError = null
                                        assistSavedNotice = false
                                    },
                                    label = { Text("Inizio") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = endTime,
                                    onValueChange = {
                                        endTime = it
                                        assistValidationError = null
                                        assistSavedNotice = false
                                    },
                                    label = { Text("Fine") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = notes,
                                onValueChange = {
                                    notes = it
                                    assistSavedNotice = false
                                },
                                label = { Text("Note assistenza") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )

                            assistValidationError?.let { err ->
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (assistSavedNotice && assistValidationError == null) {
                                Text(
                                    text = "Assistenza aggiornata",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Button(
                                onClick = {
                                    val cleanEvent = eventName.trim()
                                    val fmt = ShiftScheduleEngine.timeFormatter
                                    val parsedStart = runCatching {
                                        LocalTime.parse(startTime.trim(), fmt)
                                    }.getOrNull()
                                    val parsedEnd = runCatching {
                                        LocalTime.parse(endTime.trim(), fmt)
                                    }.getOrNull()
                                    when {
                                        cleanEvent.isEmpty() -> {
                                            assistValidationError = "Inserisci il nome dell'evento"
                                            assistSavedNotice = false
                                        }
                                        parsedStart == null || parsedEnd == null -> {
                                            assistValidationError = "Inserisci gli orari nel formato HH:mm (es. 08:00)"
                                            assistSavedNotice = false
                                        }
                                        else -> {
                                            assistValidationError = null
                                            val updatedShift = shift.copy(
                                                startTime = parsedStart.format(fmt),
                                                endTime = parsedEnd.format(fmt),
                                                notes = notes.trim(),
                                                supportSquad = cleanEvent
                                            )
                                            onUpdateAssistenza(
                                                updatedShift,
                                                currentAssistenzaStation,
                                                assStationCode,
                                                cleanEvent,
                                                eventLocation.trim()
                                            )
                                            assistSavedNotice = true
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Salva assistenza")
                            }
                        }
                    }
                }
            } else {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(cvSpring())
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val squadSuffix = if (shift.supportSquad.isNotBlank()) " — ${shift.supportSquad}" else ""
                        val availableStatuses = if (isPastShift) {
                            listOf(ShiftStatus.COMPLETATA, ShiftStatus.SALTATA)
                        } else {
                            ShiftStatus.entries
                        }
                        val statusChipText: (ShiftStatus) -> String = { st ->
                            when (st) {
                                ShiftStatus.COMPLETATA -> "Presente"
                                ShiftStatus.SALTATA -> "Assente"
                                ShiftStatus.PROGRAMMATA -> "Programmata"
                            }
                        }
                        var statusMenuExpanded by remember { mutableStateOf(false) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ShiftKind.fromCode(shift.kind).label}$squadSuffix",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box {
                                OutlinedButton(onClick = { statusMenuExpanded = true }) {
                                    Text(statusChipText(ShiftStatus.fromCode(status)))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = statusMenuExpanded,
                                    onDismissRequest = { statusMenuExpanded = false }
                                ) {
                                    availableStatuses.forEach { st ->
                                        DropdownMenuItem(
                                            text = { Text(statusChipText(st)) },
                                            onClick = {
                                                statusMenuExpanded = false
                                                status = st.code
                                                onUpdateShift(shift.copy(status = st.code))
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        var roleMenuExpanded by remember { mutableStateOf(false) }
                        val currentRole = VolontarioRole.fromCode(shift.role)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Orario: ${shift.startTime} – ${shift.endTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (currentRole == VolontarioRole.TPP) {
                                        CvGreenSelected.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.clickable { roleMenuExpanded = true }
                                ) {
                                    Text(
                                        text = "Qualifica: ${currentRole.shortLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (currentRole == VolontarioRole.TPP) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = roleMenuExpanded,
                                    onDismissRequest = { roleMenuExpanded = false }
                                ) {
                                    VolontarioRole.entries.forEach { roleOpt ->
                                        DropdownMenuItem(
                                            text = { Text(roleOpt.label) },
                                            onClick = {
                                                roleMenuExpanded = false
                                                onUpdateShift(shift.copy(role = roleOpt.code))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                val existingCodes = remember(bundle.orderedStations) {
                    bundle.orderedStations.map { it.stationCode.trim().uppercase() }.toSet()
                }
                val availablePresets = remember(existingCodes) {
                    CvTorinoCatalog.stations.filter { it.code.trim().uppercase() !in existingCodes }
                }
                var stationMenuExpanded by remember { mutableStateOf(false) }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(cvSpring())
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
                                text = "Postazioni (${bundle.orderedStations.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Box {
                                OutlinedButton(onClick = { stationMenuExpanded = true }) {
                                    Text("+ Aggiungi")
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = stationMenuExpanded,
                                    onDismissRequest = { stationMenuExpanded = false }
                                ) {
                                    if (availablePresets.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Tutte le postazioni già presenti") },
                                            enabled = false,
                                            onClick = {}
                                        )
                                    } else {
                                        availablePresets.forEach { preset ->
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(5.dp),
                                                            color = vehicleColorFromCode(preset.vehicleType.name)
                                                        ) {
                                                            Text(
                                                                text = preset.vehicleType.shortLabel,
                                                                color = Color.White,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                        Text("${preset.code} — ${preset.location}")
                                                    }
                                                },
                                                onClick = {
                                                    stationMenuExpanded = false
                                                    onAddPresetStation(preset, "", "", false)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        bundle.orderedStations.forEach { st ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = vehicleColorFromCode(st.vehicleType)
                                            ) {
                                                Text(
                                                    text = st.vehicleType,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${st.stationCode} — ${st.location}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteStation(st) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Rimuovi postazione",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (st.checklistDone) CvGreenSelected else Color.Transparent,
                                        border = BorderStroke(
                                            1.dp,
                                            if (st.checklistDone) CvGreenSelected else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.clickable { onToggleStationChecklist(st) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (st.checklistDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (st.checklistDone) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (st.checklistDone) "Checklist mezzo fatta ✓" else "Segna checklist mezzo",
                                                color = if (st.checklistDone) Color.White else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (bundle.isOnlySecondari) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Servizi (${bundle.secondaryTrips.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Button(
                            onClick = onAddSecondaryTrip,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CvGreenSelected,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = "+ Secondario",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (bundle.secondaryTrips.isNotEmpty()) {
                    itemsIndexed(bundle.secondaryTrips, key = { _, it -> it.id }) { idx, trip ->
                        SecondaryTripCard(
                            index = idx + 1,
                            onDelete = { onDeleteIntervention(trip) }
                        )
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Servizi (${bundle.emergencyInterventions.size + bundle.secondaryTrips.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onAddSecondaryTrip,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(
                                    text = "+ Secondario",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Button(
                                onClick = onNewIntervention,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CvGreenSelected,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(
                                    text = "+ 118",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                if (bundle.emergencyInterventions.isNotEmpty()) {
                    items(bundle.emergencyInterventions, key = { it.id }) { iv ->
                        InterventionSummaryCard(
                            intervention = iv,
                            onEdit = { onEditIntervention(iv.id) },
                            onDelete = { onDeleteIntervention(iv) }
                        )
                    }
                }

                if (bundle.hasSecondariStation || bundle.secondaryTrips.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Trasporti secondari (${bundle.secondaryTrips.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    itemsIndexed(bundle.secondaryTrips, key = { _, it -> it.id }) { idx, trip ->
                        SecondaryTripCard(
                            index = idx + 1,
                            onDelete = { onDeleteIntervention(trip) }
                        )
                    }
                }
            }
            }

            if (bundle.isTppShift) {
                item(key = "tpp_evaluation_card") {
                    val eval = bundle.tppEvaluation
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(cvSpring())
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
                                    text = "Valutazione TPP",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                TppEvaluationSummaryChip(evaluation = eval)
                            }

                            if (eval != null && !eval.isEmpty) {
                                TppEvaluationMatrixPreview(
                                    evaluation = eval,
                                    photoPath = shift.tppSheetPhotoPath,
                                    onViewPhoto = { showTppPhotoViewer = true }
                                )
                            } else {
                                Text(
                                    text = "Nessuna valutazione inserita per questa guardia.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (shift.tppSheetPhotoPath.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { showTppPhotoViewer = true },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Vedi scheda")
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showTppScanner = true },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text("Scansiona", maxLines = 1)
                                }
                                Button(
                                    onClick = { showTppEditor = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CvGreenSelected,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (eval != null && !eval.isEmpty) "Modifica" else "Compila",
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showDeleteShiftConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteShiftConfirm = false },
            title = { Text("Eliminare questa guardia?") },
            text = { Text("Verranno eliminati anche postazioni e interventi associati a questo turno.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteShiftConfirm = false
                        onDeleteShift(shift)
                    }
                ) {
                    Text("Elimina", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteShiftConfirm = false }) {
                    Text("Annulla")
                }
            }
        )
    }

    if (showTppEditor) {
        TppEvaluationEditorDialog(
            initialEvaluation = bundle.tppEvaluation,
            shiftLabel = "$formattedDate • ${ShiftKind.fromCode(shift.kind).label}",
            onDismiss = { showTppEditor = false },
            onSave = { updated ->
                onSaveTppEvaluation(shift, updated, null, false)
                showTppEditor = false
            },
            onDelete = {
                onSaveTppEvaluation(shift, null, null, false)
                showTppEditor = false
            }
        )
    }

    if (showTppScanner) {
        TppSheetScannerDialog(
            fixedShift = bundle,
            onDismiss = { showTppScanner = false },
            onConfirm = { targetShift, evaluation, savedPhotoPath ->
                onSaveTppEvaluation(targetShift.shift, evaluation, savedPhotoPath, false)
                showTppScanner = false
            }
        )
    }

    if (showTppPhotoViewer && shift.tppSheetPhotoPath.isNotBlank()) {
        TppSheetPhotoViewerDialog(
            photoPath = shift.tppSheetPhotoPath,
            onDismiss = { showTppPhotoViewer = false },
            onDeletePhoto = {
                onSaveTppEvaluation(shift, bundle.tppEvaluation, null, true)
                showTppPhotoViewer = false
            }
        )
    }

    exportData?.let { data ->
        ExportReportDialog(
            data = data,
            initialDarkTheme = isDarkTheme,
            onDismiss = { exportData = null }
        )
    }
}

@Composable
private fun SecondaryTripCard(
    index: Int,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = ColorSecondariGreen
            ) {
                Text(
                    text = "Secondari",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Trasporto secondario #$index",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Trasporto interospedaliero (ospedale ↔ ospedale)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Elimina uscita")
            }
        }
    }
}

@Composable
private fun InterventionSummaryCard(
    intervention: InterventionEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(intervention.id) { mutableStateOf(false) }

    val sev = remember(intervention.severity) { SeverityCode.fromCode(intervention.severity) }
    val returnCode = remember(intervention.returnOutcome) { ReturnOutcomeCode.fromCode(intervention.returnOutcome) }
    val loc = remember(intervention.locationCode) { LocationCode.fromCode(intervention.locationCode) }
    val classLabel = remember(intervention.presumedClassCode) {
        Codici118Catalog.findClass(intervention.presumedClassCode)?.let { "${it.code} ${it.label}" }
    }
    val foundLabel = remember(intervention.foundPathologyCode) {
        Codici118Catalog.findFoundPathology(intervention.foundPathologyCode)?.let { "${it.code} ${it.label}" }
    }
    val dynLabels = remember(intervention.dynamicsCsv) {
        intervention.dynamicsCsv.split(",").filter { it.isNotBlank() }.map { code ->
            Codici118Catalog.findDynamic(code)?.let { "${it.code} ${it.label}" } ?: code
        }
    }
    val procLabels = remember(intervention.proceduresCsv) {
        intervention.proceduresCsv.split(",").filter { it.isNotBlank() }.map { code ->
            Codici118Catalog.findProcedure(code)?.let { "${it.code} ${it.label}" } ?: code
        }
    }
    val eqLabels = remember(intervention.equipmentCsv) {
        intervention.equipmentCsv.split(",").filter { it.isNotBlank() }.map { key ->
            CvTorinoCatalog.equipmentNameForKey(key)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(cvSpring())
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    val locLetter = loc?.code.orEmpty()
                    val callBoxText = when {
                        intervention.presumedClassCode.isNotBlank() && locLetter.isNotBlank() ->
                            "${intervention.presumedClassCode}$locLetter"
                        intervention.presumedClassCode.isNotBlank() -> intervention.presumedClassCode
                        locLetter.isNotBlank() -> "${sev.label.uppercase()} $locLetter"
                        else -> sev.label.uppercase()
                    }
                    val returnEffectiveCode = intervention.foundPathologyCode.ifBlank { intervention.presumedClassCode }
                    val returnBoxText = when {
                        returnEffectiveCode.isNotBlank() && locLetter.isNotBlank() ->
                            "$returnEffectiveCode$locLetter"
                        returnEffectiveCode.isNotBlank() -> returnEffectiveCode
                        locLetter.isNotBlank() -> "${returnCode.label.uppercase()} $locLetter"
                        else -> returnCode.label.uppercase()
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = severityBgColor(sev)
                        ) {
                            Text(
                                text = callBoxText,
                                color = severityContentColor(sev),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (returnCode != ReturnOutcomeCode.NONE) {
                            Text("→", style = MaterialTheme.typography.labelMedium)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = returnCodeBgColor(returnCode)
                            ) {
                                Text(
                                    text = returnBoxText,
                                    color = returnCodeContentColor(returnCode),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (intervention.stationCode.isNotBlank()) {
                            Text(
                                text = "Post. ${intervention.stationCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = foundLabel ?: classLabel ?: "Codice patologia non specificato",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (foundLabel != null && classLabel != null) {
                        Text(
                            text = "Presunta: $classLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${procLabels.size} prestazioni • ${eqLabels.size} presidi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val chevronRotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = cvSpring(),
                    label = "ivExpandRot"
                )
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Comprimi dettaglio" else "Espandi dettaglio",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(cvSpring()) + fadeIn(tween(220, easing = CvMotionEasing)),
                exit = shrinkVertically(cvSpring()) + fadeOut(tween(150))
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider()
                    if (loc != null) {
                        Text(
                            text = "Luogo: ${loc.code} (${loc.label})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (classLabel != null) {
                        Text(
                            text = "Classe presunta (Tab. A): $classLabel",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (foundLabel != null) {
                        Text(
                            text = "Patologia riscontrata (Tab. B): $foundLabel",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (dynLabels.isNotEmpty()) {
                        Text(
                            text = "Dinamica (Tab. C): ${dynLabels.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = if (procLabels.isNotEmpty()) {
                            "Prestazioni: ${procLabels.joinToString(" • ")}"
                        } else {
                            "Prestazioni: nessuna"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (eqLabels.isNotEmpty()) {
                            "Presidi: ${eqLabels.joinToString(", ")}"
                        } else {
                            "Presidi: nessuno"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (intervention.notes.isNotBlank()) {
                        Text(
                            text = "Note: ${intervention.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onEdit,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Modifica")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Elimina")
                        }
                    }
                }
            }
        }
    }
}
