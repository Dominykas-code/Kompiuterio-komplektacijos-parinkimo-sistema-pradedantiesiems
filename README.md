# PCBuilder – II etapo prototipas naršyklėje

**Pagrindinė programavimo kalba – Java 21.** Svetainė atsidaro „Chrome“ arba numatytojoje naršyklėje ir naudoja tik HTML/CSS išvaizdai. Nėra React, JavaScript, Spring Boot, Maven, H2 duomenų bazės ar AI API.

Programa pagal biudžetą ir paskirtį parenka suderinamą kompiuterį, apskaičiuoja kainą bei našumo balą, aptinka konfliktą ir palaiko **dvi atskiras demonstracines organizacijas**.

## Reikalinga aplinka ir paleidimas

- **Windows 10/11**, **JDK 21**; terminale turi veikti `java -version` ir `javac -version`.
- Jokių papildomų bibliotekų ar interneto programos vykdymui nereikia.
- Išskleiskite ZIP archyvą. Projekto pagrindiniame aplanke dukart paspauskite **`start.cmd`**.
- Programa kompiliuojama ir paleidžiama viena komanda; puslapis turėtų atsidaryti naršyklėje automatiškai. Jei taip neįvyksta, **Chrome** atverkite `http://localhost:8081`.
- Juodą paleidimo langą palikite atidarytą, kol naudojatės svetaine. Norėdami sustabdyti programą, jame paspauskite **Ctrl+C** arba uždarykite langą.

Jei paleidžiate per IntelliJ: atidarykite šį projekto aplanką, nustatykite **JDK 21**, pažymėkite `src` kaip *Sources Root*, paleiskite `Main.main()`. Darbinis katalogas turi būti pagrindinis projekto aplankas, kad būtų rastas `web/style.css`.

Jei portą `8081` jau naudoja kita programa, pirmiausia ją išjunkite. Portą galima pakeisti Java paleidimo parametru `-Dpcbuilder.port=8090`.

## Automatiniai testai

Paleiskite **`test.cmd`**. Laukiamas rezultatas – `VISI TESTAI SEKME: 6/6`. Testuojama:

1. Sėkmingas 1000 € parinkimas: 965 €, 84,0/100.
2. Ribinis 800 € parinkimas: 786 €, 65,7/100.
3. Pageidaujamo GPU konfliktas ir alternatyva.
4. 200 € biudžeto klaida `NO_BUILD`.
5. Kito kliento įrašo skaitymo ir keitimo blokavimas.
6. Svetimos organizacijos katalogo komponento atmetimas.

## Pavyzdiniai duomenys ir demonstracija

| Organizacija | Demonstracinis raktas | Pradinis įrašas |
| --- | --- | --- |
| **PCStart** | `pcstart-demo-key` | `pcstart-001` |
| **BuildLab** | `buildlab-demo-key` | `buildlab-001` |

Prisijungimo puslapyje tiesiog spauskite pasirinktos organizacijos mygtuką. Demonstraciniai raktai yra vieši ir **nėra produkcinė prisijungimo sistema**.

Demonstravimo eiga:

1. PCStart → įveskite **1000** → paskirtis **Žaidimams** → nieko nepasirinkite prie pageidaujamo komponento → **965 € ir 84,0/100**.
2. Pakartokite su **800 €** → **786 € ir 65,7/100**.
3. Su 1000 € pasirinkite **MSI GeForce RTX 5050** → paaiškinamas konfliktas ir pateikiama **RTX 5060** alternatyva.
4. Su **200 €** → matomas klaidos pranešimas `NO_BUILD`.
5. Viršuje spauskite **Patikrinti izoliaciją** → kitos organizacijos skaitymas ir keitimas užblokuoti.
6. Eikite į **Mano komplektacijos**, atidarykite arba pervadinkite savo įrašą. Atsijunkite, pereikite į BuildLab ir patikrinkite, kad PCStart įrašų nematyti.
7. Parodykite `test.cmd` rezultatus.

## Kodo struktūra

- `src/BuildPlanner.java` – komponentų parinkimas, suderinamumas, biudžetas, balai, konfliktai.
- `src/DemoCatalog.java` – dviejų organizacijų komponentų duomenys.
- `src/Part.java`, `PartType.java`, `Build.java` – duomenų modeliai.
- `src/BuildStore.java` – komplektacijų saugojimas atmintyje, serverio pusėje tikrinamas `tenantId`.
- `src/Main.java` – naršyklės HTTP užklausos, demonstracinė sesija ir HTML puslapio generavimas.
- `web/style.css` – tik svetainės išvaizda; nėra JavaScript.
- `tests/Tests.java` – šeši automatiniai testai be išorinių bibliotekų.

**Suderinamumo taisyklės:** CPU lizdas, RAM tipas, korpuso formatas, GPU ilgis, PSU bent 20 % galios atsarga ir biudžetas. Našumo įvertis apskaičiuojamas iš paskirties svorių `BuildPlanner.weights()`.

**Ribos:** Kainos fiksuotos pagal 2026-11-16 mokomąjį katalogą, ne realaus laiko parduotuvių kainos. Našumo balai yra projektiniai, o ne realūs FPS. Įrašai saugomi tik atmintyje ir po paleidimo iš naujo dingsta. AI integracijos šioje supaprastintoje versijoje nėra; pateikiamas taisyklėmis pagrįstas paaiškinimas. Tai veikiantis II etapo prototipas, o ne galutinė sistema.
