# Glossary

Terms used consistently in requirements, backlog and code.

- **Repository:** voce dell'elenco dell'app che collega un repository remoto a una cartella locale; in codice `Repository` (o `RepoConfig` per la sola configurazione).
- **Remoto:** il repository git sul server, identificato da un URL HTTPS.
- **Branch seguito:** il branch remoto clonato e aggiornato per un repository; se non indicato, il branch predefinito del remoto al momento del clone.
- **Cartella locale:** cartella dello storage condiviso, scelta dall'utente, che contiene la copia di lavoro del repository.
- **Copia locale:** il contenuto git della cartella locale (working tree e `.git`).
- **Token:** credenziale di accesso HTTPS (personal access token) di un repository privato.
- **Clone:** prima copia del branch seguito nella cartella locale.
- **Pull:** aggiornamento della copia locale dal branch seguito, secondo la strategia di pull.
- **Strategia di pull:** `solo fast-forward` (avanza solo se la copia locale non ha modifiche e non diverge; altrimenti fallisce senza toccare nulla) o `sovrascrivi con il remoto` (rende la copia locale identica al remoto scartando ogni modifica locale); in codice `PullStrategy.FAST_FORWARD_ONLY` e `PullStrategy.OVERWRITE`.
- **Sincronizzazione:** un clone o un pull.
- **Esito:** risultato dell'ultima sincronizzazione: mai sincronizzato, riuscita (con data e ora, eventualmente "già aggiornato") o fallita (con il motivo).
- **Aggiorna tutti:** sincronizzazione in sequenza di tutti i repository dell'elenco.
- **Pixel di riferimento:** il Pixel 11 Pro su cui l'app è verificata e il cui API level determina minSdk e targetSdk.
