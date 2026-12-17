package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.gear.DpiWashItem
import it.cvto.diario.data.gear.GearChecklistItem
import it.cvto.diario.data.gear.GearMaintenanceType
import it.cvto.diario.data.gear.GearTrackerState
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.CvSegmentedTabs
import it.cvto.diario.ui.components.cvSpring
import it.cvto.diario.ui.theme.CvGreenSelected
import it.cvto.diario.ui.theme.SeverityRedBg
import it.cvto.diario.ui.theme.SeverityYellowBg
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class GearTab(val label: String) {
    CHECKLIST("Checklist guardia"),
    DPI("Manutenzione & DPI")
}

@Composable
fun GearTrackerScreen(
    state: GearTrackerState,
    onBack: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onResetChecklist: (markUsedForMaintenance: Boolean) -> Unit,
    onSaveChecklistItem: (id: String?, label: String, linkedDpiIds: List<String>) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onIncrementDpiWash: (String) -> Unit,
    onDecrementDpiWash: (String) -> Unit,
    onToggleDpiNeedsMaintenance: (String) -> Unit,
    onSaveDpiItem: (
        id: String?,
        name: String,
        maxWashes: Int,
        washCount: Int,
        maintenanceType: String,
        addToChecklist: Boolean
    ) -> Unit,
    onDeleteDpiItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(GearTab.CHECKLIST) }
    var showChecklistDialog by remember { mutableStateOf(false) }
    var editingChecklistItem by remember { mutableStateOf<GearChecklistItem?>(null) }
    var showEndShiftResetDialog by remember { mutableStateOf(false) }
    var showDpiDialog by remember { mutableStateOf(false) }
    var editingDpiItem by remember { mutableStateOf<DpiWashItem?>(null) }
    var pendingDeleteDpi by remember { mutableStateOf<DpiWashItem?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }
    val dpiById = remember(state.dpiItems) { state.dpiItems.associateBy { it.id } }

    Column(modifier = modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Impostazioni",
            title = "Equipaggiamento & DPI",
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            val gearTabOptions = remember { GearTab.entries.map { it to it.label } }
            CvSegmentedTabs(
                options = gearTabOptions,
                selected = selectedTab,
                onSelect = { selectedTab = it }
            )
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (slideInHorizontally(tween(260, easing = CvMotionEasing)) { w ->
                    if (forward) w / 4 else -w / 4
                } + fadeIn(tween(220, easing = CvMotionEasing))) togetherWith
                    (slideOutHorizontally(tween(220, easing = CvMotionEasing)) { w ->
                        if (forward) -w / 6 else w / 6
                    } + fadeOut(tween(150)))
            },
            label = "gearTabs",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                GearTab.CHECKLIST -> ChecklistTabContent(
                    state = state,
                    dpiById = dpiById,
                    onToggleItem = onToggleChecklistItem,
                    onRequestReset = {
                        val hasCheckedLinked = state.checklist.any { chk ->
                            chk.checked && chk.linkedDpiIds.any { it in dpiById }
                        }
                        if (hasCheckedLinked) {
                            showEndShiftResetDialog = true
                        } else {
                            onResetChecklist(false)
                        }
                    },
                    onOpenAddDialog = {
                        editingChecklistItem = null
                        showChecklistDialog = true
                    },
                    onEditItem = { item ->
                        editingChecklistItem = item
                        showChecklistDialog = true
                    },
                    onDeleteItem = onDeleteChecklistItem,
                    onOpenMaintenanceTab = { selectedTab = GearTab.DPI }
                )

                GearTab.DPI -> DpiTabContent(
                    state = state,
                    dateFormatter = dateFormatter,
                    onIncrementWash = onIncrementDpiWash,
                    onDecrementWash = onDecrementDpiWash,
                    onToggleNeedsMaintenance = onToggleDpiNeedsMaintenance,
                    onOpenAddDpi = {
                        editingDpiItem = null
                        showDpiDialog = true
                    },
                    onEditDpi = { item ->
                        editingDpiItem = item
                        showDpiDialog = true
                    },
                    onRequestDeleteDpi = { item ->
                        pendingDeleteDpi = item
                    }
                )
            }
        }
    }

    if (showChecklistDialog) {
        ChecklistItemDialog(
            existing = editingChecklistItem,
            dpiItems = state.dpiItems,
            onDismiss = { showChecklistDialog = false },
            onConfirm = { label, linkedIds ->
                onSaveChecklistItem(editingChecklistItem?.id, label, linkedIds)
                showChecklistDialog = false
            }
        )
    }

    if (showEndShiftResetDialog) {
        AlertDialog(
            onDismissRequest = { showEndShiftResetDialog = false },
            title = { Text("Fine guardia") },
            text = {
                Text(
                    "Vuoi segnare i capi e l'equipaggiamento usati in questa guardia come " +
                        "da lavare / controllare prima di azzerare le spunte?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEndShiftResetDialog = false
                        onResetChecklist(true)
                    }
                ) {
                    Text("Azzera e segna")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showEndShiftResetDialog = false }) {
                        Text("Annulla")
                    }
                    TextButton(
                        onClick = {
                            showEndShiftResetDialog = false
                            onResetChecklist(false)
                        }
                    ) {
                        Text("Solo azzera")
                    }
                }
            }
        )
    }

    if (showDpiDialog) {
        DpiItemDialog(
            existing = editingDpiItem,
            onDismiss = { showDpiDialog = false },
            onConfirm = { name, maxWashes, washCount, maintenanceType, addToChecklist ->
                onSaveDpiItem(
                    editingDpiItem?.id,
                    name,
                    maxWashes,
                    washCount,
                    maintenanceType,
                    addToChecklist
                )
                showDpiDialog = false
            }
        )
    }

    pendingDeleteDpi?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDpi = null },
            title = { Text("Elimina manutenzione / DPI") },
            text = {
                Text(
                    "Vuoi eliminare \"${target.name}\" e il relativo storico? " +
                        "Verrà scollegato anche dalla checklist."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDpiItem(target.id)
                        pendingDeleteDpi = null
                    }
                ) {
                    Text("Elimina", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDpi = null }) {
                    Text("Annulla")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChecklistTabContent(
    state: GearTrackerState,
    dpiById: Map<String, DpiWashItem>,
    onToggleItem: (String) -> Unit,
    onRequestReset: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onEditItem: (GearChecklistItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onOpenMaintenanceTab: () -> Unit
) {
    val totalCount = state.checklist.size
    val checkedCount = state.checklist.count { it.checked }
    val progress = if (totalCount > 0) checkedCount.toFloat() / totalCount.toFloat() else 0f
    val allReady = totalCount > 0 && checkedCount == totalCount
    val pendingLinkedCount = remember(state.checklist, dpiById) {
        state.checklist
            .flatMap { it.linkedDpiIds }
            .distinct()
            .count { id -> dpiById[id]?.needsMaintenance == true }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (allReady) "Tutto pronto per la guardia" else "Pronti: $checkedCount / $totalCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (allReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    if (pendingLinkedCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SeverityYellowBg.copy(alpha = 0.18f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenMaintenanceTab)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = SeverityYellowBg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$pendingLinkedCount dotazioni collegate richiedono manutenzione →",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenAddDialog,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Voce")
                        }
                        OutlinedButton(
                            onClick = onRequestReset,
                            enabled = checkedCount > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Azzera")
                        }
                    }
                }
            }
        }

        if (state.checklist.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nessuna voce nella checklist. Aggiungine una con + Voce.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.checklist, key = { it.id }) { item ->
                val linkedItems = remember(item.linkedDpiIds, dpiById) {
                    item.linkedDpiIds.mapNotNull { dpiById[it] }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onToggleItem(item.id) }
                        .animateContentSize(cvSpring())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.checked) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = if (item.checked) {
                                    CvGreenSelected
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (item.checked) FontWeight.Normal else FontWeight.Medium,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (item.checked) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onEditItem(item) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Modifica e collega",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteItem(item.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Elimina voce",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (linkedItems.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.padding(start = 36.dp, end = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                linkedItems.forEach { dpi ->
                                    val mType = GearMaintenanceType.fromCode(dpi.maintenanceType)
                                    val maxSafe = dpi.maxWashes.coerceAtLeast(1)
                                    val isOver = dpi.washCount >= maxSafe
                                    val badgeColor = when {
                                        isOver -> SeverityRedBg
                                        dpi.needsMaintenance -> SeverityYellowBg
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    val badgeTextColor = when {
                                        isOver -> Color.White
                                        dpi.needsMaintenance -> Color(0xFF1A1400)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val shortStatus = when {
                                        dpi.needsMaintenance -> mType.pendingLabel
                                        isOver -> "${dpi.washCount}/$maxSafe !"
                                        else -> "${dpi.washCount}/$maxSafe"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = badgeColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onOpenMaintenanceTab)
                                    ) {
                                        Text(
                                            text = "${dpi.name} • $shortStatus",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (dpi.needsMaintenance || isOver) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Medium
                                            },
                                            color = badgeTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DpiTabContent(
    state: GearTrackerState,
    dateFormatter: DateTimeFormatter,
    onIncrementWash: (String) -> Unit,
    onDecrementWash: (String) -> Unit,
    onToggleNeedsMaintenance: (String) -> Unit,
    onOpenAddDpi: () -> Unit,
    onEditDpi: (DpiWashItem) -> Unit,
    onRequestDeleteDpi: (DpiWashItem) -> Unit
) {
    val sortedItems = remember(state.dpiItems) {
        state.dpiItems.sortedByDescending { it.needsMaintenance }
    }
    val linkedChecklistByDpiId = remember(state.checklist) {
        val map = mutableMapOf<String, MutableList<String>>()
        state.checklist.forEach { chk ->
            chk.linkedDpiIds.forEach { dpiId ->
                map.getOrPut(dpiId) { mutableListOf() }.add(chk.label)
            }
        }
        map
    }

    val pendingCount = state.dpiItems.count { it.needsMaintenance }
    val overLimitCount = state.dpiItems.count { it.washCount >= it.maxWashes }
    val nearLimitCount = state.dpiItems.count {
        val max = it.maxWashes.coerceAtLeast(1)
        it.washCount < it.maxWashes && it.washCount.toFloat() / max.toFloat() >= 0.8f
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${state.dpiItems.size} dotazioni monitorate",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        val alertSummary = when {
                            pendingCount > 0 -> "$pendingCount da lavare o controllare"
                            overLimitCount > 0 -> "$overLimitCount oltre il limite cicli"
                            nearLimitCount > 0 -> "$nearLimitCount vicini al limite cicli"
                            else -> "Tutto pulito ed entro i cicli consigliati"
                        }
                        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                        val warningTextColor = if (isDark) SeverityYellowBg else Color(0xFFB45309)
                        val alertColor = when {
                            overLimitCount > 0 -> MaterialTheme.colorScheme.error
                            pendingCount > 0 || nearLimitCount > 0 -> warningTextColor
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = alertSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = alertColor,
                            fontWeight = if (pendingCount > 0 || overLimitCount > 0 || nearLimitCount > 0) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = onOpenAddDpi) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Voce")
                    }
                }
            }
        }

        if (sortedItems.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nessuna dotazione monitorata. Aggiungine una con + Voce.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(sortedItems, key = { it.id }) { item ->
                val mType = GearMaintenanceType.fromCode(item.maintenanceType)
                val maxSafe = item.maxWashes.coerceAtLeast(1)
                val ratio = item.washCount.toFloat() / maxSafe.toFloat()
                val isOver = item.washCount >= maxSafe
                val isNear = !isOver && ratio >= 0.8f
                val statusColor = when {
                    isOver -> SeverityRedBg
                    isNear || item.needsMaintenance -> SeverityYellowBg
                    else -> CvGreenSelected
                }
                val pillTextColor = if (isOver || (!isNear && !item.needsMaintenance)) {
                    Color.White
                } else {
                    Color(0xFF1A1400)
                }
                val formattedLastWash = remember(item.lastWashIso) {
                    if (item.lastWashIso.isBlank()) null
                    else runCatching { LocalDate.parse(item.lastWashIso).format(dateFormatter) }.getOrNull()
                }
                val linkedLabels = linkedChecklistByDpiId[item.id].orEmpty()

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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 3.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = mType.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (item.needsMaintenance) {
                                            SeverityYellowBg
                                        } else {
                                            CvGreenSelected.copy(alpha = 0.16f)
                                        },
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onToggleNeedsMaintenance(item.id) }
                                    ) {
                                        Text(
                                            text = if (item.needsMaintenance) mType.pendingLabel else "Pronto",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (item.needsMaintenance) {
                                                Color(0xFF1A1400)
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = statusColor
                            ) {
                                Text(
                                    text = "${item.washCount} / $maxSafe",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = pillTextColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            IconButton(
                                onClick = { onEditDpi(item) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Modifica",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRequestDeleteDpi(item) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Elimina",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0f, 1f) },
                            color = statusColor,
                            trackColor = statusColor.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        if (formattedLastWash != null || linkedLabels.isNotEmpty() || isOver || isNear) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (formattedLastWash != null) {
                                    Text(
                                        text = "${mType.lastDonePrefix}: $formattedLastWash",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (linkedLabels.isNotEmpty()) {
                                    Text(
                                        text = "Checklist: ${linkedLabels.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isOver || isNear) {
                                    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                                    val warningTextColor = if (isDark) SeverityYellowBg else Color(0xFFB45309)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (isOver) MaterialTheme.colorScheme.error else warningTextColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isOver) {
                                                mType.limitReachedMessage
                                            } else {
                                                "Vicino al limite consigliato"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isOver) MaterialTheme.colorScheme.error else warningTextColor
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDecrementWash(item.id) },
                                enabled = item.washCount > 0
                            ) {
                                Text("-1")
                            }
                            Button(
                                onClick = { onIncrementWash(item.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(mType.actionButtonLabel)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChecklistItemDialog(
    existing: GearChecklistItem?,
    dpiItems: List<DpiWashItem>,
    onDismiss: () -> Unit,
    onConfirm: (label: String, linkedDpiIds: List<String>) -> Unit
) {
    var label by remember(existing) { mutableStateOf(existing?.label.orEmpty()) }
    var selectedLinkedIds by remember(existing) {
        mutableStateOf(existing?.linkedDpiIds.orEmpty().toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Aggiungi alla checklist" else "Modifica voce checklist") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Oggetto o equipaggiamento") },
                    placeholder = { Text("Es. Guanti in nitrile / Occhiali") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (dpiItems.isNotEmpty()) {
                    Text(
                        text = "Collega a manutenzione / DPI (opzionale)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dpiItems.forEach { dpi ->
                            val isSelected = dpi.id in selectedLinkedIds
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedLinkedIds = if (isSelected) {
                                        selectedLinkedIds - dpi.id
                                    } else {
                                        selectedLinkedIds + dpi.id
                                    }
                                },
                                label = { Text(dpi.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(label, selectedLinkedIds.toList()) },
                enabled = label.isNotBlank()
            ) {
                Text(if (existing == null) "Aggiungi" else "Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DpiItemDialog(
    existing: DpiWashItem?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        maxWashes: Int,
        washCount: Int,
        maintenanceType: String,
        addToChecklist: Boolean
    ) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var maxWashesText by remember(existing) {
        mutableStateOf((existing?.maxWashes ?: 25).toString())
    }
    var washCountText by remember(existing) {
        mutableStateOf((existing?.washCount ?: 0).toString())
    }
    var selectedType by remember(existing) {
        mutableStateOf(GearMaintenanceType.fromCode(existing?.maintenanceType))
    }
    var addToChecklist by remember(existing) { mutableStateOf(existing == null) }

    val parsedMax = maxWashesText.toIntOrNull()
    val parsedCount = washCountText.toIntOrNull()
    val isValid = name.isNotBlank() &&
        parsedMax != null && parsedMax in 1..500 &&
        parsedCount != null && parsedCount in 0..999

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nuova dotazione / DPI" else "Modifica manutenzione") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome capo o attrezzatura") },
                    placeholder = { Text("Es. Pantaloni alta visibilità") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Tipo manutenzione",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GearMaintenanceType.entries.forEach { mType ->
                        FilterChip(
                            selected = selectedType == mType,
                            onClick = { selectedType = mType },
                            label = { Text(mType.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = maxWashesText,
                    onValueChange = { input ->
                        maxWashesText = input.filter { it.isDigit() }.take(3)
                    },
                    label = { Text("Cicli massimi consigliati") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existing != null) {
                    OutlinedTextField(
                        value = washCountText,
                        onValueChange = { input ->
                            washCountText = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Cicli effettuati") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = { washCountText = "0" },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text("Azzera conteggio (0)")
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { addToChecklist = !addToChecklist },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Aggiungi alla checklist guardia",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = addToChecklist,
                            onCheckedChange = { addToChecklist = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (isValid && parsedMax != null && parsedCount != null) {
                        onConfirm(name, parsedMax, parsedCount, selectedType.code, addToChecklist)
                    }
                },
                enabled = isValid
            ) {
                Text(if (existing == null) "Aggiungi" else "Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}
