# REQ-SYNC-002 — Pull di un repository

**State:** Active

Per un repository già clonato, l'utente avvia l'aggiornamento dal remoto del branch configurato, secondo la strategia del repository:

- `solo fast-forward`: se la copia locale non ha modifiche e il branch locale è antenato di quello remoto, avanza al remoto; altrimenti l'aggiornamento fallisce indicando il motivo (modifiche locali o storia divergente) e la copia locale resta invariata;
- `sovrascrivi con il remoto`: la copia locale diventa identica al branch remoto, scartando modifiche locali, commit locali e file non tracciati.

L'esito, compreso "già aggiornato", è registrato nell'elenco (REQ-REPO-001).
