package it.cvto.diario.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.core.content.FileProvider
import it.cvto.diario.data.db.CustomEquipmentEntity
import it.cvto.diario.data.db.ShiftWithDetails
import it.cvto.diario.data.db.WalletCardEntity
import it.cvto.diario.data.db.WalletCategory
import it.cvto.diario.data.export.ReportExportBuilder
import it.cvto.diario.data.export.ReportExportData
import it.cvto.diario.data.export.ReportScope
import it.cvto.diario.data.ocr.WalletCardOcrParser
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.components.ExportReportDialog
import it.cvto.diario.ui.theme.CvGreenSelected
import it.cvto.diario.ui.viewmodel.AppSettings
import it.cvto.diario.ui.viewmodel.TppProgressUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.Year
import java.util.Locale

@Composable
fun WalletScreen(
    cards: List<WalletCardEntity>,
    onBack: () -> Unit,
    onSaveCard: (WalletCardEntity) -> Unit,
    onDeleteCard: (WalletCardEntity) -> Unit,
    allShifts: List<ShiftWithDetails> = emptyList(),
    customEquipment: List<CustomEquipmentEntity> = emptyList(),
    settings: AppSettings = AppSettings(),
    tppProgress: TppProgressUi = TppProgressUi(),
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    var editingCard by remember { mutableStateOf<WalletCardEntity?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var viewingCard by remember { mutableStateOf<WalletCardEntity?>(null) }
    var exportData by remember { mutableStateOf<ReportExportData?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Impostazioni",
            title = "Tessere",
            onBack = onBack,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            exportData = ReportExportBuilder.build(
                                scope = ReportScope.Training(Year.now().value),
                                allShifts = allShifts,
                                customEquipment = customEquipment,
                                walletCards = cards,
                                settings = settings,
                                tppProgress = tppProgress
                            )
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Esporta formazione",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CvGreenSelected,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                editingCard = null
                                showEditDialog = true
                            }
                    ) {
                        Text(
                            text = "+ Aggiungi",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Tessere da soccorritore, DAE e certificazioni salvate offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (cards.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Nessuna tessera salvata",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Aggiungi a mano le tue tessere con stile base oppure scansionale per estrarre automaticamente colore, intestatario, matricola, ente e scadenza.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    editingCard = null
                                    showEditDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Aggiungi tessera o certificazione")
                            }
                        }
                    }
                }
            } else {
                items(cards, key = { it.id }) { card ->
                    RescuerWalletCard(
                        card = card,
                        onClick = { viewingCard = card },
                        onEdit = {
                            editingCard = card
                            showEditDialog = true
                        },
                        onDelete = { onDeleteCard(card) }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(64.dp)) }
        }
    }

    viewingCard?.let { card ->
        WalletCardDetailDialog(
            card = card,
            onDismiss = { viewingCard = null },
            onEdit = {
                viewingCard = null
                editingCard = card
                showEditDialog = true
            },
            onDelete = {
                viewingCard = null
                onDeleteCard(card)
            }
        )
    }

    if (showEditDialog) {
        WalletCardEditorDialog(
            existing = editingCard,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                onSaveCard(updated)
                showEditDialog = false
            }
        )
    }

    exportData?.let { data ->
        ExportReportDialog(
            data = data,
            initialDarkTheme = isDarkTheme,
            onDismiss = { exportData = null }
        )
    }
}

/**
 * Stile base generico per tessere aggiunte a mano; se presente accentColorHex (estratto
 * dalla scansione della tessera reale), adatta automaticamente gradiente e contrasto testo.
 */
@Composable
private fun RescuerWalletCard(
    card: WalletCardEntity,
    onClick: () -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    showActions: Boolean = true
) {
    val cat = WalletCategory.fromCode(card.category)
    val scannedBaseColor = remember(card.accentColorHex) { parseHexColorOrNull(card.accentColorHex) }

    val isCustomColored = scannedBaseColor != null
    val cardBackgroundBrush = if (scannedBaseColor != null) {
        val darker = Color(
            red = (scannedBaseColor.red * 0.80f).coerceIn(0f, 1f),
            green = (scannedBaseColor.green * 0.80f).coerceIn(0f, 1f),
            blue = (scannedBaseColor.blue * 0.80f).coerceIn(0f, 1f),
            alpha = 1f
        )
        Brush.linearGradient(listOf(scannedBaseColor, darker))
    } else {
        val base = MaterialTheme.colorScheme.surfaceVariant
        Brush.linearGradient(listOf(base, base))
    }

    val contentColor = when {
        scannedBaseColor != null && scannedBaseColor.luminance() < 0.45f -> Color.White
        scannedBaseColor != null -> Color(0xFF1A201D)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = contentColor.copy(alpha = 0.78f)
    val borderColor = if (isCustomColored) {
        contentColor.copy(alpha = 0.20f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }
    val accentStripeColor = if (isCustomColored) {
        contentColor.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.primary
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(206.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(cardBackgroundBrush)
            .border(1.2.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        // Barra laterale discreta
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(206.dp)
                .align(Alignment.CenterStart)
                .background(accentStripeColor)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = if (isCustomColored) contentColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = card.issuer.ifBlank { "Ente erogatore non specificato" },
                            color = contentColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = cat.label,
                            color = secondaryTextColor,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = card.title,
                    color = contentColor,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (card.cardNumber.isNotBlank()) {
                    Text(
                        text = card.cardNumber,
                        color = contentColor,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (card.holderName.isNotBlank()) {
                        Text(
                            text = card.holderName.uppercase(),
                            color = contentColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val datesLine = listOfNotNull(
                        card.issueDateIso.takeIf { it.isNotBlank() }?.let { "Ottenuta: $it" },
                        card.expiryDateIso.takeIf { it.isNotBlank() }?.let { "Scad.: $it" }
                    ).joinToString(" • ")
                    if (datesLine.isNotBlank()) {
                        Text(
                            text = datesLine,
                            color = secondaryTextColor,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                if (showActions) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Modifica tessera",
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Elimina tessera",
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletCardDetailDialog(
    card: WalletCardEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = card.photoPath) {
        value = if (card.photoPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                if (File(card.photoPath).exists()) {
                    WalletCardOcrParser.decodeSampledBitmap(card.photoPath, maxDimension = 1200)
                        ?.asImageBitmap()
                } else {
                    null
                }
            }
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(card.title, modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Elimina tessera")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RescuerWalletCard(card = card, onClick = {}, showActions = false)

                if (card.issuer.isNotBlank()) {
                    Text("Ente erogatore: ${card.issuer}", style = MaterialTheme.typography.bodySmall)
                }
                if (card.issueDateIso.isNotBlank()) {
                    Text("Data di ottenimento: ${card.issueDateIso}", style = MaterialTheme.typography.bodySmall)
                }
                if (card.expiryDateIso.isNotBlank()) {
                    Text("Scadenza: ${card.expiryDateIso}", style = MaterialTheme.typography.bodySmall)
                }
                if (card.notes.isNotBlank()) {
                    Text("Note: ${card.notes}", style = MaterialTheme.typography.bodySmall)
                }
                bitmap?.let { img ->
                    Text(
                        text = "Scansione allegata",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Image(
                        bitmap = img,
                        contentDescription = "Scansione tessera",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Modifica")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletCardEditorDialog(
    existing: WalletCardEntity?,
    onDismiss: () -> Unit,
    onSave: (WalletCardEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf(WalletCategory.fromCode(existing?.category)) }
    var title by remember { mutableStateOf(existing?.title ?: category.label) }
    var holderName by remember { mutableStateOf(existing?.holderName.orEmpty()) }
    var cardNumber by remember { mutableStateOf(existing?.cardNumber.orEmpty()) }
    var issuer by remember { mutableStateOf(existing?.issuer.orEmpty()) }
    var issueDate by remember { mutableStateOf(existing?.issueDateIso.orEmpty()) }
    var expiryDate by remember { mutableStateOf(existing?.expiryDateIso.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var photoPath by remember { mutableStateOf(existing?.photoPath.orEmpty()) }
    var accentColorHex by remember { mutableStateOf(existing?.accentColorHex.orEmpty()) }
    var pendingCameraPath by remember { mutableStateOf<String?>(null) }
    var tempCreatedPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var isScanningOcr by remember { mutableStateOf(false) }
    var ocrStatusMsg by remember { mutableStateOf<String?>(null) }

    val issueValid = issueDate.isBlank() || runCatching { LocalDate.parse(issueDate.trim()) }.isSuccess
    val expiryValid = expiryDate.isBlank() || runCatching { LocalDate.parse(expiryDate.trim()) }.isSuccess

    fun dismissWithoutSaving() {
        val toDelete = tempCreatedPaths
        if (toDelete.isNotEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                toDelete.forEach { p -> runCatching { File(p).delete() } }
            }
        }
        onDismiss()
    }

    suspend fun processScannedImage(path: String) {
        isScanningOcr = true
        ocrStatusMsg = "Estrazione colore e dati tessera in corso..."
        val extractedColor = extractDominantColorHex(path)
        if (!extractedColor.isNullOrBlank()) {
            accentColorHex = extractedColor
        }
        val parsed = WalletCardOcrParser.extractCardDataFromFile(path)
        if (parsed.holderName.isNotBlank()) holderName = parsed.holderName
        if (parsed.cardNumber.isNotBlank()) cardNumber = parsed.cardNumber
        if (parsed.issuer.isNotBlank()) issuer = parsed.issuer
        if (parsed.issueDateIso.isNotBlank()) issueDate = parsed.issueDateIso
        if (parsed.expiryDateIso.isNotBlank()) expiryDate = parsed.expiryDateIso
        val anyFound = listOf(
            parsed.holderName,
            parsed.cardNumber,
            parsed.issuer,
            parsed.issueDateIso,
            parsed.expiryDateIso
        ).any { it.isNotBlank() }
        ocrStatusMsg = if (anyFound) {
            "Dati estratti dalla scansione — controlla e salva"
        } else {
            "Colore estratto; completa i campi manualmente se non leggibili"
        }
        isScanningOcr = false
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraPath
        pendingCameraPath = null
        if (success && path != null && File(path).exists()) {
            tempCreatedPaths = tempCreatedPaths + path
            photoPath = path
            scope.launch { processScannedImage(path) }
        } else if (path != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { File(path).delete() }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = copyImageToLocalWallet(context, uri)
                if (saved != null) {
                    tempCreatedPaths = tempCreatedPaths + saved
                    photoPath = saved
                    processScannedImage(saved)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = ::dismissWithoutSaving,
        title = { Text(if (existing == null) "Nuova tessera / attestato" else "Modifica documento") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Tipologia", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WalletCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                val prevDefault = category.label
                                category = cat
                                if (title.isBlank() || title == prevDefault) {
                                    title = cat.label
                                }
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val dest = createWalletPhotoFile(context)
                            pendingCameraPath = dest.absolutePath
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                dest
                            )
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Scansiona")
                    }
                    OutlinedButton(
                        onClick = { galleryLauncher.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Da galleria")
                    }
                }

                ocrStatusMsg?.let { statusText ->
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isScanningOcr) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    )
                }

                parseHexColorOrNull(accentColorHex)?.let { col ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(1.dp, Color.Gray, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Colore tessera ($accentColorHex)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        TextButton(onClick = { accentColorHex = "" }) {
                            Text("Stile base")
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QUICK_WALLET_SWATCHES.forEach { (hex, swatch) ->
                        val isPicked = accentColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (isPicked) 2.2.dp else 1.dp,
                                    color = if (isPicked) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .clickable { accentColorHex = hex }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titolo documento") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = holderName,
                    onValueChange = { holderName = it },
                    label = { Text("Intestatario (Nome Cognome)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cardNumber,
                    onValueChange = { cardNumber = it },
                    label = { Text("Numero tessera / Matricola") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = issuer,
                    onValueChange = { issuer = it },
                    label = { Text("Ente erogatore (es. Croce Verde TO / ANPAS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = issueDate,
                        onValueChange = { issueDate = it },
                        label = { Text("Ottenuta (AAAA-MM-GG)") },
                        isError = !issueValid,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expiryDate,
                        onValueChange = { expiryDate = it },
                        label = { Text("Scadenza (AAAA-MM-GG)") },
                        isError = !expiryValid,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!issueValid || !expiryValid) {
                    Text(
                        text = "Inserisci le date nel formato AAAA-MM-GG (es. 2027-06-15)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note opzionali") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = issueValid && expiryValid,
                onClick = {
                    val unusedTemp = tempCreatedPaths.filter { it != photoPath }
                    if (unusedTemp.isNotEmpty()) {
                        CoroutineScope(Dispatchers.IO).launch {
                            unusedTemp.forEach { p -> runCatching { File(p).delete() } }
                        }
                    }
                    val cleanTitle = title.trim().ifBlank { category.label }
                    onSave(
                        WalletCardEntity(
                            id = existing?.id ?: 0L,
                            title = cleanTitle,
                            category = category.code,
                            holderName = holderName.trim(),
                            cardNumber = cardNumber.trim(),
                            issuer = issuer.trim(),
                            issueDateIso = issueDate.trim(),
                            expiryDateIso = expiryDate.trim(),
                            notes = notes.trim(),
                            photoPath = photoPath,
                            accentColorHex = accentColorHex
                        )
                    )
                }
            ) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = ::dismissWithoutSaving) {
                Text("Annulla")
            }
        }
    )
}

private fun createWalletPhotoFile(context: Context): File {
    val dir = File(context.filesDir, "wallet_photos").apply { mkdirs() }
    return File(dir, "card_${System.currentTimeMillis()}.jpg")
}

private suspend fun copyImageToLocalWallet(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val dest = createWalletPhotoFile(context)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            } ?: return@runCatching null
            dest.absolutePath
        }.getOrNull()
    }

private val QUICK_WALLET_SWATCHES: List<Pair<String, Color>> = listOf(
    "#1B6E3A" to Color(0xFF1B6E3A),
    "#C62828" to Color(0xFFC62828),
    "#1565C0" to Color(0xFF1565C0),
    "#D97706" to Color(0xFFD97706),
    "#6D28D9" to Color(0xFF6D28D9),
    "#374151" to Color(0xFF374151)
)

private fun rgbDistSq(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int): Int {
    val dr = r1 - r2
    val dg = g1 - g2
    val db = b1 - b2
    return dr * dr + dg * dg + db * db
}

/**
 * Campiona la tessera scansionata escludendo lo sfondo rilevato ai bordi e privilegiando
 * i cluster cromatici saturi (HSV) al centro della tessera invece di scrivanie/sfondi neutri.
 */
private suspend fun extractDominantColorHex(filePath: String): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bmp = WalletCardOcrParser.decodeSampledBitmap(filePath, maxDimension = 160)
                ?: return@runCatching null
            try {
                val w = bmp.width
                val h = bmp.height
                if (w < 8 || h < 8) return@runCatching null

                val pixels = IntArray(w * h)
                bmp.getPixels(pixels, 0, w, 0, 0, w, h)

                // 1. Rileva i colori dominanti dello sfondo lungo il margine esterno (8%)
                val borderCounts = HashMap<Int, Int>()
                val borderR = HashMap<Int, Long>()
                val borderG = HashMap<Int, Long>()
                val borderB = HashMap<Int, Long>()
                val marginX = (w * 0.08f).toInt().coerceAtLeast(1)
                val marginY = (h * 0.08f).toInt().coerceAtLeast(1)

                for (y in 0 until h) {
                    val rowOffset = y * w
                    for (x in 0 until w) {
                        val isBorder = x < marginX || x >= w - marginX || y < marginY || y >= h - marginY
                        if (!isBorder) continue
                        val px = pixels[rowOffset + x]
                        val r = (px shr 16) and 0xFF
                        val g = (px shr 8) and 0xFF
                        val b = px and 0xFF
                        val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                        borderCounts[key] = (borderCounts[key] ?: 0) + 1
                        borderR[key] = (borderR[key] ?: 0L) + r
                        borderG[key] = (borderG[key] ?: 0L) + g
                        borderB[key] = (borderB[key] ?: 0L) + b
                    }
                }

                val bgCenters = borderCounts.entries
                    .sortedByDescending { it.value }
                    .take(2)
                    .map { (key, cnt) ->
                        Triple(
                            (borderR[key]!! / cnt).toInt(),
                            (borderG[key]!! / cnt).toInt(),
                            (borderB[key]!! / cnt).toInt()
                        )
                    }

                // 2. Campiona la zona centrale (20%-80%) scartando i pixel simili allo sfondo
                val xStart = (w * 0.2f).toInt()
                val xEnd = (w * 0.8f).toInt().coerceAtLeast(xStart + 1)
                val yStart = (h * 0.2f).toInt()
                val yEnd = (h * 0.8f).toInt().coerceAtLeast(yStart + 1)
                val cXStart = w * 0.3f
                val cXEnd = w * 0.7f
                val cYStart = h * 0.3f
                val cYEnd = h * 0.7f

                val chromaWeights = HashMap<Int, Float>()
                val chromaR = HashMap<Int, Double>()
                val chromaG = HashMap<Int, Double>()
                val chromaB = HashMap<Int, Double>()
                var totalChromaWeight = 0f

                val neutralWeights = HashMap<Int, Float>()
                val neutralR = HashMap<Int, Double>()
                val neutralG = HashMap<Int, Double>()
                val neutralB = HashMap<Int, Double>()

                val hsv = FloatArray(3)
                for (y in yStart until yEnd) {
                    val rowOffset = y * w
                    for (x in xStart until xEnd) {
                        val px = pixels[rowOffset + x]
                        val r = (px shr 16) and 0xFF
                        val g = (px shr 8) and 0xFF
                        val b = px and 0xFF

                        val matchesBg = bgCenters.any { (br, bg, bb) ->
                            rgbDistSq(r, g, b, br, bg, bb) <= 2025
                        }
                        if (matchesBg) continue

                        val isInnerCore = x in cXStart.toInt()..cXEnd.toInt() && y in cYStart.toInt()..cYEnd.toInt()
                        val centerWeight = if (isInnerCore) 1.4f else 0.7f

                        android.graphics.Color.RGBToHSV(r, g, b, hsv)
                        val hue = hsv[0]
                        val sat = hsv[1]
                        val valLum = hsv[2]

                        if (sat >= 0.18f && valLum in 0.12f..0.96f) {
                            val hueBin = ((hue / 15f).toInt()).coerceIn(0, 23)
                            val satBin = if (sat >= 0.45f) 1 else 0
                            val valBin = if (valLum >= 0.50f) 1 else 0
                            val key = (hueBin shl 2) or (satBin shl 1) or valBin
                            val weight = (0.5f + sat * sat * 3.0f) *
                                (1f - abs(valLum - 0.55f) * 0.4f) * centerWeight
                            chromaWeights[key] = (chromaWeights[key] ?: 0f) + weight
                            chromaR[key] = (chromaR[key] ?: 0.0) + r * weight
                            chromaG[key] = (chromaG[key] ?: 0.0) + g * weight
                            chromaB[key] = (chromaB[key] ?: 0.0) + b * weight
                            totalChromaWeight += weight
                        } else if (valLum in 0.08f..0.92f) {
                            val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
                            neutralWeights[key] = (neutralWeights[key] ?: 0f) + centerWeight
                            neutralR[key] = (neutralR[key] ?: 0.0) + r * centerWeight
                            neutralG[key] = (neutralG[key] ?: 0.0) + g * centerWeight
                            neutralB[key] = (neutralB[key] ?: 0.0) + b * centerWeight
                        }
                    }
                }

                val topChroma = chromaWeights.maxByOrNull { it.value }
                if (topChroma != null && totalChromaWeight >= 4f) {
                    val key = topChroma.key
                    val wSum = topChroma.value.coerceAtLeast(0.001f)
                    val avgR = (chromaR[key]!! / wSum).toInt().coerceIn(0, 255)
                    val avgG = (chromaG[key]!! / wSum).toInt().coerceIn(0, 255)
                    val avgB = (chromaB[key]!! / wSum).toInt().coerceIn(0, 255)
                    return@runCatching String.format(Locale.US, "#%02X%02X%02X", avgR, avgG, avgB)
                }

                val topNeutral = neutralWeights.maxByOrNull { it.value } ?: return@runCatching null
                val key = topNeutral.key
                val wSum = topNeutral.value.coerceAtLeast(0.001f)
                val avgR = (neutralR[key]!! / wSum).toInt().coerceIn(0, 255)
                val avgG = (neutralG[key]!! / wSum).toInt().coerceIn(0, 255)
                val avgB = (neutralB[key]!! / wSum).toInt().coerceIn(0, 255)
                String.format(Locale.US, "#%02X%02X%02X", avgR, avgG, avgB)
            } finally {
                bmp.recycle()
            }
        }.getOrNull()
    }

private fun parseHexColorOrNull(hex: String): Color? {
    val clean = hex.trim()
    if (!clean.startsWith("#") || clean.length != 7) return null
    return runCatching {
        val rgb = clean.substring(1).toInt(16)
        Color(0xFF000000.toInt() or rgb)
    }.getOrNull()
}
