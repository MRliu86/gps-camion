# GPS Camion

Applicazione Android gratuita e open source per pianificare i viaggi in
camion: percorso, traffico, pause e riposi secondo il Regolamento
(CE) 561/2006, soste lungo il tragitto e navigazione con indicazioni
vocali in italiano.

Creata da **Leonardagoro Formato**.

## Screenshot

<p>
  <img src="docs/screenshots/1-traffico.png" width="220" alt="Mappa con traffico TomTom colorato">
  <img src="docs/screenshots/2-percorso-avvisi.png" width="220" alt="Percorso calcolato con avviso lavori">
  <img src="docs/screenshots/3-dettaglio-traffico.png" width="220" alt="Dettaglio strade colorate in base al traffico">
</p>

## Funzioni

- Mappa a tutto schermo stile navigatore: dopo il calcolo restano solo
  menu **⋮**, lente **🔍** per riaprire la ricerca e indicazioni in basso
- Percorso camion con profilo veicolo (dimensioni, peso, assi, Euro)
- Traffico reale colorato sulla mappa e sul percorso, con avvisi per
  incidenti, code, rallentamenti, lavori e chiusure: distanza e ritardo
  stimato, anche a voce
- Navigazione interna con GPS, velocità, km restanti, orario di arrivo,
  guida residua e voce femminile italiana (se disponibile sul telefono)
- Pianificazione in avanti dall'orario di partenza e a ritroso
  dall'orario di consegna/scarico
- Pause e riposi Regolamento 561/2006: 45 minuti oppure 15+30, guida
  giornaliera 9/10 ore, riposo 11/9 ore, con luogo di sosta consigliato
  e pulsante per raggiungerlo
- Soste lungo il percorso: aree di sosta, parcheggi, distributori e
  trattorie, con servizi noti (docce, sorveglianza, illuminazione)
- Lettura bolla di consegna e scontrino tachigrafo da foto (OCR)
- Preferiti, Casa/Lavoro, ingressi affidabili salvati sul telefono
- Android Auto (schermate semplificate: navigazione, pause, destinazioni)
- Tema chiaro/scuro, carattere e dimensione testo regolabili
- Nessuna pubblicità, nessun account: i dati restano sul telefono

## Chiavi API personali (opzionali ma consigliate)

L'app funziona anche senza chiavi, con routing gratuito non specifico
per camion. Per le funzioni complete inserisci in **Impostazioni** le
tue chiavi personali, che restano salvate solo sul tuo telefono:

- **TomTom** (consigliata): percorso camion + traffico reale colorato e
  avvisi. La chiave gratuita si crea su https://my.tomtom.com
- **HERE** oppure **OpenRouteService**: alternative per il percorso camion
- **Google Places** (opzionale): foto, descrizioni e recensioni di
  trattorie e parcheggi dentro l'app. Senza chiave restano i pulsanti
  per aprire Google Maps e TripAdvisor

Le quote gratuite e i costi dei fornitori dipendono dai loro piani:
controlla sempre le condizioni sul sito del fornitore.

**Guida dettagliata passo-passo** (chiave TomTom, chiave Google Places,
installazione e Android Auto con AAEnabler): vedi [GUIDA.md](GUIDA.md)
oppure la [guida sul sito](https://mrliu86.github.io/gps-camion/guida.html).
In breve TomTom: account gratuito su my.tomtom.com (niente carta),
**Keys → API & SDK Keys → My first API key** oppure **Create Key**
"GPS Camion" con **Routing + Traffic**; poi in app
**Impostazioni → Codice API navigazione → TomTom**, incolla la chiave,
lascia attivo **Usa traffico**, **Salva** e **Verifica impostazione
API**. Non condividere mai la chiave con nessuno.

## Installazione

1. Scarica `GPS-Camion-v0.4.apk` dall'ultima
   [Release](https://github.com/MRliu86/gps-camion/releases/latest).
2. Aprilo sul telefono e consenti l'installazione da questa origine se
   Android lo chiede: è normale per le app fuori dal Play Store.
   Google Play Protect può mostrare un avviso perché l'app non arriva
   dal Play Store.
3. Concedi il permesso di posizione precisa quando avvii la navigazione.

Requisiti: Android 7.0 o superiore.

## Limiti importanti

- GPS Camion è uno strumento di supporto: **non sostituisce la
  segnaletica stradale, le prescrizioni locali e un navigatore
  professionale**. Verifica sempre divieti, altezze, pesi, ZTL e
  chiusure prima di partire e durante il viaggio.
- Senza chiave TomTom/HERE/OpenRouteService il percorso è calcolato con
  routing gratuito non specifico per mezzi pesanti.
- Traffico, tempi e avvisi dipendono dai dati dei fornitori e possono
  essere incompleti o in ritardo.
- Pause e riposi sono calcolati sulle regole generali del Regolamento
  561/2006: deroghe, riposi settimanali e casi particolari vanno
  verificati con la tua azienda o un consulente.
- Foto e recensioni delle soste richiedono la chiave Google Places;
  servizi come docce e sicurezza sono mostrati solo se noti nelle fonti.
- Le mappe offline non sono incluse: serve connessione per mappe,
  percorso e traffico.

## Privacy

Nessun account, nessuna pubblicità, nessun tracciamento dello
sviluppatore. Profilo, preferiti, impostazioni e chiavi API restano sul
dispositivo. Le ricerche di luoghi e percorsi inviano coordinate e
testi cercati ai fornitori scelti (TomTom, HERE, OpenRouteService,
OpenStreetMap e servizi collegati, Google Places se attivi la chiave).
Dettagli nella [privacy policy](docs/privacy.html).

## Novità v0.4

Traffico TomTom colorato con avvisi incidenti/code/lavori/chiusure,
mappa a tutto schermo dopo il calcolo con menu ⋮ e lente 🔍, GPS nativo
Android con richiesta permessi e ripresa automatica, indicazioni in
basso sempre leggibili, schermata iniziale con firma dell'autore.

## Licenza

MIT — vedi [LICENSE](LICENSE). Componenti di terze parti (Leaflet,
font Pinyon Script, dati e tile dei fornitori) restano soggetti alle
rispettive licenze: vedi la cartella `licenses/` e le attribuzioni
mostrate sulla mappa.
