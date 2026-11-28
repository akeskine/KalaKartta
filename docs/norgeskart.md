# Norgeskartin karttapohjat

Tarkistettu 28.11.2026. Karttapalvelun tekninen saavutettavuus ja aineiston käyttöoikeus on tarkistettava erikseen.

## Käyttöön otetut kartat

- **Norgeskart.no maastokartta**: Kartverketin avoin WMTS, taso `topo`.
- **Norgeskart.no merikartta (rasteri)**: saman WMTS-palvelun `sjokartraster`. Tämä vastaa Norgeskartin rasterimerikarttavalintaa, ei pyydetyn esimerkkilinkin `nautical-background`-vektorikarttaa.

[Kartverketin palveludokumentaatio](https://cache.kartverket.no/) julkaisee karttatasot ja avaimettoman käyttöesimerkin. [Capabilities](https://cache.kartverket.no/v1/wmts/1.0.0/WMTSCapabilities.xml) ilmoittaa maksut ja pääsyrajoitukset puuttuviksi. KalaKartta käyttää osmdroidin kanssa yhteensopivaa `webmercator`-ruudukkoa (EPSG:3857), 256 pikselin PNG-kuvia ja tasoja 00–18. Esimerkkilinkin maastokartan UTM33-ruudukon sijaan käytetään saman `topo`-aineiston Web Mercator -esitystä.

URL: `https://cache.kartverket.no/v1/wmts/1.0.0/{layer}/default/webmercator/{matrix}/{row}/{column}.png`. WMTS-järjestys on rivi ennen saraketta. Molempien tasojen testitiilet palauttivat HTTP 200 ja `image/png` ilman tunnuksia.

## Lisenssi ja lähdemerkinnät

[Kartverketin käyttöehdot](https://www.kartverket.no/api-og-data/vilkar-for-bruk) sallivat avointen tuotteiden kaupallisen ja ei-kaupallisen käytön CC BY 4.0 -lisenssillä. Lähde on ilmoitettava muodossa © Kartverket, mahdollisuuksien mukaan linkitettynä. KalaKartta näyttää lähdelinkin kartalla, tiiviit lisenssitiedot Taustakartta-valinnassa ja käyttöehtolinkin käyttöohjeessa.

Tarkimpien maastokarttatasojen (ehdoissa zoom 12–20) Geovekst-aineistoa saa näyttää palvelusta sellaisenaan. Kopiointi ja muu käyttö edellyttävät erillistä lupaa oikeudenhaltijoilta. Karttoja näytetään karttapalvelusta; muutos ei lisää karttojen erillislatausta, vientiä tai uudelleenjakelua.

Merikartta merkitään kartalla, valinnassa ja ohjeessa tekstillä **Ei navigointikäyttöön**. Katso myös [Kartverketin rasterimerikartan tuotemäärittely](https://register.geonorge.no/data/documents/Produktspesifikasjoner_sjokart-raster-hovedkart_v1_produktspesifikasjon-kartverket-sj%C3%B8kart-raster-hovedkart-20210901_.pdf).

Rasterimerikartan tuleva saatavuus on epävarma: [Geodata ilmoittaa oman rasterimerikarttapalvelunsa päättyvän 12.1.2027](https://dokumentasjon.geodataonline.no/nyheter/2026/10/07/) ja kertoo taustalla Kartverketin rasterituotteiden alasajosta. Tämä ei yksilöi KalaKartan käyttämän Kartverketin WMTS-osoitteen sulkemispäivää. Käyttäjälle ei luvata jatkuvaa saatavuutta tai tiettyä päivitysväliä.

## Pois jätetyt pyydetyt aineistot

**Norge i bilder / ilmakuva:** [Geonorgen ajantasainen dokumentaatio](https://www.geonorge.no/nib) kertoo avointen WMTS-palvelujen sulkemisesta. Nykyiset palvelut tarvitsevat määräaikaisen tokenin ja käyttöoikeudellisen GeoID-käyttäjän. Käyttö on rajattu Norge digitalt -osapuolille ja käyttöoikeussopimuksen tehneille. Norgeskartin omaa tokenia ei saa tulkita KalaKartan käyttöoikeudeksi. Verkkosivun kuvaruutukaappausten salliminen ei ole lupa käyttää karttatiilirajapintaa.

**nautical-background:** [Norgeskartin nykyinen tyylimääritys](https://norgeskart.no/api/styles/nautisk-bakgrunnskart.json) yhdistää useita ulkopuolisia vektoritiili-, rasteri- ja nimistöpalveluja. Osa lähteistä vaatii palveluavaimen. [Kartverketin kuvaus uudesta Norgeskartista](https://kartverket.no/om-kartverket/nyheter/alle/2026/mars/norgeskart-i-ny-drakt) vahvistaa merikartan siirtyneen vektoritiiliin. Selvityksessä ei löytynyt vahvistettua avaimetonta käyttöoikeutta tälle kokonaisuudelle KalaKartassa. Verkkosivun palveluavaimia ei kopioida sovellukseen. Käyttöönotto edellyttää käyttöoikeuden selvittämistä ja vektorikartan piirron toteutusta.
