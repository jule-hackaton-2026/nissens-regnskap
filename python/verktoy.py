"""Verktøyene nissene i regnskapet har. Et verktøy er en definisjon (det
modellen ser) og en kjør-funksjon (det som faktisk skjer).
"kjør": None betyr stub, og da sendes verktøyet ikke til modellen.
"""

import json
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"


def _les(fil):
    return json.loads((DATA / fil).read_text(encoding="utf-8"))


def _finn_konsulent(søk):
    """Godtar id (k3) eller navn (Stine, Snøfjell). Flere treff gir en feil modellen kan rette."""
    alle = _les("konsulenter.json")
    s = str(søk or "").lower().strip()
    treff = [k for k in alle if k["id"] == s or s in k["navn"].lower()]
    if len(treff) == 1:
        return treff[0]
    if not treff:
        liste = ", ".join(f"{k['navn']} ({k['id']})" for k in alle)
        raise ValueError(f"Fant ingen konsulent som matcher «{søk}». Konsulentene er: {liste}")
    flere = ", ".join(f"{k['navn']} ({k['id']})" for k in treff)
    raise ValueError(f"«{søk}» matcher flere: {flere}. Bruk id.")


def _les_timer(konsulent=None, fra="2026-12-01", til="2026-12-31"):
    timer = [t for t in _les("timer.json") if fra <= t["dato"] <= til]
    if konsulent:
        k = _finn_konsulent(konsulent)
        egne = [t for t in timer if t["konsulent"] == k["id"]]
        return {
            "konsulent": k,
            "antall": len(egne),
            "føringer": egne or f"Ingen føringer for {k['navn']} fra {fra} til {til}.",
        }
    sammendrag = []
    for k in _les("konsulenter.json"):
        egne = [t for t in timer if t["konsulent"] == k["id"]]
        prosjekter = {}
        for t in egne:
            prosjekter.setdefault(t["prosjekt"], {"ført": 0, "prognose": 0})[t["status"]] += t["timer"]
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
            "fra og til (ÅÅÅÅ-MM-DD) avgrenser perioden."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "konsulent": {"type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)."},
                "fra": {"type": "string", "description": "Første dato, f.eks. 2026-12-01."},
                "til": {"type": "string", "description": "Siste dato, f.eks. 2026-12-14."},
            },
        },
    },
    "kjør": _les_timer,
}


def _les_kalender(konsulent=None):
    kalender = _les("kalender.json")
    if not konsulent:
        return kalender
    k = _finn_konsulent(konsulent)
    return {
        **kalender,
        "hendelser": [h for h in kalender["hendelser"] if k["id"] in h["konsulenter"] or "alle" in h["konsulenter"]],
    }


les_kalender = {
    "definisjon": {
        "name": "les_kalender",
        "description": (
            "Leser kalenderen for desember 2026: helligdager, firmaets fridager og kalenderhendelser (møter, kurs, reiser, vakt). "
            "Med konsulent (id eller navn) får du bare hendelsene som gjelder den personen, pluss de som gjelder alle."
        ),
        "input_schema": {
            "type": "object",
            "properties": {"konsulent": {"type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)."}},
        },
    },
    "kjør": _les_kalender,
}

les_kontrakt = {
    "definisjon": {
        "name": "les_kontrakt",
        "description": (
            "Leser kontrakten bak et prosjekt: kunde, periode, timepris, ramme, vilkår (hva som er fakturerbart) og endringer. "
            "Uten prosjekt: alle kontraktene. Endringer (tillegg) står i en egen liste."
        ),
        "input_schema": {
            "type": "object",
            "properties": {"prosjekt": {"type": "string", "description": "Prosjektkoden fra timeføringen, f.eks. P-NORD-PAKK."}},
        },
    },
    # TODO: Les data/kontrakter.json. Uten prosjekt: returner alle. Med prosjekt:
    # finn kontrakten med samme prosjektkode, og kast en feil (raise ValueError)
    # med gyldige koder hvis den ikke finnes.
    "kjør": None,
}

les_avtaler = {
    "definisjon": {
        "name": "les_avtaler",
        "description": (
            "Søker i e-poster om avtaler: godkjent overtid, vakt, forlengelser, rammer. "
            "Det som er avtalt skriftlig her, kan gjøre noe som ser ut som et avvik til noe som er lov."
        ),
        "input_schema": {
            "type": "object",
            "properties": {
                "sok": {"type": "string", "description": "Ord å søke etter i emne og tekst, f.eks. «overtid» eller «julevakt»."},
            },
        },
    },
    # TODO: Les data/avtaler.json og returner e-postene der sok finnes i emne,
    # tekst, fra eller til (uten sok: alle).
    "kjør": None,
}
