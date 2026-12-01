# Integrations

## Remoti git via JGit

- Il modulo `:git` espone operazioni sospese (`clone`, `pull`) che restituiscono un esito tipizzato, mai eccezioni di JGit, all'app.
- Autenticazione HTTPS: se il repository ha un token, è passato a JGit come credenziale per la sola operazione e non viene conservato da JGit né scritto in `.git/config`. L'URL salvato in `.git/config` non contiene credenziali.
- Errori di JGit (trasporto, autenticazione, riferimento inesistente, I/O) sono tradotti nei motivi di `SyncResult` (`data-model.md`); il messaggio originale è solo dettaglio diagnostico e non deve contenere il token.
- Versione di JGit, dipendenze transitive e regole R8: definite da SPIKE-002.

## Storage condiviso

- Come JGit accede alla cartella scelta dall'utente (SAF, permesso "tutti i file" o altro) e come l'accesso resta tra i riavvii: definito da SPIKE-001.
