# Definition of done

| Field | Value |
|---|---|
| Doc ID | DEL-006 |
| Status | Approved |
| Version | 1.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Working agreement](../06-implementation/00-project-working-agreement.md), [backlog](05-product-backlog.md), [QA](02-testing-and-qa-strategy.md) |

## Before starting

Read the [session checklist](../06-implementation/README.md), relevant epic, requirements and tests. Confirm the last working revision, dependencies and expected user-visible result. Discuss the story before editing. One story uses one implementation conversation. If interrupted, resume the same scope from its handoff.

## Story completion

- [ ] The actor can complete the promised outcome on the running local Compose application from a documented starting state. The data survives refresh and restart where applicable. No placeholder success, inaccessible next step or broken navigation is exposed.
- [ ] Complete the necessary UI, validation, loading, empty and error states, keyboard access and responsive behavior. Enforce server ownership, role, state and field permissions. Check direct API denial independently of UI controls.
- [ ] Apply versioned migrations and preserve existing data. Verify applicable time, exact money, locking, idempotency, audit, notification and scheduler behavior. Show a clear failure outcome with no partial state.
- [ ] Update affected API documentation, generate the typed Angular client and check for drift. Run relevant unit, integration and UI tests, including linked acceptance scenarios and regression checks. Record actual evidence and explain any inapplicable check.
- [ ] Verify the previous working journey and the new one. Include the relevant AC and TC identifiers, actual test names, commands, results, branch and revision in the implementation record. Update decisions, traceability, errors where applicable and session handoff.
- [ ] Review the diff, check secrets and confirm the master is unchanged. Commit coherent stages with concise subjects and descriptive bullets. Commit each verified story separately on the epic branch.

If a required check is unrun or failing, keep the story **In progress** or **Blocked**. Identify the last verified build and remaining steps. For acceptance cases shared with later stories, record the exact scenarios exercised now and the dependent scenarios due later. A later story cannot close an earlier missing outcome by assumption.

## Epic completion

Check that every story in the epic meets the story criteria and has its own recorded commits. Recheck the combined workflows on the final epic revision. Record the branch, revision, results and any outstanding issues in the handoff. Keep the epic open if any story remains incomplete. Harish R merges the finished branch into `development` and creates the next epic branch.

Under DEC-224, Harish R may merge the verified US01-01 scaffold into `development` while EP-01 remains open. After EP-10, Harish R creates a fresh branch from updated `development` for US01-02. Verify and merge that story before EP-11. All other epics retain the normal merge rule. The scaffold merge does not satisfy AC-OPS-02 or TC-US01-02.

## Release completion

Require all mandatory stories and checks, the full [release checklist](04-deliverables-and-seed-data.md), the three coverage measures, browser and load evidence, post-feature recovery verification and a successful manual pipeline for the selected revision. Record the externally verified application and documentation URLs. Record remaining limitations honestly. Track monthly availability after launch.

## US11-03 Automated demo seeding

DEC-286 supersedes DEC-224 only for local US11-03 on feature/ep11-seeder-and-release-verification. US01-02 remains mandatory before US11-01 and US11-02. Harish R manages integration. Only the root demo Compose stack seeds automatically on a fresh database. Hosted loading remains separate.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story and release acceptance gates. |
| 1.0 | 2026-12-29 | Harish R | Approve completion criteria and distinguish story commits from the epic merge. |
| 1.1 | 2026-12-29 | Harish R | Distinguish the early scaffold merge from EP-01 completion. |
| 1.2 | 2026-12-31 | Harish R | Apply DEC-286 to local demo seeding. |
