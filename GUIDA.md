# Guida GPS Camion passo-passo

Guida per utenti non tecnici: chiave TomTom gratuita, chiave Google
Places facoltativa, installazione e Android Auto.

> **Regola d'oro per le chiavi API:** una chiave è come una password.
> Non inviarla in chat, non pubblicarla, non metterla in screenshot.
> Inseriscila solo dentro GPS Camion sul tuo telefono. Se la condividi
> per sbaglio, cancellala dal sito del fornitore e creane una nuova.

## 1. Chiave TomTom gratuita (percorso camion + traffico)

Serve per: percorso calcolato per camion, strade colorate in base al
traffico, avvisi di incidenti, code, lavori e chiusure.

### Ottenere la chiave

1. Apri **https://my.tomtom.com** dal telefono o dal computer.
2. Registrati gratis con la tua email e crea una password; conferma
   l'email se TomTom lo chiede. **Non serve carta di credito.**
3. Una volta dentro, nel menu a sinistra apri **Keys**, poi
   **API & SDK Keys**.
4. Cerca **My first API key**: per i nuovi account gratuiti TomTom la
   crea già. Se c'è, copiala con il pulsante di copia.
5. Se non c'è, premi **Create Key**, chiamala `GPS Camion`, seleziona i
   prodotti **Routing** e **Traffic**, poi premi **Create** e copia la
   chiave.
6. Non incollarla in chat o in messaggi: tienila negli appunti solo il
   tempo di metterla nell'app.

### Inserirla in GPS Camion

1. Apri GPS Camion e tocca l'ingranaggio **Impostazioni ⚙️**.
2. Nella sezione **Codice API navigazione** scegli
   **TomTom — truck routing + traffico**.
3. Incolla la chiave nel campo **Codice / chiave API**.
4. Lascia attiva la casella **Usa traffico quando il fornitore lo
   supporta**.
5. Premi **Salva codice API**.
6. Premi **Verifica impostazione API**: deve dirti che percorso camion
   e tile traffico rispondono. Se segnala chiave non valida o prodotto
   Traffic non abilitato, ricontrolla di aver copiato tutta la chiave e
   che Routing e Traffic siano attivi sulla chiave.
7. Torna alla mappa, calcola un percorso: il traffico colorato si
   accende da solo; il pulsante 🚦 lo accende e spegne a mano.

### Costi e limiti gratuiti

Al 30 dicembre 2026 la pagina prezzi ufficiale TomTom
(https://docs.tomtom.com/pricing) indica richieste gratuite ogni mese
per API, senza carta di credito, tra cui **20.000 richieste Routing**
e **200.000 tile traffico** (flusso e incidenti) al mese. Per un uso
personale è normalmente più che sufficiente e il costo resta **0 €**.
Oltre la quota gratuita le richieste possono essere bloccate finché
non aggiungi credito prepagato. Quote e prezzi possono cambiare:
controlla sempre la pagina ufficiale prima di affidarti a questi numeri.

## 2. Chiave Google Places (foto e recensioni soste, facoltativa)

Serve solo per vedere **dentro l'app** foto, descrizioni, voto e
recensioni di trattorie e parcheggi. Senza chiave l'app funziona lo
stesso: toccando una sosta puoi aprire gratis **Google Maps** o, per le
trattorie, **TripAdvisor**.

### Ottenere la chiave

1. Apri **Google Cloud Console** (https://console.cloud.google.com) con
   il tuo account Google.
2. Crea un nuovo progetto e chiamalo `GPS Camion`.
3. Attiva la **fatturazione (billing)** sul progetto: Google la richiede
   anche per usare la quota gratuita, di solito con una carta. Senza
   fatturazione attiva la chiave non funziona.
4. Nel menu vai su **API e servizi → Libreria**, cerca
   **Places API (New)** e premi **Abilita**. Attenzione: deve essere la
   versione "New", non quella vecchia.
5. Vai su **Google Maps Platform → Chiavi e credenziali** (oppure
   **API e servizi → Credenziali**) e crea una **chiave API**.
6. Apri la chiave appena creata e **limitala alla sola Places API
   (New)** nelle restrizioni API: così, anche se qualcuno la trovasse,
   non potrebbe usarla per altri servizi Google a tue spese.
7. Copia la chiave senza condividerla con nessuno.

### Proteggerti dai costi

1. In Google Cloud imposta un **avviso di budget** (Fatturazione →
   Budget e avvisi), per esempio a 1 €: Google ti avvisa via email se
   la spesa si avvicina.
2. Se vuoi, imposta anche un **limite di quota** giornaliero per Places
   API (New) in API e servizi → Places API (New) → Quote.

### Inserirla in GPS Camion

1. Apri **Impostazioni ⚙️** in GPS Camion.
2. Incolla la chiave nel campo **Chiave Google Places** e salva.
3. Calcola un percorso e apri **Soste**: le prime schede si arricchiscono
   con foto e recensioni Google; le altre quando le apri.

### Costi e limiti gratuiti

Al 30 dicembre 2026 Google prevede una quota gratuita mensile per tipo
di richiesta: per i dati più ricchi usati dall'app (recensioni, foto)
la quota è di **1.000 richieste gratuite al mese** per ciascuna
categoria, poi si paga a consumo (per esempio circa 25 USD ogni 1.000
richieste con recensioni e 7 USD ogni 1.000 foto, prezzi di listino
globali). Per un uso personale normale si resta di solito a **0 €**, ma
la fatturazione deve essere attiva e oltre quota Google addebita:
budget alert e limite di quota sono caldamente consigliati. Prezzi e
quote possono cambiare: verifica su
https://developers.google.com/maps/billing-and-pricing/pricing

## 3. Installazione e Android Auto

### Installare l'app

1. Scarica `GPS-Camion-v0.4.apk` dall'ultima Release GitHub.
2. Aprilo sul telefono. Se Android chiede il permesso di installare da
   questa origine, concedilo: è normale fuori dal Play Store. Anche
   Google Play Protect può mostrare un avviso perché l'app non arriva
   dal Play Store: scegli **Analizza l'app** oppure **Installa senza
   analizzare**.
3. Al primo avvio della navigazione concedi la **posizione precisa**
   ("Consenti solo mentre l'app è in uso" va bene).

### Vederla in Android Auto

GPS Camion contiene il supporto Android Auto (categoria navigazione).
Collega il telefono all'auto con cavo o wireless e cerca l'icona
**GPS Camion** tra le app di Android Auto.

**Se non compare, è normale per le app installate da APK:** Google
mostra in auto solo le app di navigazione installate da fonti fidate
come il Play Store; l'opzione "sorgenti sconosciute" di Android Auto
non vale per questo tipo di app. La via ufficiale sarebbe la
pubblicazione sul Play Store.

In alternativa, molti utenti usano **AAEnabler**, un'app di terze parti
che rende visibili in Android Auto le app installate manualmente:

1. Installa AAEnabler **solo da una fonte affidabile** (sito/repository
   ufficiale del progetto), mai da siti di APK a caso.
2. Aprila e cerca **GPS Camion** (`it.leonardagoro.gpscamion`) nella
   lista: deve indicare che i metadati Android Auto sono rilevati
   ("Android Auto metadata detected").
3. Selezionala e premi il pulsante di installazione/abilitazione
   (**Install app** / enable) e conferma le richieste di sistema.
4. Riavvia Android Auto: scollega e ricollega il telefono, oppure
   riavvia l'auto/infotainment.
5. Apri Android Auto e verifica che compaia l'icona **GPS Camion**;
   aprila e controlla menu, navigazione, pause e destinazioni.
6. Dopo ogni aggiornamento di GPS Camion potrebbe servire ripetere
   l'abilitazione in AAEnabler, soprattutto se cambia il nome del
   pacchetto.

**Avvisi onesti su AAEnabler:** è uno strumento non ufficiale, non
supportato da Google; può smettere di funzionare dopo aggiornamenti di
Android Auto, del telefono o dell'auto, e va usato a proprio rischio.
Non concedere permessi che non capisci e non usarlo per app di cui non
ti fidi. Le schermate in auto sono semplificate (indicazioni, km,
arrivo, pause, destinazioni): la mappa completa resta sul telefono.
Non manipolare il telefono mentre guidi.
