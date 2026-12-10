# REQ-SYNC-004 — Avvio di un'app dopo il sync

**State:** Active

Ogni repository può avere un'app da avviare dopo la sincronizzazione (facoltativa, nessuna per impostazione predefinita), scelta dall'utente tra le app installate che si possono aprire dal launcher e indicata nella configurazione del repository con il suo nome.

Quando l'azione "Sync" della riga del repository termina con successo, compreso l'esito "già aggiornato", l'app avvia l'app scelta. Non la avvia se la sincronizzazione fallisce, se il repository non ha un'app scelta, né durante "Aggiorna tutti" (REQ-SYNC-003). Fa eccezione il sync avviato da una scorciatoia "Sync e apri" (REQ-SYNC-005), che dopo un fallimento avvia l'app scelta quando l'utente tocca il pulsante "Apri <app>".

Se l'app scelta non è più installata o non si può avviare, l'esito della sincronizzazione resta registrato come riuscito e l'app mostra un messaggio che spiega che l'avvio non è stato possibile.
