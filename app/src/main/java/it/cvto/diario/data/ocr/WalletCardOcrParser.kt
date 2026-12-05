package it.cvto.diario.data.ocr

import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class ExtractedCardData(
    val holderName: String = "",
    val cardNumber: String = "",
    val issuer: String = "",
    val issueDateIso: String = "",
    val expiryDateIso: String = ""
)

/**
 * Motore OCR 100% offline (ML Kit bundled TextRecognition, senza Google Play Services).
 */
object WalletCardOcrParser {

    suspend fun extractCardDataFromFile(photoPath: String): ExtractedCardData =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = BitmapFactory.decodeFile(photoPath) ?: return@withContext ExtractedCardData()
                val rawText = recognizeText(InputImage.fromBitmap(bitmap, 0))
                parseOcrText(rawText)
            }.getOrDefault(ExtractedCardData())
        }

    private suspend fun recognizeText(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
                .addOnCompleteListener {
                    runCatching { recognizer.close() }
                }
        }

    fun parseOcrText(rawText: String): ExtractedCardData {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return ExtractedCardData()

        val issuer = extractIssuer(lines)
        val cardNumber = extractCardNumber(lines)
        val holderName = extractHolderName(lines)
        val (issueDateIso, expiryDateIso) = extractDates(lines)

        return ExtractedCardData(
            holderName = holderName,
            cardNumber = cardNumber,
            issuer = issuer,
            issueDateIso = issueDateIso,
            expiryDateIso = expiryDateIso
        )
    }

    private fun extractIssuer(lines: List<String>): String {
        val joined = lines.joinToString(" ").uppercase()
        val hasCvTo = "CROCE VERDE" in joined && "TORINO" in joined
        val hasAnpas = "ANPAS" in joined
        if (hasCvTo && hasAnpas) return "Croce Verde Torino • ANPAS"
        if (hasCvTo) return "Croce Verde Torino"
        if ("NADD" in joined) return "NADD"
        if ("IRC" in joined && ("BLSD" in joined || "BLS" in joined || "RESUSCITATION" in joined)) {
            return "IRC (Italian Resuscitation Council)"
        }
        if ("AHA" in joined || "AMERICAN HEART" in joined) return "American Heart Association"
        if ("REGIONE PIEMONTE" in joined) return "Regione Piemonte • 118"
        if ("CROCE ROSSA" in joined) return "Croce Rossa Italiana"
        if (hasAnpas) return "ANPAS"

        val orgLine = lines.firstOrNull { line ->
            val up = line.uppercase()
            listOf("CROCE", "ANPAS", "118", "REGIONE", "SALVAMENTO", "AGENZIA", "ACADEMY", "ISTITUTO")
                .any { kw -> kw in up }
        }
        return orgLine.orEmpty().take(50)
    }

    private fun extractCardNumber(lines: List<String>): String {
        // 1. Etichette esplicite: Matricola / Tessera / Diver No / Numero
        val labelRegex = Regex(
            """(?i)(?:matricola|tessera|n\.?\s*tessera|diver\s*no\.?|cod\.?|numero)\s*[:.\-#]?\s*([A-Z0-9][A-Z0-9/\-]{2,20})"""
        )
        for (idx in lines.indices) {
            val m = labelRegex.find(lines[idx])
            if (m != null) {
                val cand = m.groupValues[1].trim()
                if (cand.any { it.isDigit() }) return cand
            }
            val lower = lines[idx].lowercase()
            if (listOf("matricola", "diver no", "numero tessera", "n. tessera").any { it in lower } &&
                idx + 1 < lines.size
            ) {
                val nextVal = lines[idx + 1].trim()
                if (nextVal.any { it.isDigit() } && !nextVal.contains("20") && nextVal.length <= 24) {
                    return nextVal
                }
            }
        }

        // 2. Pattern tipico tessera socio CVTO (es. V6526) o codice alfanumerico con slash (es. 157564/n/sn/blsd)
        val cvCode = Regex("""\b[Vv]\d{3,6}\b""").find(lines.joinToString(" "))
        if (cvCode != null) return cvCode.value.uppercase()

        val slashCode = Regex("""\b\d{4,10}/[A-Za-z0-9/]{2,20}\b""").find(lines.joinToString(" "))
        if (slashCode != null) return slashCode.value

        return ""
    }

    private fun extractHolderName(lines: List<String>): String {
        // 1. Cerca etichette "Nome" e "Cognome" (es. retro tessera CVTO)
        var firstName = ""
        var lastName = ""
        for (idx in lines.indices) {
            val l = lines[idx].trim()
            val lower = l.lowercase()
            val afterNome = Regex("""(?i)^nome\s*[:\-]?\s*(.+)$""").find(l)?.groupValues?.getOrNull(1)?.trim()
            if (!afterNome.isNullOrBlank() && !afterNome.equals("cognome", ignoreCase = true)) {
                firstName = afterNome
            } else if (lower == "nome" && idx + 1 < lines.size) {
                firstName = lines[idx + 1].trim()
            }

            val afterCognome = Regex("""(?i)^cognome\s*[:\-]?\s*(.+)$""").find(l)?.groupValues?.getOrNull(1)?.trim()
            if (!afterCognome.isNullOrBlank()) {
                lastName = afterCognome
            } else if (lower == "cognome" && idx + 1 < lines.size) {
                lastName = lines[idx + 1].trim()
            }
        }
        if (firstName.isNotBlank() && lastName.isNotBlank()) {
            return formatTitleCase("$firstName $lastName")
        }

        // 2. Fallback: riga con 2 o 3 parole solo alfabetiche (es. "ANDREA ...") escludendo parole di testata
        val stopWords = setOf(
            "CROCE", "VERDE", "TORINO", "SOCIO", "VOLONTARIO", "ANPAS", "NADD", "DIVE", "PASSION",
            "BLSD", "BASIC", "LIFE", "SUPPORT", "DEFIBRILLATION", "EXPIRES", "BIRTHDATE", "INSTRUCTOR",
            "DATA", "NASCITA", "INGRESSO", "CARTA", "TESSERA", "SOCCORRITORE", "REGIONE", "PIEMONTE",
            "CERTIFIED", "DIVING", "COURSE", "ITALY", "MILAN", "FIRST", "AID"
        )
        for (line in lines) {
            val words = line.split(Regex("""\s+""")).filter { it.isNotBlank() }
            if (words.size in 2..3 &&
                words.all { w -> w.length >= 2 && w.all { c -> c.isLetter() || c == '\'' || c == '-' } } &&
                words.none { it.uppercase() in stopWords }
            ) {
                return formatTitleCase(words.joinToString(" "))
            }
        }
        return ""
    }

    private fun extractDates(lines: List<String>): Pair<String, String> {
        val dmyRegex = Regex("""\b(\d{2})[/\-.](\d{2})[/\-.](\d{4})\b""")
        val ymdRegex = Regex("""\b(\d{4})[/\-.](\d{2})[/\-.](\d{2})\b""")

        data class FoundDate(val iso: String, val lineLower: String, val prevLower: String)

        val found = mutableListOf<FoundDate>()
        for (idx in lines.indices) {
            val line = lines[idx]
            val lower = line.lowercase()
            val prevLower = if (idx > 0) lines[idx - 1].lowercase() else ""
            dmyRegex.findAll(line).forEach { m ->
                val dd = m.groupValues[1].toIntOrNull() ?: return@forEach
                val mm = m.groupValues[2].toIntOrNull() ?: return@forEach
                val yyyy = m.groupValues[3].toIntOrNull() ?: return@forEach
                if (yyyy in 1990..2099 && mm in 1..12 && dd in 1..31) {
                    val iso = "%04d-%02d-%02d".format(yyyy, mm, dd)
                    found.add(FoundDate(iso, lower, prevLower))
                }
            }
            ymdRegex.findAll(line).forEach { m ->
                val yyyy = m.groupValues[1].toIntOrNull() ?: return@forEach
                val mm = m.groupValues[2].toIntOrNull() ?: return@forEach
                val dd = m.groupValues[3].toIntOrNull() ?: return@forEach
                if (yyyy in 1990..2099 && mm in 1..12 && dd in 1..31) {
                    val iso = "%04d-%02d-%02d".format(yyyy, mm, dd)
                    found.add(FoundDate(iso, lower, prevLower))
                }
            }
        }

        // Escludi date di nascita esplicite
        val relevant = found.filterNot {
            "nascit" in it.lineLower || "birth" in it.lineLower ||
                "nascit" in it.prevLower || "birth" in it.prevLower
        }
        if (relevant.isEmpty()) return "" to ""

        var issueDate = ""
        var expiryDate = ""

        relevant.forEach { d ->
            val ctx = "${d.prevLower} ${d.lineLower}"
            when {
                listOf("scad", "expir", "valid", "rinnov").any { it in ctx } -> {
                    if (expiryDate.isBlank()) expiryDate = d.iso
                }
                listOf("ingresso", "ottenut", "rilasc", "cert", "emission", "conseguit").any { it in ctx } -> {
                    if (issueDate.isBlank()) issueDate = d.iso
                }
            }
        }

        val sortedUnique = relevant.map { it.iso }.distinct().sorted()
        if (issueDate.isBlank() && sortedUnique.isNotEmpty()) {
            issueDate = sortedUnique.first()
        }
        if (expiryDate.isBlank() && sortedUnique.size >= 2) {
            val candidate = sortedUnique.last()
            if (candidate != issueDate) expiryDate = candidate
        }
        return issueDate to expiryDate
    }

    private fun formatTitleCase(text: String): String =
        text.trim()
            .split(Regex("""\s+"""))
            .joinToString(" ") { w ->
                w.lowercase().replaceFirstChar { it.uppercase() }
            }
}
