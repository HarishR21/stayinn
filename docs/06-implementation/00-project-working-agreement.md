# Project working agreement

Approved 2026-12-29 | Version 1.7 | Planning baseline approved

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

Harish R creates one branch per epic from `development` and handles the merges. Each epic suggests a name such as `feature/ep01-foundation-and-local-runtime`. Confirm the current branch against the handoff before editing. Use the same branch for all stories in that epic. Commit each story separately in one or more coherent stages, including its tracking updates. After all stories in the epic are complete, verified and committed, record the final revision and combined checks for Harish R to merge into `development`. Keep `main` for releases and `fix/*` for corrections.

Under DEC-224, Harish R may merge the verified US01-01 scaffold into `development` while EP-01 remains open. After EP-10, Harish R creates a fresh branch from updated `development` for US01-02. Verify and merge that story before EP-11. All other epics retain the normal merge rule.

Run locally through Docker Compose independently of Jenkins. The [deployment contract](../03-architecture/06-deployment-and-operations.md) permits a manual Jenkins run from any branch. Under DEC-288 the manual start selects a branch tip or explicit SHA and a target. Standard deployment requires all checks. CUSTOM may omit checks for private portfolio experiments on either Jenkins target. No automatic trigger or second prompt. Keep full release seed preparation and recovery work until after feature completion.

## US11-03 Automated demo seeding

DEC-286 supersedes DEC-224 only for local US11-03 on feature/ep11-seeder-and-release-verification. US01-02 remains mandatory before US11-01 and US11-02. Harish R manages integration. Only the root demo Compose stack seeds automatically on a fresh database. Hosted loading remains separate.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 1.1 | 2026-12-29 | Harish R | Set the author convention for future entries. |
| 1.2 | 2026-12-29 | Harish R | Clarify application planning scope and owner responsibilities. |
| 1.3 | 2026-12-29 | Harish R | Define complete story delivery, branches, tracking, local runs and manual deployment. |
| 1.4 | 2026-12-29 | Harish R | Record user-managed epic branches and merges with separate story commits. |
| 1.5 | 2026-12-29 | Harish R | Allow the EP-01 scaffold merge and defer deployment verification under DEC-224. |
| 1.6 | 2026-12-31 | Harish R | Apply DEC-286 to local demo seeding. |
| 1.7 | 2026-12-31 | Harish R | Allow DEC-288 private manual experiments and keep release verification separate. |
