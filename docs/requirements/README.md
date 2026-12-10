# Requirements — android-git-pull

**Target version:** v0.2.0

**State:** baseline

The *what* of the project, one file per requirement (`docs/process/docs.md` §1). The *how* is in `docs/design/`. Every change of scope or behavior is recorded here before updating backlog and implementation (`docs/PROCESS.md` §3, `docs/process/docs.md`). List the requirements with `python3 .agents/tools/backlog.py docs`; read only the files you need.

| File | Content |
| --- | --- |
| `README.md` | goal, actors, scope of the open version, requirement areas |
| `glossary.md` | terms used in requirements, backlog and code |
| `acceptance.md` | release acceptance of the open version |
| `REQ-<AREA>-NNN.md` | one requirement; copy `_TEMPLATE.md` |

## Goal

Tenere aggiornata sul telefono una copia locale di alcuni repository git (note, markdown, documenti), in una cartella dello storage condiviso leggibile da altre app (editor, app di note), senza un client git completo. Dal Pixel di riferimento l'utente registra i propri repository HTTPS, pubblici o privati con token, li clona e li aggiorna con un tocco, singolarmente o tutti insieme, con un comportamento prevedibile quando la copia locale diverge dal remoto.

## Actors

- **Utente:** proprietario del dispositivo e dei repository; configura i repository, avvia clone e pull e legge i file con altre app.
- **Remoto git:** server HTTPS (GitHub, GitLab, Gitea, …) che ospita i repository; autentica con un token quando il repository è privato.

## Scope

Le capacità già realizzate sono descritte dai requisiti `REQ-*`.

### In scope for v0.2.0

- App da avviare dopo un sync riuscito, facoltativa per ogni repository, scelta tra le app installate apribili dal launcher (REQ-SYNC-004, REQ-REPO-002, REQ-REPO-003).
- Azioni della riga dell'elenco: il tocco avvia il Sync, lo scorrimento verso sinistra mostra le icone di modifica e rimozione (REQ-REPO-001, REQ-REPO-003).
- Icona dell'app da avviare dopo il sync nella riga del repository che ne ha una (REQ-REPO-001, REQ-SYNC-004).
- Cambio della cartella locale di un repository dalla modifica, senza toccare i file della cartella precedente (REQ-REPO-003).
- Aggiunta di un repository dal pulsante con l'icona "+" in basso nell'elenco (REQ-REPO-002).
- Scorciatoie "Sync e apri" di un repository con un'app scelta, sulla schermata Home e nel menù del launcher dell'icona di Git Pull: un tocco sincronizza il repository e apre l'app, anche se la sincronizzazione fallisce (dopo il motivo, con il pulsante "Apri <app>") (REQ-SYNC-005, REQ-SYNC-004, REQ-REPO-001).
- Schermata "Settings" aperta dal menù ⋮ dell'elenco, con la scelta della lingua dell'interfaccia tra predefinita di sistema, inglese e italiano (REQ-SET-001, REQ-NFR-002).
- Icona dell'app di debug diversa da quella dell'app ufficiale, a colori e con le icone a tema (REQ-NFR-007).
- APK release firmato pubblicato su GitHub Releases, con una pre-release dell'ultimo `main` aggiornata a ogni merge (REQ-NFR-006).
- README di presentazione con logo, screenshot dell'app e link all'ultima release, alla pre-release in corso e al changelog.

### Out of scope for v0.2.0

Do not introduce these without first updating the requirements and the backlog:

- Avvio di un'app al termine di "Aggiorna tutti".
- Pull automatico o pianificato in background.
- Commit, push e qualsiasi modifica del remoto.
- Autenticazione SSH e remoti non HTTPS.
- Cambio di branch e più branch per repository.

## Areas

Functional requirement IDs: `REQ-<AREA>-NNN`; non-functional: `REQ-NFR-NNN`. Areas used in this project:

| Area | Meaning |
| ---- | ------- |
| `REPO` | configurazione dei repository: elenco, aggiunta, modifica, rimozione |
| `SYNC` | sincronizzazione con il remoto: clone, pull, aggiorna tutti |
| `SET` | impostazioni dell'app: lingua dell'interfaccia e altre opzioni |
| `NFR` | non-functional requirements |
