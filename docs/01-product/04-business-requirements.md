# Business requirements

| Field | Value |
|---|---|
| Doc ID | PRD-004 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-30 |
| Source Reference | [Master sections 01 to 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [Actors](03-actors-and-responsibilities.md), [Decisions](../06-implementation/02-decisions-and-flows-log.md) |

## Marketplace objective

Guests must be able to discover and book available rooms at approved hotels. Partners manage only their own hotels. The platform earns a per-hotel commission of 15% by default on the discounted pre-tax room amount. Partner payout equals that amount less commission. The original hotel rate applies to retained amounts after discounts and refunds.

## Access and onboarding

| Decision | Requirement |
|---|---|
| DEC-024 | Public visitors can search, see hotels, availability, prices, ratings and reviews. Booking requires Guest login. Visitor is an access state. |
| DEC-025 | One role per account and one account per unique email across all roles. Separate role permissions. |
| DEC-026 | Partners self-register. Admin approval of the partner precedes submission of each hotel for independent review. Extends DEC-005. |
| DEC-027 | Require the hotel profile and inventory specified in PRD-004. Start at PENDING_APPROVAL without a DRAFT state. Keep the DEC-006 rejection and resubmission flow. |
| DEC-028, DEC-243 | For approved hotels, owners can immediately update prices, inventory, room management, descriptions, amenities and hotel photos. Server enforces ownership, field restrictions and business rules. |
| DEC-029 | Block discovery and new bookings. Preserve existing holds to their deadline, cancellation, one eligible date change, front desk, reviews, inventory operations and historical reports under normal permissions. Only Admin reactivates. |
| DEC-030 | Admin manages cities and amenities and approves partner accounts in addition to DEC-020 duties. Extends DEC-020 without granting booking powers. |
| DEC-031 | Partner reporting is limited to the 30-day calendar and front desk. Platform reports remain Admin-only. |
| DEC-032 | Deactivate accounts and suspend hotels. Preserve referenced records, transactions, reviews and audit history. Unsubmitted forms can be discarded. No persisted hotel draft exists. |

## Hotel submission

The server validates each submission independently before it enters PENDING_APPROVAL.

| Group | Required information |
|---|---|
| Identity and location | Hotel name, description, city, state, address and PIN code |
| Contact | Phone number and email |
| Presentation | Upload 1 to 10 hotel images. Each room type can have 0 to 5 images. See [upload limits](../02-requirements/04-non-functional-requirements.md#security-data-and-uploads). Support amenities selected from the Admin list. |
| Time | Hotel time zone (default Asia/Kolkata), standard local check-in 12:00 and check-out 11:00 |
| Inventory | At least one room type with at least one physical room per submitted type. Each type defines base nightly price, total occupancy, adult and child limits, amenities and room count. |

Latitude and longitude are optional. The seed dataset still requires at least ten hotels with three room types each across three cities.

Admin rejection requires a reason. The partner can correct and resubmit the rejected application. After approval the server rejects changes outside DEC-028 as amended by DEC-243, including changes to name, location, contacts and time zone. Active owners may add, remove and reorder hotel photos on approved and suspended hotels. Keep 1–10 photos. Admins cannot edit photos. Neither Partner nor Admin can correct restricted fields after approval (DEC-041).

## Catalog and inventory

Admin maintains cities and the shared amenity catalog. Each Partner manages only their own hotels. Count active physical rooms, subtract maintenance, unexpired holds and sold rooms per night, then check that each reserved room can be occupied continuously for the full stay. The front desk assigns numbers at check-in. The 30-day calendar shows nightly counts, which cannot by themselves guarantee a multi-night stay.

See [REQ-002](../02-requirements/02-business-rules.md) for catalog validation, nightly inventory, pricing overrides, maintenance conflicts and worked examples.

## Guest discovery and pricing

Visitors and Guests search by city, dates and per-room occupancy. Require at least one adult across the booking. Each room must meet total occupancy and separate adult and child limits. The Partner confirms or customizes the category limits, which default to the total. Compare approved hotels using the lowest feasible full-stay total including GST before coupons. Display the recommended combination and let guests choose types manually. Revalidate the selection and require confirmation of any price change before creating a booking.

See [REQ-001](../02-requirements/01-srs.md) for search controls, result cards and the booking handoff.

## Booking ownership and inventory

The signed-in Guest is the primary guest. Booking creation protects every requested night, applicable coupon limits and a continuous provisional allocation together. Identical retries return the same booking. Partners assign actual room numbers at check-in. See [booking lifecycle](../03-architecture/05-state-machines-and-concurrency.md).

## Pricing and coupons

Apply the room type's nightly starting price, weekend premium, high occupancy premium and last-minute reduction in that order. Calculate occupancy from sold rooms before the request divided by sellable rooms. Allocate one eligible coupon proportionally before determining GST for each room-night. Show and lock the accepted breakdown at creation. See the [three-night example](../02-requirements/02-business-rules.md#worked-example-for-the-stage-2-plan).

A pending booking reserves coupon capacity. Confirmation consumes it, including for Pay at Hotel or a fully discounted stay. Pending cancellation and expiry restore capacity. A cancellation after confirmation keeps the use consumed.

## Cancellation and date changes

Before whole-booking cancellation, show the exact refund and any unpaid balance. More than 24 hours before hotel-local noon, refund the full amount paid for the stay. At exactly 24 hours or later while still eligible, retain every room's locked first-night total, including allocated discounts and GST. Track Razorpay test refunds separately from booking state.

A confirmed Guest can move a stay once before scheduled check-in, preserving its duration, hotel, room types, quantities and occupants. Pay at Hotel eligibility therefore remains unchanged. Reprice the stay. Settle the difference for prepaid bookings or replace the unpaid desk balance. Failed changes preserve the booking and entitlement. See [cancellation and refund rules](../02-requirements/02-business-rules.md#cancellation-and-refunds).

## Front desk and no-shows

The Partner confirms the full booking between noon inclusive and 23:59 exclusive on the local arrival date. Require full payment and an eligible room number for every booked room. At 23:59 the system charges an unarrived Guest the first night, releases later nights and notifies the Guest.

Standard checkout is 11:00. Early departure always releases unused nights. The Partner chooses whether to refund all unused nights. Overdue departures require manual checkout without additional fees. See [front desk rules](../02-requirements/02-business-rules.md#front-desk-and-no-shows).

## Reviews and reporting

Guests may publish one rating with optional feedback after checkout. Publication immediately updates the hotel average. Admins compare daily occupancy and room performance by hotel and financial results by city. Separate occupied room revenue from retained charges and unpaid balances. The platform calculates payouts without moving funds. See [reporting and settlement](../02-requirements/02-business-rules.md#reporting-and-settlement).

## Notifications and automation

Notify the affected users by email and in the application. Preserve successful business operations when delivery fails. Keep inbox entries for later reading. Enforce payment and arrival deadlines independently of worker execution times. See the [recipient matrix and job schedule](../02-requirements/02-business-rules.md#notifications-and-automation).

## Suspension and retention

An existing pending booking can still be paid within its original ten minutes. A confirmed guest may move the stay once for the same duration under the normal availability, repricing and difference settlement rules. Suspension does not extend deadlines or grant additional permissions. Preserve check-in, check-out and eligible post-stay reviews. Historical reports remain available to Admin.

Guests and Partners may deactivate themselves. Admins can deactivate and reactivate eligible Guest and Partner accounts. Active bookings prevent deactivation. Suspend only APPROVED hotels before deactivation. PENDING_APPROVAL, REJECTED and SUSPENDED hotels do not block it. Deny hotel approval or reactivation while the owner is deactivated. See [account controls](../02-requirements/03-auth-and-rbac-matrix.md).

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 2 access and onboarding |
| 0.2 | 2026-12-29 | Harish R | Round 3 account and access rules |
| 0.3 | 2026-12-29 | Harish R | Clarify deactivation by hotel state (DEC-048) |
| 0.4 | 2026-12-29 | Harish R | Link catalog, maintenance and availability to REQ-002. |
| 0.5 | 2026-12-29 | Harish R | Round 5 guest allocation and comparison pricing. |
| 0.6 | 2026-12-29 | Harish R | Round 6 three occupancy limits and booking ownership. |
| 0.7 | 2026-12-29 | Harish R | Round 7 coupon usage, commission and price breakdown. |
| 0.8 | 2026-12-29 | Harish R | Round 8 settlement and same-duration change policy. |
| 0.9 | 2026-12-29 | Harish R | Round 9 arrival, desk repricing and departure policy. |
| 0.10 | 2026-12-29 | Harish R | Round 10 review publishing and reporting basis. |
| 0.11 | 2026-12-29 | Harish R | Round 11 delivery reliability and automation. |
| 0.12 | 2026-12-29 | Harish R | Round 12 hotel and room image limits. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-30 | Harish R | Allow owners to manage hotel photos under DEC-243. |
