// Verktøyene nissene i regnskapet har. Et verktøy er en definisjon (det
// modellen ser) og en kjør-funksjon (det som faktisk skjer).
// kjør: null betyr stub, og da sendes verktøyet ikke til modellen.
import fs from 'node:fs';
import path from 'node:path';

const DATA = path.join(import.meta.dirname, '..', '..', 'data');
const les = (fil) => JSON.parse(fs.readFileSync(path.join(DATA, fil), 'utf8'));

// Godtar id (k3) eller navn (Stine, Snøfjell). Flere treff gir en feil modellen kan rette.
function finnKonsulent(sok) {
  const alle = les('konsulenter.json');
  const s = String(sok ?? '').toLowerCase().trim();
  const treff = alle.filter((k) => k.id === s || k.navn.toLowerCase().includes(s));
  if (treff.length === 1) return treff[0];
  const liste = alle.map((k) => `${k.navn} (${k.id})`).join(', ');
  if (!treff.length) throw new Error(`Fant ingen konsulent som matcher «${sok}». Konsulentene er: ${liste}`);
  throw new Error(`«${sok}» matcher flere: ${treff.map((k) => `${k.navn} (${k.id})`).join(', ')}. Bruk id.`);
}

export const lesTimer = {
  definisjon: {
    name: 'les_timer',
    description:
      'Leser timeføringene for desember 2026. Timer til og med 14. desember har status «ført», resten er «prognose». ' +
      'Uten konsulent: et sammendrag per konsulent og prosjekt, så du ser hvem som finnes. ' +
      'Med konsulent (id eller navn): alle føringene, med dato, prosjekt, timer, aktivitet og eventuell kommentar. ' +
      'fra og til (ÅÅÅÅ-MM-DD) avgrenser perioden.',
    input_schema: {
      type: 'object',
      properties: {
        konsulent: { type: 'string', description: 'Id (k3) eller navn (Stine Snøfjell).' },
        fra: { type: 'string', description: 'Første dato, f.eks. 2026-12-01.' },
        til: { type: 'string', description: 'Siste dato, f.eks. 2026-12-14.' },
      },
    },
  },
  kjør: async ({ konsulent, fra = '2026-12-01', til = '2026-12-31' } = {}) => {
    const timer = les('timer.json').filter((t) => t.dato >= fra && t.dato <= til);
    if (konsulent) {
      const k = finnKonsulent(konsulent);
      const egne = timer.filter((t) => t.konsulent === k.id);
      return { konsulent: k, antall: egne.length, føringer: egne.length ? egne : `Ingen føringer for ${k.navn} fra ${fra} til ${til}.` };
    }
    return les('konsulenter.json').map((k) => {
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
      'Med konsulent (id eller navn) får du bare hendelsene som gjelder den personen, pluss de som gjelder alle.',
    input_schema: {
      type: 'object',
      properties: { konsulent: { type: 'string', description: 'Id (k3) eller navn (Stine Snøfjell).' } },
    },
  },
  kjør: async ({ konsulent } = {}) => {
    const kalender = les('kalender.json');
    if (!konsulent) return kalender;
    const k = finnKonsulent(konsulent);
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
      'Uten prosjekt: alle kontraktene. Endringer (tillegg) står i en egen liste.',
    input_schema: {
      type: 'object',
      properties: { prosjekt: { type: 'string', description: 'Prosjektkoden fra timeføringen, f.eks. P-NORD-PAKK.' } },
    },
  },
  // TODO: Les data/kontrakter.json. Uten prosjekt: returner alle. Med prosjekt:
  // finn kontrakten med samme prosjektkode, og kast en Error med gyldige koder
  // hvis den ikke finnes.
  kjør: null,
};

export const lesAvtaler = {
  definisjon: {
    name: 'les_avtaler',
    description:
      'Søker i e-poster om avtaler: godkjent overtid, vakt, forlengelser, rammer. ' +
      'Det som er avtalt skriftlig her, kan gjøre noe som ser ut som et avvik til noe som er lov.',
    input_schema: {
      type: 'object',
      properties: {
        sok: { type: 'string', description: 'Ord å søke etter i emne og tekst, f.eks. «overtid» eller «julevakt».' },
      },
    },
  },
  // TODO: Les data/avtaler.json og returner e-postene der sok finnes i emne,
  // tekst, fra eller til (uten sok: alle).
  kjør: null,
};
