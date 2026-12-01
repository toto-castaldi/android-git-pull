# REQ-NFR-001 — Protezione dei token

**State:** Active

I token di accesso sono salvati cifrati con una chiave dell'Android Keystore, sono esclusi dal backup dell'app e non compaiono mai nei log, nei messaggi di errore né nell'interfaccia dopo il salvataggio. Verifica: test strumentale sul salvataggio e lettura del logcat durante clone e pull.
