# PCBuilder – II etapo prototipas naršyklėje

Sistema sukurta naudojant **Java 21 ir HTML/CSS**. Programos sąsaja veikia interneto naršyklėje, o komponentų parinkimas ir duomenų apdorojimas atliekami Java programoje.

Programa pagal naudotojo biudžetą ir pasirinktą paskirtį parenka suderinamus kompiuterio komponentus, apskaičiuoja bendrą kainą bei našumo balą, aptinka konfliktus ir palaiko dvi atskiras organizacijas.

## Reikalinga aplinka ir paleidimas

**Reikalavimai:**
- Windows 10 arba Windows 11.
- Java JDK 21.
- Turi veikti `java -version` ir `javac -version` komandos.
- Papildomų bibliotekų ir interneto ryšio programos vykdymui nereikia.

**Paleidimas:**

1. Atsisiųskite projektą iš GitHub ir išskleiskite ZIP archyvą.
2. Projekto pagrindiniame aplanke paleiskite `start.cmd`.
3. Programa automatiškai sukompiliuojama ir paleidžiama.
4. Naršyklėje atsidaro `http://localhost:8081`.

Programą taip pat galima paleisti Windows terminale:

```powershell
.\start.cmd
```

Jeigu naršyklė automatiškai neatsidaro, įveskite adresą `http://localhost:8081` rankiniu būdu.

Paleidimo langą reikia palikti atidarytą, kol naudojamasi programa. Norėdami sustabdyti serverį, paspauskite `Ctrl+C` arba uždarykite langą.

**Paleidimas per IntelliJ IDEA:**

Atidarykite projektą, nustatykite JDK 21, pažymėkite `src` kaip *Sources Root* ir paleiskite `Main.main()`. Darbinis katalogas turi būti pagrindinis projekto aplankas, kad programa rastų `web/style.css`.

Jeigu prievadas `8081` užimtas, jį galima pakeisti Java paleidimo parametru `-Dpcbuilder.port=8090`.

## Automatiniai testai

Testai paleidžiami naudojant `test.cmd` failą arba terminalo komandą:

```powershell
.\test.cmd
```

Sėkmingai įvykdžius testus pateikiamas rezultatas:

```text
VISI TESTAI SEKME: 6/6
```

**Automatiniai testai tikrina:**

1. Sėkmingą komplektacijos parinkimą su 1000 € biudžetu – 965 € ir 84,0/100.
2. Ribinį atvejį su 800 € biudžetu – 786 € ir 65,7/100.
3. Pageidaujamos vaizdo plokštės konfliktą ir alternatyvos parinkimą.
4. Per mažo 200 € biudžeto klaidą `NO_BUILD`.
5. Kitos organizacijos duomenų skaitymo ir keitimo blokavimą.
6. Kitai organizacijai priklausančio komponento atmetimą.

## Pavyzdiniai duomenys

Sistemoje naudojamos dvi demonstracinės organizacijos:

| Organizacija | Demonstracinis raktas | Pradinis įrašas |
|---|---|---|
| PCStart | `pcstart-demo-key` | `pcstart-001` |
| BuildLab | `buildlab-demo-key` | `buildlab-001` |

Prisijungimo puslapyje galima pasirinkti norimą organizaciją. Organizacijų duomenys atskiriami serverio pusėje pagal `tenantId`.

Naudojami demonstraciniai raktai, o ne pilnavertė naudotojų registracijos ir autentifikavimo sistema.

## Programos demonstravimas

1. Pasirinkite **PCStart**, įveskite **1000 €** biudžetą ir paskirtį **Žaidimams**. Sistema pateikia **965 €** komplektaciją su **84,0/100** našumo balu.
2. Pakeiskite biudžetą į **800 €**. Sistema pateikia **786 €** komplektaciją su **65,7/100** balu.
3. Su 1000 € biudžetu pasirinkite pageidaujamą **MSI GeForce RTX 5050**. Sistema nustato konfliktą ir pasiūlo **RTX 5060** alternatyvą.
4. Įveskite **200 €** biudžetą. Sistema pateikia klaidą `NO_BUILD`, nes tinkamos komplektacijos sudaryti negalima.
5. Paspauskite **Patikrinti izoliaciją**. Sistema parodo, kad kitos organizacijos įrašų negalima perskaityti ar pakeisti.
6. Atidarykite **Mano komplektacijos**, peržiūrėkite arba pervadinkite išsaugotą įrašą. Pakeiskite organizaciją į **BuildLab** ir patikrinkite, kad PCStart duomenys nepasiekiami.
7. Paleiskite automatinius testus ir parodykite jų rezultatus.

## Projekto struktūra

| Failas | Paskirtis |
|---|---|
| `src/Main.java` | Programos paleidimas, HTTP užklausų apdorojimas ir HTML puslapio generavimas |
| `src/BuildPlanner.java` | Komponentų parinkimo algoritmas, suderinamumo, biudžeto ir našumo tikrinimas |
| `src/DemoCatalog.java` | Komponentų katalogai ir demonstraciniai duomenys |
| `src/Part.java` | Kompiuterio komponento duomenų modelis |
| `src/PartType.java` | Komponentų kategorijos |
| `src/Build.java` | Sudarytos komplektacijos duomenų modelis |
| `src/BuildStore.java` | Komplektacijų saugojimas atmintyje ir organizacijų duomenų atskyrimas |
| `web/style.css` | Svetainės išvaizda |
| `tests/Tests.java` | Šeši automatiniai testai |
| `start.cmd` | Programos paleidimas |
| `test.cmd` | Automatinių testų paleidimas |

## Pagrindinės verslo taisyklės

Komplektacijų parinkimo algoritmas tikrina:

- Procesoriaus ir pagrindinės plokštės lizdo suderinamumą.
- RAM tipo suderinamumą.
- Pagrindinės plokštės ir korpuso formato suderinamumą.
- Vaizdo plokštės ilgį ir korpuso apribojimus.
- Maitinimo bloko galią su bent 20 % atsarga.
- Bendrą komponentų kainą pagal naudotojo biudžetą.

Iš tinkamų komplektacijų parenkamas didžiausią našumo balą turintis variantas. Balas apskaičiuojamas pagal komponentų įverčius ir pasirinktai paskirčiai nustatytus svorius `BuildPlanner.weights()` metode.

## Prototipo apribojimai

- Komponentų kainos yra fiksuotos pagal 2026-11-16 katalogą, o ne gaunamos realiuoju laiku.
- Našumo balai yra projektiniai įverčiai, o ne realių našumo bandymų FPS rezultatai.
- Komplektacijos saugomos operatyviojoje atmintyje, todėl perkrovus programą naudotojo sukurti įrašai neišlieka.
- AI API integracijos šioje versijoje nėra. Naudotojui pateikiami taisyklėmis pagrįsti paaiškinimai.
- Sistema yra veikiantis II etapo prototipas, o ne galutinė programos versija.
