# android-git-pull

App Android nativa e open source (Apache-2.0) che tiene aggiornata sul telefono una copia locale di alcuni repository git. Per ogni repository si indicano l'URL HTTPS, un token facoltativo per i repository privati, la cartella dello storage condiviso in cui tenere i file e la strategia di pull (`solo fast-forward` o `sovrascrivi con il remoto`). L'app clona e aggiorna i repository con un tocco, singolarmente o tutti insieme, e i file restano leggibili da altre app (editor, app di note).

L'app legge soltanto dal remoto: niente commit né push. Non usa account, server intermedi o telemetria.

## Stato

In sviluppo verso la v0.1.0: documentazione e backlog iniziali, nessun codice ancora. Lo stato aggiornato si legge con `python3 .agents/tools/backlog.py status`.

## Prerequisiti

- Python 3.10 o successivo, per la CLI del backlog (`.agents/tools/backlog.py`).
- Per compilare l'app: JDK 21 e Android SDK con `ANDROID_HOME` impostato. Gradle si usa tramite il wrapper del repository, che viene aggiunto dallo scaffold.
- Per i test sul dispositivo: `adb` e il Pixel di riferimento.

## Comandi

Lo scaffold (TEC-002) crea i comandi del quality gate:

```bash
./gradlew ktlintCheck detekt :app:lintDebug
./gradlew compileDebugKotlin
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest   # test strumentali sul dispositivo collegato
```

TEC-003 documenta la build release firmata e la pubblicazione su GitHub Releases.

## Documentazione

- Requisiti: [`docs/requirements/`](docs/requirements/)
- Design tecnico: [`docs/design/`](docs/design/)
- Decisioni e spike: [`docs/adr/`](docs/adr/), [`docs/spikes/`](docs/spikes/)
- Regole per gli agenti: [`AGENTS.md`](AGENTS.md); processo di sviluppo: [`docs/PROCESS.md`](docs/PROCESS.md)

Il progetto nasce da [agile-project-template](https://github.com/toto-castaldi/agile-project-template). Il pannello del backlog in Claude Code (`/backlog`) e quello in pi (`ctrl+shift+b`) mostrano gli item in sola lettura.

## Licenza

Apache License 2.0.
