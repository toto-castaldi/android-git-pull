# Context and main flows

```mermaid
flowchart LR
  U[Utente] --> A[app android-git-pull]
  A -- HTTPS + token --> R[(Remoto git)]
  A -- copia locale --> F[Cartella nello storage condiviso]
  O[Altre app: editor, note] -- lettura --> F
```

- L'app parla solo con i remoti configurati, via HTTPS. Nessun server intermedio, account o telemetria.
- **Aggiunta:** l'utente inserisce URL, branch facoltativo, token facoltativo e strategia, e sceglie la cartella. L'app valida i dati e salva la configurazione; il token è cifrato.
- **Clone:** per un repository senza copia locale, `:git` clona il branch seguito nella cartella. In caso di errore l'app ripulisce ciò che ha creato e registra l'esito.
- **Pull:** per un repository clonato, `:git` fa il fetch e poi applica la strategia di pull (`invariants.md`). L'app registra l'esito.
- **Aggiorna tutti:** l'app esegue in sequenza il clone o il pull di ogni repository e raccoglie gli esiti. Un fallimento non ferma i successivi.
- Le operazioni girano fuori dal main thread finché l'app è in primo piano. Non esistono lavori in background pianificati.
