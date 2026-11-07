// Verktøyene nissene i regnskapet har. Et verktøy er en definisjon (det
// modellen ser) og en kjør-funksjon (det som faktisk skjer).
// Kjor == nil betyr stub, og da sendes verktøyet ikke til modellen.
package main

import (
	"context"
	"fmt"
	"path/filepath"
	"regexp"
	"strings"

	"nisseverksted/agent"
)

var data = filepath.Join(agent.Rot, "data")

var avdelingPrefiks = regexp.MustCompile(`^avdeling\s+`)

// Hver avdeling har sin egen mappe i data/ med de samme filene. Uten avdeling
// brukes standardavdelingen, Snøhaug. Godtar id (bjellevik) eller navn (Bjellevik).
func finnAvdeling(sok string) (*agent.Obj, error) {
	alle, err := agent.LesListe(filepath.Join(data, "avdelinger.json"))
	if err != nil {
		return nil, err
	}
	s := avdelingPrefiks.ReplaceAllString(strings.TrimSpace(strings.ToLower(sok)), "")
	if s == "" {
		for _, a := range alle {
			if a.Hent("standard") == true {
				return a, nil
			}
		}
	}
	for _, a := range alle {
		if a.Tekst("id") == s || strings.ToLower(a.Tekst("navn")) == s {
			return a, nil
		}
	}
	var liste []string
	for _, a := range alle {
		std := ""
		if a.Hent("standard") == true {
			std = ", standard"
		}
		liste = append(liste, fmt.Sprintf("%s (%s%s)", a.Tekst("id"), a.Tekst("navn"), std))
	}
	return nil, fmt.Errorf("Ukjent avdeling «%s». Avdelingene er: %s", sok, strings.Join(liste, ", "))
}

// les leser en fil fra avdelingens mappe, f.eks. les("bjellevik", "kontrakter.json").
func les(avdeling, fil string) (any, error) {
	a, err := finnAvdeling(avdeling)
	if err != nil {
		return nil, err
	}
	return agent.Les(filepath.Join(data, a.Tekst("id"), fil))
}

func lesListe(avdeling, fil string) ([]*agent.Obj, error) {
	v, err := les(avdeling, fil)
	if err != nil {
		return nil, err
	}
	return agent.SomObjListe(v), nil
}

func matcher(k *agent.Obj, s string) bool {
	return k.Tekst("id") == s || strings.Contains(strings.ToLower(k.Tekst("navn")), s)
}

// Godtar id (k3) eller navn (Stine, Snøfjell). Flere treff gir en feil modellen kan rette.
func finnKonsulent(sok, avdeling string) (*agent.Obj, error) {
	alle, err := lesListe(avdeling, "konsulenter.json")
	if err != nil {
		return nil, err
	}
	s := strings.TrimSpace(strings.ToLower(sok))
	var treff []*agent.Obj
	for _, k := range alle {
		if matcher(k, s) {
			treff = append(treff, k)
		}
	}
	if len(treff) == 1 {
		return treff[0], nil
	}
	if len(treff) == 0 {
		andre, err := iAndreAvdelinger(s, avdeling)
		if err != nil {
			return nil, err
		}
		return nil, fmt.Errorf("Fant ingen konsulent som matcher «%s». Konsulentene er: %s%s", sok, navnOgId(alle), andre)
	}
	return nil, fmt.Errorf("«%s» matcher flere: %s. Bruk id.", sok, navnOgId(treff))
}

func navnOgId(konsulenter []*agent.Obj) string {
	var deler []string
	for _, k := range konsulenter {
		deler = append(deler, fmt.Sprintf("%s (%s)", k.Tekst("navn"), k.Tekst("id")))
	}
	return strings.Join(deler, ", ")
}

// Står personen i en annen avdeling, sier feilen det, så modellen kan prøve igjen.
func iAndreAvdelinger(s, avdeling string) (string, error) {
	her, err := finnAvdeling(avdeling)
	if err != nil {
		return "", err
	}
	alle, err := agent.LesListe(filepath.Join(data, "avdelinger.json"))
	if err != nil {
		return "", err
	}
	var funn []string
	for _, a := range alle {
		if a.Tekst("id") == her.Tekst("id") {
			continue
		}
		konsulenter, err := agent.LesListe(filepath.Join(data, a.Tekst("id"), "konsulenter.json"))
		if err != nil {
			return "", err
		}
		for _, k := range konsulenter {
			if matcher(k, s) {
				funn = append(funn, fmt.Sprintf("%s (%s, avdeling %s)", k.Tekst("navn"), k.Tekst("id"), a.Tekst("id")))
			}
		}
	}
	if len(funn) == 0 {
		return "", nil
	}
	return ". I andre avdelinger: " + strings.Join(funn, ", ") + ". Send med avdeling.", nil
}

var lesTimer = agent.Verktoy{
	Navn: "les_timer",
	Beskrivelse: "Leser timeføringene for desember 2026. Timer til og med 14. desember har status «ført», resten er «prognose». " +
		"Uten konsulent: et sammendrag per konsulent og prosjekt, så du ser hvem som finnes. " +
		"Med konsulent (id eller navn): alle føringene, med dato, prosjekt, timer, aktivitet og eventuell kommentar. " +
		"fra og til (ÅÅÅÅ-MM-DD) avgrenser perioden. Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
	Skjema: `{
  "type": "object",
  "properties": {
    "konsulent": { "type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)." },
    "fra": { "type": "string", "description": "Første dato, f.eks. 2026-12-01." },
    "til": { "type": "string", "description": "Siste dato, f.eks. 2026-12-14." },
    "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
  }
}`,
	Kjor: func(ctx context.Context, inn agent.Inndata) (any, error) {
		konsulent, avdeling := inn.Tekst("konsulent"), inn.Tekst("avdeling")
		fra, til := "2026-12-01", "2026-12-31"
		if inn.Finnes("fra") {
			fra = inn.Tekst("fra")
		}
		if inn.Finnes("til") {
			til = inn.Tekst("til")
		}
		alleTimer, err := lesListe(avdeling, "timer.json")
		if err != nil {
			return nil, err
		}
		var timer []*agent.Obj
		for _, t := range alleTimer {
			if d := t.Tekst("dato"); d >= fra && d <= til {
				timer = append(timer, t)
			}
		}
		egne := func(id string) []*agent.Obj {
			ut := []*agent.Obj{}
			for _, t := range timer {
				if t.Tekst("konsulent") == id {
					ut = append(ut, t)
				}
			}
			return ut
		}
		if konsulent != "" {
			k, err := finnKonsulent(konsulent, avdeling)
			if err != nil {
				return nil, err
			}
			mine := egne(k.Tekst("id"))
			var føringer any = mine
			if len(mine) == 0 {
				føringer = fmt.Sprintf("Ingen føringer for %s fra %s til %s.", k.Tekst("navn"), fra, til)
			}
			return agent.NyObj("konsulent", k, "antall", len(mine), "føringer", føringer), nil
		}
		konsulenter, err := lesListe(avdeling, "konsulenter.json")
		if err != nil {
			return nil, err
		}
		sammendrag := []*agent.Obj{}
		for _, k := range konsulenter {
			mine := egne(k.Tekst("id"))
			prosjekter := agent.NyObj()
			dager := map[string]bool{}
			for _, t := range mine {
				p, _ := prosjekter.Hent(t.Tekst("prosjekt")).(*agent.Obj)
				if p == nil {
					p = agent.NyObj("ført", 0.0, "prognose", 0.0)
					prosjekter.Sett(t.Tekst("prosjekt"), p)
				}
				p.Sett(t.Tekst("status"), agent.Tall(p.Hent(t.Tekst("status")))+agent.Tall(t.Hent("timer")))
				dager[t.Tekst("dato")] = true
			}
			sammendrag = append(sammendrag, agent.NyObj("id", k.Hent("id"), "navn", k.Hent("navn"), "rolle", k.Hent("rolle"), "dager_med_timer", len(dager), "prosjekter", prosjekter))
		}
		return sammendrag, nil
	},
}

var lesKalender = agent.Verktoy{
	Navn: "les_kalender",
	Beskrivelse: "Leser kalenderen for desember 2026: helligdager, firmaets fridager og kalenderhendelser (møter, kurs, reiser, vakt). " +
		"Med konsulent (id eller navn) får du bare hendelsene som gjelder den personen, pluss de som gjelder alle. " +
		"Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
	Skjema: `{
  "type": "object",
  "properties": {
    "konsulent": { "type": "string", "description": "Id (k3) eller navn (Stine Snøfjell)." },
    "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
  }
}`,
	Kjor: func(ctx context.Context, inn agent.Inndata) (any, error) {
		konsulent, avdeling := inn.Tekst("konsulent"), inn.Tekst("avdeling")
		v, err := les(avdeling, "kalender.json")
		if err != nil {
			return nil, err
		}
		kalender, _ := v.(*agent.Obj)
		if konsulent == "" {
			return kalender, nil
		}
		k, err := finnKonsulent(konsulent, avdeling)
		if err != nil {
			return nil, err
		}
		hendelser := []*agent.Obj{}
		for _, h := range agent.SomObjListe(kalender.Hent("hendelser")) {
			gjelder, _ := h.Hent("konsulenter").([]any)
			for _, g := range gjelder {
				if g == k.Tekst("id") || g == "alle" {
					hendelser = append(hendelser, h)
					break
				}
			}
		}
		svar := kalender.Kopi()
		svar.Sett("hendelser", hendelser)
		return svar, nil
	},
}

var lesKontrakt = agent.Verktoy{
	Navn: "les_kontrakt",
	Beskrivelse: "Leser kontrakten bak et prosjekt: kunde, periode, timepris, ramme, vilkår (hva som er fakturerbart) og endringer. " +
		"Uten prosjekt: alle kontraktene. Endringer (tillegg) står i en egen liste. Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
	Skjema: `{
  "type": "object",
  "properties": {
    "prosjekt": { "type": "string", "description": "Prosjektkoden fra timeføringen, f.eks. P-NORD-PAKK." },
    "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
  }
}`,
	// TODO: Les kontrakter.json i avdelingens mappe med lesListe(inn.Tekst("avdeling"), "kontrakter.json").
	// Uten prosjekt: returner alle. Med prosjekt: finn kontrakten med samme
	// prosjektkode, og returner en error med gyldige koder hvis den ikke finnes.
	Kjor: nil,
}

var lesAvtaler = agent.Verktoy{
	Navn: "les_avtaler",
	Beskrivelse: "Søker i e-poster om avtaler: godkjent overtid, vakt, forlengelser, rammer. " +
		"Det som er avtalt skriftlig her, kan gjøre noe som ser ut som et avvik til noe som er lov. " +
		"Gjelder én avdeling om gangen, uten avdeling Snøhaug.",
	Skjema: `{
  "type": "object",
  "properties": {
    "sok": { "type": "string", "description": "Ord å søke etter i emne og tekst, f.eks. «overtid» eller «julevakt»." },
    "avdeling": { "type": "string", "description": "Avdelingen: snohaug (standard), bjellevik eller grantoppen." }
  }
}`,
	// TODO: Les avtaler.json i avdelingens mappe med lesListe(inn.Tekst("avdeling"), "avtaler.json") og
	// returner e-postene der sok finnes i emne, tekst, fra eller til (uten sok: alle).
	Kjor: nil,
}
