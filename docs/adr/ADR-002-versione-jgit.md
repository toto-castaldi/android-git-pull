# ADR-002 — Versione di JGit e regole R8

- **State:** Accepted
- **Date:** 2026-12-02
- **Item:** SPIKE-002
- **Requirements:** REQ-SYNC-001, REQ-SYNC-002, REQ-NFR-005, REQ-NFR-006

## Context

Le operazioni git dell'app usano JGit (Java puro) nel modulo `:git`, eseguito su ART con minSdk e targetSdk 37. La distribuzione è un APK release ottimizzato con R8 (REQ-NFR-006), che rimuove e rinomina codice: JGit usa riflessione e riferisce API della JVM assenti su Android. Tutte le dipendenze incluse nell'APK devono avere una licenza compatibile con Apache-2.0 (REQ-NFR-005). [SPIKE-002](../spikes/SPIKE-002-jgit-android-r8.md) ha provato clone e pull reali sul Pixel di riferimento.

## Options considered

1. **JGit 7.8.1 (ultima release, Java 17)** — versione corrente con le correzioni di sicurezza; Java 17 è disponibile con minSdk 37; provata sul Pixel in debug e release. Richiede due regole R8.
2. **JGit 6.10.x (ultima serie per Java 11)** — nessun vantaggio con minSdk 37: serve solo a dispositivi più vecchi, che sono fuori scope, e riceve meno correzioni.
3. **Libreria nativa (libgit2 via JNI)** — esclusa dal design: binari nativi e build JNI per un solo dispositivo, senza bisogno di prestazioni maggiori.

## Decision

JGit `7.8.1.202611041320-r` nel version catalog, usata solo dal modulo `:git`, con queste regole R8 distribuite da `:git` come regole di consumo:

- `-keep class * extends org.eclipse.jgit.nls.TranslationBundle { public <init>(); public <fields>; }`, perché i bundle dei messaggi sono creati per riflessione e riempiti per nome;
- `-dontwarn` per `java.lang.ProcessHandle`, `java.lang.management.ManagementFactory`, `javax.management.**` e `org.ietf.jgss.**`, API della JVM assenti su Android e usate solo da percorsi non attraversati dall'app.

Si aggiorna JGit solo nel version catalog, ripetendo clone e pull sul Pixel nella build release.

## Consequences

- L'APK release cresce di circa 0,8 MB (da 1,8 a 2,6 MiB nella prova).
- Entrano nell'APK JGit (EDL-1.0, BSD-3-Clause), JavaEWAH e commons-codec (Apache-2.0) e slf4j-api (MIT), tutte compatibili con Apache-2.0; i loro testi di licenza vanno copiati negli asset dell'APK, perché la build li esclude.
- In release i nomi delle eccezioni di JGit sono offuscati: gli errori si traducono per tipo, non per nome di classe.
- Le regole fonetiche di commons-codec, non usate da JGit, sono escluse dall'APK.
