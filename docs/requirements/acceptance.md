# Release acceptance — v0.2.0

The version can be closed only when, on the Pixel di riferimento with the APK release firmato:

- l'utente sceglie per un repository un'app da avviare dopo il sync e la vede indicata con il suo nome nella configurazione; dopo il riavvio dell'app la scelta è invariata;
- il "Sync" riuscito di quel repository, anche "già aggiornato", avvia l'app scelta; un "Sync" fallito (per esempio con il telefono offline) non la avvia;
- "Aggiorna tutti" non avvia alcuna app;
- dopo aver disinstallato l'app scelta, il "Sync" riesce e compare un messaggio che spiega che l'avvio non è stato possibile;
- togliere l'app scelta dalla configurazione fa sì che il "Sync" non avvii più alcuna app;
- la riga di un repository non ha un pulsante Sync e toccarla avvia il suo Sync; scorrendo la riga verso sinistra compaiono le icone di modifica e rimozione: la prima apre la modifica, la seconda chiede conferma e rimuove il repository lasciando i file nella cartella;
- la riga di un repository con un'app scelta mostra l'icona di quell'app insieme alle altre informazioni; la riga di un repository senza app scelta non mostra alcuna icona di app;
- l'aggiunta di un repository si avvia dal pulsante con l'icona "+" in basso nell'elenco, senza testo;
- cambiando nella modifica la cartella di un repository clonato con una cartella vuota, la cartella precedente resta intatta, il repository risulta mai sincronizzato e il Sync successivo clona nella nuova cartella; scegliendo una cartella che contiene già una copia dello stesso repository, il Sync ne fa il pull;
- dalla riga di un repository con un'app scelta si aggiunge alla schermata Home una scorciatoia con l'icona di quell'app e il nome del repository; toccarla sincronizza il repository e apre l'app senza mostrare l'elenco, anche con il telefono offline (dopo il motivo del fallimento, toccando "Apri <app>"); tenendo premuta l'icona di Git Pull il menù del launcher mostra la stessa voce; rimosso il repository, la scorciatoia è disattivata;
- un repository configurato con v0.1.0 si legge senza app scelta e si sincronizza come prima;
- l'APK release si installa come aggiornamento di v0.1.0.
