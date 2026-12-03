# REQ-NFR-006 — Distribuzione come APK release firmato

**State:** Active

Ogni versione è distribuita come APK release firmato con la stessa chiave, ottimizzato con R8, pubblicato su GitHub Releases del repository del progetto. La chiave e le sue password non stanno nel repository. Oltre alle versioni rilasciate, una pre-release unica su GitHub Releases contiene l'APK release firmato dell'ultimo `main`, sostituito a ogni merge in `main`, così la versione in corso è sempre installabile. Verifica: l'APK della release si installa sul Pixel di riferimento come aggiornamento del precedente; dopo un merge in `main` l'APK della pre-release corrisponde a quel commit.
