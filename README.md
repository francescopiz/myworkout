# MyWorkout

Applicazione Android **ad uso strettamente personale** per il tracciamento degli allenamenti, progettata per essere essenziale, immediata durante l'uso in palestra e con un **basso impatto sui consumi energetici del telefono**.

> Nota: l'app è pensata e ottimizzata per il mio dispositivo principale (**Samsung Galaxy S25 Ultra** — `arm64-v8a`, Android 15+/API 35+, lingua italiana).

## Scelte progettuali e batteria

- **Tema True Black OLED puro** (`#000000`) per ridurre al minimo il consumo del pannello AMOLED.
- **Zero permessi** nel manifest (`INTERNET`, notifiche, vibrazione e servizi in background assenti).
- **Nessun timer in background**, polling o wake lock.
- **Dipendenze ridotte al minimo**: nessuna libreria di icone esterne (vector drawable XML locali), nessun DataStore (`SharedPreferences` per l'unica preferenza `weightStepKg`), grafici leggeri disegnati su `Canvas` senza animazioni.
- **Calcoli fuori dal Main Thread**: aggregazioni di report e riepiloghi storici vengono eseguiti su `Dispatchers.Default` / `Dispatchers.IO`.
- **APK release compatto** (`~2,7 MB`) con R8 full mode, shrinking delle risorse, `abiFilters = arm64-v8a` e `localeFilters = it`.

## Funzionalità principali

- Gestione di **piani**, **schede** (giorni) e **catalogo esercizi** con override per singola serie.
- **Schermata Oggi** con rotazione automatica del prossimo giorno e avanzamento settimanale.
- **Sessione attiva** pensata per l'uso con una mano:
  - stepper rapidi inline (`-` / `+`) per carico, ripetizioni e tempo;
  - chip contestuale **"Applica a Sx–Sy"** per propagare i valori alle serie successive non completate;
  - riepilogo dell'ultima sessione, delta e PR caricati una sola volta all'apertura.
- **Report e storico** con statistiche rapide, costanza sulle ultime 4 settimane, confronto tra sessioni e grafici di progressione.
- **Backup locale** esportabile/importabile in JSON (con compatibilità verso i backup v1) e storico esportabile in CSV.

## Build e test

```bash
# Test unitari
./gradlew testDebugUnitTest

# Build release (R8 + shrinking)
./gradlew assembleRelease

# Installazione su dispositivo collegato
./gradlew installDebug
```

> Nota: con `org.gradle.parallel=true` attivo, esegui `testDebugUnitTest` e `assembleRelease` in due comandi separati per evitare accessi concorrenti di KSP allo schema Room esportato.
