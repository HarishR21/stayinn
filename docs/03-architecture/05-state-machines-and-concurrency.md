# Booking state machine and concurrency

| Field | Value |
|---|---|
| Doc ID | ARC-005 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 02 A-H, 04 and 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Business rules](../02-requirements/02-business-rules.md), [acceptance criteria](../02-requirements/06-acceptance-criteria.md), [decisions](../06-implementation/02-decisions-and-flows-log.md) |

## Booking lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT : Guest submits online or fully discounted booking
    [*] --> CONFIRMED : Guest chooses eligible Pay at Hotel
    PENDING_PAYMENT --> CONFIRMED : Payment succeeds before expiry or zero balance settles immediately
    PENDING_PAYMENT --> EXPIRED : System enforces ten-minute deadline
    PENDING_PAYMENT --> CANCELLED : Guest cancels unpaid hold
    CONFIRMED --> CANCELLED : Guest cancels eligible stay
    CONFIRMED --> CHECKED_IN : Partner confirms all rooms after full settlement
    CONFIRMED --> NO_SHOW : System applies hotel-local 23:59 cutoff
    CHECKED_IN --> CHECKED_OUT : Partner completes normal or early checkout
    EXPIRED --> [*]
    CANCELLED --> [*]
    NO_SHOW --> [*]
    CHECKED_OUT --> [*]
```

The initial and final markers are diagram notation. Persist the seven named states. Failed payment leaves a live hold pending. An eligible one-time date change retains CONFIRMED and records a modification. Keep the night count fixed and settle the difference under BR-CHG-03. Record each actual transition in the same transaction as its effects under BR-BKG-05. Repeated processing cannot add a second transition.

## Booking transaction

DEC-093 through DEC-097 require pessimistic database locking. Use PostgreSQL 17 transactions across cooperating Spring services. See the [logical schema](04-data-model-and-er-diagram.md). At scaffold time map these locks to explicit row locks such as SELECT FOR UPDATE and verify them with independent Testcontainers transactions.

1. Authenticate the Guest and validate the request shape. Begin the database transaction. Serialize on the Guest before looking up the creation key. For a matching completed request return its booking. Reject conflicting reuse. Enforce database uniqueness for the Guest and key pair and separately for the public reference.
2. Under the Guest lock, check same-hotel overlap against live commitments. Use the Guest lock even when no matching booking exists, so two simultaneous first bookings cannot both pass. Recheck hotel status, dates and per-room capacities under the relevant locks.
3. Lock the affected room types and nightly inventory in a consistent order. Protect the entire affected type schedule against concurrent allocation or maintenance edits, including overlapping chains of stays. For date or type changes include both old and new resources. Check every night and build a feasible allocation for every requested room together.
4. Protect the coupon and its total and per-Guest usage when present. Recalculate the accepted amount from authoritative data. Reject invalid coupons, stale prices or insufficient inventory without reserving anything. Reconfirmation requires a fresh check.
5. Persist the booking with its price, commission rate and capacity snapshots, creation key, public reference, allocations, nightly inventory effects, coupon effects and initial audit entry. Online booking increases held. Eligible Pay at Hotel increases sold directly. Commit together. Roll back the entire attempted creation on failure.
6. Return the committed result. Keep gateway and email calls outside the transaction. A retry after a lost response returns the same booking without a second hold.

All competing writers must follow a common lock order. Within a resource class use stable identifiers and ascending stay dates. Include booking state locks for transitions. An expired hold encountered by inventory operations must be reconciled once under the same protections. If this requires additional earlier locks, restart with the required resources in order. Never wait for a user or an external provider while holding the locks.

## Coupon and inventory atomicity

Use the same transaction for booking, inventory and coupon effects. Lock the coupon before reading its global and Guest counts. Every writer for that coupon must take this lock, including the first use by a Guest without an existing counter. Reconcile expired reservations before checking capacity. Count live reservations plus consumed uses against each configured limit. If either is exhausted, reject the attempt and roll back all new effects. A second transaction must observe the first committed reservation before deciding whether capacity remains.

Associate the coupon use with the booking. Under the shared lock order, transition a reservation to consumed on confirmation or released on pending cancellation or expiry. Check the current state before changing counters. Payment retries, duplicate callbacks and repeated sweeps must have no further effect. Pay at Hotel consumes one use immediately. A confirmed cancellation, no-show or checkout retains the use.

For a fully discounted booking, create the pending state and immediately record successful zero-value payment and confirmation within the same transaction. Audit both transitions. Convert the reservation to consumed and held inventory to sold exactly once. Commit only the confirmed result, without an external payment request or outstanding hold. This also works for stays longer than three nights because no payment at the hotel is requested.

## Provisional and actual assignments

Keep a private provisional allocation for each reserved room over the entire half-open stay. It proves the booking fits without promising a room number. For each type, preserve checked-in assignments, exclude blocked rooms and find a simultaneous allocation of unassigned stays. Reconsider provisional choices if a different arrangement can satisfy all stays. A greedy failure alone cannot establish that a hotel is sold out.

At check-in the Partner chooses an available physical number. Test that choice as fixed, recompute the remaining provisional allocations and commit the actual assignment only if every other commitment still fits. Recheck the same invariant for maintenance and room changes. See the [two-night examples](../02-requirements/02-business-rules.md).

## Competing payment, cancellation and expiry

After locking, evaluate the current state and fresh server time. Only an unexpired PENDING_PAYMENT booking may confirm via payment. Confirmation moves held to sold exactly once. Pending cancellation before expiry or expiry at the deadline releases the hold and provisional allocations once. Repeated callbacks or sweeps cannot confirm a terminal booking, extend a hold or double-release capacity. The 30-second scheduler is a cleanup mechanism. A late payment cannot win while waiting for the next sweep.

Verify with AC-BKG-04 through AC-BKG-11. Database race tests are planned and have not run.

## Settlement and cancellation

Keep booking, payment and refund states separate per [BR-PAY-01](../02-requirements/02-business-rules.md). Match each incoming result to its original attempt. Serialize repeat results on the same transaction record. If a successful online receipt arrives after expiry, retain the receipt and create one full refund obligation. Never reopen the booking.

For cancellation, lock the booking and affected resources in the shared order. Recalculate the preview from the current locked version and server time. A changed charge requires new consent. Cancellation, check-in and no-show processing compete for one eligible state transition. Commit the terminal transition, release capacity, record any desk debt and persist any refund obligation together. Initiate eligible Razorpay test refunds outside the transaction. A failed or duplicated gateway event must not repeat an inventory release or over-refund a payment.

## Moving a confirmed stay

The booking remains CONFIRMED. Track the proposed dates, repriced snapshot, temporary allocation, deadline and any difference payment separately. Preserve the original allocation until the move commits.

1. Serialize competing modifications on the booking. Recheck ownership, eligibility, duration, overlap, coupon terms and inventory under the same ordering as creation. Protect both schedules. Validate the old and proposed continuous assignments as alternatives, without selling shared nights twice.
2. For an unpaid Pay at Hotel move, update the balance in the switch transaction without a gateway request. For an increase on a prepaid stay, reserve the additional capacity for ten minutes and collect the difference outside the transaction. Prevent other writers from invalidating either feasible outcome. A failed or expired attempt releases only the temporary resources. Never expire the original booking because its change attempt expired.
3. For timely success or a move requiring no collection, lock and validate the pending change against the current booking again. Atomically replace dates and price snapshots, switch allocation, release obsolete capacity, append history and mark the one change used. If the original booking has since been cancelled or checked in, never overwrite that state.
4. Persist any refund due as part of the switch and submit it after commit. A repeated callback cannot consume another change or duplicate settlement. Keep historical snapshots so future cancellation uses the latest accepted stay and previous payments are reconcilable.



## Front desk transitions

Use [BR-DSK-01 through BR-NSH-01](../02-requirements/02-business-rules.md#front-desk-and-no-shows) for local cutoffs. Use current server time after acquiring locks. Keep scheduled dates, actual arrival and departure timestamps and per-night inventory effects distinct.

- **Arrival.** Serialize on the booking and affected room schedules. Validate hotel ownership, CONFIRMED state, time window, full settlement and all actual room numbers together. Revalidate provisional alternatives against existing commitments. Commit assignments, check-in and audit history atomically. Never duplicate a recorded desk receipt on retry.
- **Departure.** Lock the checked-in booking and assigned rooms. Record actual departure, end physical occupancy and persist the release dates, refund choice, any refund obligation and CHECKED_OUT transition together. Preserve retained room-nights. Retry refund delivery independently of checkout. A late flag alone never releases an occupied room.
- **No-show.** Every five minutes find still-confirmed stays whose hotel-local arrival cutoff has passed or been reached, including previous local dates. Under lock, recheck the current arrival date, cutoff and state. A completed check-in or cancellation excludes this transition. Persist NO_SHOW, first-night retention, later releases, any refund or debt, audit entry and notification obligation together. Dispatch after commit. Deduplicate processing by booking and transition.

## Review publication and settlement consistency

Enforce one review per booking with a unique booking reference in the review table. Verify authenticated ownership and CHECKED_OUT on the server. Publish and update the hotel rating consistently. When storing aggregate totals, update rating sum and count atomically with insertion so concurrent reviews of different bookings both contribute. A duplicate cannot increment either value. Derive the average from the original ratings.

Preserve the commission rate captured at booking creation when changing dates. Use the accepted room-night amounts and retained charges for settlement. Keep historical capacity and actual stay records available to [reporting](../02-requirements/02-business-rules.md#reporting-and-settlement). Avoid multiplying room amounts when joining a booking to multiple payments or refunds.

## Transactional outbox and job coordination

Follow [the event matrix and job schedule](../02-requirements/02-business-rules.md#notifications-and-automation). Save a stable event ID and delivery obligations in the transaction that commits the business change. A rollback leaves no deliverable event. Enforce uniqueness on event ID, recipient and channel. Distinct payment attempts have distinct event identities.

Workers claim due deliveries atomically. Persist attempt count, next eligible time, outcome and sanitized error information for each channel. Recover abandoned claims after a worker interruption. Write the inbox entry and its delivery result together. Call SMTP outside the business transaction. Deduplication protects logical deliveries. If a worker stops after SMTP accepts a message but before success is recorded, a retry may still produce a duplicate email.

Automatic and authorized manual runs share the same job logic. Recheck eligibility under lock before changing state. Constrain inventory insertion by room type and date. Reconcile external outcomes against the original transaction reference and persist each effect once. Preserve both the Admin request audit and SYSTEM transition history for manually initiated runs.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 6 lifecycle, allocation and concurrency design. |
| 0.2 | 2026-12-29 | Harish R | Round 7 coupon locking and zero-value confirmation. |
| 0.3 | 2026-12-29 | Harish R | Round 8 refund and replacement inventory transactions. |
| 0.4 | 2026-12-29 | Harish R | Round 9 atomic front desk operations and no-show processing. |
| 0.5 | 2026-12-29 | Harish R | Round 10 consistent review publication and rate snapshots. |
| 0.6 | 2026-12-29 | Harish R | Round 11 outbox and scheduled job coordination. |
| 0.7 | 2026-12-29 | Harish R | Round 13 PostgreSQL locking and schema references. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
