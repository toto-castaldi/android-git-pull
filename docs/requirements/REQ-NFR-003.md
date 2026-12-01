# REQ-NFR-003 — Build riproducibile

**State:** Active

L'app si compila da un clone pulito con il solo Gradle wrapper del repository, JDK e Android SDK. Le versioni di toolchain e dipendenze sono bloccate in un unico version catalog. Verifica: il quality gate passa da un clone pulito.
