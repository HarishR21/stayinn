# Project working agreement

Approved 2026-12-29 | Version 1.3 | Updated in Round 15

## Requirements and decisions

The [master](../requirements/hotel-booking-platform.md) governs scope, rules, standards and deliverables. Keep it unchanged. Preserve compatible decisions. If any proposal, existing decision or implementation conflicts with it, identify the source section, explain the impact and discuss a compliant correction before changing the affected flow.

Discuss proposed work before editing documents or code. Present open questions with options, a recommendation and trade-offs. Record only confirmed choices as locked. Label assumptions and unresolved questions explicitly. Preserve prior decisions and mark replacements with the superseding ID. Update affected documents, revision histories and traceability from source through rules, features, APIs and tests. Never cut mandatory work.

## Planning and implementation

Focus planning questions and documents on the application, testing, deployment and operations. Harish R manages assessment preparation, recording and video editing separately. Keep all master requirements intact.

Keep planning in one conversation through compaction. Resume from the written record after compaction or in a new implementation conversation. Read the [session checklist](README.md) before work. At each stage update status, decisions and flows, errors and resolutions as applicable. Append a handoff with files, IDs, checks and outcomes, unresolved items and the next task. Distinguish planned work from verified implementation.

Use **Harish R** as the author for new documentation and revision entries. Preserve historical attribution.

## Version control

Make one focused commit per completed planning round. During implementation commit regularly by coherent stage. Include the related tracking updates. Review staged paths and changes, run relevant checks and verify the master is unchanged. Keep unrelated changes out. Follow commit 26f1a51 with a concise type-prefixed subject, a blank line and descriptive bullets.

## Implementation workflow

Use one implementation conversation per [user story](../05-delivery/05-product-backlog.md). Read the epic, traceability row and applicable requirements first. Discuss the outcome and checks before changing files. Work feature by feature. Each completed story leaves the current app runnable with its promised outcome, failure cases and earlier journeys working. Keep unimplemented actions hidden and record gaps honestly. Follow the [definition of done](../05-delivery/06-definition-of-done.md).

Use development for integration and main for releases. Use feature/us01-01-project-scaffold as the naming pattern for work branches and fix/ for corrections. Commit coherent stages within each story. Include tracking updates with the relevant work. Keep each planning round to a single focused commit.

Run locally through Docker Compose independently of Jenkins. The [deployment contract](../03-architecture/06-deployment-and-operations.md) permits a manual Jenkins run from any branch. The manual start approves the exact selected revision and target conditional on passing all checks. No automatic trigger or second prompt. Keep full release seed preparation and recovery work until after feature completion.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 1.1 | 2026-12-29 | Harish R | Set the author convention for future entries. |
| 1.2 | 2026-12-29 | Harish R | Clarify application planning scope and owner responsibilities. |
| 1.3 | 2026-12-29 | Harish R | Define complete story delivery, branches, tracking, local runs and manual deployment. |
