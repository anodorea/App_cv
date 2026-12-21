package it.cvto.diario.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import it.cvto.diario.data.catalog.VolontarioRole
import it.cvto.diario.data.profile.ProfilePhotoHelper
import it.cvto.diario.ui.viewmodel.DiarioViewModel
import it.cvto.diario.data.schedule.NextShiftResolver
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.notifications.ShiftReminderManager
import it.cvto.diario.notifications.WalletExpiryReminderManager
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.CvSegmentedTabs
import it.cvto.diario.ui.components.cvSpring
import it.cvto.diario.ui.theme.CvGreenSelected
import it.cvto.diario.ui.viewmodel.AppThemeMode
import it.cvto.diario.ui.viewmodel.DiarioUiState
import it.cvto.diario.ui.viewmodel.HomeSummaryPeriod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: DiarioUiState,
    onBack: () -> Unit,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onUpdateHomeSummaryPeriod: (HomeSummaryPeriod) -> Unit,
    onUpdateUserName: (String) -> Unit,
    onUpdateProfilePhotoPath: (String) -> Unit = {},
    onUpdateSquadNumber: (Int) -> Unit,
    onUpdateUserRole: (VolontarioRole) -> Unit,
    onUpdateTppConfig: (Int, String) -> Unit,
    onUpdatePreShiftNotifications: (Boolean, Int) -> Unit,
    onUpdateExpiryNotifications: (Boolean, Int) -> Unit,
    onOpenTessere: () -> Unit,
    onOpenTpp: () -> Unit = {},
    onOpenGearTracker: () -> Unit,
    onOpenInfo: () -> Unit,
    onExportBackup: suspend () -> String,
    onImportBackup: suspend (String) -> Result<Int>,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var backupFeedback by remember { mutableStateOf<String?>(null) }
    var userNameInput by remember { mutableStateOf(state.settings.userName) }
    LaunchedEffect(state.settings.userName) {
        if (userNameInput.trim() != state.settings.userName) {
            userNameInput = state.settings.userName
        }
    }
    var permissionDeniedNotice by remember { mutableStateOf(false) }
    var pendingNotifyTarget by remember { mutableStateOf<String?>(null) }
    var showTppConfigDialog by remember { mutableStateOf(false) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var avatarFeedback by remember { mutableStateOf<String?>(null) }
    var pendingAvatarCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var avatarBitmap by remember(state.settings.profilePhotoPath) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }

    LaunchedEffect(state.settings.profilePhotoPath) {
        val path = state.settings.profilePhotoPath
        avatarBitmap = if (path.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ProfilePhotoHelper.decodeAvatarBitmap(path, maxSize = 384)
            }
        }
    }

    val avatarCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val tempPath = pendingAvatarCameraPath
        pendingAvatarCameraPath = null
        if (success && !tempPath.isNullOrBlank()) {
            scope.launch {
                val saved = ProfilePhotoHelper.saveCroppedAvatarFromFile(context, tempPath)
                if (saved != null) {
                    avatarFeedback = null
                    onUpdateProfilePhotoPath(saved)
                } else {
                    avatarFeedback = "Impossibile salvare la foto"
                }
            }
        } else if (!tempPath.isNullOrBlank()) {
            scope.launch(Dispatchers.IO) {
                ProfilePhotoHelper.deleteAvatarFile(tempPath)
            }
        }
    }

    val avatarGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = ProfilePhotoHelper.saveCroppedAvatarFromUri(context, uri)
                if (saved != null) {
                    avatarFeedback = null
                    onUpdateProfilePhotoPath(saved)
                } else {
                    avatarFeedback = "Impossibile leggere l'immagine selezionata"
                }
            }
        }
    }

    val notifyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingNotifyTarget
        pendingNotifyTarget = null
        if (granted) {
            permissionDeniedNotice = false
            if (target == "EXPIRY") {
                onUpdateExpiryNotifications(true, state.settings.expiryNotifyDays)
            } else {
                onUpdatePreShiftNotifications(true, state.settings.preShiftNotifyMinutes)
            }
        } else {
            permissionDeniedNotice = true
            if (target == "EXPIRY") {
                onUpdateExpiryNotifications(false, state.settings.expiryNotifyDays)
            } else {
                onUpdatePreShiftNotifications(false, state.settings.preShiftNotifyMinutes)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val msg = runCatching {
                    val json = onExportBackup()
                    withContext(Dispatchers.IO) {
                        val stream = runCatching {
                            context.contentResolver.openOutputStream(uri, "wt")
                        }.getOrNull() ?: context.contentResolver.openOutputStream(uri)
                        stream?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: error("Impossibile aprire il file selezionato")
                    }
                }.fold(
                    onSuccess = { "File profilo scaricato! Puoi caricarlo su una nuova installazione o sul Pixel GrapheneOS." },
                    onFailure = { "Errore export: ${it.message}" }
                )
                backupFeedback = msg
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw == null) {
                    backupFeedback = "Impossibile leggere il file selezionato."
                } else {
                    val result = onImportBackup(raw)
                    backupFeedback = result.fold(
                        onSuccess = { count -> "Backup ripristinato: $count guardie importate." },
                        onFailure = { err -> "File non valido: ${err.message}" }
                    )
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Home",
            title = "Impostazioni",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                val currentRole = VolontarioRole.fromCode(state.settings.defaultRole)
                var squadMenuExpanded by remember { mutableStateOf(false) }
                var roleMenuExpanded by remember { mutableStateOf(false) }
                val initials = remember(userNameInput) {
                    val parts = userNameInput.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                    when {
                        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
                        parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase()
                        parts.size == 1 -> parts[0].take(1).uppercase()
                        else -> "CV"
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(cvSpring())
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clickable {
                                        avatarFeedback = null
                                        showAvatarDialog = true
                                    }
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .align(Alignment.Center)
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                            shape = CircleShape
                                        )
                                ) {
                                    val bmp = avatarBitmap
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Foto profilo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = CvGreenSelected,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.BottomEnd)
                                        .border(
                                            width = 1.5.dp,
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = CircleShape
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = "Cambia foto profilo",
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userNameInput.trim().ifBlank { "Volontario CV Torino" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 3.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CvGreenSelected
                                    ) {
                                        Text(
                                            text = currentRole.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = ShiftScheduleEngine.squadLabel(state.settings.squadNumber),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        avatarFeedback?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        OutlinedTextField(
                            value = userNameInput,
                            onValueChange = {
                                userNameInput = it
                                onUpdateUserName(it)
                            },
                            label = { Text("Nome (opzionale)") },
                            placeholder = { Text("Lascia vuoto per mostrare solo Ciao") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Squadra",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box {
                                    OutlinedButton(
                                        onClick = { squadMenuExpanded = true },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = ShiftScheduleEngine.squadLabel(state.settings.squadNumber),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                    DropdownMenu(
                                        expanded = squadMenuExpanded,
                                        onDismissRequest = { squadMenuExpanded = false }
                                    ) {
                                        ShiftScheduleEngine.ALL_SQUADS.forEach { sq ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = ShiftScheduleEngine.squadLabel(sq),
                                                        fontWeight = if (state.settings.squadNumber == sq) {
                                                            FontWeight.Bold
                                                        } else {
                                                            FontWeight.Normal
                                                        }
                                                    )
                                                },
                                                onClick = {
                                                    squadMenuExpanded = false
                                                    onUpdateSquadNumber(sq)
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Qualifica / Ruolo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box {
                                    OutlinedButton(
                                        onClick = { roleMenuExpanded = true },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = currentRole.shortLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                    DropdownMenu(
                                        expanded = roleMenuExpanded,
                                        onDismissRequest = { roleMenuExpanded = false }
                                    ) {
                                        VolontarioRole.entries.forEach { role ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = role.label,
                                                            fontWeight = if (role == currentRole) {
                                                                FontWeight.Bold
                                                            } else {
                                                                FontWeight.Normal
                                                            }
                                                        )
                                                        Text(
                                                            text = role.subtitle,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    roleMenuExpanded = false
                                                    onUpdateUserRole(role)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = currentRole == VolontarioRole.TPP,
                            enter = expandVertically(cvSpring()) + fadeIn(tween(220, easing = CvMotionEasing)),
                            exit = shrinkVertically(cvSpring()) + fadeOut(tween(140))
                        ) {
                            val tpp = state.tppProgress
                            val remH = tpp.remainingMinutes / 60L
                            val remM = tpp.remainingMinutes % 60L
                            val overH = tpp.overTargetMinutes / 60L
                            val overM = tpp.overTargetMinutes % 60L
                            val remText = when {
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

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenTpp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Progresso TPP — 100 ore",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${tpp.totalHoursFormatted} / ${tpp.targetHours}h",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { tpp.progressFraction },
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${tpp.countedShifts} guardie$extraNote • $remText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = onOpenTpp,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Apri")
                                        }
                                        TextButton(
                                            onClick = { showTppConfigDialog = true },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Imposta")
                                        }
                                    }
                                }
                            }
                        }

                        val tppHistoryCount = remember(state.allShifts, state.settings.tppStartDateIso) {
                            DiarioViewModel.filterTppShiftsForList(
                                state.allShifts,
                                state.settings.tppStartDateIso
                            ).size
                        }
                        AnimatedVisibility(
                            visible = currentRole != VolontarioRole.TPP && tppHistoryCount > 0,
                            enter = expandVertically(cvSpring()) + fadeIn(tween(220, easing = CvMotionEasing)),
                            exit = shrinkVertically(cvSpring()) + fadeOut(tween(140))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenTpp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Storico Tirocinio TPP",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "$tppHistoryCount guardie • ${state.tppProgress.totalHoursFormatted}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTessere)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tessere (${state.walletCards.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Socio, DAE/BLSD, certificazioni — aggiungi a mano o con scansione →",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                val checklistDone = state.gearState.checklist.count { it.checked }
                val checklistTotal = state.gearState.checklist.size
                val dpiItems = state.gearState.dpiItems
                val pendingCount = dpiItems.count { it.needsMaintenance }
                val alertCount = dpiItems.count {
                    val max = it.maxWashes.coerceAtLeast(1)
                    it.washCount >= max || it.washCount.toFloat() / max.toFloat() >= 0.8f
                }
                val dpiSummary = when {
                    pendingCount > 0 -> "$pendingCount da manutenere"
                    alertCount > 0 -> "$alertCount DPI al limite"
                    else -> "${dpiItems.size} DPI"
                }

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
                            text = "Strumenti",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenGearTracker)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Equipaggiamento & DPI",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Checklist $checklistDone/$checklistTotal • $dpiSummary",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (pendingCount > 0 || alertCount > 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                val nextThemeMode = when (state.settings.themeMode) {
                    AppThemeMode.DARK -> AppThemeMode.LIGHT
                    AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                    AppThemeMode.SYSTEM -> AppThemeMode.DARK
                }
                val themeTitle = when (state.settings.themeMode) {
                    AppThemeMode.DARK -> "Modalità — Default: Scuro"
                    AppThemeMode.LIGHT -> "Modalità — Default: Chiaro"
                    AppThemeMode.SYSTEM -> "Modalità — Default: Sistema"
                }
                val themeShort = when (state.settings.themeMode) {
                    AppThemeMode.DARK -> "Scuro"
                    AppThemeMode.LIGHT -> "Chiaro"
                    AppThemeMode.SYSTEM -> "Sistema"
                }
                val themeIcon = when (state.settings.themeMode) {
                    AppThemeMode.DARK -> Icons.Default.DarkMode
                    AppThemeMode.LIGHT -> Icons.Default.LightMode
                    AppThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateThemeMode(nextThemeMode) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = themeIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = themeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = themeShort,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                val periodOptions = remember { HomeSummaryPeriod.entries.map { it to it.label } }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Periodo riepilogo Home",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        CvSegmentedTabs(
                            options = periodOptions,
                            selected = state.settings.homeSummaryPeriod,
                            onSelect = onUpdateHomeSummaryPeriod
                        )
                    }
                }
            }

            item {
                val notifyEnabled = state.settings.preShiftNotifyEnabled
                val expiryEnabled = state.settings.expiryNotifyEnabled
                val leadOptions = remember { listOf(30, 60, 120, 180) }
                val expiryLeadOptions = remember { listOf(7, 14, 30, 60) }

                fun handlePreShiftToggle(checked: Boolean) {
                    if (!checked) {
                        permissionDeniedNotice = false
                        onUpdatePreShiftNotifications(false, state.settings.preShiftNotifyMinutes)
                        return
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !ShiftReminderManager.hasNotificationPermission(context)
                    ) {
                        pendingNotifyTarget = "PRE_SHIFT"
                        notifyPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionDeniedNotice = false
                        onUpdatePreShiftNotifications(true, state.settings.preShiftNotifyMinutes)
                    }
                }

                fun handleExpiryToggle(checked: Boolean) {
                    if (!checked) {
                        permissionDeniedNotice = false
                        onUpdateExpiryNotifications(false, state.settings.expiryNotifyDays)
                        return
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !ShiftReminderManager.hasNotificationPermission(context)
                    ) {
                        pendingNotifyTarget = "EXPIRY"
                        notifyPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionDeniedNotice = false
                        onUpdateExpiryNotifications(true, state.settings.expiryNotifyDays)
                    }
                }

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
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { handlePreShiftToggle(!notifyEnabled) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (notifyEnabled) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Notifiche pre-guardia",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = notifyEnabled,
                                onCheckedChange = ::handlePreShiftToggle
                            )
                        }

                        AnimatedVisibility(
                            visible = notifyEnabled,
                            enter = expandVertically(cvSpring()) + fadeIn(tween(220, easing = CvMotionEasing)),
                            exit = shrinkVertically(cvSpring()) + fadeOut(tween(140))
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                leadOptions.forEach { mins ->
                                    FilterChip(
                                        selected = state.settings.preShiftNotifyMinutes == mins,
                                        onClick = { onUpdatePreShiftNotifications(true, mins) },
                                        label = { Text(NextShiftResolver.formatLeadMinutes(mins)) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { handleExpiryToggle(!expiryEnabled) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (expiryEnabled) Icons.Default.NotificationsActive else Icons.Default.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Scadenza brevetti e tessere",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = expiryEnabled,
                                onCheckedChange = ::handleExpiryToggle
                            )
                        }

                        AnimatedVisibility(
                            visible = expiryEnabled,
                            enter = expandVertically(cvSpring()) + fadeIn(tween(220, easing = CvMotionEasing)),
                            exit = shrinkVertically(cvSpring()) + fadeOut(tween(140))
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                expiryLeadOptions.forEach { days ->
                                    FilterChip(
                                        selected = state.settings.expiryNotifyDays == days,
                                        onClick = { onUpdateExpiryNotifications(true, days) },
                                        label = { Text(WalletExpiryReminderManager.formatLeadDays(days)) }
                                    )
                                }
                            }
                        }

                        if (permissionDeniedNotice) {
                            Text(
                                text = "Permesso notifiche non concesso nelle impostazioni Android.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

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
                            text = "Caricamento dati",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Non essendoci alcun account, tutti i dati (guardie, interventi, tessere, equipaggiamento, nome, ruolo e squadra) restano salvati localmente nel telefono. Scarica il file profilo (.json) per caricarlo su una nuova installazione o sul futuro Pixel GrapheneOS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val fileName = "profilo_cv_torino_${state.currentDate}.json"
                                    exportLauncher.launch(fileName)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Scarica profilo")
                            }
                            OutlinedButton(
                                onClick = {
                                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Carica profilo")
                            }
                        }
                        backupFeedback?.let { msg ->
                            val isErr = msg.startsWith("Errore") ||
                                msg.startsWith("File non valido") ||
                                msg.startsWith("Impossibile")
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenInfo)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Info, Privacy e Note Legali",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Conformità GDPR, architettura 100% offline e disclaimer →",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAvatarDialog) {
        AlertDialog(
            onDismissRequest = { showAvatarDialog = false },
            title = { Text("Foto profilo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            showAvatarDialog = false
                            avatarGalleryLauncher.launch(arrayOf("image/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scegli dalla galleria")
                    }
                    OutlinedButton(
                        onClick = {
                            showAvatarDialog = false
                            val dest = ProfilePhotoHelper.createCameraTempFile(context)
                            pendingAvatarCameraPath = dest.absolutePath
                            val launch = runCatching {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    dest
                                )
                                avatarCameraLauncher.launch(uri)
                            }
                            if (launch.isFailure) {
                                pendingAvatarCameraPath = null
                                scope.launch(Dispatchers.IO) {
                                    ProfilePhotoHelper.deleteAvatarFile(dest.absolutePath)
                                }
                                avatarFeedback = "Fotocamera non disponibile"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scatta foto")
                    }
                    if (state.settings.profilePhotoPath.isNotBlank()) {
                        TextButton(
                            onClick = {
                                showAvatarDialog = false
                                avatarFeedback = null
                                onUpdateProfilePhotoPath("")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Rimuovi foto", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAvatarDialog = false }) {
                    Text("Chiudi")
                }
            }
        )
    }

    avatarFeedback?.let { msg ->
        LaunchedEffect(msg) {
            kotlinx.coroutines.delay(3000)
            avatarFeedback = null
        }
    }

    if (showTppConfigDialog) {
        TppConfigDialog(
            initialExtraHours = state.settings.tppExtraHours,
            initialStartDateIso = state.settings.tppStartDateIso,
            today = state.currentDate,
            onDismiss = { showTppConfigDialog = false },
            onConfirm = { extraHours, startDateIso ->
                onUpdateTppConfig(extraHours, startDateIso)
                showTppConfigDialog = false
            }
        )
    }
}
