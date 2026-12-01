# Test strategy

- **Unit test JVM (gate):** `:git` contro repository locali di prova creati da JGit in memoria (`InMemoryRepository`) o con un remoto finto in memoria. Coprono clone, fast-forward, rifiuto per modifiche locali o storia divergente, sovrascrittura e mappatura degli errori. `:app` copre la validazione dei dati, gli stati dell'elenco e "aggiorna tutti" con operazioni simulate. Nessun file, rete o processo reale.
- **Test JVM con filesystem:** eventuali test di `:git` su cartelle temporanee reali sono test di integrazione, fuori dal gate.
- **Test strumentali (`connectedDebugAndroidTest`):** sul Pixel di riferimento via `adb`, per Keystore, persistenza, accesso alla cartella e interfaccia.
- **End-to-end:** clone e pull reali di un repository pubblico e di uno privato con token sul Pixel di riferimento, con la build release per i criteri che la riguardano, e lettura del logcat per i token. Non si simula il remoto per dichiarare verificata un'integrazione reale.
