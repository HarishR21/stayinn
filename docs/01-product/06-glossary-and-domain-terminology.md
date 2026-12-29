# Glossary and domain terminology

| Field | Value |
|---|---|
| Doc ID | PRD-006 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Actors](03-actors-and-responsibilities.md), [rules](../02-requirements/02-business-rules.md), [state transitions](../03-architecture/05-state-machines-and-concurrency.md) |

## Marketplace and inventory

| Term | Meaning in StayInn |
|---|---|
| Visitor / Guest | Public discovery needs no account. A Guest is the signed-in owner of a booking. |
| Partner / Admin / SYSTEM | Partner operates owned hotels. Admin governs the marketplace. SYSTEM identifies automated actions. |
| Room type / room | A type defines rates, amenities and occupancy limits. A room is one physical number within a hotel. |
| Room-night | One physical room for one local stay date. A two-room, three-night booking consumes six room-nights. |
| Active / blocked / sellable | Active physical count less maintenance blocks equals sellable capacity for a type and night. |
| Held / sold / free | A hold temporarily reserves inventory. Sold counts committed units under BR-INV-01. Free equals sellable less held and sold. |
| Continuous availability | One eligible physical room can cover the entire stay for each requested room while preserving all other commitments. |
| Provisional allocation | An internal feasible room choice. The Partner confirms the actual number at check-in. |
| Local date / instant | A hotel business date uses its time zone. A recorded event is an instant stored in UTC. |

## Booking and finance

| Term | Meaning in StayInn |
|---|---|
| Quote / snapshot | A quote is a live estimate. Creation locks the accepted breakdown. A successful date move creates a new snapshot and preserves the old one. |
| Booking UUID / reference | The UUID identifies a resource in the API. The readable reference supports confirmation and desk lookup. Both require access checks. |
| Pending / confirmed | PENDING_PAYMENT holds stock for ten minutes. CONFIRMED commits stock and may still have an unpaid desk balance. |
| Checked in / checked out | CHECKED_IN records actual room assignment. CHECKED_OUT ends physical occupancy and enables one review. |
| Expired / cancelled / no-show | EXPIRED ends an unpaid hold. CANCELLED ends a Guest-cancelled stay. NO_SHOW records missed arrival at the local cutoff. |
| Coupon reservation / use | A pending reservation protects limited capacity. Confirmation consumes a use. Later cancellation preserves consumption. |
| GST | Goods and Services Tax calculated on each discounted room-night under the master bands. |
| Retained charge / refund / receivable | The charge kept under the rules, the collected excess owed back and the unpaid amount still due are separate values. |
| Commission / payout | Apply the saved percentage to retained discounted pre-tax room revenue. The remainder is calculated Partner payout. |
| Occupancy / ADR / RevPAR | Occupied divided by available room-nights as a percentage. Average daily rate divides occupied room revenue by occupied room-nights. Revenue per available room divides that revenue by available room-nights. |
| Cancellation / no-show rates | Cancelled after confirmation divided by confirmed arrivals. No-shows divided by confirmed arrivals after excluding cancellations. Use N/A for a zero denominator. |

## Delivery and integration

| Term | Meaning in StayInn |
|---|---|
| OTP / CSRF | One-time password for email verification or login. Cross-site request forgery protection uses a separate token on modifying browser requests. |
| Idempotency key | Identifies retries of the same Guest booking request so a retry cannot duplicate its effects. |
| Outbox | Durable events written with business changes and delivered independently after commit. |
| OpenAPI / DTO | OpenAPI describes enabled operations. A data transfer object defines the typed request or response exchanged with the application. |
| Epic / user story / test case | A group of related outcomes, one independently verifiable increment and a repeatable check with expected results. |
| Revision / image pair | The selected Git commit and the matching frontend and backend container images built from that commit. |

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 shared business, interface and delivery terminology. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
