# Inventory and rates

| Field | Value |
|---|---|
| Doc ID | EP-04 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep04-inventory-and-rates`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

An owner can maintain stock and rates without displacing a stay.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US04-01 Room management

As a Partner, I can manage room types and numbered rooms without losing commitments.

- **Start after** US03-04.
- **Technical tasks** — Provide forms for types, amenities, permitted media, all three occupancy limits, physical rooms and transfers. Derive counts and protect existing assignments and snapshots.
- **Contracts** — API-INV-01, API-INV-02, API-INV-03, API-INV-04, API-INV-05, API-INV-06, API-HTL-10.
- **Acceptance criteria** — AC-INV-01, AC-BKG-01, AC-NFR-05.
- **TC-US04-01** — Add two types and reject a repeated number in the same hotel. Transfer an uncommitted room and verify both counts. Refuse an unsafe reduction using test commitments.

## US04-02 Availability and maintenance

As a Partner, I can see the next 30 days and safely block rooms.

- **Start after** US04-01.
- **Technical tasks** — Build a 30-day view and block and release controls. Maintain future nightly rows, lock affected inventory and test whole-stay feasibility across provisional and fixed allocations.
- **Contracts** — API-INV-07, API-INV-08, API-INV-09, API-INV-10.
- **Acceptance criteria** — AC-INV-02, AC-JOB-02.
- **TC-US04-02** — Block then release a room and compare all counts. Refuse conflicting maintenance with affected dates and references. Reject alternating availability and repeat the daily preparation safely.

## US04-03 Nightly overrides

As a Partner, I can set, replace and remove date-specific rates.

- **Start after** US04-02.
- **Technical tasks** — Integrate single-night and range editing into the calendar. Confirm replacements, audit changes and preserve previous accepted snapshots.
- **Contracts** — API-PRC-01, API-PRC-02, API-PRC-03.
- **Acceptance criteria** — AC-INV-03.
- **TC-US04-03** — Override a Friday, replace the overlapping range only after consent, remove it and see base pricing return. Verify stored prices survive edits.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
