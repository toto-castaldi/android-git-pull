# SPIKE-001 — JGit su una cartella scelta dall'utente su API 37

- **Date:** 2026-12-01
- **Outcome:** Positive — con il permesso `MANAGE_EXTERNAL_STORAGE` JGit clona e fa pull con `java.io.File` in qualsiasi cartella dello storage condiviso, e i file sono leggibili da altre app; decisione in [ADR-001](../adr/ADR-001-accesso-cartelle-storage-condiviso.md).
- **Requirements:** REQ-REPO-002, REQ-SYNC-001

## Questions

1. Quali modi di accesso (SAF con `DocumentFile`, `MANAGE_EXTERNAL_STORAGE`, cartelle media/`Documents`, altro) permettono a JGit di clonare e fare pull, con quali permessi e limiti?
2. Per l'opzione raccomandata: come si sceglie la cartella, come si conserva l'accesso tra i riavvii e che impatto ha sulla pubblicazione dell'APK?
3. La raccomandazione funziona sul Pixel di riferimento con un clone e un pull reali di un repository pubblico, con i file leggibili da un'altra app?

## Setup delle prove

- Pixel 11 Pro, Android 17 (API 37), raggiunto con `adb` wireless via Tailscale; JGit `7.8.1.202611041320-r` (ultima su Maven Central il 2026-12-01; la versione definitiva è decisa da SPIKE-002), build debug senza R8.
- App esplorativa fuori dal repository (progetto Gradle nello scratchpad dell'agente, non unito), con due flavor e `applicationId` distinti da quelli dell'app e di SPIKE-002:
  - `com.totocastaldi.android.gitpull.spike001` ("writer"): `INTERNET` e `MANAGE_EXTERNAL_STORAGE` dichiarati; esegue clone, pull, reset e prove di scrittura su comando `adb shell am start ... --es op <op> --es path <percorso>`, e scrive l'esito in un log privato (`run-as ... cat files/log.txt`).
  - `com.totocastaldi.android.gitpull.spike001.reader` ("reader"): solo `INTERNET`; simula un'altra app (editor, app di note) che legge i file con un percorso o via SAF.
- Il permesso "tutti i file" è concesso e revocato con `adb shell appops set <package> MANAGE_EXTERNAL_STORAGE allow|default`, equivalente all'interruttore in Impostazioni.
- Remoto: `https://github.com/toto-castaldi/android-git-pull` (pubblico). Il pull è provato riportando la copia locale tre commit indietro (`reset --hard HEAD~3`) e facendo un pull reale in fast-forward dal remoto; in quella fase su `main` non c'erano commit nuovi da prendere.

## Findings

### 1. Modi di accesso, permessi e limiti

| Modo | Permessi | Clone e pull con JGit | Leggibile da altre app | Esito |
| ---- | -------- | --------------------- | ---------------------- | ----- |
| `MANAGE_EXTERNAL_STORAGE` + `java.io.File` | `MANAGE_EXTERNAL_STORAGE`, concesso dall'utente | Sì, in qualsiasi cartella dello storage condiviso (provato in `/storage/emulated/0/SpikeGit001/repo`, cartella di primo livello) | Sì | Raccomandato |
| Scoped storage senza permessi (`Documents/`, `Download/`) + `java.io.File` | Nessuno | Sì, solo sotto `Documents/` e `Download/` e solo su file creati dall'app | Sì, via SAF o con i permessi dell'altra app | Possibile ma fragile |
| SAF (`ACTION_OPEN_DOCUMENT_TREE`, `DocumentFile`) | Nessuno, concessione per URI | No: JGit non lavora su URI `content://` e la concessione non apre il percorso del file | Sì | Solo come "mirror", sconsigliato |
| Cartella esterna privata (`Android/data/<package>`) | Nessuno | Non provata a fondo: senza `getExternalFilesDir()` la cartella non esiste e JGit non la crea | No, neanche via SAF (da API 30) | Escluso |

Prove sul Pixel (log dell'app esplorativa):

- **Scoped storage, senza permessi** (`manage=false`): `mkdirs` e scrittura di una cartella con il punto (`.probe/x`, come `.git`) riescono in `Documents/spike001-scoped` e in `Download/spike001`; clone in `Documents/spike001-scoped/repo` riuscito in 8,4 s (HEAD `fbc630f`), poi `reset --hard HEAD~3` e pull `FF_ONLY` riuscito (`3b9bd13 -> fbc630f`, stato pulito). In una cartella di primo livello (`/storage/emulated/0/SpikeGit001`) `mkdirs` fallisce (`ENOENT`): senza permessi si scrive solo sotto le cartelle standard.
- **`MANAGE_EXTERNAL_STORAGE`** (`manage=true`): clone in `/storage/emulated/0/SpikeGit001/repo` riuscito in 6,3 s; pull e altre prove in §3.
- **Cartella esterna privata:** `Creating directories for .../Android/data/<package>/files/repo/.git failed`.
- **SAF:** dopo che il reader ha ricevuto con il selettore la concessione sull'albero `primary:Documents/spike001-scoped/repo`, la lettura con il percorso dello stesso `README.md` dà ancora `EACCES`: la concessione SAF vale solo per gli URI `content://`, non per i percorsi che JGit usa.
- **Altra app senza permessi** (reader, `manage=false`): con un percorso vede le cartelle ma non i file (`README.md: open failed: EACCES`), sia in `Documents/` sia nella cartella di primo livello; da API 33 `READ_EXTERNAL_STORAGE` non copre più i file non media. Un'altra app legge quindi i file via SAF (come fanno file manager ed editor) o con il proprio permesso "tutti i file".

Limiti dello scoped storage senza permessi, che lo escludono come scelta:

- solo `Documents/` e `Download/` (e le cartelle media per i soli tipi media), niente selettore di cartelle libero;
- l'app vede con i percorsi solo i file di cui è proprietaria nel MediaStore. Provato: il reader ha creato via SAF `note-other-app.md` nella copia locale in `Documents/`; il writer senza permesso riportava `STATUS clean=true untracked=[]` e il suo `clean` non poteva cancellarlo; concesso il permesso, lo stesso stato è diventato `clean=false`. Quindi senza permesso `git status`, il controllo delle modifiche di `solo fast-forward` e la pulizia di `sovrascrivi con il remoto` sono silenziosamente sbagliati;
- un file già dell'app e modificato in place da un'altra app via SAF resta dell'app: il writer senza permesso lo vede modificato (`modified=[README.md]`) e `sovrascrivi con il remoto` lo ripristina (provato);
- secondo la documentazione la proprietà si perde disinstallando l'app, quindi dopo una reinstallazione la copia locale non sarebbe più aggiornabile; non provato sul Pixel (la disinstallazione via `adb` è andata in timeout per la connessione instabile).

Limiti del mirror SAF (repository nello storage privato, working tree ricopiato con `DocumentFile`): spazio doppio, una chiamata IPC per ogni file, logica di sincronizzazione propria, e soprattutto non vede le modifiche locali fatte da altre app, quindi non può garantire `solo fast-forward` né `sovrascrivi con il remoto` (`docs/design/invariants.md`).

### 2. Opzione raccomandata: scelta della cartella, riavvii, pubblicazione

- **Scelta della cartella:** selettore di sistema `ACTION_OPEN_DOCUMENT_TREE`. L'albero restituito ha un document ID `primary:<percorso>`, convertito in `Environment.getExternalStorageDirectory()/<percorso>`; sul Pixel il selettore ha restituito l'albero di `SpikeGit001/repo` e la conversione dà `/storage/emulated/0/SpikeGit001/repo`. Si salva il percorso, non l'URI; alberi di altri volumi o provider (document ID senza `primary:`) e cartelle sotto `Android/data` o `Android/obb` vanno rifiutati.
- **Accesso tra i riavvii:** `MANAGE_EXTERNAL_STORAGE` è un'operazione di app-ops concessa dall'utente in "Accesso a tutti i file"; resta tra i riavvii e gli aggiornamenti dell'APK e si perde solo se l'utente la revoca o disinstalla l'app. L'app controlla `Environment.isExternalStorageManager()` all'avvio e prima di ogni operazione, e se manca apre `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` con `package:<applicationId>`. Il riavvio del telefono non è stato provato (Pixel condiviso con SPIKE-002 e connessione instabile); è provato il riavvio del processo dell'app.
- **Pubblicazione:** nessun impatto sull'APK firmato distribuito su GitHub Releases: il permesso si attiva dalle impostazioni anche per un'app installata a mano. Google Play limita `MANAGE_EXTERNAL_STORAGE` ad app la cui funzione principale richiede l'accesso a tutti i file, con una dichiarazione da approvare: una futura pubblicazione sullo store, fuori scope, andrebbe ridiscussa.

### 3. Prova sul Pixel di riferimento

Provato il 2026-12-01 sul Pixel 11 Pro (API 37) con il writer con `MANAGE_EXTERNAL_STORAGE` concesso e la cartella di primo livello `/storage/emulated/0/SpikeGit001/repo`:

1. **Clone reale** di `https://github.com/toto-castaldi/android-git-pull.git`: `CLONE OK head=fbc630f... ms=6348`, working tree completo con `.git`.
2. **Pull reale:** `REWIND head=3b9bd13...` (tre commit indietro) e pull `FF_ONLY` dal remoto: `PULL ok=true merge=Fast-forward 3b9bd13... -> fbc630f...`, stato pulito. Ripetuto dopo `am force-stop` del processo, con lo stesso esito: il permesso resta senza nessuna azione dell'app. Su `main` del remoto non c'erano commit nuovi durante la prova (`git ls-remote` dà ancora `fbc630f`); il pull di un commit davvero nuovo resta un controllo manuale da fare dopo il prossimo merge.
3. **Lettura da un'altra app:** il reader, senza permessi, ha scelto la cartella con il selettore di sistema ("Usa questa cartella", "Consenti") e ha letto via SAF l'elenco dei file (`.git`, `README.md`, `app`, `docs`, …) e la prima riga di `README.md` (`# android-git-pull`). Con un percorso diretto lo stesso reader ottiene `EACCES`, come atteso.
4. **File modificato da un'altra app:** il reader ha modificato `README.md` via SAF; il writer lo vede (`STATUS clean=false modified=[README.md]`) e `sovrascrivi con il remoto` (fetch, `reset --hard origin/main`, clean) lo ripristina: `RESET-REMOTE head=fbc630f... clean=true`.
5. **Selettore → percorso:** l'URI restituito `content://com.android.externalstorage.documents/tree/primary%3ASpikeGit001%2Frepo` ha document ID `primary:SpikeGit001/repo`, convertito in `/storage/emulated/0/SpikeGit001/repo`.

Durante le prove il telefono ha perso più volte la rete (`adb` bloccato, una volta `TransportException: connection failed` da JGit, poi riuscito al nuovo tentativo); non dipende dall'accesso alle cartelle.

## Limits, costs and risks

- `MANAGE_EXTERNAL_STORAGE` dà accesso a tutto lo storage condiviso: l'app deve limitarsi alle cartelle configurate, e l'utente deve fidarsi dell'app (open source, nessuna rete oltre ai remoti).
- Le politiche di Google Play sul permesso (consultate il 2026-12-01) possono cambiare; non riguardano la distribuzione su GitHub Releases.
- Prestazioni: clone del repository del progetto (circa 120 file) in 6–8 s, sia con il permesso sia senza; non sono stati provati repository grandi.
- JGit su Android senza `user.home` valido: nell'app esplorativa `user.home` è stato impostato alla cartella privata dell'app; la configurazione di JGit su Android è materia di SPIKE-002.

## Recommendations

- Decisione registrata in [ADR-001](../adr/ADR-001-accesso-cartelle-storage-condiviso.md): `MANAGE_EXTERNAL_STORAGE` con `java.io.File`, cartella scelta con `ACTION_OPEN_DOCUMENT_TREE` e salvata come percorso. Design aggiornato in `docs/design/integrations.md`, `security.md` e `README.md`.
- US-001 (aggiunta di un repository) introduce il permesso nel manifest, il flusso per chiederlo e la conversione dell'albero in percorso, con il rifiuto degli alberi non supportati; US-002 e US-003 controllano il permesso prima di clone e pull.
- I test strumentali che toccano le cartelle concedono il permesso con `adb shell appops set <package> MANAGE_EXTERNAL_STORAGE allow`.

## Sources

- Android Developers, "Manage all files on a storage device": https://developer.android.com/training/data-storage/manage-all-files
- Android Developers, "Access documents and other files from shared storage" (SAF): https://developer.android.com/training/data-storage/shared/documents-files
- Android Developers, "Storage updates in Android 11" (scoped storage, accesso diretto ai percorsi): https://developer.android.com/about/versions/11/privacy/storage
- Google Play Console Help, "Use of All files access (MANAGE_EXTERNAL_STORAGE) permission": https://support.google.com/googleplay/android-developer/answer/10467955
