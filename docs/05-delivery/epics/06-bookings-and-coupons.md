# Bookings and coupons

| Field | Value |
|---|---|
| Doc ID | EP-06 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep06-bookings-and-coupons`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

A Guest can book, retrieve and cancel a stay with a real inventory effect.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US06-01 Coupon administration

As an Admin, I can manage promotional offers. As a Guest, I can preview one code against my selection.

- **Start after** US05-02.
- **Technical tasks** — Deliver Admin offer controls and the Guest coupon field with revised totals. Apply one discount before GST with deterministic allocation. Preview reserves nothing.
- **Contracts** — API-CPN-01, API-CPN-02, API-CPN-03, API-CPN-04, API-CPN-05, API-CPN-06.
- **Acceptance criteria** — AC-CPN-01, AC-CPN-02, AC-CPN-05.
- **TC-US06-01** — Exercise a capped percentage and flat code, validity and minima, excess discount and rounding. Disable and retry. Protect financial terms after first use.

## US06-02 Book and manage a stay

As a Guest, I can complete a Pay at Hotel booking and find or cancel it in My Trips.

- **Start after** US06-01.
- **Technical tasks** — Complete checkout with consent, guest details, eligible desk and zero-due outcomes. Lock inventory and coupon counters, snapshot commission, record history, list trips and allow exact cancellation preview and release. Recheck account eligibility under locks. Include missed-arrival processing for the supported methods from the first confirmed stay. Verify desk visibility and the check-in race in US08-03.
- **Contracts** — API-BKG-01, API-BKG-02, API-BKG-03, API-CAN-01, API-CAN-02, API-CPN-01.
- **Acceptance criteria** — AC-NSH-02, AC-BKG-01, AC-BKG-02, AC-BKG-03, AC-BKG-04, AC-BKG-05, AC-BKG-06, AC-BKG-09, AC-BKG-10, AC-BKG-11, AC-CPN-03, AC-CPN-04, AC-CPN-05, AC-CPN-06, AC-COM-01, AC-CAN-02, AC-CAN-03, AC-CAN-04, AC-AUT-04.
- **TC-US06-02** — Book up to three nights, reload the reference and cancel from My Trips. Test a zero-total longer stay. Race the last room, coupon, deactivation and repeated keys. Verify history, remaining debt and no partial writes.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
