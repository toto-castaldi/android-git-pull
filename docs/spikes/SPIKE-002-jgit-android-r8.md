# SPIKE-002 — JGit su Android API 37 con R8

- **Date:** 2026-12-02
- **Outcome:** Positive — JGit `7.8.1.202611041320-r` clona e fa pull fast-forward via HTTPS, con e senza token, sul Pixel 11 Pro (API 37) sia in debug sia nella build release ottimizzata con R8, con due regole R8 e circa 0,8 MB in più nell'APK release; decisione in [ADR-002](../adr/ADR-002-versione-jgit.md).
- **Requirements:** REQ-SYNC-001, REQ-SYNC-002, REQ-NFR-005, REQ-NFR-006

## Questions

1. Quale versione di JGit è raccomandata, con quali dipendenze transitive e licenze, e sono compatibili con Apache-2.0?
2. Quali regole R8 servono e qual è la dimensione dell'APK release con e senza JGit?
3. Clone HTTPS con token e pull fast-forward funzionano sul Pixel di riferimento nella build debug e in quella release ottimizzata?
4. Come si chiude la decisione aperta in `docs/design/README.md`?

## Setup delle prove

- App esplorativa nel modulo `:spike` del branch `spike/SPIKE-002-explore` (non unito a `main`), `applicationId` `com.totocastaldi.android.gitpull.spike002`, stessa toolchain del progetto (AGP 9.5.3, Kotlin 2.4.21, compileSdk `android-37.2`, minSdk e targetSdk 37, Compose BOM 2026.11.01).
- Due flavor: `jgit` (con JGit) e `nojgit` (stesso codice senza JGit, per misurare la differenza di dimensione). Build release con `isMinifyEnabled` e `isShrinkResources`, `proguard-android-optimize.txt`, solo risorse `en`, firmata con una chiave usa e getta generata fuori dal repository (proprietà Gradle `spike002.signing`).
- Operazioni (`clone` del solo branch configurato, `pull` con `FF_ONLY` dopo il controllo che la copia sia pulita, `stepBack` = `reset --hard HEAD~1`, `show`, `delete`): senza token da `adb shell am broadcast` verso un receiver protetto dal permesso `DUMP`; con token dalla schermata dell'app, dove il token sta solo nello stato del campo. Timeout di rete di 30 s. Copie di lavoro nello storage privato dell'app (l'accesso alle cartelle condivise è di SPIKE-001).
- Remoti: `https://github.com/toto-castaldi/android-git-pull` (pubblico) e `https://github.com/toto-castaldi/test-private` (privato). Il token è quello della GitHub CLI della macchina di sviluppo, digitato nel campo con `adb shell input text "$(gh auth token)"`: non è mai stato scritto in file né mostrato.
- Pixel 11 Pro, Android 17 (API 37), collegato via USB.

## Findings

### 1. Versione, dipendenze transitive e licenze

JGit `7.8.1.202611041320-r` (`org.eclipse.jgit:org.eclipse.jgit`), l'ultima su Maven Central al 2026-12-01. La serie 7 richiede Java 17, disponibile su ART con minSdk 37 senza desugaring aggiuntivo; nessun errore di classi o metodi mancanti a runtime in debug né in release.

Albero di runtime (`./gradlew :spike:dependencies --configuration jgitReleaseRuntimeClasspath`):

| Dipendenza | Versione | Licenza | Compatibile con Apache-2.0 |
| ---------- | -------- | ------- | -------------------------- |
| `org.eclipse.jgit:org.eclipse.jgit` | 7.8.1.202611041320-r | Eclipse Distribution License 1.0 (BSD-3-Clause) | Sì (permissiva) |
| `com.googlecode.javaewah:JavaEWAH` | 1.2.3 | Apache-2.0 | Sì |
| `org.slf4j:slf4j-api` | 2.0.18 | MIT | Sì (permissiva) |
| `commons-codec:commons-codec` | 1.22.1 | Apache-2.0 (con `NOTICE`) | Sì |

Licenze lette dai POM (`slf4j-parent`: MIT; `org.eclipse.jgit-parent`: BSD-3-Clause / EDL-1.0) e dai file `META-INF/LICENSE.txt` e `NOTICE.txt` dei JAR (`commons-codec`), `about.html` per JGit; JavaEWAH dichiara Apache-2.0 su Maven Central. Senza un provider SLF4J i log di JGit vanno al logger NOP: nessun log di JGit nel logcat, coerente con `docs/design/security.md`.

L'APK release non contiene i testi delle licenze di JGit e delle sue dipendenze: Android Gradle Plugin esclude i `META-INF/LICENSE*` e `NOTICE*` e `about.html` non è incluso. Per REQ-NFR-005 il task che copia `LICENSE` negli asset dell'app dovrà copiare anche questi testi.

### 2. Regole R8 e dimensione dell'APK

Regole necessarie (`spike/proguard-rules.pro` del branch esplorativo), entrambe provate togliendole:

```
-keep class * extends org.eclipse.jgit.nls.TranslationBundle {
    public <init>();
    public <fields>;
}
-dontwarn java.lang.ProcessHandle
-dontwarn java.lang.management.ManagementFactory
-dontwarn javax.management.**
-dontwarn org.ietf.jgss.**
```

- **Senza le `-dontwarn`** la build release fallisce: `ERROR: R8: Missing class java.lang.ProcessHandle (referenced from: ... GC$PidLock.getPID())`, più `java.lang.management`/`javax.management` (monitoraggio JMX di `WindowCache`) e `org.ietf.jgss` (autenticazione Kerberos/SPNEGO). Sono API della JVM assenti su Android, usate solo da percorsi che l'app non attraversa.
- **Senza la `-keep` di `TranslationBundle`** la build riesce ma ogni operazione fallisce subito sul Pixel, anche il clone pubblico: `java.lang.Error: java.lang.NoSuchMethodException: zb0.<init> []`. JGit crea i bundle dei messaggi (`JGitText` e simili) per riflessione con il costruttore senza argomenti e ne riempie i campi pubblici per nome dai file `.properties`, che restano nell'APK (`org/eclipse/jgit/internal/JGitText.properties`).
- Le regole di consumo di JGit non esistono: il JAR non contiene `META-INF/proguard`.
- In release R8 offusca anche i nomi delle eccezioni di JGit (per esempio `FAILED c: ... Authentication is required but no CredentialsProvider has been registered`). La traduzione degli errori in motivi deve quindi usare i tipi (`is TransportException`), mai i nomi delle classi; il messaggio resta leggibile.

Dimensioni degli APK (stesso codice, flavor `jgit` e `nojgit`):

| Build | Senza JGit | Con JGit | Differenza |
| ----- | ---------- | -------- | ---------- |
| Release R8, firmata | 1.875.407 B (1,79 MiB) | 2.716.278 B (2,59 MiB) | +840.871 B (+0,80 MiB) |
| `classes.dex` della release | 1.737.416 B | 2.554.924 B | +817.508 B |
| Debug, senza R8 | 32.424.076 B | 35.837.290 B | +3.413.214 B |

La release esclude già le regole fonetiche di `commons-codec` (`org/apache/commons/codec/language/**`, circa 230 KB di risorse che JGit non usa) con `packaging.resources.excludes`.

### 3. Prove sul Pixel di riferimento

Eseguite il 2026-12-02, con l'app in primo piano. Su API 37 la rete è negata all'app quando è in background: il primo clone, avviato dal receiver con l'app non in primo piano, è fallito con `UnknownHostException: Unable to resolve host "github.com"` e `dumpsys netpolicy` mostrava `blocked_state={blocked=APP_BACKGROUND,allowed=FOREGROUND|TOP|...}`; con l'activity in primo piano le stesse operazioni sono riuscite.

| Build | Remoto | Operazione | Esito |
| ----- | ------ | ---------- | ----- |
| Debug | pubblico | clone | `HEAD=e62073f`, 1.061 ms |
| Debug | pubblico | `stepBack` ×2, pull | `Fast-forward d7cc953 → e62073f`, 727 ms; secondo pull `Already-up-to-date` |
| Debug | privato, token | clone | `HEAD=e75c6a9`, 1.571 ms |
| Debug | privato, token | `stepBack`, pull | `Fast-forward 180d381 → e75c6a9`, 865 ms |
| Release R8 | pubblico | clone | `HEAD=e62073f`, 916 ms |
| Release R8 | pubblico | `stepBack` ×2, pull | `Fast-forward d7cc953 → e62073f`, 704 ms; secondo pull `Already-up-to-date`, 539 ms |
| Release R8 | privato, senza token | clone | rifiutato: `Authentication is required but no CredentialsProvider has been registered`; nessuna cartella lasciata (`ls` mostra solo `public`) |
| Release R8 | privato, token | clone | `HEAD=e75c6a9`, 1.260 ms |
| Release R8 | privato, token | `stepBack`, pull | `Fast-forward 180d381 → e75c6a9`, 870 ms |

- Credenziali: `UsernamePasswordCredentialsProvider("x-access-token", token)` passato al singolo comando. Dopo clone e pull del privato `.git/config` (letto con `run-as` nella build debug) ha `url = https://GitHub.com/toto-castaldi/test-private` senza credenziali, e la verifica dell'app (`credentialsInConfig=false`) lo conferma anche in release.
- Logcat: salvato per intero (`logcat -b all`) dopo le prove con token, in debug e in release, e cercato per il valore del token e per URL con credenziali (`https://user:pass@`, `x-access-token`): zero occorrenze.
- Il campo del token era un `OutlinedTextField` con `PasswordVisualTransformation` ma tastiera di testo: la tastiera ha corretto l'URL in `https://GitHub.com/...` (l'host non distingue le maiuscole, quindi le operazioni sono riuscite). Un campo del token con tastiera di testo può essere elaborato da correttore e suggerimenti della tastiera.

## Limits, costs and risks

- Repository piccoli (25 e 3 file in radice): non sono state misurate memoria e durata con repository grandi.
- La rete negata in background su API 37 vale anche per l'app: se l'utente lascia l'app durante un clone o un pull, l'operazione può fallire per errore di rete. Senza pull in background (scope di `docs/requirements/README.md`) basta tradurre l'errore in un motivo di rete; non è stato provato cosa succede passando in background a operazione avviata.
- Non provati: pull con storia divergente o con modifiche locali (il controllo `isClean` precede il pull ma non è stato esercitato), `sovrascrivi con il remoto`, remoti diversi da GitHub, rete instabile durante il trasferimento.
- La chiave di firma usata è usa e getta: la firma definitiva è di TEC-003.

## Recommendations

- Decisione in [ADR-002](../adr/ADR-002-versione-jgit.md): JGit `7.8.1.202611041320-r` nel modulo `:git`, con le regole R8 sopra; design aggiornato in `docs/design/README.md`, `integrations.md`, `configuration.md` e `security.md`.
- US-002 (clone) aggiunge JGit al version catalog e a `:git`, le regole R8 come regole di consumo di `:git` (`consumerProguardFiles`), l'esclusione delle risorse di `commons-codec`, i testi delle licenze di JGit e delle dipendenze negli asset dell'APK (REQ-NFR-005) e la traduzione degli errori per tipo.
- US-001 usa per il token un campo con tastiera per password (`KeyboardType.Password`, senza correttore).
- TEC-003 verifica clone e pull nella build release firmata con la chiave definitiva.

## Sources

- JGit su Maven Central: https://central.sonatype.com/artifact/org.eclipse.jgit/org.eclipse.jgit
- Licenza di JGit (EDL-1.0): https://www.eclipse.org/org/documents/edl-v10.php
- R8 e regole di keep: https://developer.android.com/build/shrink-code
