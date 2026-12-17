package it.cvto.diario.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.Codici118Catalog
import it.cvto.diario.data.catalog.CodiciSearchEngine
import it.cvto.diario.data.catalog.CvTorinoCatalog
import it.cvto.diario.data.catalog.EquipmentCategory
import it.cvto.diario.data.catalog.LocationCode
import it.cvto.diario.data.catalog.ReturnOutcomeCode
import it.cvto.diario.data.catalog.SeverityCode
import it.cvto.diario.data.catalog.VehicleType
import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.InterventionEntity
import it.cvto.diario.data.db.SECONDARY_TRIP_SEVERITY
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.FoundPathologyPickerDialog
import it.cvto.diario.ui.components.MultiCodePickerDialog
import it.cvto.diario.ui.components.SingleCodePickerDialog
import it.cvto.diario.ui.theme.returnCodeBgColor
import it.cvto.diario.ui.theme.returnCodeContentColor
import it.cvto.diario.ui.theme.severityBgColor
import it.cvto.diario.ui.theme.severityContentColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterventionFormScreen(
    shiftId: Long,
    existingIntervention: InterventionEntity?,
    shiftBundle: ShiftWithDetails?,
    customEquipment: List<CustomEquipmentEntity>,
    onBack: () -> Unit,
    onSave: (InterventionEntity) -> Unit
) {
    val isEditing = existingIntervention != null
    val initialStationCode = remember(existingIntervention?.id, shiftBundle) {
        existingIntervention?.stationCode ?: (
            shiftBundle?.orderedStations
                ?.firstOrNull { it.vehicleType != VehicleType.SECONDARI.name }
                ?.stationCode
                ?: shiftBundle?.orderedStations?.firstOrNull()?.stationCode.orEmpty()
        )
    }

    var severity by remember(existingIntervention?.id) {
        mutableStateOf(
            existingIntervention?.let { SeverityCode.fromCode(it.severity) } ?: SeverityCode.VERDE
        )
    }
    var stationCode by remember(existingIntervention?.id) {
        mutableStateOf(initialStationCode)
    }
    var presumedClassCode by remember(existingIntervention?.id) {
        mutableStateOf(existingIntervention?.presumedClassCode ?: "19")
    }
    var foundPathologyCode by remember(existingIntervention?.id) {
        mutableStateOf(existingIntervention?.foundPathologyCode.orEmpty())
    }
    var selectedDynamics by remember(existingIntervention?.id) {
        mutableStateOf(
            existingIntervention?.dynamicsCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: listOf("16")
        )
    }
    var selectedProcedures by remember(existingIntervention?.id) {
        mutableStateOf(
            existingIntervention?.proceduresCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: listOf("66")
        )
    }
    var selectedEquipment by remember(existingIntervention?.id) {
        mutableStateOf(
            existingIntervention?.equipmentCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
        )
    }
    var returnOutcome by remember(existingIntervention?.id) {
        mutableStateOf(
            existingIntervention?.let { ReturnOutcomeCode.fromCode(it.returnOutcome) }
                ?: ReturnOutcomeCode.VERDE
        )
    }
    var returnColorCustomized by remember(existingIntervention?.id) {
        mutableStateOf(
            existingIntervention != null &&
                ReturnOutcomeCode.fromCode(existingIntervention.returnOutcome) !=
                ReturnOutcomeCode.fromCode(existingIntervention.severity)
        )
    }
    var selectedLocation by remember(existingIntervention?.id) {
        mutableStateOf(
            if (existingIntervention != null) {
                LocationCode.fromCode(existingIntervention.locationCode)
            } else {
                LocationCode.K
            }
        )
    }
    var notes by remember(existingIntervention?.id) {
        mutableStateOf(existingIntervention?.notes.orEmpty())
    }
    var isSaving by remember(existingIntervention?.id) { mutableStateOf(false) }

    LaunchedEffect(shiftBundle, existingIntervention) {
        if (existingIntervention == null && stationCode.isBlank()) {
            val preferred = shiftBundle?.orderedStations
                ?.firstOrNull { it.vehicleType != VehicleType.SECONDARI.name }
                ?: shiftBundle?.orderedStations?.firstOrNull()
            preferred?.stationCode?.let { stationCode = it }
        }
    }

    var showClassDialog by remember { mutableStateOf(false) }
    var showFoundDialog by remember { mutableStateOf(false) }
    var showDynamicsDialog by remember { mutableStateOf(false) }
    var showProceduresDialog by remember { mutableStateOf(false) }

    // Determina se la postazione selezionata è MSA (Avanzata) oppure MSB (Base).
    val selectedStationType = remember(stationCode, shiftBundle) {
        val fromShift = shiftBundle?.orderedStations
            ?.firstOrNull { it.stationCode == stationCode }?.vehicleType
        val fromCatalog = CvTorinoCatalog.findStation(stationCode)?.vehicleType?.name
        fromShift ?: fromCatalog
    }
    val isSecondariSelected = selectedStationType == VehicleType.SECONDARI.name
    val showAdvancedEquipment = when (selectedStationType) {
        VehicleType.MSB.name -> false
        VehicleType.MSA1.name, VehicleType.MSA2.name -> true
        else -> shiftBundle?.hasAdvancedVehicle ?: false
    }
    val visibleCustomEq = remember(customEquipment, showAdvancedEquipment, selectedEquipment) {
        customEquipment
            .filter { showAdvancedEquipment || !it.isAdvanced }
            .sortedByDescending { eq -> eq.name in selectedEquipment }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Annulla",
            title = if (isEditing) "Modifica Intervento" else "Nuovo Intervento",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (shiftBundle != null && shiftBundle.orderedStations.isNotEmpty()) {
                item {
                    Text(
                        text = "Postazione",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        shiftBundle.orderedStations.forEach { st ->
                            FilterChip(
                                selected = stationCode == st.stationCode,
                                onClick = { stationCode = st.stationCode },
                                label = { Text("${st.stationCode} (${st.vehicleType})") }
                            )
                        }
                        if (shiftBundle.orderedStations.none { it.vehicleType == VehicleType.SECONDARI.name }) {
                            FilterChip(
                                selected = isSecondariSelected,
                                onClick = { stationCode = "Secondari" },
                                label = { Text("Trasporto Secondario") }
                            )
                        }
                    }
                }
            } else {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !isSecondariSelected,
                            onClick = { if (isSecondariSelected) stationCode = "" },
                            label = { Text("Intervento 118") }
                        )
                        FilterChip(
                            selected = isSecondariSelected,
                            onClick = { stationCode = "Secondari" },
                            label = { Text("Trasporto Secondario") }
                        )
                    }
                }
            }

            if (isSecondariSelected) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Trasporto Secondario",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Trasporto interospedaliero (ospedale ↔ ospedale): non richiede codice gravità, patologia, località o presidi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item {
                    Button(
                        enabled = !isSaving,
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            onSave(
                                InterventionEntity(
                                    id = existingIntervention?.id ?: 0L,
                                    shiftId = shiftId,
                                    stationCode = stationCode.ifBlank { "Secondari" },
                                    severity = SECONDARY_TRIP_SEVERITY
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("Salva trasporto secondario")
                    }
                }
            } else {
            // Riga 1: Chiamata (B, V, G, R + Codice Tab. A in fondo alla riga)
            item {
                val presumedObj = Codici118Catalog.findClass(presumedClassCode)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Chiamata (invio 118)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SeverityCode.entries.forEach { sev ->
                                val selected = severity == sev
                                OutlinedButton(
                                    onClick = {
                                        severity = sev
                                        if (!returnColorCustomized) {
                                            returnOutcome = ReturnOutcomeCode.fromCode(sev.code)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f)
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) severityBgColor(sev) else severityBgColor(sev).copy(alpha = 0.28f),
                                        contentColor = if (selected) severityContentColor(sev) else MaterialTheme.colorScheme.onSurface
                                    ),
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = sev.label.take(1),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showClassDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.width(86.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (presumedClassCode.isBlank()) "Cod. --" else "Cod. $presumedClassCode",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (presumedObj != null) {
                            Text(
                                text = "Classe presunta: ${presumedObj.code} — ${presumedObj.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Riga 2 (simmetrica): Rientro (B, V, G, R, N + Codice Tab. B in fondo alla riga)
            item {
                val foundObj = Codici118Catalog.findFoundPathology(foundPathologyCode)
                val primaryReturnCodes = listOf(
                    ReturnOutcomeCode.BIANCO,
                    ReturnOutcomeCode.VERDE,
                    ReturnOutcomeCode.GIALLO,
                    ReturnOutcomeCode.ROSSO,
                    ReturnOutcomeCode.NERO
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rientro / Esito",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (returnOutcome != ReturnOutcomeCode.NONE) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        returnOutcome = ReturnOutcomeCode.NONE
                                        returnColorCustomized = true
                                    },
                                    label = { Text("Azzera") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            primaryReturnCodes.forEach { ret ->
                                val selected = returnOutcome == ret
                                OutlinedButton(
                                    onClick = {
                                        returnOutcome = if (selected) ReturnOutcomeCode.NONE else ret
                                        returnColorCustomized = true
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f)
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) returnCodeBgColor(ret) else returnCodeBgColor(ret).copy(alpha = 0.28f),
                                        contentColor = if (selected) returnCodeContentColor(ret) else MaterialTheme.colorScheme.onSurface
                                    ),
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = ret.label.take(1),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showFoundDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.width(86.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                val displayedReturnCode = when {
                                    foundPathologyCode.isNotBlank() -> "Cod. $foundPathologyCode"
                                    presumedClassCode.isNotBlank() -> "Cod. $presumedClassCode"
                                    else -> "Cod. --"
                                }
                                Text(
                                    text = displayedReturnCode,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (foundObj != null) {
                            Text(
                                text = "Patologia riscontrata: ${foundObj.code} — ${foundObj.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (presumedClassCode.isNotBlank()) {
                            Text(
                                text = "Rientro uguale a chiamata ($presumedClassCode) — tocca Cod. se cambia",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Località (Luogo 118: S, P, Y, K, L, Q, Z)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Località (luogo intervento)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LocationCode.entries.forEach { loc ->
                                val selected = selectedLocation == loc
                                OutlinedButton(
                                    onClick = {
                                        selectedLocation = if (selected) null else loc
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    ),
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = loc.code,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                        Text(
                            text = selectedLocation?.let {
                                "${it.code} — ${it.label}"
                            } ?: "S strada • P pubbl. • Y sport • K casa • L lavoro • Q scuola • Z altro",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selectedLocation != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Dinamica & Prestazioni
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Dinamica e Prestazioni 118",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val dynText = remember(selectedDynamics) {
                            if (selectedDynamics.isEmpty()) {
                                "Dinamica riscontrata (Tab. C, max 2)"
                            } else {
                                selectedDynamics.joinToString(", ") { code ->
                                    Codici118Catalog.findDynamic(code)?.let { "${it.code} ${it.label}" } ?: code
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { showDynamicsDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(dynText)
                        }

                        val procText = remember(selectedProcedures, showAdvancedEquipment) {
                            if (selectedProcedures.isEmpty()) {
                                if (showAdvancedEquipment) {
                                    "Prestazioni erogate 118 (Base + Avanzata)"
                                } else {
                                    "Prestazioni erogate 118 (solo Base)"
                                }
                            } else {
                                selectedProcedures.joinToString(", ") { code ->
                                    Codici118Catalog.findProcedure(code)?.let { "${it.code} ${it.label}" } ?: code
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { showProceduresDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(procText)
                        }
                    }
                }
            }

            // Presidi filtrati: su Base solo presidi Base; su MSA entrambi (Avanzata + Base)
            item {
                Text(
                    text = if (showAdvancedEquipment) {
                        "Presidi utilizzati (Base + Avanzata)"
                    } else {
                        "Presidi utilizzati (solo Base)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            val categoriesOrder = if (showAdvancedEquipment) {
                listOf(
                    EquipmentCategory.AVANZATA,
                    EquipmentCategory.BASE_VIE_AEREE,
                    EquipmentCategory.BASE_TRASPORTO
                )
            } else {
                listOf(
                    EquipmentCategory.BASE_VIE_AEREE,
                    EquipmentCategory.BASE_TRASPORTO
                )
            }

            categoriesOrder.forEach { category ->
                item {
                    val itemsInCat = remember(category, selectedEquipment) {
                        CvTorinoCatalog.equipment
                            .filter { it.category == category }
                            .sortedByDescending { eq -> eq.id in selectedEquipment || eq.name in selectedEquipment }
                    }
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsInCat.forEach { eq ->
                            val selected = eq.id in selectedEquipment || eq.name in selectedEquipment
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedEquipment = if (selected) {
                                        selectedEquipment.filterNot { it == eq.id || it == eq.name }
                                    } else {
                                        selectedEquipment + eq.id
                                    }
                                },
                                label = { Text(eq.name) }
                            )
                        }
                    }
                }
            }

            if (visibleCustomEq.isNotEmpty()) {
                item {
                    Text(
                        text = "Presidi personalizzati",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        visibleCustomEq.forEach { eq ->
                            val selected = eq.name in selectedEquipment
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedEquipment = if (selected) {
                                        selectedEquipment - eq.name
                                    } else {
                                        selectedEquipment + eq.name
                                    }
                                },
                                label = { Text(eq.name) }
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note personali anonime (NON inserire nomi o dati paziente)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }

            item {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        if (isSaving) return@Button
                        isSaving = true
                        val savedProcedures = if (showAdvancedEquipment) {
                            selectedProcedures
                        } else {
                            selectedProcedures.filterNot {
                                Codici118Catalog.findProcedure(it)?.isAdvanced == true
                            }
                        }
                        val savedEquipment = if (showAdvancedEquipment) {
                            selectedEquipment
                        } else {
                            selectedEquipment.filterNot { eqKey ->
                                val catEq = CvTorinoCatalog.equipment.firstOrNull {
                                    it.id == eqKey || it.name == eqKey
                                }
                                val custEq = customEquipment.firstOrNull { it.name == eqKey }
                                (catEq?.category == EquipmentCategory.AVANZATA) ||
                                    (custEq?.isAdvanced == true)
                            }
                        }
                        onSave(
                            InterventionEntity(
                                id = existingIntervention?.id ?: 0L,
                                shiftId = shiftId,
                                stationCode = stationCode,
                                severity = severity.code,
                                presumedClassCode = presumedClassCode,
                                foundPathologyCode = foundPathologyCode,
                                dynamicsCsv = selectedDynamics.joinToString(","),
                                proceduresCsv = savedProcedures.joinToString(","),
                                equipmentCsv = savedEquipment.joinToString(","),
                                returnOutcome = returnOutcome.code,
                                locationCode = selectedLocation?.code.orEmpty(),
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(if (isEditing) "Aggiorna intervento" else "Salva intervento")
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
            }
        }
    }

    if (showClassDialog) {
        val pathologyClassItems = remember {
            Codici118Catalog.pathologyClasses.map { it.code to it.label }
        }
        SingleCodePickerDialog(
            title = "Classe patologia presunta (Tab. A)",
            items = pathologyClassItems,
            selectedCode = presumedClassCode,
            onSelect = { presumedClassCode = it },
            onDismiss = { showClassDialog = false },
            extraKeywordsProvider = CodiciSearchEngine::keywordsForClass
        )
    }

    if (showFoundDialog) {
        FoundPathologyPickerDialog(
            presumedClassCode = presumedClassCode,
            selectedCode = foundPathologyCode,
            onSelect = { code ->
                foundPathologyCode = code
                if (presumedClassCode.isBlank() && code.isNotBlank()) {
                    Codici118Catalog.findFoundPathology(code)?.let {
                        presumedClassCode = it.classCode
                    }
                }
            },
            onDismiss = { showFoundDialog = false }
        )
    }

    if (showDynamicsDialog) {
        val dynamicItems = remember {
            Codici118Catalog.dynamics.map { it.code to it.label }
        }
        MultiCodePickerDialog(
            title = "Dinamica riscontrata (Tab. C)",
            items = dynamicItems,
            selectedCodes = selectedDynamics,
            maxSelections = 2,
            onConfirm = { selectedDynamics = it },
            onDismiss = { showDynamicsDialog = false },
            extraKeywordsProvider = CodiciSearchEngine::keywordsForDynamic
        )
    }

    if (showProceduresDialog) {
        val visibleProcedures = remember(showAdvancedEquipment) {
            Codici118Catalog.proceduresFor(includeAdvanced = showAdvancedEquipment)
                .map { it.code to it.label }
        }
        MultiCodePickerDialog(
            title = if (showAdvancedEquipment) "Prestazioni 118 (Base + Avanzata)" else "Prestazioni 118 (solo Base)",
            items = visibleProcedures,
            selectedCodes = selectedProcedures,
            maxSelections = null,
            onConfirm = { selectedProcedures = it },
            onDismiss = { showProceduresDialog = false },
            extraKeywordsProvider = CodiciSearchEngine::keywordsForProcedure
        )
    }
}
