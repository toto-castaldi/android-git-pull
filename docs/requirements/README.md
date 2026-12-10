# Requirements — android-git-pull

**Target version:** none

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

Nessuna versione aperta. Le capacità già realizzate sono descritte dai requisiti `REQ-*`; scope e limiti della prossima versione si scrivono qui quando la si apre.

## Areas

Functional requirement IDs: `REQ-<AREA>-NNN`; non-functional: `REQ-NFR-NNN`. Areas used in this project:

| Area | Meaning |
| ---- | ------- |
| `REPO` | configurazione dei repository: elenco, aggiunta, modifica, rimozione |
| `SYNC` | sincronizzazione con il remoto: clone, pull, aggiorna tutti |
| `SET` | impostazioni dell'app: lingua dell'interfaccia e altre opzioni |
| `NFR` | non-functional requirements |
