# Rolling Racing - Build APK da Samsung Chromebook

Questo progetto è pronto per compilare l'APK senza installare Android Studio sul Chromebook, usando **GitHub Actions** (gratuito, tutto da browser).

## Passaggi rapidi
1. Estrai questo file `.zip` sul Chromebook.
2. Vai su https://github.com e crea un nuovo repository (es. `rolling-racing`).
3. Clicca **uploading an existing file** e carica tutti i file e le cartelle estratti (mantenendo la struttura `.github/workflows/build-apk.yml`).
4. Vai nella scheda **Actions** del repository.
5. Attendi 2-3 minuti che il job `Build Rolling Racing APK` diventi verde.
6. Clicca sul job completato e scarica l'artifact `RollingRacing-debug-apk` (contiene `app-debug.apk`).
7. Copia `app-debug.apk` sul tablet Android e installalo (abilitando "Origini sconosciute" se richiesto).
