# Virtaamahavainnot

Lähde: [Syken Hydrologiarajapinta 1.2](https://rajapinnat.ymparisto.fi/api/Hydrologiarajapinta/1.2/).

- Asemat: `Paikka`, `Suure_Id eq 2`. Sivutus 500 aseman erissä.
- Havainnot: `Virtaama`, asema `Paikka_Id`, havaintoaika `Aika`, arvo `Arvo` m³/s.
- Desimaaliluku voi saapua JSON-merkkijonona. Puuttuva arvo säilytetään erillään mitatusta nollasta.
- Näkymä lataa aluksi 60 havaintoa; vanhempia haetaan 90 havainnon erissä yksiselitteisellä `Aika lt` -rajalla ja yhdellä lisärivillä seuraavan sivun tunnistamiseen.
- Kuvaajan aikaikkuna on kaksi kalenterikuukautta. Oikealle vetäminen näyttää vanhempia havaintoja.
- Lyhyet puuttuvat välit piirretään harmaalla katkoviivalla. Yli 14 päivän katkoksia ei yhdistetä eikä havaintosarjan päihin ekstrapoloida arvoja.
- Asemien kahden vuoden suodatus ja vuorokauden välimuisti ovat yhteiset toteutukset jäähavaintojen kanssa. Tallennetut valinnat ja välimuistit ovat erilliset.
- Verkkohaut suoritetaan taustalla; latausspinneri ilmestyy sekunnin jälkeen. Sulkeminen peruu näkymän haut.

Rajapintatarkistus 28.11.2026: 711 rekisteröityä virtaama-asemaa ja 440 asemaa, joilla oli alle kaksi vuotta vanha havainto. Asemat voivat sisältää myös lopetettuja havaintosarjoja. Tarkistettiin myös uusimpien havaintojen JSON-esitysmuoto ja vanhempien havaintojen päiväysrajaan perustuva sivutus.

Tarkistuksen voi toistaa komennolla `python tools/audit_ice_observations.py --check-flow`. Se lukee asemat ja tuoreen saatavuuden sekä kokeilee havaintojen sivutusta lataamatta koko virtaamahistoriaa.
