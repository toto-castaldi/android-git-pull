# Configuration and local runtime

- **Prerequisiti di sviluppo:** JDK 21, Android SDK con `ANDROID_HOME` impostato (o `sdk.dir` in `local.properties`, fuori dal repository) e licenze accettate; Gradle solo tramite il wrapper, con checksum verificato. `adb` e il Pixel di riferimento servono per test strumentali ed end-to-end.
- **Toolchain bloccata:** JDK, compileSdk, minSdk, targetSdk, Android Gradle Plugin, Kotlin, ktlint, detekt e tutte le dipendenze in `gradle/libs.versions.toml`; Gradle e checksum in `gradle/wrapper/gradle-wrapper.properties`. Si aggiorna una versione solo lì.
- **API level:** minSdk e targetSdk sono l'API level del Pixel di riferimento (`adb shell getprop ro.build.version.sdk`); compileSdk è lo stesso API level, con la minor release richiesta da AndroidX.
- **Struttura Gradle:** moduli `:app` (applicazione) e `:git` (libreria), come in `modules.md`; sorgenti in `src/main/kotlin`, test JVM in `src/test/kotlin`, test strumentali in `src/androidTest/kotlin`. Package base e dettagli definiti da TEC-002.
- **Controlli statici:** ktlint e detekt su ogni modulo, lint di Android su `:app` con i controlli sui testi hard-coded come errori (REQ-NFR-002).
- **Build release:** firmata e ottimizzata con R8; la firma viene da un file di proprietà fuori dal repository indicato da una proprietà Gradle (per esempio in `~/.gradle/gradle.properties`); definita da TEC-003.
- **Configurazione dell'app:** nessuna variabile d'ambiente né file di configurazione; repository e token si configurano dall'app.
- **Comandi:** quelli del quality gate e dei test in `AGENTS.md` §6.
