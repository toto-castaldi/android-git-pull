# REQ-SYNC-001 — Clone di un repository

**State:** Active

Per un repository non ancora presente in locale, l'utente avvia il clone del branch configurato nella cartella scelta. Durante l'operazione l'app mostra che è in corso e resta utilizzabile. Al termine l'esito è registrato nell'elenco (REQ-REPO-001). Se il clone fallisce (rete, autenticazione, URL o branch inesistente, spazio), l'app mostra il motivo e non lascia nella cartella un repository parziale.
