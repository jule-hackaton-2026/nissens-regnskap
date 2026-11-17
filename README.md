# 🧾 Nissens regnskap

![Megakart over oppgaven](kart.jpg)

Det er 15. desember, og timene for desember må leveres i dag på grunn av juleferien. Til og med 14. desember er ført, resten av måneden er prognose. Bygg verkstedet som finner avvikene før fakturaene går ut, og som skriver purringen til den det gjelder, ikke til sjefen.

Hele oppgaveteksten, med de tre nivåene, står på infosiden.

## Kom i gang

```bash
cp .env.example .env        # lim inn API-nøkkelen du har fått av arrangørene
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

```bash
cd java                             # eller cd kotlin, med de samme kommandoene
./gradlew sjekk                     # gradlew.bat på Windows
./gradlew run
./gradlew run --args="Sjekk bare Kari Granli"
```

```bash
cd go
go run ./sjekk
go run .
go run . "Sjekk bare Kari Granli"
```

Node 20.12 eller nyere, Python 3.10 eller nyere, JDK 21 eller nyere for Java og Kotlin (`./gradlew` laster ned Gradle selv), eller Go 1.24 eller nyere. Alle fem har samme navn på alt og leser de samme dataene, så et team kan ha nisser i hvert sitt språk.

## Tre avdelinger

Eksempeloppgaven gjelder Snøhaug. Bjellevik og Grantoppen har egne konsulenter, kontrakter, avtaler og feller, i samme desember. Alle verktøyene tar `avdeling` (`snohaug`, `bjellevik` eller `grantoppen`), og uten den gjelder Snøhaug. Når verkstedet virker på Snøhaug, prøv det på de andre:

```bash
npm start -- "Det er 15. desember. Finn avvikene i desembertimene for avdeling Bjellevik før faktureringen."
```

Finner det ingenting der, har dere trolig skrevet Snøhaug inn i promptene. Bjellevik og Grantoppen har dobbelt så mange konsulenter, så en kjøring koster mer.

## Hendelsesloggen

Agentløkken skriver hver hendelse fra siste kjøring til `logg/verksted.js`, én linje per hendelse:
hvem som starter, tenker (med tokens), bruker et verktøy, gir en nisse et oppdrag og får svar. Bruk den
hvis dere vil lage noe eget, eller la den ligge. Formatet:

```js
verksted({"n":4,"ms":5,"type":"oppdrag","agent":"verksmesteren","til":"lagernissen","verktoy":"spor_lagernissen","tekst":"..."});
```

Typene er `start`, `tenker`, `verktoy`, `oppdrag`, `svar` og `ferdig`. `VERKSTED_LOGG=0` i `.env` slår den av.

## Hva ligger her

```
data/avdelinger.json    de tre avdelingene: Snøhaug (standard), Bjellevik og Grantoppen
data/snohaug/           Snøhaug: åtte konsulenter og tre kontrakter. Eksempeloppgaven bruker denne
data/bjellevik/         Bjellevik: fjorten konsulenter
data/grantoppen/        Grantoppen: seksten konsulenter
                        hver avdelingsmappe har de samme filene:
  konsulenter.json      konsulentene (alle oppdiktet)
  timer.json            timeføringer for desember, «ført» til og med 14., «prognose» etter
  kalender.json         helligdager, firmaets fridager og kalenderhendelser
  kontrakter.json       kontraktene med vilkår og endringer
  avtaler.json          e-poster om det som er avtalt
  svar.json             svarene konsulentene sender når de får purringen
node/src/verksted.js    verksmesteren og nissene
node/src/verktoy.js     verktøyene på dataene
node/src/agent.js       agentløkken, nisse.js og sjekk.js som i verkstedet
python/                 det samme i Python
java/                   det samme i Java, i src/main/java/nisseverksted/ (Verksted, Verktoyene, Agent, Nisse ...)
kotlin/                 det samme i Kotlin, i src/main/kotlin/nisseverksted/
go/                     det samme i Go: verksted.go, verktoyene.go, og agent/ med løkken
logg/verksted.js        hendelsene fra siste kjøring (ikke i git)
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

```java
static final Oppsett skrivenissen = new Oppsett(
        "skrivenissen",
        "✍️",
        "Du er skrivenissen. Du skriver én høflig purring ...",
        List.of(lesTimer));

// Legg den i verksmesterens verktøy:
nisse("spor_skrivenissen", "Skriver purring til én konsulent. Gi den avvikene som gjelder personen.", skrivenissen),
```

```kotlin
val skrivenissen = Oppsett(
    navn = "skrivenissen",
    ikon = "✍️",
    system = "Du er skrivenissen. Du skriver én høflig purring ...",
    verktøy = listOf(lesTimer),
)

// Legg den i verksmesterens verktøy:
nisse("spor_skrivenissen", "Skriver purring til én konsulent. Gi den avvikene som gjelder personen.", skrivenissen),
```

```go
var skrivenissen = agent.Oppsett{
	Navn:    "skrivenissen",
	Ikon:    "✍️",
	System:  "Du er skrivenissen. Du skriver én høflig purring ...",
	Verktoy: []agent.Verktoy{lesTimer},
}

// Legg den i verksmesterens verktøy:
agent.Nisse("spor_skrivenissen", "Skriver purring til én konsulent. Gi den avvikene som gjelder personen.", skrivenissen),
```

Nissen ser bare oppdraget. Skal den skrive om tre avvik, må de tre avvikene stå i oppdraget.

## Tips

- Gi nissene ulike verktøy. Har alle de samme, har dere én agent med fire luer.
- Les hele svaret fra hver nisse i loggen før dere skylder på verksmesteren. Ofte var oppdraget for tynt.
- En kontrollnisse som alltid godkjenner, er pynt. Test den på en purring dere vet er feil.
- Hver agent stopper etter `MAX_ITERASJONER` runder (standard 10). `.env` committes aldri.
