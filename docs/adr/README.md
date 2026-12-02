# Architecture Decision Records

Use an ADR for a decision with relevant alternatives or long-term consequences that would bloat a design topic in `docs/design/` (`docs/process/docs.md` §2).

- File name: `ADR-NNN-short-slug.md`, starting from `ADR-001`, never reused.
- Copy `_TEMPLATE.md`, write the content in the project language.
- An ADR is created in the branch of the backlog item that takes the decision, and the item references it in `Design references`.
- Accepted ADRs are not rewritten: a changed decision gets a new ADR that supersedes the old one, whose state becomes `Superseded by ADR-NNN`.

| ADR | Title | State | Item |
| --- | ----- | ----- | ---- |
| [ADR-001](ADR-001-accesso-cartelle-storage-condiviso.md) | Accesso di JGit alle cartelle dello storage condiviso | Accepted | SPIKE-001 |
| [ADR-002](ADR-002-versione-jgit.md) | Versione di JGit e regole R8 | Accepted | SPIKE-002 |
