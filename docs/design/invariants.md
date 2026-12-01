# Invariants and consistency

Regole che valgono sempre, applicate nel modulo `:git` salvo diversa indicazione.

- **Solo fast-forward:** prima di toccare la copia locale si verifica che non ci siano modifiche (file modificati, in stage o non tracciati non ignorati) e che `HEAD` sia antenato del branch remoto dopo il fetch. Se una condizione fallisce, l'operazione termina con il motivo e nessun file del working tree né riferimento locale cambia (il fetch aggiorna solo i riferimenti remoti).
- **Sovrascrivi con il remoto:** dopo il fetch, il branch locale punta al commit remoto, il working tree e l'index corrispondono a quel commit e i file non tracciati sono rimossi, tranne quelli ignorati da `.gitignore`. Nessun push né modifica del remoto.
- **Clone atomico per l'utente:** se il clone fallisce, l'app rimuove i file che ha creato nella cartella e il repository resta "mai sincronizzato" o fallito, mai con una copia parziale considerata valida.
- **Un'operazione per repository:** non partono due sincronizzazioni dello stesso repository insieme (applicato in `:app`).
- **La rimozione non tocca i file:** rimuovere un repository cancella configurazione e token, mai i file della cartella locale (applicato in `:app`).
- **Mai scritture sul remoto:** l'app non esegue push, né crea branch o tag remoti.
