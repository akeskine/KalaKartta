# KalaKartta käyttöohje

KalaKartta on sovellus kalastajille, jotka haluavat pitää tarkkaa kirjaa saaliistaan ja kalapaikoistaan. Sovellus on suunniteltu erityisesti nopeaan ja helppoon käyttöön vesillä ollessa.

KalaKartan keskeisiä periaatteita ovat:
- **Helppous:** Kalapisteiden lisäys onnistuu parilla klikkauksella suoraan kartalta. Puhelimen näytön ollessa pois päältä sovelluksen saa auki ilman lukituksen avaamista. Säätietojen haku on automaattista.
- **Yksityisyys:** Omat merkintäsi tallennetaan vain laitteeseesi eikä sovelluksessa ole käyttäjätilejä tai keskitettyä palvelinta. Pisteiden jakaminen on aina käyttäjän omassa kontrollissa.
- **Suorituskyky:** Sovellus on optimoitu kestämään kymmeniä tuhansia pisteitä ja tuhansia tallennettuja kalastussessioita/reittejä takeltelematta. Tällainen määrä vastaa aktiivisen kalastajan kymmenien vuosien kaikkien kalareissujen tallentamista.
- **Visualisointi:** Voit visualisoida ja tutkia saaliitasi kartalla monipuolisesti. Voit suodattaa pisteitä esimerkiksi vuodenaikojen, kellonajan tai sääolosuhteiden (kuten tuulen suunnan) mukaan. Näet myös, millä alueilla olet kalastanut eniten ja missä pyyntiponnistus on tuottanut tulosta.
- **Monipuoliset kartat:** Voit käyttää OpenStreetMapin lisäksi Maanmittauslaitoksen (MML) tarkkoja maasto- ja ilmakuvia Suomesta, Traficomin merikartta-aineistoja, Norgeskartin maasto- ja rasterimerikarttoja Norjasta sekä Copernicus Sentinel-2 -ilmakuvia ja Sentinel-1-tutkakuvia. Karttapohjaa voi vaihtaa helposti.

## 1. Kartan käyttö

Kartan keskellä on aina tähtäin. Voit liikkua kartalla raahaamalla ja zoomata nipistämällä.<br><br>

**Yleiset -> Jäähavainnot** ja **Yleiset -> Virtaamat** keskittävät kartan lähimmälle suodatuksen sallimalle havaintoasemalle (luku 6).

Oma sijaintisi näytetään kartalla, jos sijaintilupa ja sijaintipalvelu ovat käytössä. Voit keskittää kartan omaan sijaintiisi vasemman alakulman sijaintipainikkeesta. Painikkeella tehtävä kohdistus voi käyttää myös verkkosijaintia tai viimeisintä tunnettua sijaintia, jos GPS-sijainti ei ole saatavilla.<br><br>

Kartan taustakartan voit vaihtaa valikosta (**Valikko -> Taustakartta**).<br><br> 

KalaKartassa on käytettävissä seuraavat karttapohjat:
- **OpenStreetMap:** Maailmanlaajuinen avoin kartta-aineisto.
- **MML Maastokartta ja Ilmakuva:** Maanmittauslaitoksen tarkat aineistot Suomesta. Käyttö vaatii ilmaisen API-avaimen, jonka voit hankkia Maanmittauslaitoksen OmaTili-palvelusta alla olevan ohjeen mukaan.
- **Traficom merikartta:** Traficomin virallinen merikartta-aineisto (Merikarttasarjat). *Huom: Sisältää Liikenne- ja viestintävirasto Traficomin merikartta-aineistoa. Ei navigointikäyttöön.*
- **Traficom veneilykartta:** Traficomin virallinen veneilykartta-aineisto eräiltä järvialueilta, mm. Puula ja Inari. *Huom: Sisältää Liikenne- ja viestintävirasto Traficomin merikartta-aineistoa. Ei navigointikäyttöön.*
- **Norgeskart.no maastokartta:** Kartverketin Norjan maastokartta (topo). Ei vaadi API-avainta tai käyttäjätunnuksia.
- **Norgeskart.no merikartta (rasteri):** Kartverketin Norjan rasterimerikartta (Sjøkart / sjokartraster). Ei vaadi API-avainta tai käyttäjätunnuksia. Tämä on Norgeskartissa saatavilla oleva rasterikartta; erillinen **Nautisk bakgrunnskart** (nautical-background) ei ole mukana. *Ei navigointikäyttöön.* Rasterituotteiden jatkosaatavuus on epävarma.
- **Sentinel-2 ilmakuva:** Copernicus-ohjelman satelliittikuvia. Kuvasta näytetään kartalla myös kuvauspäivä. Satelliittikuvat voivat auttaa esimerkiksi jäätilanteen tai merialueen veden värin seuraamisessa, mutta pilvisyys, aallokko ja kuvan ajankohta vaikuttavat tulkintaan.
- **Sentinel-1 tutkakuva:** Copernicuksen satelliittitutkakuva, joka muodostuu myös pilvien läpi ja pimeällä. Käytössä on Copernicus Browserin Default-asetusten **VV - decibel gamma0** -harmaasävyesitys: Sentinel-1 GRD, IW-kuvaustila, 10 × 10 metrin pikselikoko, VV+VH-aineiston VV-polarisaatio sekä nousevat että laskevat ratakulkusuunnat. Kirkkaus kuvaa tutkan takaisinsirontaa desibeliasteikolla −20–0 dB. Kuva voi auttaa veden pinnan ja jäätilanteen tarkastelussa; aallokko ja pinnan ominaisuudet vaikuttavat tulkintaan. Kartalla näkyy myös kuvauspäivä.

Norjan karttoja käyttäessäsi siirrä kartta haluamallesi alueelle Norjaan. Karttapohjan vaihtaminen säilyttää kartan sijainnin sekä omat pisteesi ja reittisi. Karttojen lataaminen vaatii verkkoyhteyden, ja kattavuus sekä tarkkuus vaihtelevat alueittain. Muualla maailmassa voit käyttää maailmanlaajuista OpenStreetMapia tai saatavilla olevia Copernicus-kuvia.

**Norgeskartin lähteet ja käyttöehdot:** © Kartverket. Avoimien aineistojen lisenssi on [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Tarkimpien maastokarttatasojen Geovekst-aineistoa saa näyttää Kartverketin palvelusta sellaisenaan; kopiointi ja muu käyttö vaativat erillisen luvan. Katso [Kartverketin käyttöehdot](https://www.kartverket.no/api-og-data/vilkar-for-bruk). Valitun kartan tiiviit lähde- ja käyttöehtotiedot löytyvät **Taustakartta**-sivun alareunasta.

**Norgeskart.no ilmakuva ei ole käytettävissä:** Norge i bilder -ilmakuvien avoimet rajapinnat on suljettu. Nykyinen rajapinta vaatii käyttöoikeussopimuksen, GeoID-tunnukset ja määräaikaisen tokenin. Norgeskartin verkkosivun katseluoikeus ei anna oikeutta käyttää ilmakuvia toisessa sovelluksessa. Katso [Norge i bilder -palvelun pääsyehdot](https://www.geonorge.no/nib). Myöskään nautical-background-vektorimerikartan avaimetonta käyttöoikeutta KalaKarttaan ei ole varmistettu.

Tunnuksia vaativan karttapohjan rivillä näkyy aluksi avainkuvake. MML-kartan avainkuvakkeesta avautuu **Aseta MML API-avain** -ikkuna. Sama API-avain käy molempiin MML-karttoihin. Kun tunnukset on asetettu, avainkuvakkeen tilalle tulee pikavalintaruutu. Pikavalinnat ovat oletuksena pois päältä.

### MML:n API-avaimen hankkiminen

MML:n maastokartta ja ilmakuva käyttävät maksutonta **Karttakuvapalvelun (WMTS) avointa rajapintaa**. Avaimen saat Maanmittauslaitoksen **OmaTili**-palvelusta:

1. **Avaa oikea palvelu:** Siirry selaimessa Maanmittauslaitoksen <a href="https://www.maanmittauslaitos.fi/rajapinnat/api-avaimen-ohje">API-avaimen käyttöohjeeseen</a>. Kohdassa **API-avaimien luominen ja hallinta** on linkit rekisteröitymiseen ja kirjautumiseen.<br><br>
2. **Rekisteröidy OmaTiliin:** Valitse **Rekisteröidy OmaTili-palveluun**. Voit avata myös suoraan <a href="https://omatili.maanmittauslaitos.fi/user/new/avoimet-rajapintapalvelut">avoimien rajapintapalveluiden rekisteröintilomakkeen</a>. Täytä pyydetyt tiedot, määritä salasana ja seuraa palvelun rekisteröintiohjeita. Hyväksy avoimen rajapintapalvelun käyttöehdot käyttöönoton yhteydessä. Jos sinulla on jo OmaTili-tunnus, siirry kirjautumiseen.<br><br>
3. **Luo API-avain:** Avaa <a href="https://omatili.maanmittauslaitos.fi/user/profile">OmaTili-palvelun kirjautumissivu</a> ja kirjaudu rekisteröinnissä käyttämälläsi **sähköpostiosoitteella ja salasanalla**. Luo kirjautumisen jälkeen uusi API-avain ja kopioi sen koko merkkijono talteen.<br><br>
4. **Syötä avain KalaKarttaan:** Avaa **Valikko -> Taustakartta** ja paina **MML Maastokartta**- tai **MML Ilmakuva** -rivin avainkuvaketta. Liitä kopioitu avain **Aseta MML API-avain** -ikkunaan ja paina **Aseta API-avain**. Sovellus tarkistaa avaimen verkkoyhteyden avulla; onnistumisesta näkyy ilmoitus **API-avain OK**.

Sama avain avaa molemmat MML-karttapohjat, ja se tallennetaan laitteeseen. Syötä KalaKarttaan pelkkä API-avaimen merkkijono. Jos poistat avaimen OmaTilistä, luo uusi ja vaihda se myös KalaKarttaan. Maanmittauslaitoksen <a href="https://www.maanmittauslaitos.fi/rajapinnat/api-avaimen-ohje">API-avainohjeesta</a> löydät myös ohjevideon ja linkin unohtuneen salasanan uusimiseen.

### Copernicus-tilin ja karttatunnusten luominen

Molemmat Copernicus-karttapohjat tarvitsevat ilmaisen **Copernicus Data Space Ecosystem (CDSE)** -tilin ja sille luodut **Client ID**- ja **Client Secret** -tunnukset. <a href="https://browser.dataspace.copernicus.eu/">browser.dataspace.copernicus.eu</a> on oikea palvelu: jos kirjaudut sinne jo, käytä samaa tiliä. Copernicuksella on muitakin sivustoja, joten seuraa alla olevia Data Space -osoitteita.

1. **Luo käyttäjätili:** Avaa selaimessa <a href="https://dataspace.copernicus.eu/">dataspace.copernicus.eu</a>. Avaa oikean yläkulman **Login**- tai käyttäjäkuvake ja tarvittaessa **Your profile**. Valitse kirjautumissivulta **Register**. Täytä pakolliset tiedot, luo salasana, hyväksy käyttöehdot ja tietosuojakäytäntö ja paina **Register**.<br><br>
2. **Vahvista sähköposti:** Avaa palvelun lähettämä sähköposti ja paina **Verify email address** -linkkiä. Tarkista tarvittaessa roskaposti. Kirjaudu sitten luomallasi sähköpostiosoitteella ja salasanalla.<br><br>
3. **Avaa tunnusten hallinta:** Siirry <a href="https://shapps.dataspace.copernicus.eu/dashboard/">shapps.dataspace.copernicus.eu/dashboard/</a>-osoitteeseen ja kirjaudu samalla CDSE-tilillä. Tämä on Data Spacen **Sentinel Hub** -hallintapaneeli; sinne pääsee myös Data Spacen **Login -> Sentinel Hub** -valinnasta.<br><br>
4. **Luo sovellustunnukset:** Valitse **User Settings -> OAuth clients -> Create** (joissakin näkymissä **Create new**). Anna nimeksi esimerkiksi **KalaKartta**. Jos lomakkeessa on **Client grant type**, valitse **Client Credentials**. Jätä **Single-page application (SPA)** -valinta pois päältä. Valitse voimassaoloaika (**Expiry date**) tai halutessasi **Never expire** ja vahvista tällöin lomakkeen edellyttämä hyväksyntä. Paina **Create** / **Create client**.<br><br>
5. **Kopioi molemmat arvot:** Tallenna **Client ID** ja **Client Secret** turvallisesti ennen ikkunan sulkemista. Secret näytetään vain luotaessa. Jos se katoaa, luo uusi OAuth-asiakas ja kopioi sen molemmat arvot.<br><br>
6. **Syötä arvot KalaKarttaan:** Avaa **Valikko -> Taustakartta** ja paina **Sentinel-2 ilmakuva**- tai **Sentinel-1 tutkakuva** -rivin avainkuvaketta. Liitä arvot **Aseta Copernicus Client ID ja secret** -ikkunan vastaaviin kenttiin ja paina **Tallenna Copernicus-tunnukset**.

KalaKarttaan syötetään luodut Client ID ja Client Secret, ei tilin sähköpostia ja salasanaa. Tunnukset säilytetään laitteessa, ja yksi tunnuspari avaa molemmat Copernicus-karttapohjat. Jos valitsit määräajan, uusi tunnukset sen umpeuduttua.

Kuvalliset palveluntarjoajan ohjeet: <a href="https://documentation.dataspace.copernicus.eu/Registration.html">tilin rekisteröinti</a> ja <a href="https://documentation.dataspace.copernicus.eu/APIs/SentinelHub/Overview/Authentication.html#registering-oauth-client">Client ID:n ja Client Secretin luominen</a>.

### Copernicus-kuvien ajankohdan valinta

**Sentinel-2 ilmakuva** -kartan **Kuvauspäivä ja pilvisyys** -asetuksissa voit valita päivämäärän sekä suurimman hyväksyttävän pilvisyyden. **Sentinel-1 tutkakuva** -kartan **Kuvauspäivä**-asetuksessa valitaan vain päivämäärä; pilvisyys ei rajoita tutkakuvien hakua. Päivämäärävalinta on yhteinen molemmille Copernicus-kartoille, ja pilvisyysraja koskee vain Sentinel-2-kuvia.

Kummallekin kartalle etsitään kartan keskikohdan alueelta valitun päivän uusinta sopivaa kuvaa tai sitä edeltävää kuvaa. Jos päivää ei valita, käytetään uusinta saatavilla olevaa kuvaa. Kartalla näkyvä kuvauspäivä kertoo satelliittikuvan ajankohdan, ei kartan käyttöpäivää. Kuva-asetukset voi avata myös painamalla kartalla näkyvää kuvauspäivää.

**Valitse kuvauspäivä** -kalenterissa piste merkitsee päivää, jolta löytyy satelliittikuva kartan keskikohdan alueelta. Sentinel-2:n merkinnät huomioivat valitun enimmäispilvisyyden. Saatavuus haetaan kuukausi kerrallaan Copernicuksen metatiedoista lataamatta kuvia. Kuukautta ja vuotta voi vaihtaa kalenterin yläreunasta. Voit valita myös päivän, jolla ei ole merkintää: silloin etsitään aiempaa sopivaa kuvaa. Jos saatavuushaku epäonnistuu, kalenteri kertoo siitä ja tarjoaa uuden yrityksen; päivämäärän voi silti valita.

Satelliittikuvan haun ja latauksen aikana kuvauspäivän paikalla näkyy matala, liikkuva latauspalkki. Kuvauspäivä palaa näkyviin latauksen valmistuttua. Myös latauspalkkia painamalla voit avata kuva-asetukset.

Voit vaihtaa karttapohjan lennossa suoraan karttanäkymästä, jos olet valinnut vähintään kaksi käytettävissä olevaa karttapohjaa **Pikavalinta**-sarakkeesta.

### Tutkakuvan hyödyntäminen vesistöillä

Sentinel-1-tutkakuva täydentää Sentinel-2-ilmakuvaa etenkin pilvisellä säällä ja pimeään vuodenaikaan. Vertaa saman alueen eri päivien kuvia ja etsi muutoksia:

- **Jäätilanne ja talven kulkuolosuhteet:** Voit seurata jäätymisen ja jäiden lähdön etenemistä sekä etsiä sulapaikkoja, jäärajoja ja suuria railoja tai röykkyisiä alueita. Tasaisen ja rikkonaisen jään tutkavaste voi erota, mutta jään pinnan sileyttä voi arvioida vain suuntaa antavasti: myös jään alapinta, rakenne ja märkä lumi vaikuttavat kuvaan.
- **Tuulen vaikutus vedenpintaan:** Tyyni, sileä vesi palauttaa yleensä vähän tutkasignaalia, tuulen karhentama pinta enemmän. Erot voivat auttaa hahmottamaan kuvaushetken tuulensuojaisia ja aallokkoisia alueita. Kuvasta ei saa suoraan tuulen nopeutta tai nykyistä tuulitilannetta.
- **Tulvat ja vesialueen laajuus:** Eri päivien kuvista voi havaita rannoille levinnyttä tulvavettä ja rantaviivan muutoksia. Kasvillisuus ja aallokko vaikeuttavat tulkintaa.
- **Alukset ja pintakalvot:** Suuret alukset voivat erottua voimakkaina heijastuksina. Öljy tai luonnolliset pintakalvot voivat vaimentaa vedenpinnan pieniä aaltoja ja erottua ympäristöään heikommin heijastavina alueina. Pelkkä kuva ei varmista öljypäästöä. Katso <a href="https://www.esa.int/ESA_Multimedia/Images/2002/10/Corsica_ASAR_MERIS_-_26_June_2002">ESA:n esimerkki pintakalvoista</a>.

KalaKartan **VV - decibel gamma0** -harmaasävyesityksessä ei ole yksiselitteistä sävyä vedelle, sileälle jäälle tai röykkyjäälle. Tutkavasteen erot näkyvät kirkkauseroina; eri kuvaussuunnatkin voivat muuttaa niitä. Käyttökohteista lisää: <a href="https://www.esa.int/ESA_Multimedia/Videos/2014/03/Safer_seas_with_Sentinel-1">ESA: meri, tuuli ja jää</a>, <a href="https://mwbs2018.esa.int/agenda/">ESA: vesialueiden ja tulvien tutkakartoitus</a> ja <a href="https://tc.copernicus.org/articles/18/869/2024/">tutkimus järvijään tutkavasteesta</a>.

**Näin vertaat jääolosuhteita kahdesta kuvasta:**

1. Valitse **Sentinel-2 ilmakuva** ja etsi mahdollisimman tuore, pilvetön kuva. Tarkastele lumen ja jääpeitteen rajoja, avovettä ja näkyviä railoja. Lumeton jääkin voi näyttää tummalta.<br><br>
2. Vaihda samasta kohdasta **Sentinel-1 tutkakuvaan** ja valitse mahdollisimman lähellä samaa ajankohtaa otettu kuva. Vertaa samoja rajoja ja poikkeavia alueita. Tarkista kummankin kartan näyttämä todellinen kuvauspäivä: yhteinen päivämäärävalinta voi tuottaa eri päivien kuvat.<br><br>
3. Vertaa myös aiempiin kuviin ja kuvauspäivien säähän. Esimerkiksi ilmakuvassa erottuva jääraja ja samassa kohdassa muuttuva tutkavaste tukevat tulkintaa jääpeitteen muutoksesta. Tumma tai heikosti heijastava alue voi kuitenkin olla tyyntä vettä, sileää uutta jäätä tai sulavaa pintaa.

**Kuvat eivät kerro jään kantavuutta tai luotettavasti sen paksuutta, lumen määrää tai kulkukelpoisuutta.** Pienet railot ja heikot kohdat voivat jäädä näkymättä. Käytä kuvia retken ennakkosuunnitteluun ja varmista jääolosuhteet paikallisista havainnoista ja paikan päällä. Taustatietoa kuvien yhteiskäytöstä: <a href="https://land.copernicus.eu/en/products/water-bodies/water-and-ice-cover-raster-20-m-60-m-europe-daily">Copernicuksen Sentinel-1- ja Sentinel-2-havaintoihin perustuva jääpeitteen seuranta</a>.

Mittausasemien jää- ja lumitiedot löydät kohdasta **Valikko -> Yleiset -> Jäähavainnot**.

## 2. Kalapisteen lisääminen

Lisää kalapiste painamalla kartan oikeassa alakulmassa olevaa **+**-painiketta. Tämä avaa Lisää merkintä -ikkunan:
- **Laji:** Valitse kalalaji kuvakkeesta. Jos lajia ei ole listalla, voit valita "Muu kalalaji" tai lisätä uusia lajeja **Valikko -> Kalalajit -> Muokkaa kalalajeja** -valikosta.
- **Tapahtuma:** Valitse oliko kyseessä saatu kala, karkuutus, varma tärppi, epävarma tärppi vai seurio.
- **Paino ja pituus:** Voit syöttää ne suoraan pikalistaan tai jättää tyhjäksi.
- **Lisää tarkemmat tiedot:** Tästä painikkeesta pääset täyttämään laajemmat tiedot (esim. viehe, syvyys, sää).

Piste tallentuu aina kartan keskipisteen (tähtäimen) kohdalle.

Voit myös painaa **+**-painiketta pitkään (noin yhden sekunnin), jolloin kala- ja paikkapisteet piilotetaan kartalta. Toista pitkä painallus palauttaa pisteet. Piilotus on vain karttanäkymän esitystapa: se ei muuta valittua suodatusta, suodattimien tuloksia tai tallennettuja tietoja. Jos pisteet ovat piilossa, lyhyt **+**-painallus palauttaa ne.

## 3. Muun paikan lisääminen

Voit tallentaa myös muita kiinnostavia kohteita kuten kiviä, matalikkoja, veneenlaskupaikkoja tai laavuja:<br><br>

1. Paina **+**-painiketta.<br><br>
2. Valitse alhaalta **"Muu paikka"**.<br><br>
3. Valitse haluamasi kohdetyyppi (esim. Kivi tai Veneramppi).<br><br>
4. Voit antaa kohteelle nimen.<br><br>

## 4. Pisteiden tarkastelu ja muokkaus

Klikkaa kartalla olevaa kuvaketta nähdäksesi sen tiedot.
- **Kalapiste:** Näyttää lajin, painon, pituuden, ajan ja tärkeimmät säätiedot.
- **Muu paikka:** Näyttää tyypin ja nimen.

Klikkaamalla tiedot-ikkunaa aukeaa muokkausnäkymä, jossa voit:
- Muuttaa kaikkia tallennettuja tietoja.
- Poistaa pisteen.
- **Meriveden korkeus:** Suomen merialueilla sijaitsevalle kalapisteelle näytetään meriveden korkeus, jos se on saatavilla, sekä sen kehityskäyrä, jos näytteitä on. Muokkausnäkymässä voit tarvittaessa syöttää tai muuttaa arvon itse kentässä **Meriveden korkeus (MW)**.
- **Media:** Voit liittää pisteeseen kuvia, äänitteitä ja videoita. Media voidaan myös yhdistää automaattisesti, jos se on tallennettu 5 metrin etäisyydellä ja 1 sekunnin aikaikkunalla pisteen tallennushetkestä. Liitetyt mediatiedostot näkyvät pisteen tiedot -dialogissa.

## 5. Tiedon suodatus

Voit suodattaa kartalla näkyviä pisteitä **Valikko -> Tiedon suodatus** -valikosta.<br><br>

Suodatusmahdollisuuksia ovat mm.:
- **Aika:** Kiinteä aikaväli tai vuosittain toistuva jakso (esim. "kaikki toukokuun saaliit eri vuosilta").
- **Kellonaika:** Esim. vain iltasyönnin saaliit.
- **Kalalaji tai paikan tyyppi.**
- **Sääolosuhteet:** Ilmanpaine, veden lämpötila ja tuulen suunta.
- **Meriveden korkeus:** Voit rajata saaliita saantihetken meriveden korkeuden minimi- ja maksimiarvolla (cm suhteessa MW:hen).
- **Meriveden kehitys:** Voit suodattaa meriveden korkeuden nousevan, tasaisen tai laskevan muutoksen sekä valita, kääntyykö kehitys alaspäin, ei selvästi vai ylöspäin. Oletusrajat ovat 1 cm/h korkeuden muutokselle ja 3 cm/h muutoksen kääntymiselle; rajoja voi muuttaa **Kehittäjäasetukset**-valikossa.
- **Tuulen suunta:** Voit määrittää sektorin (asteet min-max) 
- **Vapaa teksti:** Etsii tekstiä lisätiedoista tai muistiinpanoista.
- **Aluerajaus:** Voit rajata suodatuksen vain tietylle kartta-alueelle. Paina "Rajaa alue kartalta", rajaa haluamasi alue ja vahvista valinta.

Suodatus on voimassa, kunnes se nollataan (Poista suodattimet). Aktiivinen suodatus näkyy kartan yläreunassa tekstinä.

Jäähavaintojen ja Virtaamien asemien ikärajan valitset niiden omasta **myös vanhat** -ruudusta (luku 6).

## 6. Sää, jäähavainnot ja virtaamat

### Sääasetukset ja automaattinen haku

Sovellus hakee oletuksena säätiedot automaattisesti lähimmiltä sääasemilta, kun lisäät kalapisteen. Haun voi kytkeä pois kohdasta **Valikko -> Yleiset -> Sää -> Säädatan automaattinen haku**. Erillinen puuttuvien säätietojen päivitys täydentää jo tallennettujen pisteiden tietoja.
- **Sääasemat:** Tiedot haetaan usein usealta lähimmältä asemalta (max. 300 km säteeltä kalapisteestä) parhaan tarkkuuden saavuttamiseksi.
- **Sää-näkymä:** Näet sääennusteen lämpötiloineen, pilvisyys- ja sade-ennusteineen sekä tuulitietoineen. Ilmanpaineesta ja Suomen merialueille sijoittuvista pisteistä myös meriveden korkeudesta voidaan näyttää kehityskäyrä ja ennuste.
- **Meriveden korkeus:** Sovellus tarkistaa pisteen sijainnin ja hakee korkeustiedon Suomen merialueilla sijaitseville pisteille. Sisävesille tai maalle sitä ei haeta. Arvo haetaan lähimmältä havaintoja tarjoavalta mareografiasemalta. Korkeus ilmoitetaan senttimetreinä suhteessa teoreettiseen keskiveteen (MW), joka on vertailutaso: esimerkiksi **+22 cm** tarkoittaa 22 cm keskiveden yläpuolella ja **−22 cm** sen alapuolella.
- **Puuttuvien tietojen automaattinen päivitys:** Kun otat **Päivitä puuttuvat säätiedot automaattisesti** -asetuksen käyttöön, sovellus tarkistaa sovellukseen palattaessa, onko pisteillä puuttuvia säätietoja. Tarkistus tehdään asetetun päivitysvälin mukaan (oletus 6 tuntia). Se hakee sääarvojen lisäksi puuttuvat paine- ja meriveden korkeustiedot sekä niiden historiatiedot. Yhdellä automaattikerralla käsitellään enintään 500 pistettä.
- **Puuttuvien tietojen haku:** Voit käynnistää saman päivityksen takautuvasti **Päivitä puuttuvat säätiedot** -toiminnolla. Päivitys hakee myös puuttuvat meriveden korkeustiedot. Automaattisen päivitysvälin voi muuttaa **Kehittäjäasetukset**-valikossa.

### Jäähavainnot ja jokivesien virtaamat

Avaa **Valikko -> Yleiset -> Jäähavainnot** tai **Virtaamat**. Havainnot haetaan Syken avoimesta palvelusta verkkoyhteydellä; API-avainta ei tarvita.

- **Avaus:** Näkymä valitsee kartan tähtäintä lähimmän suodatuksen salliman aseman ja keskittää kartan sille. Otsikon alla näkyvät aseman nimi sekä viimeisimmän havainnon päivä ja arvo.
- **Asemien suodatus:** Oletuksena mukana ovat asemat, joilla on alle kaksi vuotta vanhoja havaintoja. **Muut havaintopaikat (☐ myös vanhat)** -otsikon valintaruutu tuo mukaan vanhemmatkin asemat. Valinta muistetaan erikseen kummallekin näkymälle, myös seuraavalla avauskerralla.
- **Aseman vaihto:** Valintalistassa näkyvät muut asemat 300 km:n säteellä avoimesta asemasta, lähimmät ensin. Etäisyys lasketaan avoimesta asemasta. Valinta vaihtaa kuvaajan ja keskittää kartan uudelle asemalle.
- **Kuvaajan selaus:** Aikaikkuna on kaksi kuukautta. Vedä oikealle vanhempiin ja vasemmalle uudempiin havaintoihin; kuvaaja seuraa sormea. Vanhempia havaintoja haetaan tarvittaessa lisää. Yli sekunnin kestävässä haussa näkyy latausilmaisin.
- **Puuttuvat arvot:** Harmaa katkoviiva tarkoittaa puuttuvan mittauksen yli arvioitua eli interpoloitua osuutta. Pitkien katkojen yli käyrää ei yhdistetä. Mitattu nolla on eri asia kuin puuttuva mittaus.

**Jäähavainnot:** Aluksi ladataan enintään 10 havaintopäivää. Kuvaajassa näkyvät asemalta saatavat jää-, lumi- ja vesimittaukset senttimetreinä, esimerkiksi kokonaispaksuus ja teräsjään paksuus. Värien selitteet ovat kuvaajan alla; kokonaispaksuuden viiva on muita paksumpi. Vedenpinnan lukeman nollataso on jään alapinta. Heikko jää näkyy kolmiona.

**Virtaamat:** Aluksi ladataan 60 uusinta havaintoa. Virtaaman yksikkö on m³/s (kuutiometriä sekunnissa), ja pystyakseli skaalautuu havaintojen mukaan.

## 7. Kalalajien hallinta

Voit muokata kalalajeja kohdasta **Valikko -> Kalalajit**.
- **Muokkaa lajeja:** Voit vaihtaa lajien järjestystä sovelluksen valintalistoissa ja asettaa rajat "pienelle", "suurelle" ja "jättiläiselle" kalalle.
- **Omat ikonit:** Voit lisätä lajin eri kokoisille kaloille oman kuvan puhelimesi galleriasta. Kuvan maksimikoko on 1536 x 1024 pikseliä, sen pitää olla png-muotoinen. Kuvan taustan kannattaa olla läpinäkyvä (transparent).
- **Lajin lisäys:** Voit myös lisätä kokonaan uusia kalalajeja ja määritellä niille omat ikonit.
- **Omien kalalajien export** Voit tuoda ja viedä omien kalalajiesi tiedot JSON-muodossa. Tiedoissa viedään myös mahdolliset omat ikonit binäärimuodossa.

## 8. Pisteiden tuonti ja vienti (Export/Import)

Voit viedä ja tuoda pisteitä, reittejä, mediaa ja kalapäiväkirjasivuja JSON-muodossa (**Valikko -> Tiedonsiirto**).
- **Vie kaikki tiedot:** Tallentaa sovelluksen kaiken datan (pisteet, reitit, kalapäiväkirjasivut, mediatiedostojen linkitykset ja asetukset) yhteen tiedostoon.
- **Karttapohjat:** Karttapalvelujen karttakuvat eivät sisälly vientiin. Norjan kartat ladataan Kartverketin palvelusta käytön aikana.
- **Jää- ja virtaamahavainnot:** Syken palvelusta haettavat havainnot eivät sisälly vientiin.
- **Tuo kaikki tiedot:** Palauttaa kaikki sovelluksen tiedot, myös kalapäiväkirjasivut, tiedostosta.
- **Poista kaikki tiedot:** Tyhjentää kaikki sovelluksen tiedot, mukaan lukien pisteet, reitit, mediat, kalapäiväkirjan ja asetukset.
- **Vie kalapisteet ja muut pisteet:** Tallentaa kaikki kalapisteet ja muut merkit tiedostoon.
- **Vie suodatetut pisteet:** Jos suodatus on päällä, voit halutessasi viedä vain ne pisteet, jotka näkyvät parhaillaan kartalla.
- **Tuo kalapisteet ja muut pisteet:** Lukee pisteet tiedostosta.
- **Vie kalastussessiot:** Tallentaa kaikki kalastussessiot ja niiden reittipisteet tiedostoon.
- **Tuo kalastussessiot:** Lukee sessiot ja reitit tiedostosta.
- **Poista kalastussessiot:** Tyhjentää kaikki tallennetut reittitiedot sovelluksesta.
- **Duplikaatit:** Tuonnin yhteydessä sovellus tarkistaa päällekkäisyydet. Pisteet katsotaan samoiksi, jos niiden etäisyys on **enintään 2 metriä**. Voit valita ohitetaanko duplikaatit, korvataanko vanhat vai tuodaanko kaikki. Reittien osalta tuodaan toistaiseksi kaikki sessiot uusina.
- **Infopallo (i):** Tiedonsiirto-valikon yläreunassa on infopainike, josta näet yksityiskohtaiset tilastot sovelluksen sisältämästä datasta (sessiot, pisteet, päiväkirjasivut, mediatiedostot) ja käytetystä tallennustilasta.

## 9. Yhteenveto ja reissumuistiinpanot

- **Yhteenveto:** **Valikko -> Yhteenveto** näyttää tilastot saaliistasi valitulta ajalta (esim. kpl-määrät ja suurimmat kalat). Tietoa voidaan suodattaa myös kalastajan mukaan, esim. jos halutaan nähdä erikseen Esan ja Vesan saaliit viikonlopun ajalta. Voit kopioida yhteenvedon tekstimuodossa leikepöydälle (Kopioi teksti -painike) jaettavaksi eteenpäin.
- **Näytä kartalla:** Voit tarkastella yhteenvedon sisältämiä pisteitä suoraan kartalla painamalla karttakuvaketta.
- **Kopioi:** Voit kopioida yhteenvedon tekstin leikepöydälle painamalla kopiointikuvaketta.

## 10. Yleiset asetukset

Yleisistä asetuksista voit:

- Avata **Sään**, **Jäähavainnot** ja **Virtaamat** (luku 6).
- Määrittää **oletuskalastajan**, joka asetetaan automaattisesti uusiin saaliisiin. Kalastajatietoa voidaan käytää myöhemmin suodatus- ja yhteenveto-toimintojen rajaamiseen.
- Kytkeä päälle/pois **mittaustyökalut**. Tämän valinnan alta voit valita näytetäänkö kartalla mittakaavajana ja/tai mittaustyökalu-painike.
- Kytkeä päälle/pois **oletuskalastaja** kartan oikeassa alareunassa.
- Valita keskitetäänkö kartta käynnistyksessä tai sovellukseen palattaessa automaattisesti omaan sijaintiisi. Tämä on testatusti kätevää vesillä, jos halutaan lisätä kala puhelimen ollessa taskussa näyttö pois päältä. Automaattinen kohdistus tehdään vain, kun sijaintipalvelu on päällä ja sovellus saa GPS-sijainnin, jonka tarkkuus on enintään 30 metriä, yleensä 10 sekunnin kuluessa. Verkkosijaintia, vanhaa GPS-sijaintia tai liian epätarkkaa sijaintia ei käytetä automaattiseen kohdistukseen. Jos käyttäjä liikuttaa karttaa odotuksen aikana, automaattinen kohdistus perutaan.
- Määrittää puhuvan kellon asetukset sekä käynnistää ja pysäyttää sen.

## 11. Karttapohjan pikavalinta

Pikavalinnan avulla voit vaihtaa karttapohjaa nopeasti suoraan karttanäkymästä ilman asetuksiin menemistä.

- Mene kohtaan **Valikko -> Taustakartta** ja valitse haluamasi karttapohjat **Pikavalinta**-sarakkeesta.
- Norgeskartin maasto- ja rasterimerikartan voi valita pikavalintaan heti ilman tunnuksia, esimerkiksi Norjan kalareissua varten. Pikavalinnat ovat aluksi pois päältä. Vaihtaminen säilyttää kartan sijainnin.
- Kun pikavalintaan on valittu vähintään kaksi käytettävissä olevaa karttapohjaa, kartan vasempaan yläreunaan ilmestyy karttavalinnan pikakuvake. Painiketta klikkaamalla karttapohja vaihtuu seuraavaan valittuun vaihtoehtoon.
- Pikavalinta poistuu näkyvistä, jos käytettävissä olevia valittuja karttapohjia on vähemmän kuin kaksi. MML:n kartat ovat mukana vain, jos olet asettanut toimivan API-avaimen, ja molemmat Copernicus-kartat vain, jos yhteiset tunnukset on asetettu.

## 12. Mittaustyökalu

Mittaustyökalulla voit mitata etäisyyksiä ja reittien pituuksia suoraan kartalta. Työkalu on käytettävissä, kun se on kytketty päälle Yleisistä asetuksista Mittaustyökalut-sivulta.
- **Aloitus:** Paina kartan oikeassa yläreunassa olevaa mittaustyökalu-painiketta (nuppineula-ikoni). Kartan keskellä (tähtäimen kohdalla) on tällöin aloituspiste.
- **Reittipisteiden lisäys:** Siirrä karttaa niin, että tähtäin on haluamassasi kohdassa ja paina mittauspainiketta lyhyesti. Pisteeseen tulee punainen nuppineula ja näet etäisyyden edellisestä pisteestä sekä koko reitin pituuden ruudun yläreunassa.
- **Pisteen poisto:** Voit poistaa viimeisimmän lisätyn pisteen mittauspainikkeen alapuolella olevalla "Undo"-painikkeella.
- **Nollaus:** Voit nollata mittauksen painamalla mittauspainiketta pitkään (n. 1 sekunti). Kaikki mittauspisteet ja reitti häviävät kartalta.

## 13. Kalastussessiot

Kalastussessiot mahdollistavat kuljetun reitin tallentamisen automaattisesti taustalla ja reittitiedon keräämisen.

- **Käyttö taustalla:** Voit siirtyä toiseen sovellukseen tai sammuttaa näytön. Jätä kalastussession ilmoitus näkyviin ja lopeta tallennus aina sovelluksen omalla **Lopeta tallennus** -toiminnolla.
- **Akunhallinta:** Jos puhelin tarjoaa KalaKartalle akun käytön asetusta, valitse sovellukselle **Rajoittamaton** tai salli taustakäyttö. Androidin **Pakota lopetus** sekä laitteen asetusten tai valmistajan työkalun **Pysäytä aktiiviset sovellukset** voivat keskeyttää tallennuksen.
- **Sijaintilupa:** Salli sijainnin käyttö myös taustalla ja pidä sijaintipalvelu päällä koko session ajan. Jos sijainti poistetaan käytöstä, sovellus päättää session viimeiseen turvallisesti tallennettavaan tilaan.
- **Prosessin palautuminen:** Jos Android vapauttaa muistia ja käynnistää palvelun myöhemmin uudelleen, sovellus yrittää jatkaa samaa keskeneräistä sessiota. Jos jatkettava sessio ei ole yksiselitteinen, sovellus kysyy käyttäjältä, mitä keskeneräisille sessioille tehdään.
- **Tallennusvälit:** Jos olet paikallasi, seuraava reittipiste voidaan tallentaa enintään 300 sekunnin kuluttua. Tämä on akun säästämiseksi tarkoituksellista.

- **Tallennuksen aloitus:** **Valikko -> Kalastussessiot -> Aloita tallennus**. Kun tallennus on käynnissä, kartan vasemmassa yläkulmassa näkyy REC-teksti. Tallennuksen aloitus on mahdollista vain, jos sijaintipalvelu on puhelimessa päällä.
- **Tallennuksen lopetus:** **Valikko -> Kalastussessiot -> Lopeta tallennus**.
- **Sessioiden tarkastelu:** Pääset selaamaan tallennettuja sessioita kohdasta **Valikko -> Kalastussessiot -> Hae kalastussessiot**.
- **Kalenteri:** Sessiot on järjestetty kalenteriin. Vaihda kuukautta ja vuotta suoraan kalenterin yläpuolisista valikoista tai selaa kuukausia nuolilla. Valinta päivittää kalenterin heti. Valitse päivä nähdäksesi kyseisen päivän sessiot.
- **Toistaminen:** Klikkaamalla sessiota näet sen keston, pituuden ja reittipisteiden määrän. Voit toistaa session kartalla painamalla **"Toista"**. Toiston käynnistys on manuaalinen. Toiston aikana voit säätää nopeutta (jopa 2880x), kelata reittiä eteen ja taaksepäin tai pysäyttää toiston haluamaasi kohtaan.
- **Muokkaus ja trimmaus:** Voit muokata session tietoja, kuten **kalastajan nimeä**, session editorissa. Trimmaustoiminnolla voit poistaa session alusta tai lopusta turhia siirtymiä (esim. siirtymä rannasta kalapaikalle).
- **Tallennusvälit:** Voit säätää reittipisteiden tallennusvälejä omassa dialogissaan. Sovellus pidentää tallennusväliä automaattisesti, jos pysyt paikallaan (etäisyys < 20 m) akun säästämiseksi.
- **Vienti ja tuonti:** Sessiot reitteineen voidaan viedä ja tuoda JSON-muodossa **Tiedonsiirto**-asetuksista.

## 14. Kalastetut alueet (Heat map)

Kalastetut alueet -toiminto (Heat map) visualisoi kartalla ne alueet, joissa olet viettänyt eniten aikaa kalastussessioiden aikana. Tämän toiminnon avulla voit verrata saamiasi saaliita alueella viettämääsi aikaan tai nähdä helposti, mitkä osat vesistöä ansaitsisivat vielä lisää tutkimista.

- **Käyttöönotto:** Voit kytkeä ominaisuuden päälle kohdasta **Valikko -> Kalastetut alueet -> Näytä kalastetut alueet**.
- **Näytä kalastetut alueet**: Tällä valinnalla tehdään kalastettujen alueiden heat map kartalla näkyväksi. 
- **Näytä kalastussessioiden reitit**: Tällä valinnalla tehdään kalastussessioiden reitit kartalla näkyväksi. 
- **Suodatus:** Voit valita, että kartalle valitut suodatusehdot pätevät myös heat mapiin ja/tai reittipisteisiin.
- **Pikavalinta:** Voit lisätä kartan yläreunaan painikkeen heat mapin nopeaa kytkemistä varten valitsemalla **"Näytä kalastettujen alueiden pikavalinta"**.
- **Konfigurointi:**
    - **Väri:** Voit vaihtaa heat mapin värin klikkaamalla väripalkkia (vaihtoehdot punainen, violetti, vihreä).<br><br>
    - **Ruudun koko:** Määrittää kuinka tarkasti alueet jaetaan (vaihtoehdot 50, 100, 300 ja 1000 metriä). Oletus on 300 metriä.<br><br>
    - **Laskentatapa:** Voit vaihtaa ruudun käyntikertojen laskentatapaa. Vaihtoehto **Reittipisteet + 3x sessiot** laskee jokaisesta ruudun reittipisteestä yhden pisteen ja jokaisesta ruudussa käyneestä sessiosta kolme pistettä. Säätämällä pistemäärän minimi- ja maksimiarvoja ruutua kohden voit määrittää, minkä pistemäärän tietty heat mapin värisävy vaatii.<br><br>
    - **Nopeussuodatus:** Voit suodattaa heat mapia reittipisteen nopeuden perusteella.<br><br>
    - **Siirtymäpisteet:** Voit valita, poistetaanko siirtymien (suuret nopeudet) kohdalta vain heat map -ruudut vai myös reittipisteet kartalta. Voit myös valita, kuinka suuri nopeus reittipisteessä tekee reittipisteestä siirtymäpisteeksi tulkittavan.<br><br>
- **Reittien lisäasetukset:** Avaa **Kalastetut alueet -> Reittien lisäasetukset** ja ota käyttöön **Häivytä vanhat reittiviivat**. Asetus näyttää uusimmat reitit täysin näkyvinä, häivyttää vanhempia reittejä vähitellen ja jättää aloitusrajan ylittäneet vanhat reitit piirtämättä. Asetuksen alla olevat arvot ilmoitetaan päivinä: vasemmanpuoleinen arvo kertoo, minkä iän jälkeen häivytys alkaa, ja oikeanpuoleinen, mihin asti reitti näkyy täysin.
- **Suorituskyky:** Jos kartan reittiviivojen piirtäminen hidastaa sovellusta, pienennä Reittien lisäasetuksissa häivytyksen aloitusrajaa. Tällöin kartalle piirretään vain uudemmat reitit ja vanhat jätetään kokonaan pois. Tarvittaessa rajaa dataa myös **Tiedon suodatus** -asetuksen aika- tai aluerajauksella. Sovellus rajoittaa lisäksi näytettävien heat map -ruutujen ja reittipisteiden enimmäismäärää; näitä rajoja voi muuttaa **Kehittäjäasetukset**-valikosta.

## 15. Puhuva kello

Puhuva kello on toiminnallisuus, joka kertoo kellonajan ja muita tietoja ääneen, jotta sinun ei tarvitse katsoa puhelinta kalastuksen aikana. Toiminto vaatii käyttäjältä luvan lähettää ilmoituksia.<br><br>

- **Käyttöönotto:** Pääset puhuvan kellon asetuksiin ja statussivulle **Valikko -> Yleiset -> Puhuva kello**.
- **Toiminnot:** Sovellus voi ilmoittaa kellonajan lisäksi auringon nousu- ja laskuajat, sääennusteen sekä akun varauksen.
- **Asetukset:** Voit määrittää kellonajan ilmoitusvälin, auringon nousu- ja laskuajoista ilmoittamisen, sääennusteiden asetukset sekä vakiopuhuttelun. Voit myös valita, onko kello automaattisesti päällä kalastussession ollessa käynnissä.
- **Äänenhallinta:** Sovellus vaimentaa automaattisesti muun musiikin tai puheen ilmoituksen ajaksi.
- **Status:** Dialogin otsikon alla näet kellon nykyisen tilan ja seuraavan ilmoitusajan.

## 16. Kalapäiväkirja

Kalapäiväkirja löytyy kohdasta **Valikko -> Kalapäiväkirja**. Se on erillinen muistiinpano-osio saalismerkinnöistä ja kalastussessioista koostuville reissukuvauksille.

- **Kalenterin käyttö:** Kalenterissa päivä, jolla on vähintään yksi päiväkirjasivu, merkitään erillisellä ilmaisimella. Vaihda kuukautta ja vuotta suoraan kalenterin yläpuolisista valikoista tai selaa kuukausia nuolilla. Valinta päivittää kalenterin heti. Valitse päivä nähdäksesi sitä koskevat sivut. Koko näkymää voi vierittää myös vaakasuuntaisessa näyttötilassa.
- **Uusi sivu:** Valitse **Lisää päiväkirjasivu**, valitse päivämäärä ja syötä paikka, kalastustapa, saalis ja kertomus. Valitsemalla **Usean päivän merkintä** voit antaa sivulle myös loppupäivämäärän.
- **Tekstin generointi:** **Saalis**-kentän **Generoi** muodostaa yhteenvedon valitun aikavälin saaliista. **Kertomus**-kentän **Generoi** muodostaa yhteenvedon samalla aikavälillä tallennetuista kalastussessioista. Voit muokata muodostettua tekstiä ennen tallentamista.
- **Media:** Päiväkirjasivulle voi liittää kuvia, äänitteitä ja videoita. Kalenterinäkymässä kortin avaaminen näyttää sivun tiedot ja siihen liittyvän median.
- **Sivujen käsittely:** Avaa sivu napauttamalla sen laatikkoa. Jos samalle päivälle osuu useita sivuja, otsikossa näytetään sivunumero, esimerkiksi `14.9.2026 (sivu 2) - Laru`. Sivun valikosta voit muokata tai poistaa sivun.
- **Sivujen selaaminen.** Pyyhkäise avattua sivua selaustilassa **vasemmalle** avataksesi uudemman merkinnän ja **oikealle** avataksesi vanhemman. Saman päivän sisällä vanha sivu sulkeutuu ja uusi avautuu. Jos päivä vaihtuu, kalenteri valitsee uuden sivun päivän ja näyttää tarvittaessa oikean kuukauden. Näkymä vierii tarvittaessa avatun sivun kohdalle. Hakutuloksesta pyyhkäisy avaa seuraavan sivun kalenterinäkymään koko päiväkirjan aikajärjestyksessä.
- **Haku:** Kirjoita hakusana kenttään **Hae päiväkirjasivuista** ja paina **Hae** tai näppäimistön hakupainiketta. Haku kohdistuu päivämäärään, paikkaan, kalastustapaan, saaliiseen ja kertomukseen. Haku ei käynnisty jokaisella näppäimenpainalluksella.
- **Hakusäännöt:** Haku ei huomioi kirjainkokoa ja löytää osittaisia osumia. Useampi sana tarkoittaa, että jokaisen sanan pitää löytyä jostain haettavasta kentästä. Päivämäärän voi antaa muodossa `15.9.2026` tai pelkkänä vuotena, kuten `2026`; monipäiväinen sivu löytyy, jos päivä osuu sen aikavälille. Kalalajisanasto tunnistaa myös yleisiä taivutusmuotoja ja yhdyssanoja, joten esimerkiksi `hauki` löytää tekstin `hauenkalastus`.

Kalapäiväkirjasivut voidaan viedä ja tuoda JSON-muodossa **Valikko -> Tiedonsiirto** -valikon **Vie kalapäiväkirja**- ja **Tuo kalapäiväkirja**-toiminnoilla.
