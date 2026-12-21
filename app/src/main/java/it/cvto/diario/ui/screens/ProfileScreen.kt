package it.cvto.diario.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import it.cvto.diario.data.schedule.ShiftScheduleEngine
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.CvMotionEasing
import it.cvto.diario.ui.components.cvSpring
import it.cvto.diario.ui.theme.CvGreenSelected
import it.cvto.diario.ui.viewmodel.DiarioUiState
import it.cvto.diario.ui.viewmodel.DiarioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileScreen(
    state: DiarioUiState,
    onBack: () -> Unit,
    onUpdateUserName: (String) -> Unit,
    onUpdateProfilePhotoPath: (String) -> Unit,
    onUpdateSquadNumber: (Int) -> Unit,
    onUpdateUserRole: (VolontarioRole) -> Unit,
    onUpdateTppConfig: (Int, String) -> Unit,
    onOpenTpp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var userNameInput by remember { mutableStateOf(state.settings.userName) }
    LaunchedEffect(state.settings.userName) {
        if (userNameInput.trim() != state.settings.userName) {
            userNameInput = state.settings.userName
        }
    }

    var squadMenuExpanded by remember { mutableStateOf(false) }
    var roleMenuExpanded by remember { mutableStateOf(false) }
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

    val currentRole = VolontarioRole.fromCode(state.settings.defaultRole)
    val initials = remember(userNameInput) {
        val parts = userNameInput.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase()
            parts.size == 1 -> parts[0].take(1).uppercase()
            else -> "CV"
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Impostazioni",
            title = "Profilo",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clickable {
                                avatarFeedback = null
                                showAvatarDialog = true
                            }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(88.dp)
                                .align(Alignment.Center)
                                .border(
                                    width = 1.5.dp,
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
                                        style = MaterialTheme.typography.headlineMedium,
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
                                .size(26.dp)
                                .align(Alignment.BottomEnd)
                                .border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.background,
                                    shape = CircleShape
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Cambia foto profilo",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            avatarFeedback = null
                            showAvatarDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (state.settings.profilePhotoPath.isNotBlank()) "Cambia foto" else "Aggiungi foto",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    avatarFeedback?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = userNameInput,
                            onValueChange = {
                                userNameInput = it
                                onUpdateUserName(it)
                            },
                            label = { Text("Nome") },
                            placeholder = { Text("Il tuo nome") },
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
                                        color = CvGreenSelected,
                                        trackColor = CvGreenSelected.copy(alpha = 0.16f),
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
            delay(3000)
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
