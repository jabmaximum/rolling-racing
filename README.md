# Rolling Racing 🏁

Gioco da tavolo di corse a turni in pixel art ispirata ai 16 bit. Quattro auto, 1–4 giocatori sullo stesso tablet, avversari CPU, tre circuiti, 1–3 giri, audio sintetizzato e interfaccia italiana/inglese. Il gioco usa un Canvas HTML5 e Web Audio, contenuti locali e un contenitore Android nativo. Non richiede connessione a Internet per giocare.

## Come ottenere l'APK senza Android Studio

1. **Estrai lo ZIP nella cartella del tuo repository GitHub**. La radice del repository deve contenere direttamente `settings.gradle`, `build.gradle`, `app/` e la cartella nascosta `.github/`. Se il repository contiene già un progetto, controlla prima di sostituirne eventuali file con lo stesso nome.
2. Fai commit e push di tutti i file, compreso `.github/workflows/build-apk.yml`. Se usi Git da terminale, dalla radice del repository:
   ```bash
   git add -A
   git commit -m "Add Rolling Racing Android game"
   git push
   ```
3. Su GitHub apri **Actions → Rolling Racing - Build APK**. Il workflow parte automaticamente al push. Se necessario, puoi avviarlo dalla voce **Run workflow**.
4. Attendi che il workflow risulti completato con successo. Apri la relativa esecuzione e, nella sezione **Artifacts**, scarica **Rolling-Racing-APK**.
5. Il download di GitHub è uno ZIP contenente `Rolling-Racing.apk`. Estrai l'APK, trasferiscilo sul tablet e aprilo per installarlo. Se Android lo richiede, consenti l'installazione da quella specifica app di gestione file.

La build GitHub usa Java 17, Android SDK 35, Gradle 8.9 e Android Gradle Plugin 8.7.3. Genera un APK debug firmato automaticamente, adatto all'installazione personale; non è un pacchetto firmato per la pubblicazione su Play Store. Se una successiva build debug ha una firma diversa, Android potrebbe chiedere di disinstallare la versione precedente prima di installarla.

## Giocare

- Nel menu scegli il circuito, da 1 a 4 piloti umani, i nomi e da 1 a 3 giri. Gli altri piloti sono controllati automaticamente.
- Premi **IN PISTA**. Dopo il semaforo, premi **VAI!** al tuo turno; seleziona il turbo prima del dado se desideri raddoppiare il movimento.
- L'auto segue automaticamente le caselle. In caso di gabbiano, scegli il bersaglio fra i rivali. Il pulsante di pausa consente di riprendere, ricominciare o tornare al menu.
- La musica si può disattivare. La prima interazione attiva l'audio, come previsto dalle regole di riproduzione dei browser/WebView.

## Circuiti

| Circuito | Passaggi per giro | Caselle fisiche | Oggetti a inizio gara |
|---|---:|---:|---|
| PONZA | 20 (6 + 4 + 6 + 4) | 20 | 2 macchie, 1 gabbiano, 2 taniche |
| GOLDSTONE | 26 (8 + 5 + 8 + 5) | 25 | 3 macchie, 2 gabbiani, 3 taniche |
| SUORA | 37 | 35 | 4 macchie, 3 gabbiani, 4 taniche |

Goldstone ha una casella condivisa fra i due rettilinei; Suora ha due incroci condivisi. Le auto seguono il proprio tragitto senza scegliere deviazioni.

### Interpretazioni delle regole

- La tanica si raccoglie soltanto terminando il tiro esattamente sulla sua casella, come indicato nella sezione dettagliata del brief.
- Nuove macchie e una tanica compaiono quando il leader comincia un nuovo giro. Gli oggetti precedenti non raccolti restano sulla pista. La partenza è mantenuta libera dagli oggetti.
- Una carica turbo usata si ricostituisce al terzo turno successivo del pilota, al passaggio dalla partenza o raccogliendo la benzina.
- In una catena di incidenti ciascuna auto coinvolta termina il movimento forzato; ogni auto può essere innescata una sola volta nella stessa catena, per evitare una sequenza infinita. Ogni gabbiano può colpire una sola volta per turno.
- La classifica è ordinata per avanzamento complessivo sul percorso; in caso di parità perfetta si usa l'ordine iniziale dei colori.
- I piloti umani sono i primi colori nell'ordine giallo, rosso, blu, verde; le restanti auto sono CPU.
- Il pubblico Ponza fornito contiene sei sagome in pose miste, non dodici sprite a coppie: l'animazione combina le pose originali con movimento delle braccia e bandierine. Il gabbiano usa i tre fotogrammi originali.

## Risorse e nuove piste

Tutti i 15 PNG Ponza forniti sono conservati **byte per byte** in:
`app/src/main/assets/art/ponza/`. Gli sfondi incorporati in alcuni sprite sono mascherati durante la visualizzazione del gioco, senza modificare i file originali.

Goldstone e Suora sono già giocabili con paesaggi, vetture, spalti, elementi animati e premi graficamente distinti, creati dal renderer pixel art del gioco. Le immagini personalizzate di queste piste non erano incluse nell'archivio Ponza e possono essere integrate in un secondo momento.

Il file `app/src/main/assets/art-manifest.js` contiene le risorse suddivise per circuito. Per sostituire le risorse programmatiche, crea le cartelle `art/goldstone/` e/o `art/suora/`, aggiungi i PNG e registra le corrispondenti voci nel manifest. Il renderer gestisce i nomi `sfondo`, `asfalto`, `auto_gialla`, `auto_rossa`, `auto_blu`, `auto_verde`, `tribuna`, `pubblico` e `torre` senza cambiare la logica della gara. Gabbiano, olio e tanica sono risorse comuni del gioco.

## Struttura

- `engine.js` — circuito, caselle condivise, regole, oggetti, turbo, avanzamento e classifica.
- `game.js` — menu, turni, scelta bersaglio, avversari automatici, animazioni temporizzate, traduzioni e pausa.
- `graphics.js` — renderer Canvas, ombre, sprite, pubblico, semafori, bandiere e podio.
- `audio.js` — composizioni originali ed effetti sintetizzati con Web Audio.
- `art-manifest.js` — organizzazione delle risorse grafiche per pista.
- `app/src/main/java/it/rollingracing/game/MainActivity.java` — contenitore WebView Android a schermo intero, con comandi touch e risorse HTTPS locali.
- `.github/workflows/build-apk.yml` — compilazione automatica e caricamento dell'APK.

### Versione web facoltativa

I file web sono completi e senza librerie esterne. È possibile attivare GitHub Pages dalla radice del repository: `index.html` rinvia alla pagina del gioco. Il gioco deve essere aperto da un'origine HTTP/HTTPS (oppure dall'APK), perché alcuni browser bloccano la lettura dei pixel Canvas delle immagini aperte tramite URL `file://`.

## Compatibilità

Layout orizzontale ottimizzato per tablet, orientamento forzato in modalità landscape nell'APK, modalità adattiva sul web. Android 6.0 o successivo, con Android System WebView aggiornato.
