"""Verktøyene nissene i regnskapet har. Et verktøy er en definisjon (det
modellen ser) og en kjør-funksjon (det som faktisk skjer).
"kjør": None betyr stub, og da sendes verktøyet ikke til modellen.
"""

import json
import re
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"


def _les_json(*deler):
    return json.loads(DATA.joinpath(*deler).read_text(encoding="utf-8"))


def finn_avdeling(søk=None):
    """Hver avdeling har sin egen mappe i data/ med de samme filene. Uten avdeling
    brukes standardavdelingen, Snøhaug. Godtar id (bjellevik) eller navn (Bjellevik)."""
    alle = _les_json("avdelinger.json")
    s = re.sub(r"^avdeling\s+", "", str(søk or "").lower().strip())
    if not s:
        return next(a for a in alle if a["standard"])
    for a in alle:
        if a["id"] == s or a["navn"].lower() == s:
            return a
    liste = ", ".join(f"{a['id']} ({a['navn']}{', standard' if a['standard'] else ''})" for a in alle)
    raise ValueError(f"Ukjent avdeling «{søk}». Avdelingene er: {liste}")


def les(avdeling, fil):
    """Leser en fil fra avdelingens mappe, f.eks. les("bjellevik", "kontrakter.json")."""
    return _les_json(finn_avdeling(avdeling)["id"], fil)


def _finn_konsulent(søk, avdeling=None):
    """Godtar id (k3) eller navn (Stine, Snøfjell). Flere treff gir en feil modellen kan rette."""
    alle = les(avdeling, "konsulenter.json")
    s = str(søk or "").lower().strip()
    treff = [k for k in alle if k["id"] == s or s in k["navn"].lower()]
    if len(treff) == 1:
        return treff[0]
    if not treff:
        liste = ", ".join(f"{k['navn']} ({k['id']})" for k in alle)
        raise ValueError(f"Fant ingen konsulent som matcher «{søk}». Konsulentene er: {liste}{_i_andre_avdelinger(s, avdeling)}")
    flere = ", ".join(f"{k['navn']} ({k['id']})" for k in treff)
    raise ValueError(f"«{søk}» matcher flere: {flere}. Bruk id.")


def _i_andre_avdelinger(s, avdeling):
    """Står personen i en annen avdeling, sier feilen det, så modellen kan prøve igjen."""
    her = finn_avdeling(avdeling)["id"]
    funn = [
        f"{k['navn']} ({k['id']}, avdeling {a['id']})"
        for a in _les_json("avdelinger.json")
        if a["id"] != her
        for k in _les_json(a["id"], "konsulenter.json")
        if k["id"] == s or s in k["navn"].lower()
    ]
    return f". I andre avdelinger: {', '.join(funn)}. Send med avdeling." if funn else ""


def _les_timer(konsulent=None, fra="2026-12-01", til="2026-12-31", avdeling=None):
    timer = [t for t in les(avdeling, "timer.json") if fra <= t["dato"] <= til]
    if konsulent:
        k = _finn_konsulent(konsulent, avdeling)
        egne = [t for t in timer if t["konsulent"] == k["id"]]
        return {
            "konsulent": k,
            "antall": len(egne),
            "føringer": egne or f"Ingen føringer for {k['navn']} fra {fra} til {til}.",
        }
    sammendrag = []
    for k in les(avdeling, "konsulenter.json"):
        egne = [t for t in timer if t["konsulent"] == k["id"]]
        prosjekter = {}
        for t in egne:
            prosjekter.setdefault(t["prosjekt"], {"ført": 0, "prognose": 0})[t["status"]] += t["timer"]
        # 75.0 skrives som 75, som i Node.
        prosjekter = {p: {s: int(v) if float(v).is_integer() else v for s, v in sum_.items()} for p, sum_ in prosjekter.items()}
        sammendrag.append(
            {
                "id": k["id"],
                "navn": k["navn"],
                "rolle": k["rolle"],
                "dager_med_timer": len({t["dato"] for t in egne}),
                "prosjekter": prosjekter,
            }
        )
    return sammendrag


les_timer = {
    "definisjon": {
        "name": "les_timer",
        "description": (
            "Leser timeføringene for desember 2026. Timer til og med 14. desember har status «ført», resten er «prognose». "
            "Uten konsulent: et sammendrag per konsulent og prosjekt, så du ser hvem som finnes. "
            "Med konsulent (id eller navn): alle føringene, med dato, prosjekt, timer, aktivitet og eventuell kommentar. "
            "fra og til (ÅÅÅÅ-MM-DD) avgrenser perioden. Gjelder én avdeling om gangen, uten avdeling Snøhaug."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "konsulent": {"type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)."},
                "fra": {"type": "string", "description": "Første dato, f.eks. 2026-12-01."},
                "til": {"type": "string", "description": "Siste dato, f.eks. 2026-12-14."},
                "avdeling": {"type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen."},
            },
        },
    },
    "kjør": _les_timer,
}


def _les_kalender(konsulent=None, avdeling=None):
    kalender = les(avdeling, "kalender.json")
    if not konsulent:
        return kalender
    k = _finn_konsulent(konsulent, avdeling)
    return {
        **kalender,
        "hendelser": [h for h in kalender["hendelser"] if k["id"] in h["konsulenter"] or "alle" in h["konsulenter"]],
    }


les_kalender = {
    "definisjon": {
        "name": "les_kalender",
        "description": (
            "Leser kalenderen for desember 2026: helligdager, firmaets fridager og kalenderhendelser (møter, kurs, reiser, vakt). "
            "Med konsulent (id eller navn) får du bare hendelsene som gjelder den personen, pluss de som gjelder alle. "
            "Gjelder én avdeling om gangen, uten avdeling Snøhaug."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "konsulent": {"type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)."},
                "avdeling": {"type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen."},
            },
        },
    },
    "kjør": _les_kalender,
}

les_kontrakt = {
    "definisjon": {
        "name": "les_kontrakt",
        "description": (
            "Leser kontrakten bak et prosjekt: kunde, periode, timepris, ramme, vilkår (hva som er fakturerbart) og endringer. "
            "Uten prosjekt: alle kontraktene. Endringer (tillegg) står i en egen liste. Gjelder én avdeling om gangen, uten avdeling Snøhaug."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "prosjekt": {"type": "string", "description": "Prosjektkoden fra timeføringen, f.eks. P-NORD-PAKK."},
                "avdeling": {"type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen."},
            },
        },
    },
    # TODO: Les kontrakter.json i avdelingens mappe med les(avdeling, "kontrakter.json").
    # Uten prosjekt: returner alle. Med prosjekt: finn kontrakten med samme
    # prosjektkode, og kast en feil (raise ValueError) med gyldige koder hvis den ikke finnes.
    "kjør": None,
}

les_avtaler = {
    "definisjon": {
        "name": "les_avtaler",
        "description": (
            "Søker i e-poster om avtaler: godkjent overtid, vakt, forlengelser, rammer. "
            "Det som er avtalt skriftlig her, kan gjøre noe som ser ut som et avvik til noe som er lov. "
            "Gjelder én avdeling om gangen, uten avdeling Snøhaug."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "sok": {"type": "string", "description": "Ord å søke etter i emne og tekst, f.eks. «overtid» eller «julevakt»."},
                "avdeling": {"type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen."},
            },
        },
    },
    # TODO: Les avtaler.json i avdelingens mappe med les(avdeling, "avtaler.json") og
    # returner e-postene der sok finnes i emne, tekst, fra eller til (uten sok: alle).
    "kjør": None,
}
