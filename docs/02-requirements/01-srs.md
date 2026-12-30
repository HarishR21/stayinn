# Software requirements specification

| Field | Value |
|---|---|
| Doc ID | REQ-001 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-30 |
| Source Reference | [Master sections 02 A-H, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [Rules](02-business-rules.md), [access](03-auth-and-rbac-matrix.md), [journeys](05-use-cases-and-user-journeys.md), [acceptance](06-acceptance-criteria.md) |

## Scope

This specification covers catalog and Partner operations, public discovery through booking creation, holds, My Trips, pricing, coupons, payments, refunds, date changes, front desk operations, reviews, Admin reports, notifications and scheduled work. See [the decision register](../06-implementation/02-decisions-and-flows-log.md) for DEC-067 through DEC-157. Apply [REQ-004](04-non-functional-requirements.md) across all portals, APIs and scheduled operations.

## Search and discovery

| ID | Required behavior | Decisions |
|---|---|---|
| FR-SRC-01 | Visitors and Guests can search active cities by partial name regardless of case. Show city and state and require a catalog selection. Start with no city, check-in today where eligible, checkout tomorrow, one room, two adults and zero children. | DEC-067, DEC-068 |
| FR-SRC-02 | Accept one to four room entries, each with its own adult and child counts, for one to 30 nights. Enforce the master booking window in hotel-local dates. Validate on the server under BR-SRC-01. | DEC-069 to DEC-071 |
| FR-SRC-03 | Return approved hotels in the selected city with a feasible allocation for the whole request. Allow single or mixed types and enforce BR-INV-01 to BR-INV-03. | DEC-072, DEC-073 |
| FR-SRC-04 | Show one card per hotel with cover image, name, city and location, average rating and review count, selected amenities, recommended room combination, room and night counts, starting total, included GST and View details. Use BR-SRC-02. | DEC-074 to DEC-076 |
| FR-SRC-05 | Filter by complete stay price, minimum rating and all selected amenities. Sort total price or rating ascending or descending. Default to price ascending. Apply BR-SRC-03 and BR-SRC-04 before server pagination at ten hotels per page. | DEC-077 to DEC-081 |
| FR-SRC-06 | Preserve city, dates, per-room counts, filters, sort and page in query parameters so refresh, Back and shared links reconstruct the search using live data. | DEC-082 |
| FR-SRC-07 | Show gallery, hotel name, location, rating and count, description, amenities, standard local check-in and checkout, cancellation policy and reviews. Allow changes to dates and occupancy. Display eligible types with images where available, capacities, amenities, descriptions, live prices, booking summary and Continue. | DEC-083 |
| FR-SRC-08 | Require manual room type selection for each room. Recompute eligible choices and the total after every change. A recommendation does not select rooms. Only allow a complete valid selection to proceed. | DEC-084 |
| FR-SRC-09 | Expand each selected room by night. Show base, any replacing override, each applicable adjustment in order, subtotal, applicable pre-tax coupon allocation, GST and total. Sum to the displayed booking total using exact decimal amounts. | DEC-085 |
| FR-SRC-10 | Revalidate the selected combination and price at booking creation. On a changed price show the revised breakdown and request explicit acceptance. On lost availability report sold out. Follow BR-SRC-05. | DEC-086 |
| FR-SRC-11 | Preserve hotel, dates, per-room counts and selected types through login or registration. Return an authenticated Guest to review and revalidate. Never create a hold while browsing or authenticating. | DEC-087 |

## Booking and My Trips

| ID | Required behavior | Rules |
|---|---|---|
| FR-BKG-01 | In room type setup collect maximum total occupancy and separate adult and child limits. Suggest the total for both category limits and let the Partner confirm or customize them. Enforce all three limits per room in search, selection and booking. | BR-CAT-05, BR-SRC-01 |
| FR-BKG-02 | Require the authenticated Guest as primary guest. Require name and mobile, prefill email from the account and retain each room's adult and child counts. Other occupant names and special requests are optional. Do not request government ID. | BR-BKG-01 |
| FR-BKG-03 | Validate the hotel, dates, room types, room quantities and overlapping stays again at submission. Never create a partial multi-room booking. | BR-BKG-01, BR-BKG-02 |
| FR-BKG-04 | Return one stable, random, human-readable public booking reference, for example STY-7K4M9Q2X. Keep the internal ID separate. Check ownership or authorized hotel access even when the reference is known. Protect creation retries with an idempotency key. | BR-BKG-03 |
| FR-BKG-05 | Recheck the accepted quote, coupon, nightly counts and continuous room allocation together. Save provisional allocations internally. Return a clear sold-out error on lost inventory. Only the Partner assigns physical rooms at check-in. | BR-SRC-05, BR-INV-02, BR-INV-03 |
| FR-BKG-06 | Online creation with a positive balance returns PENDING_PAYMENT and the server deadline. Allow payment retry or cancellation while pending. Pay at Hotel confirms immediately for eligible stays. Record the initial state and every transition. | BR-BKG-04, BR-BKG-05 |
| FR-BKG-07 | Show only the signed-in Guest's bookings in My Trips, grouped by state as below. Move a booking to its new group when its state changes. | BR-BKG-05 |

| My Trips tab | States |
|---|---|
| Pending Payment | PENDING_PAYMENT |
| Upcoming | CONFIRMED |
| Active Stay | CHECKED_IN |
| Past | CHECKED_OUT |
| Cancelled & Others | CANCELLED, EXPIRED, NO_SHOW |

See [booking state machine and concurrency](../03-architecture/05-state-machines-and-concurrency.md) for transition triggers and transaction boundaries.

## Pricing and coupon management

| ID | Required behavior | Rules |
|---|---|---|
| FR-PRC-01 | Use one server pricing calculation for discovery, details, review and creation. Use the pre-request occupancy of each type and night. Never count pending holds as sales. | BR-PRC-01 to BR-PRC-03 |
| FR-PRC-02 | Show the adjusted subtotal, apportioned coupon, post-discount net, GST rate, tax and total per room-night. Reconcile to the booking total and persist the accepted breakdown at creation. | BR-PRC-04, BR-CPN-02 |
| FR-CPN-01 | Let the Guest preview one percentage or flat code. Explain rejection, preserve the selection and recheck eligibility at creation. Preview alone reserves nothing. | BR-CPN-01 |
| FR-CPN-02 | Protect total and per-Guest usage under concurrency, including pending reservations, immediate confirmations, retries and expiry. | BR-CPN-03 |
| FR-CPN-03 | Admin can configure the code, discount type and value, percentage cap, minimum value and nights, validity, global and per-Guest limits and active status. Enforce financial edit restrictions on the server. | BR-CPN-04 |
| FR-CPN-04 | For a fully discounted stay, show immediate confirmation with zero due. Record a zero-value payment outcome without opening checkout. | BR-CPN-05 |
| FR-COM-01 | Calculate commission and payout from discounted pre-tax room revenue at the hotel rate saved at booking creation. | BR-COM-01 |

## Payments, refunds and date changes

| ID | Required behavior | Rules |
|---|---|---|
| FR-PAY-01 | Track each attempt and refund with separate statuses, amounts, references, timestamps and failures. Initiate Razorpay test refunds for eligible payments. Deduplicate repeat results. | BR-PAY-01 |
| FR-PAY-02 | Handle late success automatically. Show the expired booking and refund status without restoring inventory. | BR-PAY-01 |
| FR-CAN-01 | In My Trips, show the owning Guest a full-booking preview with the locked first-night calculation, exact refund and remaining amount due. Revalidate before accepting confirmation. | BR-CAN-01, BR-REF-01 |
| FR-CAN-02 | Cancel and release inventory once. Track any refund to completion separately. Preserve the desk charge for an unpaid late cancellation. | BR-REF-01 |
| FR-CHG-01 | Offer one date move before scheduled check-in for an eligible confirmed booking. Keep duration fixed in the UI and enforce it again on the server for both payment methods. | BR-CHG-01 |
| FR-CHG-02 | Display replacement dates, current nightly prices, original coupon eligibility, revised GST, new total and settlement difference. Require consent to the revised quote. | BR-CHG-02 |
| FR-CHG-03 | Preserve the original stay during additional payment. Commit the new stay and consume the entitlement only on success. Release obsolete capacity and initiate any paid excess refund. | BR-CHG-03 |

## Partner front desk and automated no-shows

| ID | Required behavior | Rules |
|---|---|---|
| FR-DSK-01 | For the selected owned hotel, display today's arrivals and departures, currently checked-in stays, overdue departures and pending desk payments. Allow lookup by booking reference or Guest name. Apply the hotel scope to every list, search and action. | BR-DSK-01, BR-DSK-04 |
| FR-DSK-02 | Show provisional room suggestions and eligible alternatives. Require Partner confirmation. Check in the whole booking atomically during the arrival window. Reject partial assignment and transfers after check-in. | BR-DSK-01 |
| FR-DSK-03 | Show the repriced outstanding desk balance after a date move. Require full settlement before completing check-in and prevent duplicate collection. | BR-DSK-02 |
| FR-DSK-04 | Preview early departure nights and refund amount. Let the Partner choose all or none. Complete checkout and release unused inventory regardless of refund choice. | BR-DSK-03 |
| FR-DSK-05 | Highlight overdue departures, prevent occupied-room reassignment and support fee-free late checkout without automatic checkout or a cleaning workflow. | BR-DSK-04 |
| FR-NSH-01 | Mark eligible no-shows automatically. Retain first-night charges, release later nights, initiate refunds or record desk amounts due, retain coupon use, notify the Guest and audit the transition. | BR-NSH-01 |

## Reviews and Admin reporting

| ID | Required behavior | Rules |
|---|---|---|
| FR-REV-01 | Offer review submission for an eligible stay in My Trips. Enforce ownership, checkout, one immutable review per booking, rating and text limits on the server. | BR-REV-01 |
| FR-REV-02 | Immediately publish the Guest's first name, stay month, rating and optional text. Update the review count and one-decimal average in hotel details and search. | BR-REV-02 |
| FR-RPT-01 | Allow Admins to filter the dashboard by date range, city and hotel. Apply the same filters to summary cards, charts and detailed tables. Keep Partner access limited to calendar and front desk. | BR-RPT-01 to BR-RPT-03, DEC-031 |
| FR-RPT-02 | Show daily occupancy per hotel, ADR and RevPAR with the underlying available and occupied room-night counts. Show cancellation and no-show rates by scheduled arrival. | BR-RPT-01, BR-RPT-02 |
| FR-RPT-03 | Report revenue and commission per city. Show gross room revenue, coupon discounts, refunds, retained charges, GST, outstanding desk payments and calculated Partner payouts. | BR-RPT-03, BR-COM-03 |
| FR-COM-02 | Validate and audit Admin rate changes per hotel. Keep the booking's original rate throughout its lifecycle and calculate commission on the retained discounted room amount before GST. | BR-COM-01, BR-COM-02 |

## Notifications and automation

| ID | Required behavior | Rules |
|---|---|---|
| FR-NTF-01 | Send business notifications by email and in-app according to the [recipient matrix](02-business-rules.md#notifications-and-automation). Keep authentication email separate. | BR-NTF-01, BR-NTF-02 |
| FR-NTF-02 | Persist events atomically with business changes. Send after commit and track each recipient and channel independently through success or terminal failure. | BR-NTF-02 |
| FR-NTF-03 | Show a notification bell and unread count. Poll every 30 seconds, paginate on the server, support mark read and mark all read, and link to authorized resources. Retain read entries. | BR-NTF-03 |
| FR-JOB-01 | Run all seven scheduled jobs safely across retries and concurrent workers. Enforce deadlines even when workers are delayed. | BR-JOB-01 |
| FR-JOB-02 | Restrict manual runs by environment and Admin authorization. Audit requests without permitting direct booking intervention. Use real deadlines for seeded records. | BR-JOB-02 |

## Catalog and Partner operations

| ID | Required behavior | Rules |
|---|---|---|
| FR-CAT-01 | Admin maintains Indian cities and scoped amenities. Prevent duplicate cities and unsafe changes to active listings. | BR-CAT-01 to BR-CAT-03 |
| FR-HTL-01 | An approved Partner submits complete hotels independently. Admin approves or rejects with a reason. Permit correction and resubmission without a persisted draft. | PRD-004, DEC-026, DEC-027 |
| FR-HTL-02 | Allow active owners to edit descriptions, amenities and hotel photos after approval and while suspended. Lock identity fields and stop new sales on suspension. Preserve existing commitments and historical data. | DEC-028, DEC-029, DEC-041, DEC-243 |
| FR-INV-01 | Manage types, capacities, physical numbers, room images and active status. Preserve historical snapshots and existing commitments during changes. | BR-CAT-04 to BR-CAT-07, BR-INV-04, BR-INV-05 |
| FR-INV-02 | Show the 30-day calendar, derive sellable and free capacity, maintain continuous allocations and reject unsafe maintenance with conflict details. | BR-INV-01 to BR-INV-03, BR-INV-06, BR-MNT-01, BR-MNT-02 |
| FR-INV-03 | Set, confirm replacements for and remove overrides by local date or range. Protect accepted prices. | BR-PRC-01 |

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 5 search and hotel details. |
| 0.2 | 2026-12-29 | Harish R | Round 6 booking and trip requirements. |
| 0.3 | 2026-12-29 | Harish R | Round 7 pricing, coupons and commission. |
| 0.4 | 2026-12-29 | Harish R | Round 8 payment, refund and date move requirements. |
| 0.5 | 2026-12-29 | Harish R | Round 9 Partner operations and no-shows. |
| 0.6 | 2026-12-29 | Harish R | Round 10 review, Admin dashboard and settlement requirements. |
| 0.7 | 2026-12-29 | Harish R | Round 11 notification center and automation requirements. |
| 0.8 | 2026-12-29 | Harish R | Round 12 link cross-cutting quality targets. |
| 0.9 | 2026-12-29 | Harish R | Round 15. Index existing catalog and Partner rules for traceability. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-30 | Harish R | Clarify post-approval hotel photo rights. |
