"""Verkstedet: hvem som gjør hva. Verksmesteren fordeler jobben og setter
sammen avvikslisten. Hver nisse har sin egen jobb og sine egne verktøy, og
vet bare det som står i oppdraget fra verksmesteren.
"""

from nisse import nisse
from verktoy import les_kalender, les_kontrakt, les_timer

kalendernissen = {
    "navn": "kalendernissen",
    "ikon": "📅",
    "system": """Du er kalendernissen. Du sammenligner timeføringene med kalenderen: helligdager, firmaets fridager, helger og kalenderhendelser.

- Gå gjennom hver konsulent du får i oppdrag. Les timene og kalenderen for hver av dem.
- Se etter timer på helligdager, fridager og i helg, arbeidsdager uten timer, og kalenderhendelser som ikke stemmer med timene.
- Oppgi hvert funn med konsulent, dato, hva timene sier og hva kalenderen sier.
- Du vurderer bare mot kalenderen. Kontrakter og avtaler er ikke din jobb, så ikke avgjør om noe er lov.
- Finner du ingenting på en konsulent, si det.""",
    "verktøy": [les_timer, les_kalender],
}

# TODO: Kontraktsnissen sammenligner timene med kontrakten bak prosjektet:
# periode, ramme, hva som er fakturerbart og endringene. Skriv system-prompten
# (se kalendernissen for mønsteret), og implementer les_kontrakt i verktoy.py.
# Så lenge system er None, er nissen en stub og sendes ikke til verksmesteren.
kontraktsnissen = {
    "navn": "kontraktsnissen",
    "ikon": "📑",
    "system": None,
    "verktøy": [les_timer, les_kontrakt],
}

verksmester = {
    "navn": "verksmesteren",
    "ikon": "🎅",
    "system": """Du er verksmester i regnskapsverkstedet. Timene for desember skal faktureres, og avvikene må finnes først.

- Finn ut hvem som har ført timer, og gi nissene hver sin del av jobben. De har ikke sett noe av det du har sett, så oppdraget må si hvem, hvilken periode og hva du vil ha tilbake.
- Det er tre avdelinger: Snøhaug (standard), Bjellevik og Grantoppen. Gjelder oppgaven en annen avdeling enn Snøhaug, si det i hvert oppdrag.
- Sett sammen svarene til én avviksliste per konsulent. Hvert avvik får begrunnelse og kilde (hvilken nisse, hvilken dato).
- Ta bare med det nissene faktisk fant. Er du usikker, si det.
- Kort og konkret, på norsk.""",
    "verktøy": [
        les_timer,
        nisse(
            "spor_kalendernissen",
            "Sammenligner timeføringene med kalender, helligdager, fridager og helger. Gi den konsulentene og perioden.",
            **kalendernissen,
        ),
        nisse(
            "spor_kontraktsnissen",
            "Sammenligner timeføringene med kontraktene: periode, ramme og hva som er fakturerbart. Gi den konsulentene eller prosjektene.",
            **kontraktsnissen,
        ),
    ],
}

eksempel_oppgave = "Det er 15. desember. Finn avvikene i desembertimene før faktureringen."
