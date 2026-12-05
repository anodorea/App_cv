package it.cvto.diario.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Info, Privacy e Note Legali") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                LegalInfoCard(
                    icon = Icons.Default.Info,
                    title = "1. Natura dell'applicazione (Strumento personale)",
                    body = "Questa applicazione è un diario personale indipendente pensato per i volontari soccorritori. Non è un'app ufficiale né affiliata ad Azienda Zero / 118 Piemonte o a Croce Verde Torino ODV e non sostituisce in alcun modo la scheda di intervento 118, i registri di sede o le comunicazioni operative ufficiali."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Security,
                    title = "2. Privacy e conformità GDPR (Reg. UE 2016/679)",
                    body = "L'applicazione è progettata secondo il principio di Privacy by Design per garantire l'assoluto rispetto della normativa sulla protezione dei dati personali (GDPR e D.Lgs. 196/2003):\n\n" +
                        "• Nessun dato identificativo o sanitario di pazienti o terzi viene raccolto o memorizzato (nessun nome, cognome, codice fiscale, indirizzo, data di nascita, numero di telefono o documento clinico).\n" +
                        "• Vengono registrati esclusivamente indicatori statistici e operativi generici (codice colore, classe Tab. A–D, località generica S/P/Y/K/L/Q/Z e presidi usati), ovvero dati pienamente anonimi ai sensi del Considerando 26 del GDPR.\n" +
                        "• L'utente si impegna a non inserire mai dati personali o riferimenti idonei a identificare pazienti o persone nei campi liberi delle Note."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Lock,
                    title = "3. Architettura 100% offline e controllo dei dati",
                    body = "• Nessun account, nessuna registrazione e nessun server esterno.\n" +
                        "• Nessun permesso di accesso alla rete (INTERNET) né permesso diretto alla fotocamera (CAMERA) nel manifest Android.\n" +
                        "• Tutti i dati (turni, statistiche, nome profilo e tessere) risiedono esclusivamente nella memoria privata locale del telefono (SQLite/Room e SharedPreferences). Anche l'eventuale scansione OCR delle proprie tessere avviene interamente on-device.\n" +
                        "• L'eventuale file di backup (.json) esportato per il cambio dispositivo rimane sotto l'esclusiva custodia e responsabilità dell'utente."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Badge,
                    title = "4. Tessere personali",
                    body = "La sezione Tessere consente al solo titolare del dispositivo di conservare un promemoria digitale delle proprie qualifiche e certificazioni personali. Le schede visualizzate hanno valore puramente informativo e non sostituiscono i tesserini fisici o le autorizzazioni ufficiali."
                )
            }

            item {
                LegalInfoCard(
                    icon = Icons.Default.Gavel,
                    title = "5. Esclusione di responsabilità",
                    body = "Le tabelle dei codici e delle prestazioni 118 incluse nell'app hanno finalità esclusivamente consultive e di supporto alla memoria personale. L'applicazione viene fornita \"così com'è\" (as is), senza garanzie di alcun tipo, e l'autore declina ogni responsabilità per un uso improprio o difforme dalle presenti indicazioni."
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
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
