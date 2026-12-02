# android-git-pull

App Android nativa e open source (Apache-2.0) che tiene aggiornata sul telefono una copia locale di alcuni repository git. Per ogni repository si indicano l'URL HTTPS, un token facoltativo per i repository privati, la cartella dello storage condiviso in cui tenere i file e la strategia di pull (`solo fast-forward` o `sovrascrivi con il remoto`). L'app clona e aggiorna i repository con un tocco, singolarmente o tutti insieme, e i file restano leggibili da altre app (editor, app di note).

L'app legge soltanto dal remoto: niente commit né push. Non usa account, server intermedi o telemetria.

## Stato

In sviluppo verso la v0.1.0: l'app mostra l'elenco dei repository, permette di aggiungerne, modificarne e rimuoverne (URL HTTPS, branch, cartella, token cifrato, strategia di pull) e con il pulsante "Sync" della sua riga clona un repository nella sua cartella, che deve essere vuota, e poi lo aggiorna dal remoto secondo la sua strategia di pull, senza mai cambiare branch. Al primo avvio l'app chiede il permesso "Accesso a tutti i file", necessario per lavorare nelle cartelle dello storage condiviso. Lo stato aggiornato si legge con `python3 .agents/tools/backlog.py status`.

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
./gradlew connectedDebugAndroidTest   # test strumentali sul dispositivo collegato e sbloccato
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
