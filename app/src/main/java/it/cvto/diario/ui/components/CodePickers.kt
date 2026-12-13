package it.cvto.diario.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
                    items(filtered, key = { it.first }) { (code, label) ->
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
                    items(filtered, key = { it.code }) { item ->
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

    val filtered = remember(query, items, selectedCodes) {
        val q = query.trim()
        val matched = if (q.isEmpty()) items
        else items.filter {
            it.first.contains(q, ignoreCase = true) || it.second.contains(q, ignoreCase = true)
        }
        matched.sortedByDescending { it.first in selectedCodes }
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
                    items(filtered, key = { it.first }) { (code, label) ->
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
