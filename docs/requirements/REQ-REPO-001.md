# REQ-REPO-001 — Elenco dei repository

**State:** Active

L'app mostra l'elenco dei repository configurati. Per ognuno indica il nome, l'URL remoto, la cartella locale e l'esito dell'ultima sincronizzazione (mai sincronizzato, riuscita con data e ora, fallita con il motivo). Se il repository ha un'app da avviare dopo il sync (REQ-SYNC-004), la riga mostra anche l'icona di quell'app, accanto alle altre informazioni; se l'app non è più installata mostra un'icona generica al suo posto. Toccare la riga di un repository avvia la sua azione "Sync" (REQ-SYNC-001, REQ-SYNC-002), senza un pulsante "Sync" separato; scorrere la riga verso sinistra mostra le icone "Modifica" e "Rimuovi" (REQ-REPO-003) e, per un repository con un'app scelta, "Aggiungi alla schermata Home" (REQ-SYNC-005), nascoste altrimenti. Una breve nota in testo piccolo, una sola volta in cima all'elenco, spiega questi due gesti. L'elenco e la configurazione restano tra un avvio e l'altro.
