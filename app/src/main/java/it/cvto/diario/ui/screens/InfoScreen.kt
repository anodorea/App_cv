package it.cvto.diario.ui.screens

import android.os.Build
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cvto.diario.BuildConfig
import it.cvto.diario.ui.components.CvCompactTopBar
import it.cvto.diario.ui.theme.CvGreenSelected

@Composable
fun InfoScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        CvCompactTopBar(
            backLabel = "Impostazioni",
            title = "Info e Privacy",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AppVersionInfoCard()
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Info,
                    title = "Strumento personale",
                    body = "InGuardia è un diario personale indipendente per volontari soccorritori. Non è un'app ufficiale né collegata ad Azienda Zero / 118 Piemonte o a Croce Verde Torino ODV e non sostituisce la scheda 118, i registri di sede o le comunicazioni di servizio."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Security,
                    title = "Privacy e dati anonimi",
                    body = "Non raccoglie dati identificativi o sanitari di pazienti o terzi (niente nomi, cognomi, codici fiscali, indirizzi, date di nascita o numeri di telefono).\n\n" +
                        "Vengono salvati solo dati statistici e operativi generici (codice colore, codici Tab. A–D, lettera località S/P/Y/K/L/Q/Z e presidi utilizzati). Evita sempre di inserire riferimenti che possano identificare persone nei campi Note."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Lock,
                    title = "Salvataggio in locale",
                    body = "• Nessun account e nessun server esterno.\n" +
                        "• Nessun permesso INTERNET né CAMERA nel manifest Android.\n" +
                        "• Turni, statistiche, profilo e tessere restano nella memoria locale del telefono (SQLite/Room e SharedPreferences). Anche l'OCR delle tessere gira solo sul dispositivo.\n" +
                        "• I file di backup (.json) esportati per sicurezza o cambio telefono restano sotto il controllo di chi li salva."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Badge,
                    title = "Tessere",
                    body = "Spazio personale per segnare qualifiche, brevetti e scadenze. Ha solo valore di promemoria e non sostituisce i tesserini fisici o le autorizzazioni ufficiali."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Gavel,
                    title = "Note e responsabilità",
                    body = "Le tabelle codici e prestazioni 118 servono solo come supporto di consultazione rapida. L'app viene fornita senza garanzie e l'autore non risponde di eventuali usi impropri o errori rispetto ai protocolli ufficiali."
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AppVersionInfoCard() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "InGuardia",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CvGreenSelected
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            HorizontalDivider()
            InfoDetailRow("Versione", "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
            InfoDetailRow("Edizione", "App nativa Android (${if (BuildConfig.DEBUG) "Debug" else "Release"})")
            InfoDetailRow("Sistema", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            InfoDetailRow("Archivio locale", "SQLite / Room (v7)")
            InfoDetailRow("Licenza", "GNU AGPLv3 (open source)")
        }
    }
}

@Composable
private fun InfoDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun LegalInfoCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
