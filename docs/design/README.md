# Technical design — android-git-pull

**Target version:** v0.2.0

The *how* of the project, one file per topic (`docs/process/docs.md` §2). Requirements are in `docs/requirements/`. Items reference a topic as `design/<topic>` (the file `docs/design/<topic>.md`). Topics grow with the items that introduce or change design choices; relevant decisions with meaningful alternatives go into `docs/adr/`. List the topics with `python3 .agents/tools/backlog.py docs`; read only the files you need.

Add a topic by copying `_TEMPLATE.md` to `<topic>.md` (lowercase kebab-case); split a topic that covers more than one subject.

## Initial architectural decisions

| Decision | Choice | Rationale |
| -------- | ------ | --------- |
| Piattaforma | App Android nativa in Kotlin (JDK 21), minSdk e targetSdk pari all'API level del Pixel di riferimento | Un solo dispositivo di riferimento, stessa toolchain del progetto `android-dektop-mode-herdr-app` |
| Interfaccia | Jetpack Compose, Material 3, una sola activity | Standard attuale di Android, testabile |
| Git | JGit 7.8.1 (Java puro) nel modulo `:git`, con regole R8 di consumo (`integrations.md`) | Nessun binario nativo né build JNI; funziona su ART con API 37 anche con R8, circa 0,8 MB nell'APK release ([ADR-002](../adr/ADR-002-versione-jgit.md)) |
| Moduli | `:app` e `:git`, con `:git` indipendente dall'interfaccia (`modules.md`) | La logica git si prova con test unitari JVM su repository locali |
| Configurazione | Elenco dei repository nello storage privato dell'app; token cifrati con una chiave AES dell'Android Keystore | Nessun database necessario per pochi repository; i token non escono mai in chiaro (`security.md`) |
| Strategie di pull | Fast-forward esplicito oppure fetch e reset hard al branch remoto più pulizia dei file non tracciati | Comportamento prevedibile, senza merge né conflitti da risolvere sul telefono (`invariants.md`) |
| Storage condiviso | JGit su `java.io.File` con il permesso `MANAGE_EXTERNAL_STORAGE`, cartella scelta con il selettore di sistema | SAF non dà percorsi a JGit e lo scoped storage non permette di riscrivere file di altre app ([ADR-001](../adr/ADR-001-accesso-cartelle-storage-condiviso.md)) |
| Distribuzione | APK release firmato con R8, su GitHub Releases; firma da file di proprietà fuori dal repository | Nessuno store; aggiornamenti con la stessa chiave |

## Open decisions

Decisions still to be closed and the backlog items that will close them:

- Come elencare e identificare l'app da avviare dopo il sync (visibilità dei pacchetti con `<queries>` sulle activity del launcher, campo salvato nella configurazione, comportamento se l'app non è installata): US-007.
