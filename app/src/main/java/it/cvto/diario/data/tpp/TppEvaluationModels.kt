package it.cvto.diario.data.tpp

import it.cvto.diario.data.db.ShiftWithDetails
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

enum class TppArea(
    val code: String,
    val label: String,
    val shortLabel: String
) {
    VALUTAZIONE_SOGGETTO(
        code = "VALUTAZIONE_SOGGETTO",
        label = "Valutazione del soggetto",
        shortLabel = "Valut. soggetto"
    ),
    MANOVRE_SOCCORSO(
        code = "MANOVRE_SOCCORSO",
        label = "Manovre di soccorso",
        shortLabel = "Manovre"
    ),
    GESTIONE_SOCCORSO(
        code = "GESTIONE_SOCCORSO",
        label = "Gestione del soccorso",
        shortLabel = "Gestione"
    ),
    COORDINAMENTO_SQUADRA(
        code = "COORDINAMENTO_SQUADRA",
        label = "Coordinamento con la squadra",
        shortLabel = "Coordinamento"
    )
}

enum class TppCriterion(
    val code: String,
    val label: String,
    val subtitle: String,
    val shortLabel: String
) {
    COMPETENZA(
        code = "COMPETENZA",
        label = "Competenza ed affidabilità",
        subtitle = "Sa farlo bene",
        shortLabel = "Comp."
    ),
    AUTONOMIA(
        code = "AUTONOMIA",
        label = "Autonomia",
        subtitle = "Sa farlo da solo",
        shortLabel = "Auton."
    ),
    PUNTUALITA(
        code = "PUNTUALITA",
        label = "Puntualità",
        subtitle = "Sa farlo in tempo",
        shortLabel = "Punt."
    ),
    RELAZIONALITA(
        code = "RELAZIONALITA",
        label = "Relazionalità",
        subtitle = "Sa dove è e sa lavorare con gli altri",
        shortLabel = "Relaz."
    )
}

enum class TppGrade(
    val code: String,
    val label: String,
    val score: Int
) {
    I("I", "Insufficiente", 1),
    A("A", "Accettabile", 2),
    B("B", "Buono", 3),
    O("O", "Ottimo", 4);

    companion object {
        fun fromCode(code: String?): TppGrade? = when (code?.trim()?.uppercase()) {
            "I" -> I
            "A" -> A
            "B" -> B
            "O" -> O
            else -> null
        }

        fun fromScore(score: Double): TppGrade = when {
            score >= 3.5 -> O
            score >= 2.5 -> B
            score >= 1.5 -> A
            else -> I
        }
    }
}

const val TPP_TOTAL_CELLS = 16

fun tppGradeKey(area: TppArea, criterion: TppCriterion): String =
    "${area.code}.${criterion.code}"

@Serializable
data class TppEvaluation(
    val grades: Map<String, String> = emptyMap(),
    val notes: String = ""
) {
    fun gradeFor(area: TppArea, criterion: TppCriterion): TppGrade? =
        TppGrade.fromCode(grades[tppGradeKey(area, criterion)])

    fun withGrade(area: TppArea, criterion: TppCriterion, grade: TppGrade?): TppEvaluation {
        val key = tppGradeKey(area, criterion)
        val updated = grades.toMutableMap()
        if (grade == null) {
            updated.remove(key)
        } else {
            updated[key] = grade.code
        }
        return copy(grades = updated)
    }

    val filledCount: Int
        get() {
            var count = 0
            for (area in TppArea.entries) {
                for (criterion in TppCriterion.entries) {
                    if (gradeFor(area, criterion) != null) count++
                }
            }
            return count
        }

    val isEmpty: Boolean
        get() = filledCount == 0 && notes.isBlank()

    val isComplete: Boolean
        get() = filledCount == TPP_TOTAL_CELLS

    fun countOf(grade: TppGrade): Int {
        var count = 0
        for (area in TppArea.entries) {
            for (criterion in TppCriterion.entries) {
                if (gradeFor(area, criterion) == grade) count++
            }
        }
        return count
    }

    val averageScore: Double?
        get() {
            var sum = 0
            var count = 0
            for (area in TppArea.entries) {
                for (criterion in TppCriterion.entries) {
                    val g = gradeFor(area, criterion) ?: continue
                    sum += g.score
                    count++
                }
            }
            return if (count > 0) sum.toDouble() / count.toDouble() else null
        }

    val summaryGrade: TppGrade?
        get() = averageScore?.let { TppGrade.fromScore(it) }

    val compactCountsText: String
        get() = buildList {
            for (g in listOf(TppGrade.O, TppGrade.B, TppGrade.A, TppGrade.I)) {
                val c = countOf(g)
                if (c > 0) add("$c ${g.code}")
            }
        }.joinToString(" · ")

    val summaryBadgeLabel: String
        get() {
            val avg = averageScore
            val sg = summaryGrade
            if (avg == null || sg == null) return "Da valutare"
            return if (isComplete) {
                "${sg.code} • ${String.format(Locale.ITALIAN, "%.1f", avg)}"
            } else {
                "Parziale $filledCount/$TPP_TOTAL_CELLS"
            }
        }

    fun areaAverage(area: TppArea): Double? {
        var sum = 0
        var count = 0
        for (criterion in TppCriterion.entries) {
            val g = gradeFor(area, criterion) ?: continue
            sum += g.score
            count++
        }
        return if (count > 0) sum.toDouble() / count.toDouble() else null
    }

    fun areaTupleLabel(area: TppArea): String =
        TppCriterion.entries.joinToString(" ") { criterion ->
            gradeFor(area, criterion)?.code ?: "—"
        }
}

object TppEvaluationCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    private val validKeys: Set<String> = buildSet {
        for (area in TppArea.entries) {
            for (criterion in TppCriterion.entries) {
                add(tppGradeKey(area, criterion))
            }
        }
    }

    fun sanitize(raw: TppEvaluation?): TppEvaluation? {
        if (raw == null) return null
        val cleanGrades = linkedMapOf<String, String>()
        for (area in TppArea.entries) {
            for (criterion in TppCriterion.entries) {
                val key = tppGradeKey(area, criterion)
                val grade = TppGrade.fromCode(raw.grades[key]) ?: continue
                cleanGrades[key] = grade.code
            }
        }
        // ignore unknown keys defensively
        raw.grades.forEach { (key, value) ->
            if (key in validKeys && key !in cleanGrades) {
                val grade = TppGrade.fromCode(value) ?: return@forEach
                cleanGrades[key] = grade.code
            }
        }
        val cleanNotes = raw.notes.trim().take(500)
        if (cleanGrades.isEmpty() && cleanNotes.isEmpty()) return null
        return TppEvaluation(grades = cleanGrades, notes = cleanNotes)
    }

    fun encodeToJson(evaluation: TppEvaluation?): String {
        val clean = sanitize(evaluation) ?: return ""
        return runCatching { json.encodeToString(clean) }.getOrDefault("")
    }

    fun decodeFromJson(raw: String?): TppEvaluation? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val parsed = json.decodeFromString<TppEvaluation>(raw)
            sanitize(parsed)
        }.getOrNull()
    }
}

data class TppEvaluationOverview(
    val evaluatedShifts: Int = 0,
    val totalShifts: Int = 0,
    val countO: Int = 0,
    val countB: Int = 0,
    val countA: Int = 0,
    val countI: Int = 0,
    val overallAverage: Double? = null,
    val areaAverages: Map<TppArea, Double> = emptyMap()
) {
    val overallSummaryGrade: TppGrade?
        get() = overallAverage?.let { TppGrade.fromScore(it) }
}

fun computeTppEvaluationOverview(shifts: List<ShiftWithDetails>): TppEvaluationOverview {
    var evaluatedShifts = 0
    var countO = 0
    var countB = 0
    var countA = 0
    var countI = 0
    var totalScoreSum = 0
    var totalScoreCount = 0

    val areaSums = mutableMapOf<TppArea, Int>()
    val areaCounts = mutableMapOf<TppArea, Int>()

    for (bundle in shifts) {
        val eval = bundle.tppEvaluation ?: continue
        if (eval.filledCount == 0) continue
        evaluatedShifts++

        for (area in TppArea.entries) {
            for (criterion in TppCriterion.entries) {
                val g = eval.gradeFor(area, criterion) ?: continue
                when (g) {
                    TppGrade.O -> countO++
                    TppGrade.B -> countB++
                    TppGrade.A -> countA++
                    TppGrade.I -> countI++
                }
                totalScoreSum += g.score
                totalScoreCount++
                areaSums[area] = (areaSums[area] ?: 0) + g.score
                areaCounts[area] = (areaCounts[area] ?: 0) + 1
            }
        }
    }

    val areaAverages = buildMap {
        for (area in TppArea.entries) {
            val cnt = areaCounts[area] ?: 0
            if (cnt > 0) {
                put(area, (areaSums[area] ?: 0).toDouble() / cnt.toDouble())
            }
        }
    }

    return TppEvaluationOverview(
        evaluatedShifts = evaluatedShifts,
        totalShifts = shifts.size,
        countO = countO,
        countB = countB,
        countA = countA,
        countI = countI,
        overallAverage = if (totalScoreCount > 0) totalScoreSum.toDouble() / totalScoreCount.toDouble() else null,
        areaAverages = areaAverages
    )
}
