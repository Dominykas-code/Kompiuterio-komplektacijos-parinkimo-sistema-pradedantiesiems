# PCBuilder – kompiuterio komplektacijos parinkimo sistema pradedantiesiems

Programų sistemų projektavimas, III etapas. Java 21, JDK HTTP serveris, HTML ir CSS. Pagrindinis II etapo algoritmas išliko: septynių kategorijų deriniai, biudžeto ir suderinamumo tikrinimas, našumo balas, pageidaujamo komponento alternatyva.

## Paleidimas konteineryje (III etapas)

Reikia Docker Desktop su Linux konteineriais ir Docker Compose v2. Windows PowerShell, projekto šakniniame aplanke:

```powershell
Copy-Item .env.example .env
```

`.env` faile pakeiskite `PCBUILDER_SECRET` į savo ilgą atsitiktinę reikšmę. Demonstraciniai keturi prisijungimo raktai turi būti skirtingi ir netušti. `.env` nekeliamas į GitHub. Po pradinio paruošimo viena komanda:

```powershell
docker compose up --build
```

Atidarykite http://localhost:8081 (arba pakeistą `PCBUILDER_PUBLIC_PORT`). Jei jau veikia `start.cmd`, pirmiausia jį sustabdykite su Ctrl+C. `docker compose down` sustabdo konteinerį, bet išsaugo `pcbuilder-data` tomą. `docker compose down -v` **ištrina** demonstracinius saugomus duomenis; naudokite tik jei tikrai norite pradėti iš naujo. Docker konfigūraciją patikrinti reikia vietoje: rengimo aplinkoje Docker nebuvo prieinamas, todėl nėra teiginio, kad konteineris faktiškai paleistas.

`compose.yaml` perduoda host, port, duomenų kelią, parašo raktą ir keturis prisijungimo raktus kaip aplinkos kintamuosius. Konteineris pasiekiamas tik iš vietinio kompiuterio. Saugykla yra atskiras Docker tomas; tas pats `BuildStore` gali naudoti bendrą disko katalogą keliuose procesuose viename kompiuteryje.

## Paleidimas be Docker (atsarginis variantas)

Reikia JDK 21, `java` ir `javac` PATH. Windows:

```powershell
.\start.cmd
```

Naršyklė atidaroma automatiškai; jei ne, atidarykite http://localhost:8081. Be Docker `.env` automatiškai neskaitomas: naudojami sistemos aplinkos kintamieji arba kode numatytos demonstracinės reikšmės. Duomenys saugomi `data/` kataloge (ne GitHub). Jį ištrynus sustabdžius programą, prarandami vietiniai duomenys.

## Prisijungimas ir rolės

| Organizacija | ADMIN | VIEWER |
|---|---|---|
| PCStart | `pcstart-demo-key` | `pcstart-viewer-key` |
| BuildLab | `buildlab-demo-key` | `buildlab-viewer-key` |

ADMIN gali kurti, skaityti ir pervadinti savo komplektacijas, keisti savo organizacijos biudžeto limitą. VIEWER gali tik skaityti savo organizacijos įrašus ir nustatymus. Serveris tikrina rolę prieš POST veiksmą, ne vien HTML sąsajoje. Svetimas ID grąžina 404. Prisijungiant gaunamas HMAC pasirašytas 1 val. slapukas, nereikalaujantis sesijų žemėlapio JVM atmintyje. Atsijungimas išvalo naršyklės slapuką; pavogtas galiojantis slapukas nėra centralizuotai atšaukiamas. API galima naudoti `Authorization: Bearer <demonstracinis raktas>`.

## Gynimo scenarijus

1. Prisijunkite kaip PCStart ADMIN. Nustatymuose įsitikinkite, kad limitas 10000 EUR. Įveskite 1000 EUR, žaidimams: 965 EUR, 84.0 balai. 800 EUR -> 786 EUR, 65.7. 200 EUR -> NO_BUILD. Su 1000 EUR ir RTX 5050 siūloma RTX 5060 alternatyva.
2. Prisijunkite kaip BuildLab ADMIN, limitas 10000 EUR; 1000 EUR žaidimams -> 881 EUR, 66.2 balai. Atsijunkite.
3. PCStart ADMIN: Nustatymai -> 800 EUR -> Išsaugoti. Pakartokite 1000 EUR parinkimą: 786 EUR, 65.7 balai, pranešimas apie limitą. BuildLab rezultatas išlieka 881 EUR, 66.2; limitas 10000 EUR.
4. Prisijunkite kaip PCStart VIEWER. Peržiūrėkite savo įrašą. Pabandykite pervadinti arba sukurti komplektaciją: serveris grąžina 403. Prisijungę kaip ADMIN, tą patį savo įrašo pervadinimą galite atlikti.
5. PCStart ADMIN: atidarykite http://localhost:8081/build?id=buildlab-001 -> 404. Paspauskite „Patikrinti izoliaciją“ arba atlikite žemiau pateiktą HTTP POST su svetimu ID; BuildLab įrašas nepakinta.
6. Atkurkite PCStart limitą 10000 EUR, kad II etapo demonstracija vėl rodytų pradinius rezultatus. Testai naudoja izoliuotą atmintį arba laikiną katalogą, todėl nepriklauso nuo jūsų vietinių įrašų.

## HTTP API (PowerShell)

API atsako UTF-8 paprastu tekstu (laukas=reikšmė, atskiros eilutės). Raktas perduodamas kiekvienoje užklausoje, todėl nereikia ankstesnės užklausos būsenos tame pačiame JVM. Pavyzdžiai numatytiesiems demonstraciniams raktams ir 8081 prievadui; pakeiskite, jei naudojate kitus.

```powershell
curl.exe -i -H "Authorization: Bearer pcstart-demo-key" -d "budget=1000&purpose=gaming&preferred=" http://localhost:8081/api/recommend
curl.exe -i -H "Authorization: Bearer pcstart-demo-key" "http://localhost:8081/api/build?id=buildlab-001"
curl.exe -i -H "Authorization: Bearer pcstart-demo-key" -d "id=buildlab-001&label=Negalima" http://localhost:8081/api/rename
curl.exe -i -H "Authorization: Bearer pcstart-viewer-key" -d "id=pcstart-001&label=Negalima" http://localhost:8081/api/rename
curl.exe -i -H "Authorization: Bearer pcstart-demo-key" -d "maxBudget=800" http://localhost:8081/api/settings
curl.exe -i -H "Authorization: Bearer buildlab-demo-key" http://localhost:8081/api/settings
curl.exe -i -H "Authorization: Bearer pcstart-demo-key" -d "maxBudget=10000" http://localhost:8081/api/settings
```

Laukiama: 201 sukūrus, 404 svetimam GET/POST, 403 VIEWER keitimui, 200 keičiant/gaunant savo nustatymą. 401 be galiojančio rakto; 422 netinkamai įvesčiai. Visos užklausos naudoja tą pačią verslo logiką kaip naršyklės forma.

## Testai ir kokybės įrodymai

II etapas (JDK 21):

```powershell
.\test.cmd
```

III etapas (JDK 21 ir Python 3, standartinės bibliotekos):

```powershell
.\test-iii.cmd
```

Arba `python tests/test_stage3.py`. Skriptas pats kompiliuoja kodą, paleidžia du atskirus JVM su laikinu bendru katalogu ir testiniais raktais, vykdo tikras HTTP užklausas, sustabdo procesus ir patikrina atkūrimą. Nenaudoja realios `data/` saugyklos. Bandymų išvestis: [II etapo testai](docs/II-testai.txt), [III etapo rezultatai](docs/III-bandymo-rezultatai.txt). Saugumo tikslas – 10/10 patikrų; papildomas patikimumo tikslas – 3/3 išliekamumo patikrų; SaaS nustatymai ir veikimas per du procesus – 6/6. Pateikti faktiniai vietinių Java procesų bandymai, ne Docker bandymo rezultatas.

## Architektūros dokumentas

[III etapo architektūros dokumentas (PDF)](docs/Architekturos_dokumentas_III.pdf) – sistemos schema, kodo vietos, I etapo palyginimas, AI naudojimas ir bandymų įrodymai. [Redaguojamas Word dokumentas](docs/Architekturos_dokumentas_III.docx).

## Struktūra

- `src/PartType.java`, `Part.java`, `Build.java`: duomenų modeliai.
- `src/DemoCatalog.java`: demonstraciniai organizacijų katalogai.
- `src/BuildPlanner.java`: pagrindinis parinkimo algoritmas; naujas overload su `TenantSettings`.
- `src/TenantSettings.java`: biudžeto limito taisyklė.
- `src/Auth.java`: demonstraciniai raktai, rolės ir pasirašytas slapukas.
- `src/BuildStore.java`: saugojimas, klientų filtravimas, bendras failas su užraktu ir atominiu perrašymu.
- `src/Main.java`: HTTP, HTML, API, prieigos tikrinimas.
- `web/style.css`: išvaizda; `tests/`: II ir III etapų testai.
- `Dockerfile`, `compose.yaml`, `.env.example`: konteinerių konfigūracija.

## Ribojimai

Vietinis demonstracinis SaaS prototipas, ne gamybinė paslauga. Nėra TLS, realių naudotojų registracijos, slaptažodžių duomenų bazės, centralizuoto sesijų atšaukimo, visų saugumo grėsmių audito ar paskirstytos duomenų bazės. Failų saugyklą turi valdyti tik patikimas serverio procesas; nenaudokite svetimų `store.bin` failų. Keli procesai gali dalintis tuo pačiu lokaliu katalogu, bet tai nėra kelių hostų ar tinklo failų sistemų garantija. Kainos ir balai demonstraciniai, techninis suderinamumas supaprastintas. AI integracijos sistemoje nėra. I etape numatytas naudojamumo tyrimas su 5 žmonėmis neatliktas; pagrindinis III etapo atributas pakeistas į saugumą, nes įrodymas automatiškai pakartojamas.
