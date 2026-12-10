# AGENTS.md

## 0. Process

This project follows the shared process in [`docs/PROCESS.md`](docs/PROCESS.md); it says which files of `docs/process/` to read for each topic. Claude Code already has it in context through `CLAUDE.md` and does not read it again; other agents read it before doing any work.

This file contains only project-specific rules. Where it conflicts with `docs/PROCESS.md`, the process wins unless the deviation is listed in [Process overrides](#8-process-overrides).

At the start of every session run `python3 .agents/tools/backlog.py status`, then `show` for the relevant items. Read and change the backlog only through that CLI (`docs/PROCESS.md` §3).

## 1. Project

- **Name:** android-git-pull
- **Summary:** app Android nativa e open source (Apache-2.0), per uso personale, che clona e aggiorna con un tocco una lista di repository git HTTPS in cartelle dello storage condiviso, leggibili da altre app. Dispositivo di riferimento: Pixel 11 Pro.
- **Current version:** see `python3 .agents/tools/backlog.py status`.
- **Requirements:** `docs/requirements/` · **Design:** `docs/design/` (one file each, list them with `python3 .agents/tools/backlog.py docs`; read only those you need)

## 2. Language

- **Project language:** Italian
- Project content (`docs/PROCESS.md` §2) is written in the project language.
- User-facing messages of the app are in English (default) and Italian, in localizable Android string resources, never hard-coded (`REQ-NFR-002`).
- Code identifiers and code comments: English.

## 3. Scope

The scope of the current version is defined in `docs/requirements/README.md`. Do not implement anything listed there as out of scope without first updating requirements and backlog and agreeing the scope change with the user.

- L'app legge soltanto dal remoto: niente commit, push né altre scritture sul remoto.
- Solo HTTPS con token facoltativo: niente SSH, niente pull in background, niente cambio di branch.
- Niente pubblicazione negli store: la distribuzione è l'APK release firmato su GitHub Releases.

## 4. Stack and architecture

Unless a different decision is recorded in the backlog and in the technical design:

- Kotlin su Android (JDK 21); minSdk e targetSdk = API level del Pixel 11 Pro di riferimento, nel version catalog (`docs/design/configuration.md`)
- Gradle (Kotlin DSL) solo tramite il wrapper, dipendenze nel version catalog
- Jetpack Compose (Material 3); JGit per le operazioni git (versione nel version catalog, ADR-002)
- Nessun database: configurazione nello storage privato dell'app, token cifrati con una chiave dell'Android Keystore, copie di lavoro nelle cartelle scelte dall'utente (accesso con `MANAGE_EXTERNAL_STORAGE`, ADR-001)
- JUnit (test unitari JVM), test strumentali Android sul dispositivo
- Runtime locale: Pixel 11 Pro (API 37) collegato via USB con il debug USB di `adb` (dettagli in `docs/design/configuration.md`)

Architecture and module boundaries: moduli `app` (interfaccia, configurazione, Keystore) e `git` (JGit, strategie di pull, esiti tipizzati); `git` non dipende da `app`. Details in `docs/design/modules.md`.

## 5. Domain rules

- Con `solo fast-forward`, se la copia locale ha modifiche o diverge dal remoto, il pull fallisce e non cambia alcun file.
- Con `sovrascrivi con il remoto`, la copia locale diventa identica al remoto; nessun'altra operazione scarta modifiche locali.
- Rimuovere un repository non cancella né modifica i file della sua cartella.
- Mai scrivere sul remoto.
- Il token non compare mai in log, messaggi di errore, `.git/config` o backup.
- Nessun account, server intermedio o telemetria; rete solo verso i remoti configurati.

Full rules: `docs/design/invariants.md`.

## 6. Quality gate

Closing gate (`docs/PROCESS.md` §6):

```bash
./gradlew ktlintCheck detekt :app:lintDebug
./gradlew compileDebugKotlin
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Preparation: JDK 21 e Android SDK con `ANDROID_HOME` impostato (o `sdk.dir` in `local.properties`); il wrapper scarica Gradle e Gradle le dipendenze al primo avvio.

Integration and end-to-end suites: `./gradlew :git:testDebugUnitTest -Pintegration` (test JVM di `:git` su cartelle temporanee e repository locali, `*IntegrationTest`); `scripts/with-device.sh ./gradlew connectedDebugAndroidTest` (test strumentali in `src/androidTest/kotlin`) con il Pixel 11 Pro collegato via USB con il debug USB, negli item che toccano interfaccia, Keystore o accesso alle cartelle; verifiche end-to-end con clone e pull reali di repository HTTPS (pubblico e privato con token) per i criteri che coinvolgono un remoto. Non simulare il remoto per dichiarare verificata un'integrazione reale.

Dopo ogni merge in `main` pushato, eseguire `scripts/publish-prerelease.sh`, che aggiorna la pre-release `next` di GitHub con l'APK di `main` (`docs/design/configuration.md`); se fallisce, riportare il motivo all'utente. Poi aggiornare l'app ufficiale sul Pixel con quell'APK release firmato di `main` (`gh release download next --pattern '*.apk'`, poi `adb install -r`, che conserva configurazione e token); se l'installazione fallisce, riportarlo all'utente senza mai disinstallare l'app ufficiale.

Uso del Pixel: ogni comando che installa o avvia l'app di debug (`connectedDebugAndroidTest`, `installDebug`, i comandi `adb` che preparano una verifica manuale) e l'`adb install -r` dell'app ufficiale si eseguono con `scripts/with-device.sh <comando>`, che prende il lock del dispositivo condiviso da tutti i clone e progetti della macchina (`~/.cache/adb-locks/<seriale>.lock`, se occupato aspetta) e poi esegue `scripts/check-device.sh`: questo porta `stay_on_while_plugged_in` a 7 se diverso e stampa `ok`, `not connected`, `unauthorized` o `locked` (schermo spento o bloccato). Con un esito diverso da `ok` il comando non parte: chiedere subito all'utente di collegare il Pixel, accettare la chiave `adb` o sbloccarlo, senza avviare i test. Dettagli in `docs/design/configuration.md`.

Test strumentali e verifiche manuali sul Pixel usano solo l'app di debug (`com.totocastaldi.android.gitpull.debug`, "Git Pull debug" nel launcher), che convive con l'app ufficiale; l'app ufficiale (`com.totocastaldi.android.gitpull`) contiene configurazione e token dell'utente e non si disinstalla e non si sostituisce mai con una build di prova (niente `adb uninstall` né `pm clear` sul suo package).

## 7. Definition of Done additions

In addition to `docs/PROCESS.md` §6:

- Il comportamento visibile è verificato sul Pixel 11 Pro e l'outcome dice come.
- Nessuna nuova dipendenza inclusa nell'app ha una licenza incompatibile con Apache-2.0.
- Il logcat prodotto dall'item non contiene token né URL con credenziali.

## 8. Process overrides

None.

## 9. Security and configuration

- Never commit secrets. L'app non richiede configurazione d'ambiente; chiavi di firma, file di proprietà della firma, `local.properties` e keystore restano fuori dal repository.
- Do not log tokens, credentials or sensitive personal data.
- I token stanno solo cifrati con una chiave dell'Android Keystore ed esclusi dal backup (`docs/design/security.md`).
- Nessun SDK di analisi e nessuna connessione di rete oltre a quelle verso i remoti configurati dall'utente.

## 10. Parallel work

Settings of `docs/PROCESS-PARALLEL.md`, which explains them. If `Shared claims` is `on`, read its §1 before working on an item; a worker of parallel work also reads the **Workers** list of its §2, and the orchestrator follows the `orchestrate` skill.

- **Shared claims:** `on`
- **Parallel work:** `on`
- **Workspace root:** `../android-git-pull-work`
- **Worker agent command:** `pi --approve`
