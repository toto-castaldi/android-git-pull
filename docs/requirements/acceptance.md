# Release acceptance — v0.1.0

The version can be closed only when, on the Pixel di riferimento with the APK release firmato:

- l'utente aggiunge un repository pubblico senza token e uno privato con token, ciascuno in una propria cartella dello storage condiviso, e li vede in elenco come mai sincronizzati;
- il clone di entrambi riesce e i file sono leggibili da un'altra app; l'elenco mostra l'esito con data e ora;
- dopo un nuovo commit sul remoto, il pull con `solo fast-forward` porta la copia locale al nuovo commit;
- con una modifica locale a un file, il pull con `solo fast-forward` fallisce indicando le modifiche locali e il file resta invariato; dopo aver impostato `sovrascrivi con il remoto`, il pull riesce e il file torna come sul remoto;
- con un repository dal token non valido, "aggiorna tutti" aggiorna gli altri, segna fallito quello e riassume riusciti e falliti;
- dopo il riavvio dell'app elenco, impostazioni ed esiti sono invariati e il token non è mostrato;
- rimuovere un repository lo toglie dall'elenco e lascia i file nella cartella;
- il logcat raccolto durante questi scenari non contiene token;
- l'APK release si installa come aggiornamento della release precedente, se esiste.
