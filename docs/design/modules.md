# Modules

Moduli logici dell'app, uno per modulo Gradle. Dipendenze ammesse: `app` → `git`; `git` non dipende da `app` né dal framework UI.

| ID | Nome | Responsabilità | Posizione |
| --- | --- | --- | --- |
| `MOD-001` | `app` | Applicazione Android: interfaccia Compose, elenco e configurazione dei repository, scelta della cartella, salvataggio dei token nel Keystore, avvio delle operazioni e presentazione degli esiti, impostazioni e lingua per app | `app/` |
| `MOD-002` | `git` | Operazioni git con JGit (clone, pull fast-forward, sovrascrittura con il remoto), autenticazione HTTPS con token, esiti tipizzati; testabile con test unitari JVM | `git/` |
