package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import it.cvto.diario.data.catalog.LocationCode
import it.cvto.diario.data.catalog.ProcedureCode
import it.cvto.diario.ui.theme.ColorBaseBlue

private enum class ReferenceTab(val label: String) {
    PATHOLOGIES("Patologie"),
    PROCEDURES("Prestazioni"),
    DYNAMICS_LOCATIONS("Dinamiche & Luoghi")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CodiciReferenceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(ReferenceTab.PATHOLOGIES) }
    var expandedClasses by remember { mutableStateOf(setOf<String>()) }
    var expandedPathologies by remember { mutableStateOf(setOf<String>()) }

    val q = query.trim()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Codici e Prestazioni 118") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Cerca codice, patologia o prestazione...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReferenceTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activeTab) {
                    ReferenceTab.PATHOLOGIES -> {
                        val visibleClasses = Codici118Catalog.pathologyClasses.filter { cls ->
                            if (q.isEmpty()) true
                            else {
                                val clsMatch = cls.code.contains(q, true) || cls.label.contains(q, true)
                                val foundMatch = Codici118Catalog.foundPathologiesForClass(cls.code)
                                    .any { it.code.contains(q, true) || it.label.contains(q, true) }
                                clsMatch || foundMatch
                            }
                        }
                        if (visibleClasses.isEmpty()) {
                            item {
                                Text(
                                    text = "Nessuna patologia trovata per \"$q\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            items(visibleClasses, key = { it.code }) { cls ->
                                val allFound = Codici118Catalog.foundPathologiesForClass(cls.code)
                                val baseProcs = Codici118Catalog.baseProceduresForPathologyClass(cls.code)
                                val isExpanded = q.isNotEmpty() || cls.code in expandedClasses

                                val displayedFound = if (q.isEmpty()) {
                                    allFound
                                } else {
                                    val filtered = allFound.filter {
                                        it.code.contains(q, true) || it.label.contains(q, true)
                                    }
                                    filtered.ifEmpty { allFound }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    tonalElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    expandedClasses = if (cls.code in expandedClasses) {
                                                        expandedClasses - cls.code
                                                    } else {
                                                        expandedClasses + cls.code
                                                    }
                                                },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${cls.code} — ${cls.label}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${allFound.size} patologie Tab. B (tocca per prestazioni Base)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null
                                            )
                                        }

                                        AnimatedVisibility(visible = isExpanded) {
                                            Column(
                                                modifier = Modifier.padding(top = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                displayedFound.forEach { fp ->
                                                    val isPatExpanded = fp.code in expandedPathologies
                                                    Column(modifier = Modifier.fillMaxWidth()) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable {
                                                                    expandedPathologies = if (isPatExpanded) {
                                                                        expandedPathologies - fp.code
                                                                    } else {
                                                                        expandedPathologies + fp.code
                                                                    }
                                                                }
                                                                .padding(vertical = 4.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.weight(1f),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    text = fp.code,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.width(48.dp)
                                                                )
                                                                Text(
                                                                    text = fp.label,
                                                                    style = MaterialTheme.typography.bodySmall
                                                                )
                                                            }
                                                            Icon(
                                                                imageVector = if (isPatExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                                contentDescription = "Prestazioni correlate",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }

                                                        AnimatedVisibility(visible = isPatExpanded) {
                                                            Surface(
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(start = 12.dp, top = 4.dp, bottom = 6.dp)
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier.padding(10.dp),
                                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    Text(
                                                                        text = "Prestazioni correlate (solo Base)",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = ColorBaseBlue
                                                                    )
                                                                    baseProcs.forEach { proc ->
                                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                                            Text(
                                                                                text = proc.code,
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                fontWeight = FontWeight.Bold,
                                                                                modifier = Modifier.width(68.dp)
                                                                            )
                                                                            Text(
                                                                                text = proc.label,
                                                                                style = MaterialTheme.typography.bodySmall
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    HorizontalDivider()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ReferenceTab.PROCEDURES -> {
                        val filteredProcs = Codici118Catalog.procedures.filter { p ->
                            !p.isAdvanced && (q.isEmpty() || p.code.contains(q, true) || p.label.contains(q, true))
                        }
                        items(filteredProcs, key = { it.code }) { proc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    ProcedureRefRow(proc = proc)
                                }
                            }
                        }
                    }

                    ReferenceTab.DYNAMICS_LOCATIONS -> {
                        item {
                            Text(
                                text = "Località 118 (Lettere)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val locs = LocationCode.entries.filter {
                            q.isEmpty() || it.code.contains(q, true) || it.label.contains(q, true)
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    locs.forEach { loc ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = loc.code,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.width(32.dp)
                                            )
                                            Text(
                                                text = loc.label,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Dinamiche riscontrate (Tab. C)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val dyns = Codici118Catalog.dynamics.filter {
                            q.isEmpty() || it.code.contains(q, true) || it.label.contains(q, true)
                        }
                        items(dyns, key = { it.code }) { dyn ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dyn.code,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(36.dp)
                                    )
                                    Text(
                                        text = dyn.label,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun ProcedureRefRow(proc: ProcedureCode) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = proc.code,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = ColorBaseBlue,
            modifier = Modifier.width(74.dp)
        )
        Text(
            text = proc.label,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
