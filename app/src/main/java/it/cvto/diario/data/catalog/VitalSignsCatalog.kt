package it.cvto.diario.data.catalog

enum class VitalAgeGroup(val label: String) {
    ADULT("Adulto"),
    PEDIATRIC("Pediatrico")
}

enum class VitalCategory(val label: String) {
    VITALS("Parametri vitali"),
    SCALES("Scale e valutazioni rapide")
}

data class VitalBandRow(
    val label: String,
    val range: String
)

data class VitalReferenceItem(
    val id: String,
    val name: String,
    val shortCode: String,
    val unit: String,
    val adultRange: String,
    val adultNotes: String,
    val pediatricBands: List<VitalBandRow>,
    val pediatricNotes: String,
    val category: VitalCategory = VitalCategory.VITALS,
    val adultBands: List<VitalBandRow> = emptyList(),
    val onlyPediatric: Boolean = false
)

object VitalSignsCatalog {

    val items: List<VitalReferenceItem> = listOf(
        // --- PARAMETRI VITALI ---
        VitalReferenceItem(
            id = "pa",
            name = "Pressione arteriosa",
            shortCode = "PSNI",
            unit = "mmHg",
            adultRange = "110–120 / 70–80 mmHg",
            adultNotes = "Normale: 90–139 / 60–89 • Ipotensione < 90 sist. • Ipertensione ≥ 140/90",
            pediatricBands = listOf(
                VitalBandRow("Neonato (< 1 mese)", "60–85 / 35–55 mmHg"),
                VitalBandRow("Lattante (1–12 mesi)", "70–100 / 50–65 mmHg"),
                VitalBandRow("Bambino (1–5 anni)", "80–110 / 55–75 mmHg"),
                VitalBandRow("Scolare (6–12 anni)", "90–120 / 60–80 mmHg")
            ),
            pediatricNotes = "Ipotensione sistolica: neonato < 60, lattante < 70, 1–10a < 70 + 2×età, > 10a < 90"
        ),
        VitalReferenceItem(
            id = "fc",
            name = "Frequenza cardiaca",
            shortCode = "FC",
            unit = "bpm",
            adultRange = "60 – 100 bpm",
            adultNotes = "Bradicardia < 60 • Tachicardia > 100 (sportivi a riposo anche 50–60)",
            pediatricBands = listOf(
                VitalBandRow("Neonato (< 1 mese)", "120 – 160 bpm"),
                VitalBandRow("Lattante (1–12 mesi)", "100 – 160 bpm"),
                VitalBandRow("Bambino (1–5 anni)", "90 – 140 bpm"),
                VitalBandRow("Scolare (6–12 anni)", "70 – 120 bpm")
            ),
            pediatricNotes = "Valori a riposo/veglia; pianto e febbre aumentano la FC"
        ),
        VitalReferenceItem(
            id = "spo2",
            name = "Saturazione ossigeno",
            shortCode = "SpO₂",
            unit = "%",
            adultRange = "95 – 100 %",
            adultNotes = "Ideale ≥ 97% • Ipossia < 94% • Grave < 90% • BPCO cronico: target 88–92%",
            pediatricBands = listOf(
                VitalBandRow("Tutte le età", "95 – 100 %")
            ),
            pediatricNotes = "Ideale ≥ 97% • Ipossia < 94% • Grave < 90% • Usare sensore pediatrico"
        ),
        VitalReferenceItem(
            id = "fr",
            name = "Frequenza respiratoria",
            shortCode = "FR",
            unit = "atti/min",
            adultRange = "12 – 20 atti/min",
            adultNotes = "Bradipnea < 12 • Tachipnea > 20 • Allarme < 10 o > 29",
            pediatricBands = listOf(
                VitalBandRow("Neonato (< 1 mese)", "30 – 60 atti/min"),
                VitalBandRow("Lattante (1–12 mesi)", "30 – 50 atti/min"),
                VitalBandRow("Bambino (1–5 anni)", "22 – 34 atti/min"),
                VitalBandRow("Scolare (6–12 anni)", "18 – 30 atti/min")
            ),
            pediatricNotes = "Valutare anche lavoro respiratorio, rientramenti e alitamento pinne nasali"
        ),
        VitalReferenceItem(
            id = "tc",
            name = "Temperatura corporea",
            shortCode = "TC",
            unit = "°C",
            adultRange = "36,0 – 37,2 °C",
            adultNotes = "Ipotermia < 35,0 • Febbricola 37,3–37,9 • Febbre ≥ 38,0 • Iperpiressia > 40,0",
            pediatricBands = listOf(
                VitalBandRow("Tutte le età", "36,5 – 37,5 °C")
            ),
            pediatricNotes = "Ipotermia < 35,5 • Febbre ≥ 38,0 (rettale/timpanica ~0,5 °C più alta dell'ascellare)"
        ),
        VitalReferenceItem(
            id = "glic",
            name = "Glicemia capillare",
            shortCode = "GLIC",
            unit = "mg/dL",
            adultRange = "70 – 100 mg/dL",
            adultNotes = "A digiuno (post-prandiale < 140) • Ipoglicemia < 70 (grave < 50) • Iperglicemia > 180–200",
            pediatricBands = listOf(
                VitalBandRow("Bambino / Lattante", "70 – 110 mg/dL"),
                VitalBandRow("Neonato (< 1 mese)", "45 – 100 mg/dL")
            ),
            pediatricNotes = "Ipoglicemia < 60–70 mg/dL nel bambino, < 45 mg/dL nel neonato"
        ),
        VitalReferenceItem(
            id = "refill",
            name = "Riempimento capillare",
            shortCode = "REFILL",
            unit = "sec",
            adultRange = "< 2 sec",
            adultNotes = "Normale < 2 s • ≥ 2 s può indicare ipoperfusione periferica (valutare anche freddo ambientale)",
            pediatricBands = listOf(
                VitalBandRow("Tutte le età", "< 2 sec")
            ),
            pediatricNotes = "Comprimere 5 s su sterno o letto ungueale; ≥ 3 s è segno di ipoperfusione significativa"
        ),
        VitalReferenceItem(
            id = "etco2",
            name = "Capnometria (MSA)",
            shortCode = "EtCO₂",
            unit = "mmHg",
            adultRange = "35 – 45 mmHg",
            adultNotes = "Ipercapnia > 45 • Ipocapnia < 35 • In RCP target ≥ 10–20 mmHg (picco improvviso = possibile ROSC)",
            pediatricBands = listOf(
                VitalBandRow("Tutte le età", "35 – 45 mmHg")
            ),
            pediatricNotes = "Conferma posizionamento tubo endotracheale e monitoraggio ventilazione su MSA1/MSA2"
        ),

        // --- SCALE E VALUTAZIONI RAPIDE ---
        VitalReferenceItem(
            id = "gcs",
            name = "Coscienza (AVPU / GCS)",
            shortCode = "GCS",
            unit = "punti",
            adultRange = "15 / 15",
            adultNotes = "GCS totale 3–15 • Lieve 14–15 • Moderato 9–13 • Grave ≤ 8 (protezione vie aeree)",
            pediatricBands = listOf(
                VitalBandRow("AVPU", "A vigile • V voce • P dolore • U non risponde"),
                VitalBandRow("Occhi (E)", "4 spont. • 3 voce • 2 dolore • 1 nessuna"),
                VitalBandRow("Verbale ped. (V)", "5 sorride/parole • 4 pianto consol. • 3 pianto dolore • 2 gemiti • 1 nessuna"),
                VitalBandRow("Motorio (M)", "6 spont./obbed. • 5 local. • 4 ritrae • 3 fless. • 2 estens. • 1 nessuna")
            ),
            pediatricNotes = "GCS totale 3–15 • Valutare sempre la reattività rispetto all'età",
            category = VitalCategory.SCALES,
            adultBands = listOf(
                VitalBandRow("AVPU", "A vigile • V voce • P dolore • U non risponde"),
                VitalBandRow("Occhi (E)", "4 spont. • 3 voce • 2 dolore • 1 nessuna"),
                VitalBandRow("Verbale (V)", "5 orient. • 4 conf. • 3 parole • 2 suoni • 1 nessuna"),
                VitalBandRow("Motorio (M)", "6 obbed. • 5 local. • 4 ritrae • 3 fless. • 2 estens. • 1 nessuna")
            )
        ),
        VitalReferenceItem(
            id = "pupils",
            name = "Pupille (PERRLA)",
            shortCode = "PUP",
            unit = "mm",
            adultRange = "2 – 5 mm",
            adultNotes = "Verificare diametro, simmetria e riflesso fotomotore diretto e consensuale",
            pediatricBands = listOf(
                VitalBandRow("Normale (2–5 mm)", "Isocoriche, rotonde, fotoreagenti"),
                VitalBandRow("Miosi (< 2 mm)", "Oppioidi, lesioni pontine, colliri"),
                VitalBandRow("Midriasi (> 5 mm)", "Ipossia, simpaticomimetici, trauma"),
                VitalBandRow("Anisocoria", "Differenza > 1 mm — sosp. lesione endocranica")
            ),
            pediatricNotes = "Verificare diametro, simmetria e riflesso fotomotore diretto e consensuale",
            category = VitalCategory.SCALES,
            adultBands = listOf(
                VitalBandRow("Normale (2–5 mm)", "Isocoriche, rotonde, fotoreagenti"),
                VitalBandRow("Miosi (< 2 mm)", "Oppioidi, lesioni pontine, colliri"),
                VitalBandRow("Midriasi (> 5 mm)", "Ipossia, simpaticomimetici, trauma"),
                VitalBandRow("Anisocoria", "Differenza > 1 mm — sosp. lesione endocranica")
            )
        ),
        VitalReferenceItem(
            id = "pain",
            name = "Scala del dolore",
            shortCode = "NRS",
            unit = "0–10",
            adultRange = "0 – 10",
            adultNotes = "NRS verbale / VAS: chiedere intensità da 0 (nessun dolore) a 10 (peggior dolore)",
            pediatricBands = listOf(
                VitalBandRow("FLACC (< 4 anni)", "Viso, Gambe, Attività, Pianto, Consolabilità 0–10"),
                VitalBandRow("Wong-Baker (3–7 anni)", "Scala delle faccine 0–10"),
                VitalBandRow("NRS (≥ 8 anni)", "0 assente • 1–3 lieve • 4–6 mod. • 7–10 severo")
            ),
            pediatricNotes = "Scegliere la scala in base all'età e alla capacità collaborativa del bambino",
            category = VitalCategory.SCALES,
            adultBands = listOf(
                VitalBandRow("Assente", "0"),
                VitalBandRow("Lieve", "1 – 3"),
                VitalBandRow("Moderato", "4 – 6"),
                VitalBandRow("Severo", "7 – 10")
            )
        ),
        VitalReferenceItem(
            id = "fast",
            name = "Scala Cincinnati / FAST",
            shortCode = "FAST",
            unit = "ictus",
            adultRange = "F-A-S-T",
            adultNotes = "Anche 1 solo segno positivo = alto sospetto ictus (avvisare subito CO 118)",
            pediatricBands = listOf(
                VitalBandRow("F — Viso (Face)", "Asimmetria sorriso / rima buccale"),
                VitalBandRow("A — Braccia (Arms)", "Slivellamento a occhi chiusi per 10 s"),
                VitalBandRow("S — Linguaggio (Speech)", "Parola impastata, afasia, frasi errate"),
                VitalBandRow("T — Tempo (Time)", "Annotare ora esordio / ultimo momento visto sano")
            ),
            pediatricNotes = "Anche 1 solo segno positivo = alto sospetto ictus (avvisare subito CO 118)",
            category = VitalCategory.SCALES,
            adultBands = listOf(
                VitalBandRow("F — Viso (Face)", "Asimmetria sorriso / rima buccale"),
                VitalBandRow("A — Braccia (Arms)", "Slivellamento a occhi chiusi per 10 s"),
                VitalBandRow("S — Linguaggio (Speech)", "Parola impastata, afasia, frasi errate"),
                VitalBandRow("T — Tempo (Time)", "Annotare ora esordio / ultimo momento visto sano")
            )
        ),
        VitalReferenceItem(
            id = "burns",
            name = "Ustioni — Regola del 9",
            shortCode = "TBSA",
            unit = "%",
            adultRange = "Regola del 9",
            adultNotes = "Il palmo della mano del paziente (dita incluse) corrisponde a circa 1% della superficie corporea",
            pediatricBands = listOf(
                VitalBandRow("Capo e collo", "18 % — diminuisce con l'età"),
                VitalBandRow("Arto superiore (ciascuno)", "9 %"),
                VitalBandRow("Tronco anteriore / posteriore", "18 % / 18 %"),
                VitalBandRow("Arto inferiore (ciascuno)", "14 % — aumenta con l'età"),
                VitalBandRow("Palmo mano del bambino", "1 %")
            ),
            pediatricNotes = "Nel bambino il capo ha superficie maggiore e gli arti inferiori minore rispetto all'adulto",
            category = VitalCategory.SCALES,
            adultBands = listOf(
                VitalBandRow("Capo e collo", "9 %"),
                VitalBandRow("Arto superiore (ciascuno)", "9 %"),
                VitalBandRow("Tronco anteriore / posteriore", "18 % / 18 %"),
                VitalBandRow("Arto inferiore (ciascuno)", "18 %"),
                VitalBandRow("Perineo / palmo mano paziente", "1 %")
            )
        ),
        VitalReferenceItem(
            id = "ped_weight",
            name = "Peso stimato pediatrico",
            shortCode = "PESO",
            unit = "kg",
            adultRange = "—",
            adultNotes = "",
            pediatricBands = listOf(
                VitalBandRow("Neonato a termine", "~ 3,5 kg"),
                VitalBandRow("Lattante (3–12 mesi)", "(mesi + 9) / 2 kg"),
                VitalBandRow("Bambino (1–5 anni)", "(età × 2) + 8 kg"),
                VitalBandRow("Scolare (6–12 anni)", "(età × 3) + 7 kg"),
                VitalBandRow("Formula rapida (1–10 anni)", "(età + 4) × 2 kg")
            ),
            pediatricNotes = "Stima rapida in emergenza quando il peso reale non è noto",
            category = VitalCategory.SCALES,
            onlyPediatric = true
        )
    )
}
