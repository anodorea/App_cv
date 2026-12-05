package it.cvto.diario.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.Codici118Catalog
import it.cvto.diario.data.catalog.CvTorinoCatalog
import it.cvto.diario.data.catalog.StationPreset
import it.cvto.diario.data.catalog.VehicleType
import it.cvto.diario.ui.theme.vehicleColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddStationDialog(
    existingStationCodes: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onAddPreset: (preset: StationPreset, startTime: String, endTime: String, checklistDone: Boolean) -> Unit,
    onAddCustom: (code: String, type: VehicleType, location: String, startTime: String, endTime: String, checklistDone: Boolean) -> Unit
) {
    val normalizedExisting = remember(existingStationCodes) {
        existingStationCodes.map { it.trim().uppercase() }.toSet()
    }
    val availablePresets = remember(normalizedExisting) {
        CvTorinoCatalog.stations.filter { it.code.trim().uppercase() !in normalizedExisting }
    }
    var selectedPreset by remember(availablePresets) { mutableStateOf(availablePresets.firstOrNull()) }
    var useCustom by remember(availablePresets) { mutableStateOf(availablePresets.isEmpty()) }
    var customCode by remember { mutableStateOf("") }
    var customLocation by remember { mutableStateOf("Sede CV TO") }
    var customType by remember { mutableStateOf(VehicleType.MSB) }
    var customError by remember { mutableStateOf<String?>(null) }
    var startTime by remember { mutableStateOf("") }
    var endTime by remember { mutableStateOf("") }
    var checklistDone by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aggiungi postazione") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !useCustom,
                        onClick = { useCustom = false },
                        label = { Text("Postazioni Torino") }
                    )
                    FilterChip(
                        selected = useCustom,
                        onClick = { useCustom = true },
                        label = { Text("Altra postazione") }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (!useCustom) {
                    if (availablePresets.isEmpty()) {
                        Text(
                            text = "Tutte le postazioni predefinite sono già presenti.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 230.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(availablePresets) { station ->
                                val selected = selectedPreset?.code == station.code
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    tonalElevation = if (selected) 6.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedPreset = station }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "Postazione ${station.code} — ${station.location}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${station.vehicleType.label} • ${station.notes}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = vehicleColor(station.vehicleType)
                                        ) {
                                            Text(
                                                text = station.vehicleType.shortLabel,
                                                color = androidx.compose.ui.graphics.Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = customCode,
                        onValueChange = { customCode = it; customError = null },
                        label = { Text("Codice o nome postazione") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    customError?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customLocation,
                        onValueChange = { customLocation = it },
                        label = { Text("Ubicazione") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VehicleType.entries.filter { it != VehicleType.ASSISTENZA }.forEach { type ->
                            FilterChip(
                                selected = customType == type,
                                onClick = { customType = type },
                                label = { Text(type.shortLabel) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Fascia oraria in questa postazione (opzionale, utile se cambi postazione a metà turno):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Dalle (es. 20:00)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("Alle (es. 01:00)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { checklistDone = !checklistDone },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Checklist mezzo eseguita",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = checklistDone,
                        onCheckedChange = { checklistDone = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (useCustom) {
                        val cleaned = customCode.trim()
                        if (cleaned.isNotBlank()) {
                            if (cleaned.uppercase() in normalizedExisting) {
                                customError = "Postazione già inserita in questo turno"
                            } else {
                                onAddCustom(cleaned, customType, customLocation, startTime, endTime, checklistDone)
                                onDismiss()
                            }
                        }
                    } else {
                        selectedPreset?.let {
                            onAddPreset(it, startTime, endTime, checklistDone)
                            onDismiss()
                        }
                    }
                }
            ) {
                Text("Aggiungi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@Composable
fun SingleCodePickerDialog(
    title: String,
    items: List<Pair<String, String>>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, items, selectedCode) {
        val q = query.trim()
        val matched = if (q.isEmpty()) items
        else items.filter {
            it.first.contains(q, ignoreCase = true) || it.second.contains(q, ignoreCase = true)
        }
        matched.sortedByDescending { selectedCode.isNotBlank() && it.first == selectedCode }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cerca codice o testo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    item {
                        TextButton(
                            onClick = {
                                onSelect("")
                                onDismiss()
                            }
                        ) {
                            Text("Nessuna selezione")
                        }
                    }
                    items(filtered) { (code, label) ->
                        val isSelected = code == selectedCode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(code)
                                    onDismiss()
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = code,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(52.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi")
            }
        }
    )
}

@Composable
fun FoundPathologyPickerDialog(
    presumedClassCode: String,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterByClass by remember { mutableStateOf(presumedClassCode.isNotBlank()) }

    val baseList = remember(presumedClassCode, filterByClass) {
        if (filterByClass && presumedClassCode.isNotBlank()) {
            Codici118Catalog.foundPathologiesForClass(presumedClassCode)
        } else {
            Codici118Catalog.foundPathologies
        }
    }

    val filtered = remember(query, baseList) {
        val q = query.trim()
        if (q.isEmpty()) baseList
        else baseList.filter {
            it.code.contains(q, ignoreCase = true) || it.label.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Patologia riscontrata (Tab. B)") },
        text = {
            Column(modifier = Modifier.heightIn(max = 440.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cerca codice o patologia") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (presumedClassCode.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val clsLabel = Codici118Catalog.findClass(presumedClassCode)?.label ?: presumedClassCode
                        Text(
                            text = "Solo classe $presumedClassCode ($clsLabel)",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = filterByClass,
                            onCheckedChange = { filterByClass = it }
                        )
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 310.dp)) {
                    item {
                        TextButton(
                            onClick = {
                                onSelect("")
                                onDismiss()
                            }
                        ) {
                            Text("Nessuna selezione")
                        }
                    }
                    items(filtered) { item ->
                        val isSelected = item.code == selectedCode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(item.code)
                                    onDismiss()
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.code,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(56.dp)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi")
            }
        }
    )
}

@Composable
fun MultiCodePickerDialog(
    title: String,
    items: List<Pair<String, String>>,
    selectedCodes: List<String>,
    maxSelections: Int?,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var current by remember { mutableStateOf(selectedCodes) }

    val filtered = remember(query, items, current) {
        val q = query.trim()
        val matched = if (q.isEmpty()) items
        else items.filter {
            it.first.contains(q, ignoreCase = true) || it.second.contains(q, ignoreCase = true)
        }
        matched.sortedByDescending { it.first in current }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (maxSelections != null) "$title (max $maxSelections)"
                else title
            )
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 440.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cerca codice o voce") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 330.dp)) {
                    items(filtered) { (code, label) ->
                        val checked = code in current
                        val canCheck = checked || maxSelections == null || current.size < maxSelections
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canCheck) {
                                    current = if (checked) {
                                        current - code
                                    } else {
                                        current + code
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                enabled = canCheck,
                                onCheckedChange = { wantCheck ->
                                    current = if (wantCheck && canCheck) current + code else current - code
                                }
                            )
                            Text(
                                text = "$code — $label",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(current)
                    onDismiss()
                }
            ) {
                Text("Conferma (${current.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}
