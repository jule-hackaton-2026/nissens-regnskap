# 🧾 Nissens regnskap

![Megakart over oppgaven](kart.jpg)

Det er 15. desember, og timene for desember må leveres i dag på grunn av juleferien. Til og med 14. desember er ført, resten av måneden er prognose. Bygg verkstedet som finner avvikene før fakturaene går ut, og som skriver purringen til den det gjelder, ikke til sjefen.

Hele oppgaveteksten, med de tre nivåene, står på infosiden.

## Kom i gang

```bash
cp .env.example .env        # lim inn API-nøkkelen fra Nisserådet
```

```bash
cd node
npm install
npm run sjekk
npm start
npm start -- "Sjekk bare Kari Granli"
```

```bash
cd python
pip install -r requirements.txt     # eller bruk uv run
python -m sjekk
python main.py
python main.py "Sjekk bare Kari Granli"
```

Node 20.12 eller nyere, eller Python 3.10 eller nyere. Node og Python har samme navn på alt og leser de samme dataene, så et team kan ha nisser i hvert sitt språk.

## Hva ligger her

```
data/konsulenter.json   åtte konsulenter (alle oppdiktet)
data/timer.json         timeføringer for desember, «ført» til og med 14., «prognose» etter
data/kalender.json      helligdager, firmaets fridager og kalenderhendelser
data/kontrakter.json    tre kontrakter med vilkår og endringer
data/avtaler.json       e-poster om det som er avtalt
data/svar.json          svarene konsulentene sender når de får purringen
node/src/verksted.js    verksmesteren og nissene
node/src/verktoy.js     verktøyene på dataene
node/src/agent.js       agentløkken, nisse.js og sjekk.js som i verkstedet
python/                 det samme i Python
```

## Hva er ferdig

| | Ferdig | Stub |
|---|---|---|
| Nisser | 🎅 verksmesteren, 📅 kalendernissen | 📑 kontraktsnissen |
| Verktøy | `les_timer`, `les_kalender` | `les_kontrakt`, `les_avtaler` |

Kjør det som det er, og verksmesteren bruker kalendernissen alene. Det er under nivå 1: dere trenger minst to nisser med hver sin jobb. Første steg er kontraktsnissen. Gi den en system-prompt og implementer `les_kontrakt`, så blir den med til verksmesteren av seg selv.

Skrivenissen og kontrollnissen finnes ikke ennå. Dem bygger dere. `les_avtaler` er tenkt for den som skal sjekke om noe er lov.

## Lag en nisse

```js
const skrivenissen = {
  navn: 'skrivenissen',
  ikon: '✍️',
  system: 'Du er skrivenissen. Du skriver én høflig purring ...',
  verktøy: [lesTimer],
};

// Legg den i verksmesterens verktøy:
nisse('spor_skrivenissen', 'Skriver purring til én konsulent. Gi den avvikene som gjelder personen.', skrivenissen),
```

```python
nisse("spor_skrivenissen", "Skriver purring til én konsulent. Gi den avvikene som gjelder personen.", **skrivenissen)
```

Nissen ser bare oppdraget. Skal den skrive om tre avvik, må de tre avvikene stå i oppdraget.

## Tips

- Gi nissene ulike verktøy. Har alle de samme, har dere én agent med fire luer.
- Les hele svaret fra hver nisse i loggen før dere skylder på verksmesteren. Ofte var oppdraget for tynt.
- En kontrollnisse som alltid godkjenner, er pynt. Test den på en purring dere vet er feil.
- Hver agent stopper etter `MAX_ITERASJONER` runder (standard 10). `.env` committes aldri.
