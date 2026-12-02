# Integrations

## Remoti git via JGit

- Il modulo `:git` espone operazioni sospese (`clone`, `pull`) che restituiscono un esito tipizzato, mai eccezioni di JGit, all'app.
- Autenticazione HTTPS: se il repository ha un token, è passato a JGit come credenziale per la sola operazione e non viene conservato da JGit né scritto in `.git/config`. L'URL salvato in `.git/config` non contiene credenziali.
- Errori di JGit (trasporto, autenticazione, riferimento inesistente, I/O) sono tradotti nei motivi di `SyncResult` (`data-model.md`); il messaggio originale è solo dettaglio diagnostico e non deve contenere il token.
- Versione di JGit, dipendenze transitive e regole R8: definite da SPIKE-002.

## Storage condiviso

- JGit lavora con `java.io.File` sul percorso della cartella scelta, grazie al permesso `MANAGE_EXTERNAL_STORAGE` ("Accesso a tutti i file"), concesso dall'utente dalle impostazioni ([ADR-001](../adr/ADR-001-accesso-cartelle-storage-condiviso.md)).
- La cartella si sceglie con il selettore di sistema (`ACTION_OPEN_DOCUMENT_TREE`): l'albero `primary:<percorso>` diventa il percorso `/storage/emulated/0/<percorso>`, salvato nella configurazione. Sono rifiutati gli alberi di altri volumi o provider, e le cartelle sotto `Android/data` e `Android/obb`.
- Il permesso resta tra i riavvii e gli aggiornamenti. All'avvio e prima di ogni clone o pull l'app controlla `Environment.isExternalStorageManager()`; se manca, guida l'utente a `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` e non avvia l'operazione.
- Le altre app leggono i file con i propri mezzi (SAF o i loro permessi), qualunque app li abbia creati; con il permesso l'app sovrascrive e cancella anche file creati o modificati da altre app, come richiede `sovrascrivi con il remoto`.
