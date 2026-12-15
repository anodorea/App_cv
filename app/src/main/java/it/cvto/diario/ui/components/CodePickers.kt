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
import it.cvto.diario.data.catalog.CodiciSearchEngine

@Composable
fun SingleCodePickerDialog(
    title: String,
    items: List<Pair<String, String>>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    extraKeywordsProvider: (String) -> String = { "" }
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val compiled = remember(q) { CodiciSearchEngine.compileQuery(q) }
    val filtered = remember(compiled, items, selectedCode, extraKeywordsProvider) {
        if (compiled.isEmpty) {
            items.sortedByDescending { selectedCode.isNotBlank() && it.first == selectedCode }
        } else {
            items
                .mapNotNull { entry ->
                    val score = compiled.score(
                        code = entry.first,
                        primaryText = entry.second,
                        extraKeywords = extraKeywordsProvider(entry.first)
                    )
                    if (score > 0) entry to score else null
                }
                .sortedWith(
                    compareByDescending<Pair<Pair<String, String>, Int>> { it.second }
                        .thenByDescending { selectedCode.isNotBlank() && it.first.first == selectedCode }
                )
                .map { it.first }
        }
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
                    if (filtered.isEmpty() && q.isNotEmpty()) {
                        item {
                            Text(
                                text = "Nessuna voce trovata per \"$q\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                            )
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

    val q = query.trim()
    val compiled = remember(q) { CodiciSearchEngine.compileQuery(q) }
    val filtered = remember(compiled, baseList, selectedCode) {
        if (compiled.isEmpty) {
            baseList.sortedByDescending { selectedCode.isNotBlank() && it.code == selectedCode }
        } else {
            baseList
                .mapNotNull { item ->
                    val score = compiled.score(
                        code = item.code,
                        primaryText = item.label,
                        extraKeywords = CodiciSearchEngine.keywordsForFound(item.code)
                    )
                    if (score > 0) item to score else null
                }
                .sortedWith(
                    compareByDescending<Pair<it.cvto.diario.data.catalog.FoundPathology, Int>> { it.second }
                        .thenByDescending { selectedCode.isNotBlank() && it.first.code == selectedCode }
                )
                .map { it.first }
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
                    if (filtered.isEmpty() && q.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (filterByClass && presumedClassCode.isNotBlank()) {
                                        "Nessuna patologia trovata nella classe $presumedClassCode per \"$q\"."
                                    } else {
                                        "Nessuna patologia trovata per \"$q\"."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (filterByClass && presumedClassCode.isNotBlank()) {
                                    TextButton(onClick = { filterByClass = false }) {
                                        Text("Cerca in tutte le classi")
                                    }
                                }
                            }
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
    onDismiss: () -> Unit,
    extraKeywordsProvider: (String) -> String = { "" }
) {
    var query by remember { mutableStateOf("") }
    var current by remember { mutableStateOf(selectedCodes) }

    val q = query.trim()
    val compiled = remember(q) { CodiciSearchEngine.compileQuery(q) }
    val filtered = remember(compiled, items, selectedCodes, extraKeywordsProvider) {
        if (compiled.isEmpty) {
            items.sortedByDescending { it.first in selectedCodes }
        } else {
            items
                .mapNotNull { entry ->
                    val score = compiled.score(
                        code = entry.first,
                        primaryText = entry.second,
                        extraKeywords = extraKeywordsProvider(entry.first)
                    )
                    if (score > 0) entry to score else null
                }
                .sortedWith(
                    compareByDescending<Pair<Pair<String, String>, Int>> { it.second }
                        .thenByDescending { it.first.first in selectedCodes }
                )
                .map { it.first }
        }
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
                    if (filtered.isEmpty() && q.isNotEmpty()) {
                        item {
                            Text(
                                text = "Nessuna voce trovata per \"$q\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                            )
                        }
                    }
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
