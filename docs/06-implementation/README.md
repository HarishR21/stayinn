# Implementation Context & Codex Memory Guide

This folder (`docs/06-implementation/`) is the **living memory layer** for **StayInn**, built across multiple Codex conversations. It keeps every new conversation lightweight, accurate, and aligned with locked decisions, current progress, and past bug resolutions.

---

## Generic Bootstrap Prompt (Copy-Paste into Every New Codex Session)

> Read [the working agreement](00-project-working-agreement.md), the [master](../requirements/hotel-booking-platform.md) and the [index](../README.md). Discuss changes before editing.
>
> Read the following project context files before making any plan or code change:
> 1. `docs/06-implementation/01-implementation-status.md` (what is done, in progress, blocked, and next)
> 2. `docs/06-implementation/02-decisions-and-flows-log.md` (locked business/technical decisions and core flows)
> 3. `docs/06-implementation/03-error-and-resolution-log.md` (errors already hit, root causes, and preventive rules)
> 4. `docs/06-implementation/04-session-handoff-log.md` (latest session summary and immediate next step)
>
> Then inspect the specific requirement, architecture, or module/API docs relevant to today's task (indexed in `docs/README.md`). Follow all documented naming, ID, locking, money (`BigDecimal`), and UTC/timezone conventions strictly. Do not contradict locked decisions without flagging it first.
>
> Before finishing this session, update `01-implementation-status.md`, append any new decisions or errors to `02-decisions-and-flows-log.md` / `03-error-and-resolution-log.md`, and add a short entry to `04-session-handoff-log.md`.
>
> **Today's task** is one story from the [backlog](../05-delivery/05-product-backlog.md). Check the epic branch that Harish R created and continue on it across story conversations. Commit the story separately and leave merges to Harish R. Apply the DEC-224 exception in the working agreement for EP-01. Read its epic, [traceability row](../02-requirements/07-requirements-traceability-matrix.md) and [definition of done](../05-delivery/06-definition-of-done.md). Discuss the outcome before editing. Leave the app runnable in Docker Compose and record actual verification.

---

## Maintenance Rules

1. **Keep entries concise and factual.** Every file here is read repeatedly across sessions — prefer crisp tables and bullet points over long essays.
2. **Never delete historical error or decision entries.** Mark superseded decisions as `SUPERSEDED by DEC-NNN` so future sessions do not re-introduce old approaches.
3. **Update status atomically** when finishing a task (only mark `Done` after tests/verification pass).
4. **Always cite paths, test names, and rule IDs** (e.g., `BR-AVL-02`, `API-BKG-01`, `ERR-004`).
5. **Single source of truth:** Detailed specifications live in `01-product/` through `05-delivery/`; this folder summarizes and links to them.
