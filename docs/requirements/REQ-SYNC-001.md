# REQ-SYNC-001 — Clone di un repository

**State:** Active

Per un repository che l'app non ha ancora clonato con successo, l'utente avvia il clone del branch configurato nella cartella scelta con l'azione "Sync" della sua riga dell'elenco. Durante l'operazione l'app mostra che è in corso e resta utilizzabile; lo stesso repository non può essere sincronizzato due volte insieme. Al termine l'esito, con data e ora, è registrato nell'elenco (REQ-REPO-001). Se la cartella esiste e non è vuota, il clone è rifiutato prima di toccare qualsiasi file, con il motivo storage. Se il clone fallisce (rete, autenticazione, URL o branch inesistente, spazio), l'app mostra il motivo e non lascia nella cartella un repository parziale.
