package nisseverksted;

import static nisseverksted.Nisse.nisse;
import static nisseverksted.Verktoyene.lesKalender;
import static nisseverksted.Verktoyene.lesKontrakt;
import static nisseverksted.Verktoyene.lesTimer;

import java.util.List;

/**
 * Verkstedet: hvem som gjør hva. Verksmesteren fordeler jobben og setter
 * sammen avvikslisten. Hver nisse har sin egen jobb og sine egne verktøy, og
 * vet bare det som står i oppdraget fra verksmesteren.
 */
final class Verksted {
    private Verksted() {}

    static final Oppsett kalendernissen = new Oppsett(
            "kalendernissen",
            "📅",
            """
            Du er kalendernissen. Du sammenligner timeføringene med kalenderen: helligdager, firmaets fridager, helger og kalenderhendelser.

            - Gå gjennom hver konsulent du får i oppdrag. Les timene og kalenderen for hver av dem.
            - Se etter timer på helligdager, fridager og i helg, arbeidsdager uten timer, og kalenderhendelser som ikke stemmer med timene.
            - Oppgi hvert funn med konsulent, dato, hva timene sier og hva kalenderen sier.
            - Du vurderer bare mot kalenderen. Kontrakter og avtaler er ikke din jobb, så ikke avgjør om noe er lov.
            - Finner du ingenting på en konsulent, si det.""",
            List.of(lesTimer, lesKalender));

    // TODO: Kontraktsnissen sammenligner timene med kontrakten bak prosjektet:
    // periode, ramme, hva som er fakturerbart og endringene. Skriv system-prompten
    // (se kalendernissen for mønsteret), og implementer les_kontrakt i Verktoyene.java.
    // Så lenge system er null, er nissen en stub og sendes ikke til verksmesteren.
    static final Oppsett kontraktsnissen = new Oppsett(
            "kontraktsnissen",
            "📑",
            null,
            List.of(lesTimer, lesKontrakt));

    static final Oppsett verksmester = new Oppsett(
            "verksmesteren",
            "🎅",
            """
            Du er verksmester i regnskapsverkstedet. Timene for desember skal faktureres, og avvikene må finnes først.

            - Finn ut hvem som har ført timer, og gi nissene hver sin del av jobben. De har ikke sett noe av det du har sett, så oppdraget må si hvem, hvilken periode og hva du vil ha tilbake.
            - Det er tre avdelinger: Snøhaug (standard), Bjellevik og Grantoppen. Gjelder oppgaven en annen avdeling enn Snøhaug, si det i hvert oppdrag.
            - Sett sammen svarene til én avviksliste per konsulent. Hvert avvik får begrunnelse og kilde (hvilken nisse, hvilken dato).
            - Ta bare med det nissene faktisk fant. Er du usikker, si det.
            - Kort og konkret, på norsk.""",
            List.of(
                    lesTimer,
                    nisse(
                            "spor_kalendernissen",
                            "Sammenligner timeføringene med kalender, helligdager, fridager og helger. Gi den konsulentene og perioden.",
                            kalendernissen),
                    nisse(
                            "spor_kontraktsnissen",
                            "Sammenligner timeføringene med kontraktene: periode, ramme og hva som er fakturerbart. Gi den konsulentene eller prosjektene.",
                            kontraktsnissen)));

    static final String eksempelOppgave = "Det er 15. desember. Finn avvikene i desembertimene før faktureringen.";
}
