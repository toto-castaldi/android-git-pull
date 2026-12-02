# Requirements — android-git-pull

**Target version:** v0.1.0

**State:** baseline

The *what* of the project, one file per requirement (`docs/process/docs.md` §1). The *how* is in `docs/design/`. Every change of scope or behavior is recorded here before updating backlog and implementation (`docs/PROCESS.md` §3, `docs/process/docs.md`). List the requirements with `python3 .agents/tools/backlog.py docs`; read only the files you need.

| File | Content |
| --- | --- |
| `README.md` | goal, actors, scope of the open version, requirement areas |
| `glossary.md` | terms used in requirements, backlog and code |
| `acceptance.md` | release acceptance of the open version |
| `REQ-<AREA>-NNN.md` | one requirement; copy `_TEMPLATE.md` |

## Goal

Tenere aggiornata sul telefono una copia locale di alcuni repository git (note, markdown, documenti), in una cartella dello storage condiviso leggibile da altre app (editor, app di note), senza un client git completo. Per v0.1.0 il successo è: dal Pixel di riferimento l'utente registra i propri repository HTTPS, pubblici o privati con token, li clona e li aggiorna con un tocco, singolarmente o tutti insieme, con un comportamento prevedibile quando la copia locale diverge dal remoto.

## Actors

- **Utente:** proprietario del dispositivo e dei repository; configura i repository, avvia clone e pull e legge i file con altre app.
- **Remoto git:** server HTTPS (GitHub, GitLab, Gitea, …) che ospita i repository; autentica con un token quando il repository è privato.

## Scope

### In scope for v0.1.0

- Elenco dei repository configurati con l'esito dell'ultima sincronizzazione (REQ-REPO-001).
- Aggiunta, modifica e rimozione di un repository, con cartella scelta dall'utente, token facoltativo e strategia di pull (REQ-REPO-002, REQ-REPO-003).
- Clone e pull manuale di un repository, con strategia `solo fast-forward` o `sovrascrivi con il remoto` (REQ-SYNC-001, REQ-SYNC-002).
- Aggiorna tutti (REQ-SYNC-003).
- APK release firmato pubblicato su GitHub Releases (REQ-NFR-006).
- Icona dell'app ispirata al logo di git e alla sincronizzazione, nella palette delle app di toto-castaldi (REQ-NFR-007).

### Out of scope for v0.1.0

Do not introduce these without first updating the requirements and the backlog:

- Pull automatico o pianificato in background.
- Commit, push e qualsiasi modifica del remoto.
- Autenticazione SSH e remoti non HTTPS.
- Cambio di branch dopo l'aggiunta e gestione di più branch per repository.
- Submodule, Git LFS.
- Pubblicazione su Google Play o F-Droid.

## Areas

Functional requirement IDs: `REQ-<AREA>-NNN`; non-functional: `REQ-NFR-NNN`. Areas used in this project:

| Area | Meaning |
| ---- | ------- |
| `REPO` | configurazione dei repository: elenco, aggiunta, modifica, rimozione |
| `SYNC` | sincronizzazione con il remoto: clone, pull, aggiorna tutti |
| `NFR` | non-functional requirements |
