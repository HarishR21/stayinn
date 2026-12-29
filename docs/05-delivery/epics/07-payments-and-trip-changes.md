# Payments and trip changes

| Field | Value |
|---|---|
| Doc ID | EP-07 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep07-payments-and-trip-changes`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

A Guest can settle, cancel and move a booking under verified deadlines.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US07-01 Online payment and expiry

As a Guest, I can pay online or safely retry before my hold expires.

- **Start after** US06-02.
- **Technical tasks** — Add the ten-minute hold, Razorpay test checkout, retries, cancellation, expiry worker, verified confirmation and working standard paid cancellation with exact refund and release. Include reconciliation, prepaid no-show settlement and trip status with this feature.
- **Contracts** — API-BKG-01, API-BKG-02, API-BKG-03, API-PAY-01, API-PAY-02, API-PAY-03, API-CAN-01, API-CAN-02.
- **Acceptance criteria** — AC-NSH-01, AC-BKG-08, AC-BKG-10, AC-CPN-04, AC-PAY-01, AC-PAY-02, AC-JOB-01.
- **TC-US07-01** — Pay successfully, fail and retry without extra time, cancel pending at zero charge and race a late receipt against expiry. Preserve the terminal state and refund a late settlement once.

## US07-02 Refund settlement

As a Guest, I can confirm a paid cancellation with an exact and trackable refund.

- **Start after** US07-01.
- **Technical tasks** — Complete the settlement view across all methods. Handle stale previews, multiple payment portions, independent refund status and failed or duplicate gateway results.
- **Contracts** — API-CAN-01, API-CAN-02, API-PAY-03.
- **Acceptance criteria** — AC-CAN-01, AC-CAN-02, AC-CAN-03, AC-CAN-04, AC-PAY-01, AC-PAY-02.
- **TC-US07-02** — Cross the 24-hour boundary after preview. Require fresh consent. Verify first-night retention across rooms and one obligation per refundable portion. Retry after failure without cancelling twice.

## US07-03 Move dates

As a Guest, I can move a confirmed stay once without losing it during payment.

- **Start after** US07-02.
- **Technical tasks** — Show revised dates, coupon and settlement, then apply a same-duration move. Hold only additional capacity during top-up. Run replacement expiry and reconcile desk balances and refunds.
- **Contracts** — API-CHG-01, API-CHG-02, API-PAY-01, API-PAY-02, API-PAY-03, API-BKG-03.
- **Acceptance criteria** — AC-CHG-01, AC-CHG-02, AC-CHG-03, AC-CHG-04, AC-CHG-05, AC-DSK-04, AC-JOB-01, AC-HTL-02.
- **TC-US07-03** — Test higher, lower and equal totals, overlapping old dates, suspended hotel and unpaid desk cases. Fail or expire the top-up and keep original inventory and change entitlement.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
