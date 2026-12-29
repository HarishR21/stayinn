# Reviews and reports

| Field | Value |
|---|---|
| Doc ID | EP-09 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep09-reviews-and-reports`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

Completed stays produce reviews, retained commission and reproducible reports.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US09-01 Verified reviews

As a Guest, I can publish one review after checkout.

- **Start after** US08-03.
- **Technical tasks** — Offer the form on eligible trips. Publish the limited public identity and update aggregate ratings in search and details atomically.
- **Contracts** — API-REV-01, API-REV-02, API-SRC-01, API-SRC-02.
- **Acceptance criteria** — AC-REV-01, AC-REV-02, AC-REV-03.
- **TC-US09-01** — Race submissions for one stay. Accept one, deny edits and other owners, then check average, count, ordering and hidden contact information.

## US09-02 Hotel commission

As an Admin, I can set future rates and verify retained amounts.

- **Start after** US09-01.
- **Technical tasks** — Implement the rate editor, validation, change history and notifications. Extend settlement checks to every retained amount using the rate captured at creation.
- **Contracts** — API-COM-01, API-COM-02.
- **Acceptance criteria** — AC-COM-01, AC-COM-02, AC-RPT-05.
- **TC-US09-02** — Apply a new rate between booking and date move. Confirm the original rate on the moved booking and the new rate on another. Verify zero and full retention.

## US09-03 Platform reports

As an Admin, I can understand occupancy, rates and city revenue.

- **Start after** US09-02.
- **Technical tasks** — Build filtered cards, accessible tables and Chart.js views with hotel-local historical projections. Reconcile room-night, arrival and settlement facts.
- **Contracts** — API-RPT-01, API-RPT-02, API-RPT-03, API-RPT-04.
- **Acceptance criteria** — AC-RPT-01, AC-RPT-02, AC-RPT-03, AC-RPT-04, AC-RPT-05.
- **TC-US09-03** — Reproduce the occupancy and city examples, test zero denominators and prevent double counting of retained charges and later receipts. Reject Partner access.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
