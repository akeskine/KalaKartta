# Version 0.20.1 tietokantakorjauksen kokeilu

**Käytä korjausversiota 0.20.2:** versiossa 0.20.1 havaittiin tietokannan
avauksen jälkeinen ActivityResult-rekisteröinnin ajoitusvirhe.
[Version 0.20.2 korjaus ja kokeiluohje](room-upgrade-0.20.2.md).

Korjaus palauttaa migraatioiden 8→9 ja 19→20 ilmanpainesarakkeen nimeksi
`pressure`. Merivedenkorkeuden `seaLevel` lisätään edelleen migraatiossa 24→25.
Tietokantaversio säilyy numerossa 26. Sovellusversio on 0.20.1, versionCode 2.
Tietokantaa ei tyhjennetä, eikä tuhoavaa migraatiovaihtoehtoa ole käytössä.

## Millä lähtöversioilla virhe toistuu?

| Lähtöversio | Alkuperäiseen 0.20:een päivittäminen |
| --- | --- |
| Tarkistetut 0.2–0.15-julkaisucommitit | Epäonnistuu: `no such column: seaLevel`, Room 19→20 |
| `dev_0_15_10` (Room 19) | Sama virhe; hyvä lähtöversio käsin tehtävään kokeeseen |
| 0.16 (`29ce4e4`) ja 0.17 (`94afea4`), Room 24 | Tätä virhettä ei esiinny |
| 0.18 (`5d114f9`) ja 0.19 (`04a9e55`), Room 26 | Skeema sama kuin 0.20:ssa |

Sovellusversio 0.20 ja Roomin tietokantaversio 20 ovat eri asioita.
Alkuperäisen sovellusversion 0.20 commit on `7f13042`, Room-versio 26.
Kehitysversioissa sama versionName voi kattaa useita Room-versioita, joten
käytä toistettavassa kokeessa yllä mainittua tagia tai committia.

## Käsin tehtävä päivityskoe

Käytä emulaattoria tai testipuhelinta. Aloita puhtaalla testiasennuksella.
Kaikkien kolmen APK:n pitää käyttää samaa applicationId:tä ja allekirjoitusavainta.
Älä vaihda debug- ja release-allekirjoitusten välillä.
Vanhat APK:t voi ottaa talteen aiemmista julkaisuista tai rakentaa erillisissä
Git-työhakemistoissa, jolloin korjauksen keskeneräisiä muutoksia ei tarvitse vaihtaa pois.

1. Asenna `dev_0_15_10`-tagista rakennettu 0.15. Käynnistä sovellus ja tallenna
   muutama tunnistettava saalis. Hae ainakin yhdelle säätiedot, jotta myös
   ilmanpaineen säilymisen voi tarkistaa. Tallenna halutessasi myös kalastussessio
   reittipisteineen, mediaa, muu paikka ja päiväkirjamerkintä.
2. Sulje sovellus. Asenna alkuperäinen 0.20 (`7f13042`) sen päälle.
   Sovellusta ei poisteta eikä sen tietoja tyhjennetä asennusten välissä.
3. Käynnistä 0.20. Odotettu tulos on migraatiovirhe `no such column: seaLevel`.
   Tässä versiossa virhe voi näkyä vain kaatumisena.
4. Asenna korjattu 0.20.1 suoraan epäonnistuneen päivityksen päälle.
5. Tarkista, että sovellus avautuu ja aiemmin tallennetut saaliit, säätiedot sekä
   muut tallenteet ovat tallella. Käynnistä vielä uudelleen ja tallenna uusi saalis.

Esimerkkikomennot, kun APK-tiedostot on nimetty vastaavasti:

```powershell
adb install -r kalakartta-0.15.apk
# Käynnistä, tallenna testitiedot ja sulje sovellus.
adb install -r kalakartta-0.20-original.apk
# Käynnistä ja totea virhe.
adb logcat -d -s AndroidRuntime:E KalaKartta:E
adb install -r app/build/outputs/apk/debug/app-debug.apk
# Käynnistä korjausversio ja tarkista tiedot.
```

Tee erillisinä kokeina myös 0.15→0.20.1 ilman epäonnistuvaa välivaihetta,
0.16→0.20.1, 0.19→0.20.1, 0.20→0.20.1 sekä 0.20.1:n puhdas asennus.
Kokeile lopuksi sovelluksen sulkemista, taustalle siirtämistä ja näytön kääntöä.

## Tietokantavirheilmoitus

Tietokannan avaaminen, migraatiot ja oletustietojen alustus tehdään taustasäikeessä
ennen varsinaisen käyttöliittymän ja tietokantahakujen käynnistämistä.
Epäonnistuminen näyttää **Tietokantavirhe**-ikkunan, jossa ovat **Yritä uudelleen**,
**Sulje** ja **Kopioi virhe**. Kopioitaviin tietoihin sisältyvät sovellusversio ja
koko virhepinojälki. Ilmoitus kehottaa säilyttämään paikalliset tiedot.

Ilmoituksen testaamista varten voi tehdä erillisen paikallisen testiversion,
jossa palauttaa vain migraation 19→20 alkuperäisen virheellisen SQL:n
tiedostosta `app/src/androidTest/assets/room-broken-19-20.sql`.
Asenna tämä testiversio 0.15-testiasennuksen päälle ja varmista, että ikkuna
näkyy, kopiointi toimii ja uusi yritys näyttää virheen uudelleen. Älä jaa tätä
tarkoituksella rikottua testiversiota. Palauta korjaus ja asenna toimiva versio
saman testitietokannan päälle.

## Automaattiset testit

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests fi.anssi.kalakartta.data.HistoricalDatabaseMigrationTest
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=fi.anssi.kalakartta.data.HistoricalRoomOpenTest
```

JVM-testit suorittavat tuotannon migraatiot oikealla SQLite-moottorilla
(SQLite JDBC) Room-versioista 2–26, sekä tyhjillä että tietoja sisältävillä
tietokannoilla. Ne tarkistavat säilyvät sarakearvot kaikista vanhoista tauluista,
Roomin `TableInfo`-rakenteen (sarakkeet, tyypit, NULL-rajoitteet, avaimet ja
indeksit), viite-eheyden ja SQLite-eheyden. Lisäksi ne toistavat alkuperäisen
0.20-virheen transaktiossa ja tarkistavat palautumisen sekä korjatun päivityksen.

Android-testit avaavat samat historialliset skeemat oikealla Roomilla ja
suorittavat myös generoidun skeema- ja identiteettivalidoinnin sekä DAO-haun.
Niiden suorittaminen edellyttää kytkettyä testilaitetta tai emulaattoria.
Testit käyttävät satunnaisesti nimettyjä omia tietokantojaan.

Testiskeemat ovat tiedostossa `app/src/androidTest/assets/room-history.json`.
Ne on muodostettu kunkin historiallisen version entiteettimäärittelyistä,
riippumatta nykyisistä migraatioista. Lähdecommitit on kirjattu tiedostoon.
Versio 2 on päätelty version 3 skeemasta poistamalla `tripNotes`, ja versio 18
käyttää version 19 kanonista entiteettiskeemaa; näistä ei ole erillisiä skeemia
Git-historiassa. Vanhojen kehitysversioiden kaikkia mahdollisia välitiloja
ei näin voi todentaa.
