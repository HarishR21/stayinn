# Discovery and pricing

| Field | Value |
|---|---|
| Doc ID | EP-05 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep05-discovery-and-pricing`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

Visitors can inspect a real, feasible price for their complete stay.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US05-01 Live hotel search

As a Visitor, I can find eligible hotels and compare total prices.

- **Start after** US04-03.
- **Technical tasks** — Build city lookup, date and occupancy controls, shared nightly pricing and cheapest feasible combinations. Connect cards, filters, sorting and URL pagination to live stock. Show New until reviews exist.
- **Contracts** — API-CAT-01, API-CAT-05, API-SRC-01.
- **Acceptance criteria** — AC-SRC-01, AC-SRC-02, AC-SRC-03, AC-SRC-04, AC-SRC-05, AC-SRC-06, AC-SRC-07, AC-PRC-01, AC-PRC-02, AC-PRC-03, AC-PRC-04.
- **TC-US05-01** — Use two mixed types and check totals inclusive of GST. Test availability across every night, exact sales and GST thresholds, tie order, a shared URL and an empty result.

## US05-02 Hotel details and quote

As a Guest, I can select rooms manually and inspect a complete stay quote.

- **Start after** US05-01.
- **Technical tasks** — Serve the gallery, policies, rating and review list, per-room choices and expandable price breakdown. Restore selection across login. End with a real reviewable quote until booking is available.
- **Contracts** — API-SRC-02, API-SRC-03, API-SRC-04, API-HTL-10, API-REV-01.
- **Acceptance criteria** — AC-SRC-08, AC-SRC-09, AC-SRC-10, AC-SRC-11.
- **TC-US05-02** — Change dates or occupancy and invalidate stale options. Verify room-night totals and a restored selection after login. Confirm that quoting and login create no hold.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
