# Data model

Modello concettuale; il modello fisico è definito da US-001.

- **RepoConfig:** identificativo stabile, nome mostrato, URL remoto HTTPS, branch seguito (facoltativo), riferimento alla cartella locale (forma decisa da SPIKE-001), presenza di un token, strategia di pull (`FAST_FORWARD_ONLY` predefinita, `OVERWRITE`).
- **Token:** al più uno per repository, salvato cifrato separatamente dalla configurazione e indicizzato con l'identificativo del repository; cancellato quando il repository è rimosso.
- **SyncResult:** esito dell'ultima sincronizzazione di un repository: `Never`, `Success(time, upToDate)` o `Failure(time, reason)`, dove `reason` è un tipo (rete, autenticazione, remoto o branch inesistente, modifiche locali, storia divergente, storage, altro) che l'app rende con le proprie risorse dei testi.
- Vincoli: URL solo `https://`; due repository non condividono la stessa cartella locale; URL e cartella non cambiano dopo l'aggiunta.
