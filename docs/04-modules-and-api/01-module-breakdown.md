# Module breakdown

| Field | Value |
|---|---|
| Doc ID | MOD-001 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Backend](../03-architecture/07-backend-architecture.md), [frontend](../03-architecture/03-frontend-architecture.md), [API catalog](02-api-specification.md) |

## Ownership

One Spring Boot process hosts these feature packages. One Angular app loads portal features on demand. The API column maps to ID prefixes in the catalog. Internal packages participate through services and scheduled work. Keep authorization, validation and state changes in the backend.

| Packages | Owns and provides | Angular consumers | API groups and governing requirements |
|---|---|---|---|
| auth, user | Registration, OTP, credentials, revocable sessions, profile, account eligibility and Admin invitations | Auth forms, guards, profile, Admin account list | AUT, USR / FR-AUT-01 to 14 |
| partner | Partner application, status, rejection and approval | Partner onboarding, Admin queue | PRT / FR-AUT-03 |
| hotel | City and amenity catalogs, hotel submission, ownership, publication, media and restricted edits | Guest details, Partner listings, Admin approvals and catalogs | CAT, HTL / PRD-004, BR-CAT-01 to 04 |
| inventory | Room types, rooms, maintenance, daily counts, provisional allocations and physical feasibility | Partner setup, calendar and desk | INV / BR-CAT-05 to 07, BR-INV-01 to 06, BR-MNT-01 to 02 |
| search | Eligible combinations, sorting, filters and page selection | Guest discovery and hotel details | SRC / FR-SRC-01 to 11 |
| pricing | Rate overrides, ordered adjustments, allocation of discounts and GST per room-night | Partner rate editor, Guest quote breakdown | PRC / BR-PRC-01 to 04 |
| coupon | Coupon terms, eligibility, reservation and consumption counters | Guest review, Admin coupon management | CPN / FR-CPN-01 to 04 |
| booking | Creation, overlap, consent, snapshots, transitions, trips, cancellation, date changes and no-shows | Guest checkout, My Trips and Partner desk | BKG, CAN, CHG / FR-BKG-01 to 07, FR-CAN, FR-CHG, FR-NSH |
| payment, refund | Test orders, verified outcomes, desk collections, refund obligations and reconciliation | Guest payment and trip details, Partner balance | PAY, DSK / FR-PAY, BR-REF-01, BR-DSK-02 |
| frontdesk | Hotel queues, eligible assignments and departure previews. Calls booking and inventory services for transitions. | Partner desk | DSK / FR-DSK-01 to 05 |
| review | One review per eligible stay and published hotel rating | My Trips, results and details | REV / FR-REV-01 to 02 |
| commission, reporting | Hotel rates, historical settlement calculations and read-only reporting projections | Admin rate settings and dashboard | COM, RPT / FR-COM, FR-RPT |
| notification, audit | Outbox, dispatch, inbox and append-only activity records | Portal bell and inbox | NTF / FR-NTF, FR-AUT-09 |
| config, shared | Scheduling configuration, job dispatch, time, exact money, error mapping and correlation | API infrastructure, restricted job controls | JOB / FR-JOB, NFR-API-01 |

## Collaboration rules

- Resolve the authenticated user and hotel scope on every call. Pass identifiers and typed results across feature services. Keep write access to entities and repositories within the owner. Keep generated Angular clients behind feature services.
- Search asks inventory for feasible combinations and pricing for totals. Booking uses those same policies under locks. Coupon previews reserve nothing. Booking coordinates a single transaction for inventory, coupon capacity, state, history and outbox. See [transaction boundaries](../03-architecture/05-state-machines-and-concurrency.md).
- Payment verifies a provider result before booking applies it. Refund records survive a provider failure. Use [integration adapters](../03-architecture/10-integration-architecture.md) outside business locks. Schedulers invoke the same domain services with SYSTEM attribution.
- Front desk submits the complete assignment or departure decision. Booking rechecks state, inventory validates the room set, payment confirms collection and the transition commits atomically with its effects.
- Reporting reads historical facts and original rates. Reviews update public aggregates on publication. Notification failure cannot undo committed business changes. Deny unauthorized cross-hotel access even when a caller knows a valid UUID.

## Coverage source sets

Report line coverage separately under NFR-TST-01. Include hand-written production code only. Keep generated clients, build output, test fixtures and test code outside the measured sources.

| Measure | Minimum | Included production code |
|---|---|---|
| Backend business logic | 90% | Domain policies, services, validators, calculators, state transitions, scheduled decisions and business branches in custom persistence or integration code across the packages above |
| Backend overall | 80% | All hand-written backend production classes, including controllers, repositories, mappers, security, configuration and adapters |
| Frontend business logic | 75% | Feature services, form validators, guards, state and selection logic, formatters, interceptors and component logic that decides behavior |

Keep calculation and decision logic in testable classes. Verify the inclusion patterns against the actual scaffold. Test database constraints, SQL and UI behavior separately from line coverage.

## Verification by boundary

Exercise controllers with MockMvc and role, ownership and state variations. Test service calculations with a controlled clock. Use real PostgreSQL transactions for contention, rollback and retry cases. Verify Angular against generated contracts and the [acceptance criteria](../02-requirements/06-acceptance-criteria.md). Test across modules from search through payment, desk, review and reporting, including rejected transitions.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 14 module ownership, dependencies and verification boundaries. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
