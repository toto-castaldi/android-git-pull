<p align="center">
  <img src="docs/images/logo.svg" alt="Logo di Git Pull" width="128">
</p>

<h1 align="center">android-git-pull</h1>

<p align="center">
  <strong>I tuoi repository git sul telefono, aggiornati con un tocco.</strong><br>
  App Android nativa e open source che clona e aggiorna repository HTTPS in cartelle leggibili da editor e app di note.
</p>

<p align="center">
  <a href="https://github.com/toto-castaldi/android-git-pull/releases/latest"><img src="https://img.shields.io/github/v/release/toto-castaldi/android-git-pull?label=ultima%20release&color=9C68D4" alt="Ultima release"></a>
  <a href="https://github.com/toto-castaldi/android-git-pull/releases/tag/next"><img src="https://img.shields.io/badge/in%20sviluppo-pre--release%20di%20main-FFA726" alt="Pre-release in corso"></a>
  <a href="CHANGELOG.md"><img src="https://img.shields.io/badge/changelog-per%20versione-FF7061" alt="Changelog"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licenza-Apache--2.0-282828" alt="Licenza Apache-2.0"></a>
</p>

<p align="center">
  <img src="docs/images/screenshot-list.png" alt="Elenco dei repository dopo Update all" width="240">
  &nbsp;
  <img src="docs/images/screenshot-add.png" alt="Aggiunta di un repository" width="240">
  &nbsp;
  <img src="docs/images/screenshot-edit.png" alt="Modifica di un repository" width="240">
</p>

## Download

- **[Ultima release](https://github.com/toto-castaldi/android-git-pull/releases/latest):** l'APK firmato dell'ultima versione rilasciata.
- **[Pre-release in corso](https://github.com/toto-castaldi/android-git-pull/releases/tag/next):** l'APK dell'ultimo `main`, aggiornato a ogni merge; si installa come aggiornamento della release.
- **[Changelog](CHANGELOG.md):** le modifiche di ogni versione.

Scaricato l'APK sul telefono, aprirlo e consentire l'installazione da quella sorgente; al primo avvio l'app chiede il permesso "Accesso a tutti i file", necessario per lavorare nelle cartelle dello storage condiviso.

## Cosa fa

Per ogni repository si indicano l'URL HTTPS, un token facoltativo per i repository privati, la cartella dello storage condiviso in cui tenere i file e la strategia di pull (`solo fast-forward` o `sovrascrivi con il remoto`). L'app clona e aggiorna i repository con un tocco, singolarmente o tutti insieme, e i file restano leggibili da altre app (editor, app di note).

L'app legge soltanto dal remoto: niente commit né push. Non usa account, server intermedi o telemetria. Licenza Apache-2.0.

## Stato

Rilasciata la v0.2.0. L'app mostra l'elenco dei repository, permette di aggiungerne, modificarne e rimuoverne (URL HTTPS, branch, cartella, token cifrato, strategia di pull) e, per ogni repository, di scegliere un'app da aprire dopo un "Sync" riuscito della sua riga (per esempio l'app di note); toccando la riga di un repository ne avvia il "Sync", che lo clona nella sua cartella, che deve essere vuota, e poi lo aggiorna dal remoto secondo la sua strategia di pull, senza mai cambiare branch; scorrendo la riga verso sinistra compaiono le icone per modificarlo e rimuoverlo; "Update all" nella barra in alto aggiorna tutti i repository uno alla volta e al termine mostra quanti sono riusciti e quanti falliti; dal menù ⋮ la schermata "Settings" sceglie la lingua dell'interfaccia (predefinita di sistema, inglese o italiano). Per un repository con un'app scelta, una scorciatoia sulla schermata Home o la voce del menù che compare tenendo premuta l'icona di Git Pull lo sincronizza e apre l'app con un solo tocco. Lo stato aggiornato si legge con `python3 .agents/tools/backlog.py status`.

## Prerequisiti

- Python 3.10 o successivo, per la CLI del backlog (`.agents/tools/backlog.py`).
- Per compilare l'app: JDK 21 e Android SDK con `ANDROID_HOME` impostato. Gradle si usa solo tramite il wrapper del repository (`./gradlew`).
- Per i test sul dispositivo: `adb` e il Pixel di riferimento.

## Comandi

Quality gate e test:

```bash
./gradlew ktlintCheck detekt :app:lintDebug
./gradlew compileDebugKotlin
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew :git:testDebugUnitTest -Pintegration   # test JVM di integrazione di git, fuori dal gate
scripts/check-device.sh   # Pixel collegato, autorizzato, acceso e sbloccato
scripts/with-device.sh ./gradlew connectedDebugAndroidTest   # test strumentali, con il lock del dispositivo
```

## Build release e pubblicazione

L'APK release è firmato sempre con la stessa chiave, così ogni versione si installa come aggiornamento della precedente: se la chiave va persa, la nuova non si installa sopra quella vecchia. Chiave, password e file di proprietà restano fuori dal repository (`.gitignore` esclude `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `keystore.properties`, `signing.properties` e `*-signing.properties`).

1. Creare la chiave una volta sola, fuori dal repository, e conservarne una copia di sicurezza:

   ```bash
   mkdir -p ~/.android-signing
   keytool -genkeypair -v -keystore ~/.android-signing/android-git-pull.jks \
     -alias android-git-pull -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Scrivere il file di proprietà, per esempio `~/.android-signing/android-git-pull-signing.properties` (`storeFile` assoluto, con `~/` o relativo alla cartella del file), leggibile solo dall'utente (`chmod 600`):

   ```properties
   storeFile=android-git-pull.jks
   storePassword=...
   keyAlias=android-git-pull
   keyPassword=...
   ```

3. Indicarlo a Gradle in `~/.gradle/gradle.properties`:

   ```properties
   gitpull.signing=~/.android-signing/android-git-pull-signing.properties
   ```

   Senza questa proprietà, o con un file incompleto, la build release fallisce indicando il motivo; le build debug non cambiano.

4. Controllare che `app-version` in `gradle/libs.versions.toml` sia la versione da pubblicare (`versionCode` ne deriva), poi compilare l'APK release, ottimizzato con R8:

   ```bash
   ./gradlew assembleRelease
   apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk   # facoltativo, dal build-tools dell'SDK
   ```

5. Dopo il merge della release in `main` e il tag `vX.Y.Z`, compilare da quel tag e pubblicare su GitHub Releases, allegando l'APK con un nome che la contiene:

   ```bash
   cp app/build/outputs/apk/release/app-release.apk /tmp/android-git-pull-0.1.0.apk
   gh release create v0.1.0 /tmp/android-git-pull-0.1.0.apk --title "v0.1.0" --notes-file <note della versione>
   ```

   Le note sono la sezione della versione in `CHANGELOG.md`.

### Pre-release dell'ultimo `main`

La release [`next`](https://github.com/toto-castaldi/android-git-pull/releases/tag/next), marcata come pre-release, contiene l'APK release firmato dell'ultimo `main`, con versione `<versione>+main.<commit>`, e si installa come aggiornamento dell'app ufficiale. Dopo ogni merge in `main` pushato, dal PC con la chiave configurata:

```bash
scripts/publish-prerelease.sh
```

Lo script compila `origin/main` in un worktree temporaneo, sposta il tag `next` su quel commit e sostituisce APK, titolo e note (le modifiche della versione in corso). Se `main` locale non coincide con `origin/main` o la build fallisce, si ferma senza toccare la pre-release.

## Documentazione

- Requisiti: [`docs/requirements/`](docs/requirements/)
- Design tecnico: [`docs/design/`](docs/design/)
- Decisioni e spike: [`docs/adr/`](docs/adr/), [`docs/spikes/`](docs/spikes/)
- Regole per gli agenti: [`AGENTS.md`](AGENTS.md); processo di sviluppo: [`docs/PROCESS.md`](docs/PROCESS.md)

Il progetto nasce da [agile-project-template](https://github.com/toto-castaldi/agile-project-template). Il pannello del backlog in Claude Code (`/backlog`) e quello in pi (`ctrl+shift+b`) mostrano gli item in sola lettura.

## Licenza

Apache License 2.0.
