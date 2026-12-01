# ADR-001 — Accesso di JGit alle cartelle dello storage condiviso

- **State:** Accepted
- **Date:** 2026-12-01
- **Item:** SPIKE-001
- **Requirements:** REQ-REPO-002, REQ-SYNC-001, REQ-SYNC-002

## Context

JGit lavora solo su `java.io.File` (e `java.nio.file`), mentre su Android 17 (API 37) lo storage condiviso è a "scoped storage": un'app senza permessi speciali vede con i percorsi dei file solo ciò che ha creato lei, e solo sotto alcune cartelle standard; lo Storage Access Framework (SAF) dà invece URI `content://`, non percorsi. L'app deve clonare e aggiornare repository in cartelle scelte dall'utente, leggibili da altre app (editor, app di note), e la strategia `sovrascrivi con il remoto` deve poter sovrascrivere o cancellare anche file modificati o creati da quelle app. La distribuzione è solo l'APK su GitHub Releases, niente store. Le prove sono nel report di SPIKE-001 (`docs/spikes/SPIKE-001-jgit-cartella-utente.md`).

## Options considered

1. **SAF con `DocumentFile`** — nessun permesso speciale, cartella scelta con il selettore di sistema, accesso persistente con `takePersistableUriPermission`. Ma JGit non può lavorare su URI `content://`, e la concessione SAF non apre l'accesso al percorso del file. Resta solo un "mirror": repository nello storage privato e working tree ricopiato via SAF, che raddoppia lo spazio, è lento (una chiamata IPC per file) e non vede le modifiche locali fatte da altre app, quindi rompe il `solo fast-forward` (`invariants.md`).
2. **Scoped storage senza permessi (`Documents/`, `Download/`)** — JGit clona e fa pull con i percorsi dei file, senza permessi. Ma solo sotto `Documents/` e `Download/`, senza selettore di cartelle, e l'app vede solo i file di cui è proprietaria: un file creato da un'altra app nella copia locale è invisibile, quindi `git status`, il controllo di `solo fast-forward` e la pulizia di `sovrascrivi con il remoto` sono silenziosamente sbagliati (provato); secondo la documentazione, dopo una reinstallazione l'app perde la proprietà di tutti i file.
3. **Cartella privata dell'app su storage esterno (`Android/data/<package>`)** — nessun permesso, ma da API 30 le altre app non possono leggerla, neanche via SAF. Esclusa dal requisito.
4. **`MANAGE_EXTERNAL_STORAGE` ("Accesso a tutti i file") con `java.io.File`** — JGit lavora in qualsiasi cartella dello storage condiviso (tranne `Android/data` e `Android/obb`), su file di chiunque, e l'accesso non dipende dalla proprietà dei file né dalla reinstallazione. Richiede che l'utente attivi il permesso dalle impostazioni; Google Play lo limita a categorie di app precise, ma l'app non è pubblicata negli store.

## Decision

Opzione 4: l'app dichiara `MANAGE_EXTERNAL_STORAGE` e JGit lavora con `java.io.File` sul percorso della cartella scelta.

- **Scelta della cartella:** selettore di sistema `ACTION_OPEN_DOCUMENT_TREE`; l'URI dell'albero `primary:<percorso>` è convertito nel percorso `/storage/emulated/0/<percorso>` (`Environment.getExternalStorageDirectory()`), che è ciò che l'app salva nella configurazione. Si accettano solo alberi del volume primario; schede SD o provider non locali sono rifiutati con un messaggio. Non serve conservare il permesso SAF.
- **Accesso tra i riavvii:** il permesso è un'operazione di app-ops concessa dall'utente e resta tra i riavvii e gli aggiornamenti dell'app. A ogni avvio, e prima di ogni clone o pull, l'app controlla `Environment.isExternalStorageManager()`; se il permesso manca, chiede all'utente di attivarlo con `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` invece di avviare l'operazione.
- **Pubblicazione:** nessun impatto sull'APK distribuito su GitHub Releases; una futura pubblicazione su Google Play richiederebbe la dichiarazione del permesso e potrebbe non essere accettata, e andrebbe ridiscussa con un nuovo ADR.

## Consequences

- JGit si usa senza adattatori di filesystem; i test strumentali sulle cartelle richiedono il permesso concesso (`adb shell appops set <package> MANAGE_EXTERNAL_STORAGE allow`).
- Il manifest ha un permesso in più oltre a `INTERNET` (`security.md`), e l'app ha un flusso per chiederlo.
- L'app può leggere e scrivere tutto lo storage condiviso: il codice deve limitarsi alle cartelle dei repository configurati.
- Le altre app leggono i file con i loro mezzi (SAF o i loro permessi), indipendentemente da chi li ha creati.
