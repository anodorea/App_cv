package it.cvto.diario.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.cvto.diario.data.catalog.Codici118Catalog
import it.cvto.diario.data.catalog.CodiciSearchEngine
import it.cvto.diario.data.catalog.LocationCode
import it.cvto.diario.data.catalog.ProcedureCode
import it.cvto.diario.data.catalog.VitalAgeGroup
import it.cvto.diario.data.catalog.VitalBandRow
import it.cvto.diario.data.catalog.VitalCategory
import it.cvto.diario.data.catalog.VitalReferenceItem
import it.cvto.diario.data.catalog.VitalSignsCatalog
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.CvSearchField
import it.cvto.diario.ui.components.CvSegmentedTabs
import it.cvto.diario.ui.components.cvSpring
import it.cvto.diario.ui.theme.ColorBaseBlue
import it.cvto.diario.ui.theme.CvGreenSelected

private enum class ReferenceTab(val label: String) {
    PATHOLOGIES("Patologie"),
    PROCEDURES("Prestazioni"),
    DYNAMICS_LOCATIONS("Dinamiche"),
    VITALS("Parametri")
}

@Composable
fun CodiciReferenceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(ReferenceTab.PATHOLOGIES) }
    var selectedAgeGroup by remember { mutableStateOf(VitalAgeGroup.ADULT) }
    var expandedClasses by remember { mutableStateOf(setOf<String>()) }
    var expandedPathologies by remember { mutableStateOf(setOf<String>()) }

    val q = query.trim()
    val compiledQuery = remember(q) { CodiciSearchEngine.compileQuery(q) }

    val visibleClasses = remember(compiledQuery) {
        if (compiledQuery.isEmpty) {
            Codici118Catalog.pathologyClasses
        } else {
            Codici118Catalog.pathologyClasses
                .mapNotNull { cls ->
                    val clsScore = compiledQuery.score(
                        code = cls.code,
                        primaryText = cls.label,
                        extraKeywords = CodiciSearchEngine.keywordsForClass(cls.code)
                    )
                    val bestFoundScore = Codici118Catalog.foundPathologiesForClass(cls.code)
                        .maxOfOrNull { fp ->
                            compiledQuery.score(
                                code = fp.code,
                                primaryText = fp.label,
                                extraKeywords = CodiciSearchEngine.keywordsForFound(fp.code)
                            )
                        } ?: 0
                    val best = maxOf(clsScore, bestFoundScore)
                    if (best > 0) cls to best else null
                }
                .sortedByDescending { it.second }
                .map { it.first }
        }
    }
    val filteredProcs = remember(compiledQuery) {
        val base = Codici118Catalog.proceduresFor(includeAdvanced = false)
        if (compiledQuery.isEmpty) {
            base
        } else {
            base
                .mapNotNull { p ->
                    val score = compiledQuery.score(
                        code = p.code,
                        primaryText = p.label,
                        extraKeywords = CodiciSearchEngine.keywordsForProcedure(p.code)
                    )
                    if (score > 0) p to score else null
                }
                .sortedByDescending { it.second }
                .map { it.first }
        }
    }
    val filteredLocs = remember(compiledQuery) {
        if (compiledQuery.isEmpty) {
            LocationCode.entries
        } else {
            LocationCode.entries
                .mapNotNull { loc ->
                    val score = compiledQuery.score(
                        code = loc.code,
                        primaryText = "${loc.label} ${loc.phonetic}",
                        extraKeywords = CodiciSearchEngine.keywordsForLocation(loc.code)
                    )
                    if (score > 0) loc to score else null
                }
                .sortedByDescending { it.second }
                .map { it.first }
        }
    }
    val filteredDyns = remember(compiledQuery) {
        if (compiledQuery.isEmpty) {
            Codici118Catalog.dynamics
        } else {
            Codici118Catalog.dynamics
                .mapNotNull { dyn ->
                    val score = compiledQuery.score(
                        code = dyn.code,
                        primaryText = dyn.label,
                        extraKeywords = CodiciSearchEngine.keywordsForDynamic(dyn.code)
                    )
                    if (score > 0) dyn to score else null
                }
                .sortedByDescending { it.second }
                .map { it.first }
        }
    }
    val filteredVitals = remember(compiledQuery, selectedAgeGroup) {
        if (compiledQuery.isEmpty) {
            VitalSignsCatalog.items.filter { item ->
                !(item.onlyPediatric && selectedAgeGroup == VitalAgeGroup.ADULT)
            }
        } else {
            VitalSignsCatalog.items
                .mapNotNull { item ->
                    val score = compiledQuery.score(
                        code = item.shortCode,
                        primaryText = item.name,
                        extraKeywords = CodiciSearchEngine.keywordsForVital(item)
                    )
                    if (score > 0) item to score else null
                }
                .sortedByDescending { it.second }
                .map { it.first }
        }
    }
    val (vitalItems, scaleItems) = remember(filteredVitals) {
        filteredVitals.partition { it.category == VitalCategory.VITALS }
    }
    val ageOptions = remember { VitalAgeGroup.entries.map { it to it.label } }

    Column(modifier = modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Home",
            title = "Codici e Prestazioni 118",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CvSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Cerca codice, patologia, prestazione o parametro..."
            )
            val tabOptions = remember { ReferenceTab.entries.map { it to it.label } }
            CvSegmentedTabs(
                options = tabOptions,
                selected = activeTab,
                onSelect = { activeTab = it }
            )
        }

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val forward = ReferenceTab.entries.indexOf(targetState) >
                    ReferenceTab.entries.indexOf(initialState)
                (slideInHorizontally(tween(240, easing = CvMotionEasing)) { if (forward) it / 10 else -it / 10 } +
                    fadeIn(tween(220, easing = CvMotionEasing))) togetherWith
                    (slideOutHorizontally(tween(180, easing = CvMotionEasing)) { if (forward) -it / 10 else it / 10 } +
                        fadeOut(tween(140)))
            },
            label = "codiciTabAnim",
            modifier = Modifier.weight(1f)
        ) { currentTab ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (currentTab) {
                    ReferenceTab.PATHOLOGIES -> {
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
                                val allFound = remember(cls.code) {
                                    Codici118Catalog.foundPathologiesForClass(cls.code)
                                }
                                val baseProcs = remember(cls.code) {
                                    Codici118Catalog.baseProceduresForPathologyClass(cls.code)
                                }
                                val isExpanded = q.isNotEmpty() || cls.code in expandedClasses

                                val displayedFound = remember(compiledQuery, allFound) {
                                    if (compiledQuery.isEmpty) {
                                        allFound
                                    } else {
                                        allFound
                                            .mapNotNull { fp ->
                                                val score = compiledQuery.score(
                                                    code = fp.code,
                                                    primaryText = fp.label,
                                                    extraKeywords = CodiciSearchEngine.keywordsForFound(fp.code)
                                                )
                                                if (score > 0) fp to score else null
                                            }
                                            .sortedByDescending { it.second }
                                            .map { it.first }
                                            .ifEmpty { allFound }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    tonalElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(cvSpring())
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
                                            val clsRotation by animateFloatAsState(
                                                targetValue = if (isExpanded) 180f else 0f,
                                                animationSpec = cvSpring(),
                                                label = "clsChevronRot"
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.rotate(clsRotation)
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = isExpanded,
                                            enter = expandVertically(cvSpring()) +
                                                fadeIn(tween(220, easing = CvMotionEasing)),
                                            exit = shrinkVertically(cvSpring()) + fadeOut(tween(140))
                                        ) {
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
                                                            val patRotation by animateFloatAsState(
                                                                targetValue = if (isPatExpanded) 180f else 0f,
                                                                animationSpec = cvSpring(),
                                                                label = "patChevronRot"
                                                            )
                                                            Icon(
                                                                imageVector = Icons.Default.ExpandMore,
                                                                contentDescription = "Prestazioni correlate",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.rotate(patRotation)
                                                            )
                                                        }

                                                        AnimatedVisibility(
                                                            visible = isPatExpanded,
                                                            enter = expandVertically(cvSpring()) +
                                                                fadeIn(tween(220, easing = CvMotionEasing)),
                                                            exit = shrinkVertically(cvSpring()) + fadeOut(tween(140))
                                                        ) {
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
                        if (filteredProcs.isEmpty()) {
                            item {
                                Text(
                                    text = "Nessuna prestazione trovata per \"$q\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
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
                    }

                    ReferenceTab.DYNAMICS_LOCATIONS -> {
                        if (filteredLocs.isEmpty() && filteredDyns.isEmpty()) {
                            item {
                                Text(
                                    text = "Nessuna località o dinamica trovata per \"$q\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            if (filteredLocs.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Località 118 (Lettere)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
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
                                            filteredLocs.forEach { loc ->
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
                            }

                            if (filteredDyns.isNotEmpty()) {
                                item {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Dinamiche riscontrate (Tab. C)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(filteredDyns, key = { it.code }) { dyn ->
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
                    }

                    ReferenceTab.VITALS -> {
                        item(key = "vitals_age_tabs") {
                            CvSegmentedTabs(
                                options = ageOptions,
                                selected = selectedAgeGroup,
                                onSelect = { selectedAgeGroup = it }
                            )
                        }
                        if (filteredVitals.isEmpty()) {
                            item {
                                Text(
                                    text = "Nessun parametro trovato per \"$q\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            if (vitalItems.isNotEmpty()) {
                                item(key = "vitals_header") {
                                    Text(
                                        text = VitalCategory.VITALS.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(vitalItems, key = { it.id }) { item ->
                                    VitalReferenceCard(
                                        item = item,
                                        ageGroup = selectedAgeGroup
                                    )
                                }
                            }
                            if (scaleItems.isNotEmpty()) {
                                item(key = "scales_header") {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = VitalCategory.SCALES.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(scaleItems, key = { it.id }) { item ->
                                    VitalReferenceCard(
                                        item = item,
                                        ageGroup = selectedAgeGroup
                                    )
                                }
                            }
                            item(key = "vitals_footer_note") {
                                Text(
                                    text = "Valori indicativi di riferimento 118/IRC; valutare sempre il contesto clinico.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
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
private fun VitalReferenceCard(
    item: VitalReferenceItem,
    ageGroup: VitalAgeGroup
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(cvSpring())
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CvGreenSelected
                    ) {
                        Text(
                            text = item.shortCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = item.unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedContent(
                targetState = ageGroup,
                transitionSpec = {
                    fadeIn(tween(200, easing = CvMotionEasing)) togetherWith
                        fadeOut(tween(120))
                },
                label = "vitalAgeAnim_${item.id}"
            ) { group ->
                val showPediatric = group == VitalAgeGroup.PEDIATRIC || item.onlyPediatric
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!showPediatric) {
                        if (item.adultBands.isNotEmpty()) {
                            VitalBandsTable(bands = item.adultBands)
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Valore ideale",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = item.adultRange,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.adultNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        VitalBandsTable(bands = item.pediatricBands)
                        Text(
                            text = item.pediatricNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VitalBandsTable(bands: List<VitalBandRow>) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            bands.forEachIndexed { idx, band ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = band.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(0.45f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = band.range,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.55f)
                    )
                }
                if (idx < bands.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                    )
                }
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
