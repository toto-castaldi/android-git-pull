# REQ-SYNC-002 — Pull di un repository

**State:** Active

Per un repository già clonato dall'app, l'azione "Sync" della sua riga dell'elenco avvia l'aggiornamento dal remoto del branch configurato (se non è indicato, il branch della copia locale), secondo la strategia del repository:

- `solo fast-forward`: se la copia locale non ha modifiche e il branch locale è antenato di quello remoto, avanza al remoto; altrimenti l'aggiornamento fallisce indicando il motivo (modifiche locali o storia divergente) e la copia locale resta invariata;
- `sovrascrivi con il remoto`: la copia locale diventa identica al branch remoto, scartando modifiche locali, commit locali e file non tracciati.

In entrambe le strategie l'aggiornamento fallisce indicando il motivo, senza cambiare alcun file, se:

- la cartella non è più una copia git valida: manca `.git` o non è un repository (motivo storage), oppure il remoto `origin` ha un URL diverso da quello configurato (motivo remoto);
- la copia locale è su un branch diverso da quello configurato, o su nessun branch (motivo "branch diverso"): l'app non cambia mai il branch della copia locale.

L'esito, compreso "già aggiornato", è registrato nell'elenco (REQ-REPO-001).
