# REQ-REPO-002 — Aggiunta di un repository

**State:** Active

L'utente avvia l'aggiunta con il pulsante con l'icona "+", in basso nell'elenco dei repository, e aggiunge un repository indicando:

- l'URL remoto HTTPS (obbligatorio);
- il branch da seguire (facoltativo: se vuoto si usa il branch predefinito del remoto);
- la cartella locale, scelta dall'utente nello storage condiviso del dispositivo;
- il token di accesso (facoltativo, per i repository privati);
- la strategia di pull: `solo fast-forward` (predefinita) o `sovrascrivi con il remoto`;
- l'app da avviare dopo un sync riuscito (facoltativa, REQ-SYNC-004).

L'app rifiuta un URL non HTTPS e una cartella già usata da un altro repository dell'elenco, con un messaggio che spiega il motivo.
