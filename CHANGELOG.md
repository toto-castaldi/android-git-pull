# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project follows [Semantic Versioning](https://semver.org/). Entries are written in the project language and reference the backlog item ID. Each section is generated from the backlog when the version closes (`backlog changelog`); `[Unreleased]` stays empty, and `backlog changelog` shows the open version.

## [Unreleased]

## [0.2.0] - 2026-12-10

### Added

- per ogni repository si può scegliere un'app da aprire dopo un Sync riuscito della sua riga (US-007)
- dalla modifica si può cambiare la cartella locale di un repository; una copia git valida già presente viene adottata (US-010)
- la riga di un repository mostra l'icona dell'app che si apre dopo il sync (US-011)
- menù ⋮ con la schermata Settings per scegliere la lingua dell'app (predefinita di sistema, inglese, italiano) (US-012)
- scorciatoia sulla schermata Home che sincronizza un repository e apre la sua app con un tocco (US-013)
- tenendo premuta l'icona di Git Pull, il menù offre "Sync e apri" per ogni repository con un'app scelta (US-014)
- pre-release next su GitHub con l'APK firmato dell'ultimo main, aggiornata a ogni merge (TEC-005)

### Changed

- toccare la riga di un repository avvia il Sync; scorrendola a sinistra compaiono Modifica e Rimuovi, spiegati da una nota in cima all'elenco (US-008)
- il pulsante per aggiungere un repository mostra solo l'icona "+" (US-009)
- README con logo, screenshot e link all'ultima release, alla pre-release in corso e al changelog (TEC-006)

## [0.1.0] - 2026-12-02

### Added

- elenco dei repository e aggiunta di un repository con URL HTTPS, branch, cartella, token cifrato e strategia di pull (US-001)
- clone di un repository nella sua cartella vuota con il pulsante Sync dell'elenco, con l'esito e il motivo dell'errore (US-002)
- Sync di un repository già clonato lo aggiorna dal remoto in solo fast-forward o sovrascrivendo la copia locale (US-003)
- comando Update all che clona o aggiorna tutti i repository uno alla volta e riassume riusciti e falliti (US-004)
- modifica di nome, branch, token e strategia di un repository e rimozione con conferma che non tocca i file della cartella (US-005)
- icona dell'app ispirata al logo di git con frecce di sincronizzazione, anche nella versione per le icone a tema (US-006)
- documentazione iniziale del progetto: requisiti, design e backlog di v0.1.0 (TEC-001)
- APK release firmato e ottimizzato con R8, pubblicato su GitHub Releases (TEC-003)
