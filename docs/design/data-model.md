# Data model

Modello concettuale e, in fondo, il modello fisico definito da US-001.

- **RepoConfig:** identificativo stabile, nome mostrato (derivato dall'URL: ultimo segmento del percorso senza `.git`; l'URL intero se non ha percorso), URL remoto HTTPS, branch seguito (facoltativo), riferimento alla cartella locale (forma decisa da SPIKE-001), presenza di un token, strategia di pull (`FAST_FORWARD_ONLY` predefinita, `OVERWRITE`).
- **Token:** al più uno per repository, salvato cifrato separatamente dalla configurazione e indicizzato con l'identificativo del repository; cancellato quando il repository è rimosso.
- **SyncResult:** esito dell'ultima sincronizzazione di un repository: `Never`, `Success(time, upToDate)` o `Failure(time, reason)`, dove `reason` è un tipo (rete, autenticazione, remoto o branch inesistente, modifiche locali, storia divergente, storage, altro) che l'app rende con le proprie risorse dei testi.
- Vincoli: URL solo `https://`, con host e senza credenziali (nome utente o password nell'URL finirebbero in `.git/config`: il token ha il suo campo); due repository non condividono la stessa cartella locale, né una cartella che contiene quella di un altro o vi è contenuta (confronto sui percorsi normalizzati); URL e cartella non cambiano dopo l'aggiunta.

## Modello fisico

- **Configurazione:** file JSON `filesDir/repos.json` nello storage privato dell'app, scritto con kotlinx.serialization: `{"version": 1, "repos": [...]}`. Ogni repository ha `id` (UUID), `url`, `branch` (`null` = branch predefinito del remoto), `folder` (percorso assoluto, per esempio `/storage/emulated/0/Documents/notes`, ADR-001), `hasToken`, `strategy` (`FAST_FORWARD_ONLY` o `OVERWRITE`) e `lastSync` (`{"type": "never"}`, `{"type": "success", "time", "upToDate"}`, `{"type": "failure", "time", "reason"}`, con `time` in millisecondi epoch). Il nome mostrato non è salvato. Alla lettura i campi sconosciuti sono ignorati; `version` permette di migrare il formato.
- **Scrittura atomica:** il file è scritto in `repos.json.tmp`, sincronizzato su disco e spostato su `repos.json` con una rinomina atomica, così un'interruzione lascia la lista vecchia o quella nuova.
- **Token:** un file `filesDir/tokens/<id>.bin` per repository: lunghezza dell'IV (1 byte), IV e testo cifrato AES-GCM con il tag, con la chiave `repo-tokens` dell'Android Keystore (`security.md`). Il token è salvato prima della configurazione; se la configurazione non si salva, il token è cancellato.
- **Cartella scelta:** l'albero di `ACTION_OPEN_DOCUMENT_TREE` è convertito nel percorso (`integrations.md`); il permesso SAF non è conservato.
