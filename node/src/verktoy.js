// Verktøyene nissene i regnskapet har. Et verktøy er en definisjon (det
// modellen ser) og en kjør-funksjon (det som faktisk skjer).
// kjør: null betyr stub, og da sendes verktøyet ikke til modellen.
import fs from 'node:fs';
import path from 'node:path';

const DATA = path.join(import.meta.dirname, '..', '..', 'data');
const lesJson = (...deler) => JSON.parse(fs.readFileSync(path.join(DATA, ...deler), 'utf8'));

// Hver avdeling har sin egen mappe i data/ med de samme filene. Uten avdeling
// brukes standardavdelingen, Snøhaug. Godtar id (bjellevik) eller navn (Bjellevik).
export function finnAvdeling(sok) {
  const alle = lesJson('avdelinger.json');
  const s = String(sok ?? '').toLowerCase().trim().replace(/^avdeling\s+/, '');
  if (!s) return alle.find((a) => a.standard);
  const treff = alle.find((a) => a.id === s || a.navn.toLowerCase() === s);
  if (treff) return treff;
  const liste = alle.map((a) => `${a.id} (${a.navn}${a.standard ? ', standard' : ''})`).join(', ');
  throw new Error(`Ukjent avdeling «${sok}». Avdelingene er: ${liste}`);
}

// Leser en fil fra avdelingens mappe, f.eks. les('bjellevik', 'kontrakter.json').
export const les = (avdeling, fil) => lesJson(finnAvdeling(avdeling).id, fil);

// Godtar id (k3) eller navn (Stine, Snøfjell). Flere treff gir en feil modellen kan rette.
function finnKonsulent(sok, avdeling) {
  const alle = les(avdeling, 'konsulenter.json');
  const s = String(sok ?? '').toLowerCase().trim();
  const treff = alle.filter((k) => k.id === s || k.navn.toLowerCase().includes(s));
  if (treff.length === 1) return treff[0];
  const liste = alle.map((k) => `${k.navn} (${k.id})`).join(', ');
  if (!treff.length) throw new Error(`Fant ingen konsulent som matcher «${sok}». Konsulentene er: ${liste}${iAndreAvdelinger(s, avdeling)}`);
  throw new Error(`«${sok}» matcher flere: ${treff.map((k) => `${k.navn} (${k.id})`).join(', ')}. Bruk id.`);
}

// Står personen i en annen avdeling, sier feilen det, så modellen kan prøve igjen.
function iAndreAvdelinger(s, avdeling) {
  const her = finnAvdeling(avdeling).id;
  const funn = lesJson('avdelinger.json')
    .filter((a) => a.id !== her)
    .flatMap((a) =>
      lesJson(a.id, 'konsulenter.json')
        .filter((k) => k.id === s || k.navn.toLowerCase().includes(s))
        .map((k) => `${k.navn} (${k.id}, avdeling ${a.id})`),
    );
  return funn.length ? `. I andre avdelinger: ${funn.join(', ')}. Send med avdeling.` : '';
}

export const lesTimer = {
  definisjon: {
    name: 'les_timer',
    description:
      'Leser timeføringene for desember 2026. Timer til og med 14. desember har status «ført», resten er «prognose». ' +
      'Uten konsulent: et sammendrag per konsulent og prosjekt, så du ser hvem som finnes. ' +
      'Med konsulent (id eller navn): alle føringene, med dato, prosjekt, timer, aktivitet og eventuell kommentar. ' +
      'fra og til (ÅÅÅÅ-MM-DD) avgrenser perioden. Gjelder én avdeling om gangen, uten avdeling Snøhaug.',
    input_schema: {
      type: 'object',
      properties: {
        konsulent: { type: 'string', description: 'Id (k3) eller navn (Stine Snøfjell).' },
        fra: { type: 'string', description: 'Første dato, f.eks. 2026-12-01.' },
        til: { type: 'string', description: 'Siste dato, f.eks. 2026-12-14.' },
        avdeling: { type: 'string', description: 'Avdelingen: snohaug (standard), bjellevik eller grantoppen.' },
      },
    },
  },
  kjør: async ({ konsulent, fra = '2026-12-01', til = '2026-12-31', avdeling } = {}) => {
    const timer = les(avdeling, 'timer.json').filter((t) => t.dato >= fra && t.dato <= til);
    if (konsulent) {
      const k = finnKonsulent(konsulent, avdeling);
      const egne = timer.filter((t) => t.konsulent === k.id);
      return { konsulent: k, antall: egne.length, føringer: egne.length ? egne : `Ingen føringer for ${k.navn} fra ${fra} til ${til}.` };
    }
    return les(avdeling, 'konsulenter.json').map((k) => {
      const egne = timer.filter((t) => t.konsulent === k.id);
      const prosjekter = {};
      for (const t of egne) {
        prosjekter[t.prosjekt] ??= { ført: 0, prognose: 0 };
        prosjekter[t.prosjekt][t.status] += t.timer;
      }
      return { id: k.id, navn: k.navn, rolle: k.rolle, dager_med_timer: new Set(egne.map((t) => t.dato)).size, prosjekter };
    });
  },
};

export const lesKalender = {
  definisjon: {
    name: 'les_kalender',
    description:
      'Leser kalenderen for desember 2026: helligdager, firmaets fridager og kalenderhendelser (møter, kurs, reiser, vakt). ' +
      'Med konsulent (id eller navn) får du bare hendelsene som gjelder den personen, pluss de som gjelder alle. ' +
      'Gjelder én avdeling om gangen, uten avdeling Snøhaug.',
    input_schema: {
      type: 'object',
      properties: {
        konsulent: { type: 'string', description: 'Id (k3) eller navn (Stine Snøfjell).' },
        avdeling: { type: 'string', description: 'Avdelingen: snohaug (standard), bjellevik eller grantoppen.' },
      },
    },
  },
  kjør: async ({ konsulent, avdeling } = {}) => {
    const kalender = les(avdeling, 'kalender.json');
    if (!konsulent) return kalender;
    const k = finnKonsulent(konsulent, avdeling);
    return {
      ...kalender,
      hendelser: kalender.hendelser.filter((h) => h.konsulenter.includes(k.id) || h.konsulenter.includes('alle')),
    };
  },
};

export const lesKontrakt = {
  definisjon: {
    name: 'les_kontrakt',
    description:
      'Leser kontrakten bak et prosjekt: kunde, periode, timepris, ramme, vilkår (hva som er fakturerbart) og endringer. ' +
      'Uten prosjekt: alle kontraktene. Endringer (tillegg) står i en egen liste. Gjelder én avdeling om gangen, uten avdeling Snøhaug.',
    input_schema: {
      type: 'object',
      properties: {
        prosjekt: { type: 'string', description: 'Prosjektkoden fra timeføringen, f.eks. P-NORD-PAKK.' },
        avdeling: { type: 'string', description: 'Avdelingen: snohaug (standard), bjellevik eller grantoppen.' },
      },
    },
  },
  // TODO: Les kontrakter.json i avdelingens mappe med les(avdeling, 'kontrakter.json').
  // Uten prosjekt: returner alle. Med prosjekt: finn kontrakten med samme
  // prosjektkode, og kast en Error med gyldige koder hvis den ikke finnes.
  kjør: null,
};

export const lesAvtaler = {
  definisjon: {
    name: 'les_avtaler',
    description:
      'Søker i e-poster om avtaler: godkjent overtid, vakt, forlengelser, rammer. ' +
      'Det som er avtalt skriftlig her, kan gjøre noe som ser ut som et avvik til noe som er lov. ' +
      'Gjelder én avdeling om gangen, uten avdeling Snøhaug.',
    input_schema: {
      type: 'object',
      properties: {
        sok: { type: 'string', description: 'Ord å søke etter i emne og tekst, f.eks. «overtid» eller «julevakt».' },
        avdeling: { type: 'string', description: 'Avdelingen: snohaug (standard), bjellevik eller grantoppen.' },
      },
    },
  },
  // TODO: Les avtaler.json i avdelingens mappe med les(avdeling, 'avtaler.json') og
  // returner e-postene der sok finnes i emne, tekst, fra eller til (uten sok: alle).
  kjør: null,
};
