# Integrations

## Remoti git via JGit

- Il modulo `:git` espone `GitClient` (interfaccia `GitOperations`) con operazioni bloccanti (`clone` e `pull`) che restituiscono un esito tipizzato (`GitResult`: `Success(upToDate)` o `Failure(GitFailure)`), mai eccezioni di JGit; l'app le esegue fuori dal thread principale e traduce `GitFailure` nei motivi di `SyncResult`.
- JGit ignora ogni configurazione git fuori dai repository (di sistema, dell'utente e la propria): `:git` installa un `SystemReader` che restituisce configurazioni vuote, perché su Android non c'è una home valida e le operazioni non devono dipendere dalla macchina.
- Autenticazione HTTPS: se il repository ha un token, è passato a JGit come `UsernamePasswordCredentialsProvider("x-access-token", token)` del singolo comando e non viene conservato da JGit né scritto in `.git/config`. L'URL salvato in `.git/config` non contiene credenziali.
- Il clone parte solo in una cartella assente o vuota: se esiste e non è vuota (o non è una cartella leggibile) l'esito è il motivo storage e nessun file è toccato. Una cartella assente è creata con le cartelle superiori mancanti; se il clone fallisce, anche per un `Error` di JGit, `:git` cancella il contenuto della cartella e le cartelle che ha creato.
- L'azione "Sync" fa il clone se il repository non è segnato come clonato (`cloned` della configurazione), altrimenti il pull con la strategia del repository (`PullMode` di `:git`); un clone o un pull riuscito segna il repository come clonato. Cambiare cartella dalla modifica (REQ-REPO-003) lo ricalcola al salvataggio con `GitOperations.isWorkingCopy` (stessi controlli del pull su `.git`, `origin` e branch, in sola lettura, eseguito fuori dal thread principale): con una copia valida dello stesso URL e branch il Sync successivo fa il pull, altrimenti il clone, che in una cartella non vuota fallisce con il motivo storage. Nessun'altra operazione lo toglie.
- "Update all" (azione della top app bar, REQ-SYNC-003) esegue l'azione "Sync" di ogni repository, uno alla volta nell'ordine dell'elenco preso all'avvio; ogni esito è registrato appena l'operazione termina e un fallimento non ferma i successivi. Parte solo con l'accesso a tutti i file e se nessuna operazione è in corso; mentre è in corso le righe mostrano "Syncing…" o "Waiting…", e "Sync", la modifica (con la rimozione) e il pulsante "+" di aggiunta sono disabilitati. Al termine uno snackbar mostra quanti repository sono riusciti e quanti falliti.
- Il pull (`GitPull`) controlla la copia locale (`invariants.md`); con `solo fast-forward` legge lo stato (`status`, che non conta i file ignorati) prima del fetch; poi recupera il solo branch con la refspec `+refs/heads/<branch>:refs/remotes/origin/<branch>`. Fast-forward: stesso commit è "già aggiornato", `HEAD` non antenato del remoto (anche con commit locali non nel remoto) è storia divergente, altrimenti `merge` con `FF_ONLY`; sovrascrittura: `reset --hard` sul commit remoto e `clean` con cartelle, forza e rispetto di `.gitignore`, "già aggiornato" se prima del fetch la copia non aveva modifiche ed era già al commit remoto.
- Il clone prende solo il branch configurato (`setBranch` e `setBranchesToClone`); un branch configurato che non esiste nel remoto dà il motivo remoto o branch inesistente; clone, fetch e pull hanno un timeout di rete di 30 s, perché senza timeout JGit resta in attesa su una connessione caduta.
- Le operazioni con la rete partono con l'app in primo piano: su API 37 la rete è negata a un'app in background (`APP_BACKGROUND`), e l'errore che ne risulta è un motivo di rete.
- Errori di JGit sono tradotti in `GitFailure` guardando la catena delle cause, secondo il tipo dell'eccezione e i testi del bundle dei messaggi di JGit (`JGitText`, confrontati come formati `MessageFormat`), mai il nome della classe, che R8 offusca nella build release: autenticazione se un messaggio è `notAuthorized`, `noCredentialsProvider` o `authenticationNotSupported`; remoto o branch inesistente per `NoRemoteRepositoryException`, `InvalidRemoteException` o i testi `remoteBranchNotFound`, `remoteDoesNotHaveSpec` (branch sparito dal remoto al fetch del pull), `repositoryNotFound`, `invalidURL`, `URINotSupported`; rete per gli errori di socket, DNS, timeout, TLS e ogni altro errore di trasporto; storage per gli altri `IOException`; altro in ogni altro caso. Il messaggio originale non è mostrato né registrato.
- Versione: JGit `7.8.1.202611041320-r` nel version catalog ([ADR-002](../adr/ADR-002-versione-jgit.md)); dipendenze transitive JavaEWAH, slf4j-api (senza provider: i log di JGit vanno al logger NOP) e commons-codec, con le licenze in `configuration.md`.
- Regole R8, fornite da `:git` come `consumerProguardFiles` perché JGit non ne distribuisce:

  ```
  -keep class * extends org.eclipse.jgit.nls.TranslationBundle {
      public <init>();
      public <fields>;
  }
  -dontwarn java.lang.ProcessHandle
  -dontwarn java.lang.management.ManagementFactory
  -dontwarn javax.management.**
  -dontwarn org.ietf.jgss.**
  ```

  La `-keep` serve perché i bundle dei messaggi sono creati per riflessione e riempiti per nome dai file `.properties` (senza, ogni operazione fallisce con `NoSuchMethodException`); le `-dontwarn` coprono API della JVM assenti su Android (JMX, Kerberos/SPNEGO, `ProcessHandle`) usate solo da percorsi che l'app non attraversa (senza, la build release fallisce).
- L'APK esclude le regole fonetiche di commons-codec (`org/apache/commons/codec/language/**`), che JGit non usa, con `packaging.resources.excludes` di `:app`.

## Avvio di un'app dopo il sync

- La scelta (REQ-SYNC-004) è il campo "Launch after sync" del modulo di aggiunta e modifica: mostra icona e nome dell'app scelta (il nome del pacchetto se non è più installata) o "None", e il pulsante "Choose app" apre un dialogo con "None" seguito dalle app che hanno un'activity `MAIN`/`LAUNCHER`, una per pacchetto, senza l'app stessa, con icona e nome, in ordine alfabetico del nome (`Collator` della lingua del dispositivo). Si salva il nome del pacchetto (`launchApp`, `data-model.md`).
- Riga dell'elenco (REQ-REPO-001): se il repository ha un'app scelta, la riga mostra in posizione finale (elemento trailing delle liste Material 3, 40 dp, in alto a destra) l'icona del launcher dell'app (`getApplicationIcon`), letta fuori dal thread principale; se il pacchetto non è più installato mostra l'icona generica `ic_app_generic` (vector drawable dell'app, icona Material "apps", colore `onSurfaceVariant`). Il testo resta a sinistra e prende lo spazio rimanente; una riga senza app non ha l'elemento e conserva il layout. La descrizione per l'accessibilità è "Opens <nome> after Sync" (`repo_launch_app_icon`), con il nome del pacchetto se l'app non è installata. L'icona dipende dal pacchetto della configurazione, quindi cambiare o togliere l'app dalla modifica aggiorna la riga.
- Visibilità dei pacchetti: il manifest dichiara un elemento `<queries>` con il solo intent `MAIN`/`LAUNCHER`, senza `QUERY_ALL_PACKAGES`; nessun permesso aggiunto.
- Decisione: dopo l'azione "Sync" della riga, se l'esito è un successo (clone, pull o "già aggiornato") e il repository (con la configurazione del momento) ha un'app scelta, il view model chiede l'avvio; un fallimento, un repository senza app o "Update all" non avviano nulla (`LaunchAfterSync`).
- Avvio: `PackageManager.getLaunchIntentForPackage` e `startActivity`. Se l'intent manca (app non installata) o l'avvio fallisce, l'esito del sync resta quello registrato (successo) e uno snackbar dell'elenco spiega che l'app non si è potuta aprire.

## Storage condiviso

- JGit lavora con `java.io.File` sul percorso della cartella scelta, grazie al permesso `MANAGE_EXTERNAL_STORAGE` ("Accesso a tutti i file"), concesso dall'utente dalle impostazioni ([ADR-001](../adr/ADR-001-accesso-cartelle-storage-condiviso.md)).
- La cartella si sceglie con il selettore di sistema (`ACTION_OPEN_DOCUMENT_TREE`), nell'aggiunta e nella modifica (pulsante "Choose folder", che mostra la cartella attuale finché non se ne sceglie un'altra): l'albero `primary:<percorso>` diventa il percorso `/storage/emulated/0/<percorso>`, salvato nella configurazione. Sono rifiutati gli alberi di altri volumi o provider, e le cartelle sotto `Android/data` e `Android/obb`.
- Il permesso resta tra i riavvii e gli aggiornamenti. L'app controlla `Environment.isExternalStorageManager()` all'avvio (e al ritorno in primo piano), all'aggiunta di un repository, al salvataggio di una modifica che cambia cartella e prima di ogni clone o pull; se manca, spiega il motivo e guida l'utente a `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`, e non salva il repository né avvia l'operazione.
- Le altre app leggono i file con i propri mezzi (SAF o i loro permessi), qualunque app li abbia creati; con il permesso l'app sovrascrive e cancella anche file creati o modificati da altre app, come richiede `sovrascrivi con il remoto`.
