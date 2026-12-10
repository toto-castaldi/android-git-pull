# REQ-SYNC-005 — Scorciatoie "Sync e apri"

**State:** Active

Per ogni repository con un'app da avviare dopo il sync (REQ-SYNC-004), l'utente può sincronizzare il repository e aprire l'app con un solo tocco, senza passare dall'elenco, da una scorciatoia di Android:

- **Scorciatoia sulla schermata Home:** scorrendo verso sinistra la riga di un repository con un'app scelta, accanto a "Modifica" e "Rimuovi" compare l'icona "Aggiungi alla schermata Home" (REQ-REPO-001); Android chiede conferma e aggiunge alla schermata Home un'icona con l'icona dell'app scelta, contrassegnata da un segno di sincronizzazione, e il nome del repository.
- **Menù del launcher:** tenendo premuta l'icona di Git Pull, il menù del launcher elenca una voce per ogni repository con un'app scelta (fino al numero massimo mostrato dal launcher), con le stesse icona ed etichetta.

Toccare una scorciatoia apre una schermata essenziale di Git Pull con il nome del repository e un indicatore di avanzamento, esegue l'azione "Sync" del repository con la sua strategia (REQ-SYNC-001, REQ-SYNC-002) e registra l'esito come nell'elenco; dopo un successo avvia subito l'app scelta; se la sincronizzazione fallisce mostra il motivo del fallimento e un pulsante "Apri <app>" che avvia l'app scelta **anche dopo il fallimento**, quando l'utente lo tocca (non dopo un'attesa). Non apre l'elenco dei repository. Se manca l'accesso a tutti i file, la schermata lo spiega e guida l'utente a concederlo, senza sincronizzare né avviare l'app.

Le scorciatoie seguono la configurazione: cambiare nome o app di un repository aggiorna icona ed etichetta delle sue scorciatoie; rimuovere il repository o togliergli l'app le disattiva, e toccarne una disattivata mostra un messaggio che spiega che il repository non è più disponibile. Se l'app scelta non è più installata o non si può avviare, si applica il messaggio di REQ-SYNC-004. L'icona di Git Pull nel launcher non cambia e apre sempre l'elenco.
