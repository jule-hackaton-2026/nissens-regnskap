// Verktøyene nissene i regnskapet har. Et verktøy er en definisjon (det
// modellen ser) og en kjør-funksjon (det som faktisk skjer).
// kjør = null betyr stub, og da sendes verktøyet ikke til modellen.
package nisseverksted

val DATA = Miljo.ROT.resolve("data")

private fun avdelinger(): List<Map<String, Any?>> = Json.les(DATA.resolve("avdelinger.json"))

// Hver avdeling har sin egen mappe i data/ med de samme filene. Uten avdeling
// brukes standardavdelingen, Snøhaug. Godtar id (bjellevik) eller navn (Bjellevik).
fun finnAvdeling(søk: String?): Map<String, Any?> {
    val alle = avdelinger()
    val s = (søk ?: "").lowercase().trim().replace(Regex("""^avdeling\s+"""), "")
    if (s.isEmpty()) return alle.first { it["standard"] == true }
    return alle.firstOrNull { it["id"] == s || (it["navn"] as String).lowercase() == s }
        ?: throw IllegalArgumentException(
            "Ukjent avdeling «$søk». Avdelingene er: " +
                alle.joinToString(", ") { "${it["id"]} (${it["navn"]}${if (it["standard"] == true) ", standard" else ""})" },
        )
}

/** Leser en fil fra avdelingens mappe, f.eks. les("bjellevik", "kontrakter.json"). */
fun <T> les(avdeling: String?, fil: String): T = Json.les(DATA.resolve(finnAvdeling(avdeling)["id"] as String).resolve(fil))

private fun matcher(k: Map<String, Any?>, s: String) = k["id"] == s || (k["navn"] as String).lowercase().contains(s)

// Godtar id (k3) eller navn (Stine, Snøfjell). Flere treff gir en feil modellen kan rette.
fun finnKonsulent(søk: String?, avdeling: String?): Map<String, Any?> {
    val alle: List<Map<String, Any?>> = les(avdeling, "konsulenter.json")
    val s = (søk ?: "").lowercase().trim()
    val treff = alle.filter { matcher(it, s) }
    if (treff.size == 1) return treff[0]
    fun liste(k: List<Map<String, Any?>>) = k.joinToString(", ") { "${it["navn"]} (${it["id"]})" }
    if (treff.isEmpty()) throw IllegalArgumentException("Fant ingen konsulent som matcher «$søk». Konsulentene er: ${liste(alle)}${iAndreAvdelinger(s, avdeling)}")
    throw IllegalArgumentException("«$søk» matcher flere: ${liste(treff)}. Bruk id.")
}

// Står personen i en annen avdeling, sier feilen det, så modellen kan prøve igjen.
private fun iAndreAvdelinger(s: String, avdeling: String?): String {
    val her = finnAvdeling(avdeling)["id"]
    val funn = avdelinger().filter { it["id"] != her }.flatMap { a ->
        Json.les<List<Map<String, Any?>>>(DATA.resolve(a["id"] as String).resolve("konsulenter.json"))
            .filter { matcher(it, s) }
            .map { "${it["navn"]} (${it["id"]}, avdeling ${a["id"]})" }
    }
    return if (funn.isEmpty()) "" else ". I andre avdelinger: ${funn.joinToString(", ")}. Send med avdeling."
}

val lesTimer = Verktoy(
    navn = "les_timer",
    beskrivelse = "Leser timeføringene for desember 2026. Timer til og med 14. desember har status «ført», resten er «prognose». " +
        "Uten konsulent: et sammendrag per konsulent og prosjekt, så du ser hvem som finnes. " +
        "Med konsulent (id eller navn): alle føringene, med dato, prosjekt, timer, aktivitet og eventuell kommentar. " +
        "fra og til (ÅÅÅÅ-MM-DD) avgrenser perioden. Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
    skjema = """
    {
      "type": "object",
      "properties": {
        "konsulent": { "type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)." },
        "fra": { "type": "string", "description": "Første dato, f.eks. 2026-12-01." },
        "til": { "type": "string", "description": "Siste dato, f.eks. 2026-12-14." },
        "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
      }
    }""",
) { inn ->
    val konsulent = inn.tekst("konsulent")
    val fra = inn.tekst("fra") ?: "2026-12-01"
    val til = inn.tekst("til") ?: "2026-12-31"
    val avdeling = inn.tekst("avdeling")
    val timer = les<List<Map<String, Any?>>>(avdeling, "timer.json").filter { (it["dato"] as String) in fra..til }
    if (!konsulent.isNullOrEmpty()) {
        val k = finnKonsulent(konsulent, avdeling)
        val egne = timer.filter { it["konsulent"] == k["id"] }
        return@Verktoy mapOf(
            "konsulent" to k,
            "antall" to egne.size,
            "føringer" to egne.ifEmpty { "Ingen føringer for ${k["navn"]} fra $fra til $til." },
        )
    }
    les<List<Map<String, Any?>>>(avdeling, "konsulenter.json").map { k ->
        val egne = timer.filter { it["konsulent"] == k["id"] }
        val prosjekter = linkedMapOf<String, MutableMap<String, Double>>()
        for (t in egne) {
            val sum = prosjekter.getOrPut(t["prosjekt"] as String) { linkedMapOf("ført" to 0.0, "prognose" to 0.0) }
            sum.merge(t["status"] as String, t["timer"].somTall(), Double::plus)
        }
        mapOf(
            "id" to k["id"],
            "navn" to k["navn"],
            "rolle" to k["rolle"],
            "dager_med_timer" to egne.map { it["dato"] }.toSet().size,
            "prosjekter" to prosjekter,
        )
    }
}

val lesKalender = Verktoy(
    navn = "les_kalender",
    beskrivelse = "Leser kalenderen for desember 2026: helligdager, firmaets fridager og kalenderhendelser (møter, kurs, reiser, vakt). " +
        "Med konsulent (id eller navn) får du bare hendelsene som gjelder den personen, pluss de som gjelder alle. " +
        "Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
    skjema = """
    {
      "type": "object",
      "properties": {
        "konsulent": { "type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)." },
        "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
      }
    }""",
) { inn ->
    val avdeling = inn.tekst("avdeling")
    val kalender: Map<String, Any?> = les(avdeling, "kalender.json")
    val konsulent = inn.tekst("konsulent")
    if (konsulent.isNullOrEmpty()) return@Verktoy kalender
    val k = finnKonsulent(konsulent, avdeling)
    @Suppress("UNCHECKED_CAST")
    val hendelser = kalender["hendelser"] as List<Map<String, Any?>>
    kalender + ("hendelser" to hendelser.filter {
        val gjelder = it["konsulenter"] as List<*>
        k["id"] in gjelder || "alle" in gjelder
    })
}

val lesKontrakt = Verktoy(
    navn = "les_kontrakt",
    beskrivelse = "Leser kontrakten bak et prosjekt: kunde, periode, timepris, ramme, vilkår (hva som er fakturerbart) og endringer. " +
        "Uten prosjekt: alle kontraktene. Endringer (tillegg) står i en egen liste. Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
    skjema = """
    {
      "type": "object",
      "properties": {
        "prosjekt": { "type": "string", "description": "Prosjektkoden fra timeføringen, f.eks. P-NORD-PAKK." },
        "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
      }
    }""",
    // TODO: Les kontrakter.json i avdelingens mappe med les(inn.tekst("avdeling"), "kontrakter.json").
    // Uten prosjekt: returner alle. Med prosjekt: finn kontrakten med samme
    // prosjektkode, og kast en IllegalArgumentException med gyldige koder hvis den ikke finnes.
    kjør = null,
)

val lesAvtaler = Verktoy(
    navn = "les_avtaler",
    beskrivelse = "Søker i e-poster om avtaler: godkjent overtid, vakt, forlengelser, rammer. " +
        "Det som er avtalt skriftlig her, kan gjøre noe som ser ut som et avvik til noe som er lov. " +
        "Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
    skjema = """
    {
      "type": "object",
      "properties": {
        "sok": { "type": "string", "description": "Ord å søke etter i emne og tekst, f.eks. «overtid» eller «julevakt»." },
        "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
      }
    }""",
    // TODO: Les avtaler.json i avdelingens mappe med les(inn.tekst("avdeling"), "avtaler.json") og
    // returner e-postene der sok finnes i emne, tekst, fra eller til (uten sok: alle).
    kjør = null,
)
