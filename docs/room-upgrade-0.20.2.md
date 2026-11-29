# Version 0.20.2 käynnistyskorjaus

Versio 0.20.1 korjasi vanhojen tietokantojen migraatiot, mutta tietokannan
asynkroninen avaus siirsi käyttöliittymän alustuksen ajankohtaan, jolloin
Activity saattoi olla jo RESUMED-tilassa. LocationController yritti silloin
rekisteröidä sijaintiluvan tuloskäsittelijän liian myöhään. Sama ongelma koski
asetuksia ja tiedostojen tuontia/vientiä.

Tyypillinen virhe oli:

```text
LifecycleOwners must call register before they are STARTED.
    at LocationController.<init>
    at MainActivity.initializeContent
```

Tässä tilanteessa tietokannan avaus ja mahdolliset migraatiot ovat jo
valmistuneet onnistuneesti, sillä `initializeContent` käynnistyy vasta niiden
jälkeen. Käyttöliittymän kaatuminen ei itsessään tyhjennä tietokantaa.

Versiossa 0.20.2 (versionCode 3) kaikki MainActivityn ActivityResult-kutsut
rekisteröidään Activityn kenttien alustuksessa, ennen STARTED-tilaa. Ohjaimet
liittävät käsittelijänsä valmiisiin rekisteröinteihin Roomin avauduttua.
Tietokannan avaamisen aikana palautuvat tulokset, myös peruutetut tiedostovalinnat,
odottavat käyttöliittymän valmistumista. Rekisteröintijärjestys säilyy ennallaan
Activityn uudelleenluontia varten, ja AndroidX hoitaa rekisteröintien elinkaaren.

Room-versio on edelleen 26, ja version 0.20.1 migraatiokorjaukset sekä
tietokantavirheilmoitus säilyvät käytössä.

## Kokeile näin

1. Asenna 0.20.2 suoraan kaatuneen 0.20.1-asennuksen päälle samalla
   allekirjoitusavaimella. Älä poista sovellusta tai tyhjennä sen tietoja.
2. Käynnistä sovellus ja kuittaa mahdollinen edellisen kaatumisen ilmoitus.
   Tarkista kartan avautuminen ja aiemmin tallennetut saaliit.
3. Sulje ja käynnistä sovellus uudelleen. Kokeile myös taustalle siirtämistä
   ja näytön kääntöä.
4. Kokeile sijaintiluvan hyväksymistä ja epäämistä testiasennuksella sekä
   asetusten avaamista ja niistä palaamista.
5. Avaa tiedoston tuonti/vienti ja peruuta tiedostonvalinta. Kokeile myös
   näytön kääntöä tiedostonvalinnan ollessa auki ja palaa sovellukseen.
6. Tee erillinen suora päivityskoe 0.15→0.20.2 sekä puhdas 0.20.2-asennus.

Alkuperäisen migraatiovirheen toistaminen ja vanhojen skeemojen testiaineiston
kuvaus ovat [version 0.20.1 ohjeessa](room-upgrade-0.20.1.md).

## Automaattiset tarkistukset

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=fi.anssi.kalakartta.ui.DeferredActivityResultLifecycleTest
```

Yksikkötestit tarkistavat Roomin avauksen aikana palaavan lupatuloksen,
peruutetun tiedostonvalinnan sekä kaikkien 12 tuonti-/vientikäsittelijän
myöhäisen liittämisen ilman uusia rekisteröintejä. Aiemmat 50 migraatiotestiä
kattavat edelleen Room-versiot 2–26.

Android-regressiotesti käyttää aitoa AndroidX:n ActivityResultRegistryä ja
LifecycleRegistryä: se toistaa myöhäisen rekisteröinnin virheen ja tarkistaa
korjatun menettelyn Activityn ollessa jo RESUMED-tilassa sekä rekisteröintien
purkamisen DESTROYED-tilassa. Tämä testi ei avaa sovelluksen tietokantaa.
Sen suorittaminen edellyttää kytkettyä testilaitetta tai emulaattoria.
