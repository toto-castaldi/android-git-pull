# REQ-REPO-003 — Modifica e rimozione di un repository

**State:** Active

L'utente apre la modifica con l'icona "Modifica" e avvia la rimozione con l'icona "Rimuovi", mostrate scorrendo verso sinistra la riga del repository (REQ-REPO-001). Nella modifica cambia nome, branch, token, strategia di pull, app da avviare dopo il sync (anche togliendola) e cartella locale di un repository; cambiare URL richiede di rimuoverlo e aggiungerlo di nuovo.

La nuova cartella si sceglie come nell'aggiunta, con gli stessi controlli (REQ-REPO-002). Cambiare cartella non sposta, non cancella e non modifica i file della cartella precedente. L'ultima sincronizzazione torna "mai sincronizzato"; se la nuova cartella contiene già una copia git valida dello stesso URL e branch, il Sync successivo ne fa il pull (REQ-SYNC-002), altrimenti ne fa il clone (REQ-SYNC-001). Rimuovere un repository, dopo una conferma, lo toglie dall'elenco e cancella il suo token, senza cancellare né modificare i file nella cartella locale.
