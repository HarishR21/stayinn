# Release verification and delivery

| Field | Value |
|---|---|
| Doc ID | EP-11 |
| Status | Approved |
| Version | 1.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep11-release-verification-and-delivery`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

The final dataset and verified public deployment run on the same reviewed revision.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US11-01 Release rehearsal

As an Operator, I can verify the completed app and recover a working copy.

- **Start after** US01-02 is verified and merged following EP-10 (DEC-224).
- **Technical tasks** — Run full cross-role, security, accessibility, migration and load suites on isolated fixtures. After features, implement backup and test recovery on a separate target. Rehearse hosting and rollback.
- **Contracts** — API-DOC-01, API-DOC-02.
- **Acceptance criteria** — AC-NFR-01, AC-NFR-02, AC-NFR-03, AC-NFR-04, AC-NFR-05, AC-NFR-06, AC-NFR-07, AC-NFR-08, AC-NFR-09, AC-NFR-10, AC-OPS-02.
- **TC-US11-01** — Record browser versions, measured p95 values, coverage, race evidence, restored totals and elapsed recovery time. Confirm failed upgrades cannot erase the working stack.

## US11-02 Seed and publish

As an Operator, I can release the verified application with the final dataset.

- **Start after** US11-01.
- **Technical tasks** — After full implementation, agree remaining seed choices, load and verify the required dataset once, then smoke test the reviewed release. Finish setup instructions, known issues and the feature status list.
- **Contracts** — API-DOC-01, API-DOC-02, API-SRC-01.
- **Acceptance criteria** — AC-OPS-03, AC-AUT-05, AC-NFR-08.
- **TC-US11-02** — Verify repeat startup, required accounts and booking span. Check external HTTPS, documentation and all role journeys. Confirm private endpoints remain inaccessible and record the deployed revision.

## US11-03 Automated demo seeding

DEC-286 supersedes DEC-224 only for local US11-03 on feature/ep11-seeder-and-release-verification. US01-02 remains mandatory before US11-01 and US11-02. Harish R manages integration. Only the root demo Compose stack seeds automatically on a fresh database. Hosted loading remains separate.

As an operator I can start a populated local demo with docker compose up --build -d after external settings setup.

- TC-US11-03 covers master 04 seed data, FR-AUT-14, AC-AUT-05 and local portions of AC-OPS-03. Check eight demo logins, search and images, desk operations, trips, cancellation, simulated refunds, reviews, inbox and report totals.
- Require three cities, twelve searchable hotels plus three moderation cases, three room types each, two approved Partners, one Admin, 150 Guests, three coupons and 2,400 stays across seven states spanning two calendar months each way from load time.
- Verify inventory continuity, money, histories, no external side effects, rollback and restart preservation. Leave image boundary and burst testing to US11-01.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
| 1.1 | 2026-12-29 | Harish R | Require verified deployment before release rehearsal. |
| 1.2 | 2026-12-31 | Harish R | Apply DEC-286 to local demo seeding. |
