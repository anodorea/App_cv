package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.Codici118Catalog
import it.cvto.diario.data.catalog.CvTorinoCatalog
import it.cvto.diario.data.catalog.LocationCode
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.db.InterventionEntity
import it.cvto.diario.data.db.ShiftStationEntity
import it.cvto.diario.data.db.ShiftStatus
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.schedule.ShiftKind
import it.cvto.diario.ui.components.AddStationDialog
import it.cvto.diario.ui.theme.ColorAssistenzaViolet
import it.cvto.diario.ui.theme.ColorSecondariGreen
import it.cvto.diario.ui.theme.returnCodeBgColor
import it.cvto.diario.ui.theme.returnCodeContentColor
import it.cvto.diario.ui.theme.severityBgColor
import it.cvto.diario.ui.theme.severityContentColor
import it.cvto.diario.ui.theme.vehicleColorFromCode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShiftDetailScreen(
    bundle: ShiftWithDetails?,
    onBack: () -> Unit,
    onUpdateShift: (it.cvto.diario.data.db.ShiftEntity) -> Unit,
    onUpdateAssistenza: (it.cvto.diario.data.db.ShiftEntity, ShiftStationEntity?, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteShift: (it.cvto.diario.data.db.ShiftEntity) -> Unit,
    onAddPresetStation: (it.cvto.diario.data.catalog.StationPreset, String, String, Boolean) -> Unit,
    onAddCustomStation: (String, it.cvto.diario.data.catalog.VehicleType, String, String, String, Boolean) -> Unit,
    onToggleStationChecklist: (ShiftStationEntity) -> Unit,
    onDeleteStation: (ShiftStationEntity) -> Unit,
    onNewIntervention: () -> Unit,
    onAddSecondaryTrip: () -> Unit,
    onEditIntervention: (Long) -> Unit,
    onDeleteIntervention: (InterventionEntity) -> Unit
) {
    var showAddStation by remember { mutableStateOf(false) }
    var showDeleteShiftConfirm by remember { mutableStateOf(false) }

    if (bundle == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Dettaglio guardia") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                Text("Caricamento guardia...")
            }
        }
        return
    }

    val shift = bundle.shift
    val currentAssistenzaStation = bundle.orderedStations.firstOrNull()
    var startTime by remember(shift.id) { mutableStateOf(shift.startTime) }
    var endTime by remember(shift.id) { mutableStateOf(shift.endTime) }
    var role by remember(shift.id) { mutableStateOf(shift.role) }
    var status by remember(shift.id) { mutableStateOf(shift.status) }
    var notes by remember(shift.id) { mutableStateOf(shift.notes) }
    var eventName by remember(shift.id) { mutableStateOf(shift.supportSquad) }
    var assStationCode by remember(shift.id) {
        mutableStateOf(currentAssistenzaStation?.stationCode ?: CvTorinoCatalog.assistenzaStations.first())
    }

    LaunchedEffect(shift.startTime, shift.endTime, shift.role, shift.status, shift.notes, shift.supportSquad, currentAssistenzaStation?.stationCode) {
        startTime = shift.startTime
        endTime = shift.endTime
        role = shift.role
        status = shift.status
        notes = shift.notes
        eventName = shift.supportSquad
        if (currentAssistenzaStation != null) {
            assStationCode = currentAssistenzaStation.stationCode
        }
    }

    val isPastShift = remember(shift.dateIso) {
        runCatching { LocalDate.parse(shift.dateIso).isBefore(LocalDate.now()) }.getOrDefault(false)
    }

    val italianLocale = remember { Locale("it", "IT") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE dd MMM yyyy", italianLocale) }
    val formattedDate = remember(shift.dateIso) {
        runCatching { LocalDate.parse(shift.dateIso).format(dateFmt).replaceFirstChar { it.uppercase() } }
            .getOrElse { shift.dateIso }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(formattedDate, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteShiftConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Elimina")
                    }
                }
            )
        },
        floatingActionButton = {
            if (!bundle.isAssistenza) {
                FloatingActionButton(
                    onClick = {
                        if (bundle.isOnlySecondari) onAddSecondaryTrip() else onNewIntervention()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (bundle.isOnlySecondari) "Aggiungi uscita" else "Nuovo intervento"
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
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
                                onValueChange = { eventName = it },
                                label = { Text("Evento") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("Postazione", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CvTorinoCatalog.assistenzaStations.forEach { stCode ->
                                    FilterChip(
                                        selected = assStationCode == stCode,
                                        onClick = { assStationCode = stCode },
                                        label = { Text(stCode) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = startTime,
                                    onValueChange = { startTime = it },
                                    label = { Text("Inizio") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = endTime,
                                    onValueChange = { endTime = it },
                                    label = { Text("Fine") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Note assistenza") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )

                            Button(
                                onClick = {
                                    onUpdateShift(
                                        shift.copy(
                                            startTime = startTime.trim(),
                                            endTime = endTime.trim(),
                                            notes = notes.trim(),
                                            supportSquad = eventName.trim()
                                        )
                                    )
                                    onUpdateAssistenza(
                                        shift.copy(
                                            startTime = startTime.trim(),
                                            endTime = endTime.trim(),
                                            notes = notes.trim(),
                                            supportSquad = eventName.trim()
                                        ),
                                        currentAssistenzaStation,
                                        assStationCode,
                                        eventName.trim()
                                    )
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val squadSuffix = if (shift.supportSquad.isNotBlank()) " — ${shift.supportSquad}" else ""
                        Text(
                            text = "${ShiftKind.fromCode(shift.kind).label}$squadSuffix",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text("Stato guardia (tocca per modificare subito)", style = MaterialTheme.typography.labelMedium)
                        val availableStatuses = if (isPastShift) {
                            listOf(ShiftStatus.COMPLETATA, ShiftStatus.SALTATA)
                        } else {
                            ShiftStatus.entries
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableStatuses.forEach { st ->
                                val chipLabel = when {
                                    isPastShift && st == ShiftStatus.COMPLETATA -> "Presente"
                                    isPastShift && st == ShiftStatus.SALTATA -> "Assente / Non registrata"
                                    else -> st.label
                                }
                                FilterChip(
                                    selected = status == st.code,
                                    onClick = {
                                        status = st.code
                                        onUpdateShift(
                                            shift.copy(
                                                startTime = startTime.trim(),
                                                endTime = endTime.trim(),
                                                role = role,
                                                status = st.code,
                                                notes = notes.trim()
                                            )
                                        )
                                    },
                                    label = { Text(chipLabel) }
                                )
                            }
                        }
                        if (isPastShift) {
                            Text(
                                text = "Guardia passata: senza postazione resta assente/non registrata; scegliendo una postazione diventa automaticamente Presente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = startTime,
                                onValueChange = { startTime = it },
                                label = { Text("Inizio") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endTime,
                                onValueChange = { endTime = it },
                                label = { Text("Fine") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text("Ruolo in equipaggio", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CvTorinoCatalog.defaultRoles.forEach { r ->
                                FilterChip(
                                    selected = role == r,
                                    onClick = { role = r },
                                    label = { Text(r) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Note guardia (squadra, cambi...)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )

                        Button(
                            onClick = {
                                onUpdateShift(
                                    shift.copy(
                                        startTime = startTime.trim(),
                                        endTime = endTime.trim(),
                                        role = role,
                                        status = status,
                                        notes = notes.trim()
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Salva dettagli guardia")
                        }
                    }
                }
            }

            // Sezione Postazioni (1 o più) con checklist mezzo
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Postazioni del turno (${bundle.orderedStations.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(onClick = { showAddStation = true }) {
                        Icon(Icons.Default.AddLocationAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Aggiungi")
                    }
                }
            }

            if (bundle.orderedStations.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAddStation = true }
                    ) {
                        Text(
                            text = "Nessuna postazione ancora segnata. Tocca \"Aggiungi\" per scegliere tra 003, 007, 011, 055 (CTO), 360, 400, 410, 430 o inserire un'altra postazione.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(bundle.orderedStations, key = { it.id }) { st ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                                            text = "Postazione ${st.stationCode} — ${st.location}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (st.startTime.isNotBlank() || st.endTime.isNotBlank()) {
                                        Text(
                                            text = "Fascia: ${st.startTime.ifBlank { "?" }} – ${st.endTime.ifBlank { "?" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteStation(st) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Rimuovi postazione")
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            FilterChip(
                                selected = st.checklistDone,
                                onClick = { onToggleStationChecklist(st) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (st.checklistDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null
                                    )
                                },
                                label = {
                                    Text(
                                        if (st.checklistDone) "Checklist mezzo fatta" else "Segna checklist mezzo"
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Sezione Interventi / Uscite Secondari
            if (bundle.isOnlySecondari) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Trasporti Secondari (${bundle.secondaryTrips.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Button(onClick = onAddSecondaryTrip) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Trasporto secondario")
                        }
                    }
                }

                if (bundle.secondaryTrips.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Nessun trasporto secondario registrato. Tocca \"Trasporto secondario\" per segnarne uno.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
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
                            text = "Interventi 118 (${bundle.emergencyInterventions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = onAddSecondaryTrip) {
                                Text("+ Secondario")
                            }
                            Button(onClick = onNewIntervention) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Intervento")
                            }
                        }
                    }
                }

                if (bundle.emergencyInterventions.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Nessun intervento registrato in questa guardia.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Trasporti Secondari (${bundle.secondaryTrips.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedButton(onClick = onAddSecondaryTrip) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Secondario")
                            }
                        }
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

            item { Spacer(modifier = Modifier.height(64.dp)) }
        }
    }

    if (showAddStation) {
        AddStationDialog(
            onDismiss = { showAddStation = false },
            onAddPreset = onAddPresetStation,
            onAddCustom = onAddCustomStation
        )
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

    val sev = SeverityCode.fromCode(intervention.severity)
    val returnCode = ReturnOutcomeCode.fromCode(intervention.returnOutcome)
    val loc = LocationCode.fromCode(intervention.locationCode)
    val classLabel = Codici118Catalog.findClass(intervention.presumedClassCode)?.let { "${it.code} ${it.label}" }
    val foundLabel = Codici118Catalog.findFoundPathology(intervention.foundPathologyCode)?.let { "${it.code} ${it.label}" }
    val dynLabels = intervention.dynamicsCsv.split(",").filter { it.isNotBlank() }.map { code ->
        Codici118Catalog.findDynamic(code)?.let { "${it.code} ${it.label}" } ?: code
    }
    val procLabels = intervention.proceduresCsv.split(",").filter { it.isNotBlank() }.map { code ->
        Codici118Catalog.findProcedure(code)?.let { "${it.code} ${it.label}" } ?: code
    }
    val eqLabels = intervention.equipmentCsv.split(",").filter { it.isNotBlank() }.map { key ->
        CvTorinoCatalog.equipmentNameForKey(key)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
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
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Comprimi dettaglio" else "Espandi dettaglio",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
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
