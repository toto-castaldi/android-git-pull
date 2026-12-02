# Security and observability

- **Token:** cifrati con AES-GCM e una chiave non esportabile dell'Android Keystore, nello storage privato dell'app, separati dalla configurazione. Sono decifrati solo per la durata di un'operazione git, non sono mai mostrati dopo il salvataggio e sono cancellati con il repository. Il campo in cui si inserisce il token usa la tastiera per password (`KeyboardType.Password`, senza correttore né suggerimenti), perché una tastiera di testo può elaborare e memorizzare quello che si digita.
- **Backup:** configurazione e token sono esclusi dal backup e dal trasferimento tra dispositivi (`dataExtractionRules`), perché la chiave del Keystore non è trasferibile.
- **Rete:** solo HTTPS verso gli URL configurati, con la verifica dei certificati di sistema. Nessun cleartext (`usesCleartextTraffic=false`), nessuno SDK di analisi o crash reporting.
- **Log:** nessun token, URL con credenziali o contenuto dei file nel logcat. Gli errori sono loggati con il tipo di motivo e il messaggio dell'eccezione già ripulito.
- **Firma:** chiave di firma e password restano fuori dal repository (`configuration.md`).
- **Permessi:** `INTERNET` e `MANAGE_EXTERNAL_STORAGE` ([ADR-001](../adr/ADR-001-accesso-cartelle-storage-condiviso.md)). Il secondo dà accesso a tutto lo storage condiviso: l'app legge e scrive solo nelle cartelle dei repository configurati.
