package nisseverksted;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Verktøyene nissene i regnskapet har. Et verktøy er en definisjon (det
 * modellen ser) og en kjør-funksjon (det som faktisk skjer).
 * kjør = null betyr stub, og da sendes verktøyet ikke til modellen.
 */
final class Verktoyene {
    private Verktoyene() {}

    static final Path DATA = Miljo.ROT.resolve("data");

    // Hver avdeling har sin egen mappe i data/ med de samme filene. Uten avdeling
    // brukes standardavdelingen, Snøhaug. Godtar id (bjellevik) eller navn (Bjellevik).
    static Map<String, Object> finnAvdeling(String søk) {
        List<Map<String, Object>> alle = Json.les(DATA.resolve("avdelinger.json"));
        String s = (søk == null ? "" : søk).toLowerCase(Locale.ROOT).strip().replaceFirst("^avdeling\\s+", "");
        if (s.isEmpty()) return alle.stream().filter(a -> Boolean.TRUE.equals(a.get("standard"))).findFirst().orElseThrow();
        for (Map<String, Object> a : alle) {
            if (a.get("id").equals(s) || ((String) a.get("navn")).toLowerCase(Locale.ROOT).equals(s)) return a;
        }
        String liste = String.join(", ", alle.stream()
                .map(a -> a.get("id") + " (" + a.get("navn") + (Boolean.TRUE.equals(a.get("standard")) ? ", standard" : "") + ")")
                .toList());
        throw new IllegalArgumentException("Ukjent avdeling «" + søk + "». Avdelingene er: " + liste);
    }

    /** Leser en fil fra avdelingens mappe, f.eks. les("bjellevik", "kontrakter.json"). */
    static <T> T les(String avdeling, String fil) {
        return Json.les(DATA.resolve((String) finnAvdeling(avdeling).get("id")).resolve(fil));
    }

    // Godtar id (k3) eller navn (Stine, Snøfjell). Flere treff gir en feil modellen kan rette.
    static Map<String, Object> finnKonsulent(String søk, String avdeling) {
        List<Map<String, Object>> alle = les(avdeling, "konsulenter.json");
        String s = (søk == null ? "" : søk).toLowerCase(Locale.ROOT).strip();
        List<Map<String, Object>> treff = alle.stream().filter(k -> matcher(k, s)).toList();
        if (treff.size() == 1) return treff.get(0);
        if (treff.isEmpty()) {
            throw new IllegalArgumentException("Fant ingen konsulent som matcher «" + søk + "». Konsulentene er: " + navnOgId(alle) + iAndreAvdelinger(s, avdeling));
        }
        throw new IllegalArgumentException("«" + søk + "» matcher flere: " + navnOgId(treff) + ". Bruk id.");
    }

    private static boolean matcher(Map<String, Object> k, String s) {
        return k.get("id").equals(s) || ((String) k.get("navn")).toLowerCase(Locale.ROOT).contains(s);
    }

    // Står personen i en annen avdeling, sier feilen det, så modellen kan prøve igjen.
    private static String iAndreAvdelinger(String s, String avdeling) {
        Object her = finnAvdeling(avdeling).get("id");
        List<Map<String, Object>> avdelinger = Json.les(DATA.resolve("avdelinger.json"));
        List<String> funn = new ArrayList<>();
        for (Map<String, Object> a : avdelinger) {
            if (a.get("id").equals(her)) continue;
            List<Map<String, Object>> konsulenter = Json.les(DATA.resolve((String) a.get("id")).resolve("konsulenter.json"));
            for (Map<String, Object> k : konsulenter) {
                if (matcher(k, s)) funn.add(k.get("navn") + " (" + k.get("id") + ", avdeling " + a.get("id") + ")");
            }
        }
        return funn.isEmpty() ? "" : ". I andre avdelinger: " + String.join(", ", funn) + ". Send med avdeling.";
    }

    private static String navnOgId(List<Map<String, Object>> konsulenter) {
        return String.join(", ", konsulenter.stream().map(k -> k.get("navn") + " (" + k.get("id") + ")").toList());
    }

    static final Verktoy lesTimer = new Verktoy(
            "les_timer",
            "Leser timeføringene for desember 2026. Timer til og med 14. desember har status «ført», resten er «prognose». "
                    + "Uten konsulent: et sammendrag per konsulent og prosjekt, så du ser hvem som finnes. "
                    + "Med konsulent (id eller navn): alle føringene, med dato, prosjekt, timer, aktivitet og eventuell kommentar. "
                    + "fra og til (ÅÅÅÅ-MM-DD) avgrenser perioden. Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
            """
            {
              "type": "object",
              "properties": {
                "konsulent": { "type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)." },
                "fra": { "type": "string", "description": "Første dato, f.eks. 2026-12-01." },
                "til": { "type": "string", "description": "Siste dato, f.eks. 2026-12-14." },
                "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
              }
            }""",
            inn -> {
                String konsulent = inn.tekst("konsulent");
                String fra = inn.tekst("fra", "2026-12-01");
                String til = inn.tekst("til", "2026-12-31");
                String avdeling = inn.tekst("avdeling");
                List<Map<String, Object>> alleTimer = les(avdeling, "timer.json");
                List<Map<String, Object>> timer = alleTimer.stream()
                        .filter(t -> ((String) t.get("dato")).compareTo(fra) >= 0 && ((String) t.get("dato")).compareTo(til) <= 0)
                        .toList();
                if (konsulent != null && !konsulent.isEmpty()) {
                    Map<String, Object> k = finnKonsulent(konsulent, avdeling);
                    List<Map<String, Object>> egne = timer.stream().filter(t -> t.get("konsulent").equals(k.get("id"))).toList();
                    return Json.obj(
                            "konsulent", k,
                            "antall", egne.size(),
                            "føringer", egne.isEmpty() ? "Ingen føringer for " + k.get("navn") + " fra " + fra + " til " + til + "." : egne);
                }
                List<Map<String, Object>> konsulenter = les(avdeling, "konsulenter.json");
                return konsulenter.stream().map(k -> {
                    List<Map<String, Object>> egne = timer.stream().filter(t -> t.get("konsulent").equals(k.get("id"))).toList();
                    Map<String, Map<String, Object>> prosjekter = new LinkedHashMap<>();
                    for (Map<String, Object> t : egne) {
                        prosjekter.computeIfAbsent((String) t.get("prosjekt"), p -> Json.obj("ført", 0.0, "prognose", 0.0))
                                .merge((String) t.get("status"), Json.tall(t.get("timer")), (a, b) -> Json.tall(a) + Json.tall(b));
                    }
                    long dager = new LinkedHashSet<>(egne.stream().map(t -> t.get("dato")).toList()).size();
                    return Json.obj("id", k.get("id"), "navn", k.get("navn"), "rolle", k.get("rolle"), "dager_med_timer", dager, "prosjekter", prosjekter);
                }).toList();
            });

    static final Verktoy lesKalender = new Verktoy(
            "les_kalender",
            "Leser kalenderen for desember 2026: helligdager, firmaets fridager og kalenderhendelser (møter, kurs, reiser, vakt). "
                    + "Med konsulent (id eller navn) får du bare hendelsene som gjelder den personen, pluss de som gjelder alle. "
                    + "Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
            """
            {
              "type": "object",
              "properties": {
                "konsulent": { "type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)." },
                "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
              }
            }""",
            inn -> {
                String avdeling = inn.tekst("avdeling");
                Map<String, Object> kalender = les(avdeling, "kalender.json");
                String konsulent = inn.tekst("konsulent");
                if (konsulent == null || konsulent.isEmpty()) return kalender;
                Map<String, Object> k = finnKonsulent(konsulent, avdeling);
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> hendelser = (List<Map<String, Object>>) kalender.get("hendelser");
                Map<String, Object> svar = new LinkedHashMap<>(kalender);
                svar.put("hendelser", hendelser.stream()
                        .filter(h -> ((List<?>) h.get("konsulenter")).contains(k.get("id")) || ((List<?>) h.get("konsulenter")).contains("alle"))
                        .toList());
                return svar;
            });

    static final Verktoy lesKontrakt = new Verktoy(
            "les_kontrakt",
            "Leser kontrakten bak et prosjekt: kunde, periode, timepris, ramme, vilkår (hva som er fakturerbart) og endringer. "
                    + "Uten prosjekt: alle kontraktene. Endringer (tillegg) står i en egen liste. Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
            """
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
            null);

    static final Verktoy lesAvtaler = new Verktoy(
            "les_avtaler",
            "Søker i e-poster om avtaler: godkjent overtid, vakt, forlengelser, rammer. "
                    + "Det som er avtalt skriftlig her, kan gjøre noe som ser ut som et avvik til noe som er lov. "
                    + "Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
            """
            {
              "type": "object",
              "properties": {
                "sok": { "type": "string", "description": "Ord å søke etter i emne og tekst, f.eks. «overtid» eller «julevakt»." },
                "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
              }
            }""",
            // TODO: Les avtaler.json i avdelingens mappe med les(inn.tekst("avdeling"), "avtaler.json") og
            // returner e-postene der sok finnes i emne, tekst, fra eller til (uten sok: alle).
            null);
}
