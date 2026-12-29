# Front desk and no-shows

| Field | Value |
|---|---|
| Doc ID | EP-08 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep08-front-desk-and-no-shows`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

A Partner can operate a complete day at the desk and reconcile missed arrivals.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US08-01 Arrivals and room assignment

As a Partner, I can collect the desk balance and check in all rooms together.

- **Start after** US07-03.
- **Technical tasks** — Implement scoped queues, lookup, desk receipts, eligible room suggestions and atomic assignment. Reject unsafe alternatives. Store actor and actual time.
- **Contracts** — API-DSK-01, API-DSK-02, API-DSK-03, API-DSK-04.
- **Acceptance criteria** — AC-DSK-01, AC-DSK-02, AC-DSK-03, AC-DSK-04, AC-BKG-07.
- **TC-US08-01** — Test wrong ownership, partial payment, duplicate receipt, blocked rooms and check-in at noon and 23:59. Verify an unsafe pair leaves both rooms unassigned.

## US08-02 Departures

As a Partner, I can check out a stay and choose the early refund.

- **Start after** US08-01.
- **Technical tasks** — Show due and overdue departures, unused-night preview and all-or-none settlement. Release the correct inventory and end physical occupancy in one transition.
- **Contracts** — API-DSK-01, API-DSK-05, API-DSK-06.
- **Acceptance criteria** — AC-DSK-05, AC-DSK-06.
- **TC-US08-02** — Compare 11:00 with one second later for both refund choices. Keep an overdue room unavailable until actual checkout and charge no extra fee.

## US08-03 Missed arrivals

As a Partner, I can see no-shows and outstanding first-night charges.

- **Start after** US08-02.
- **Technical tasks** — Enforce the cutoff when processing arrivals. Sweep overdue confirmations, settle the first night, release later nights, notify and display resulting debts. SYSTEM owns the transition.
- **Contracts** — API-DSK-01, API-DSK-03, API-BKG-03.
- **Acceptance criteria** — AC-NSH-01, AC-NSH-02, AC-NSH-03, AC-JOB-01.
- **TC-US08-03** — Race a check-in with the cutoff. Repeat a missed run after midnight for prepaid and desk stays. Verify a single effect, correct refunds and no change to checked-in stays.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
