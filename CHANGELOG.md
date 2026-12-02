# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project follows [Semantic Versioning](https://semver.org/). Entries are written in the project language and reference the backlog item ID. Each section is generated from the backlog when the version closes (`backlog changelog`); `[Unreleased]` stays empty, and `backlog changelog` shows the open version.

## [Unreleased]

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
