# Business rules

| Field | Value |
|---|---|
| Doc ID | REQ-002 |
| Status | Draft |
| Version | 0.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01, 02 A-C/E/F, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [Business requirements](../01-product/04-business-requirements.md), [permissions](03-auth-and-rbac-matrix.md), [DEC-051 through DEC-066](../06-implementation/02-decisions-and-flows-log.md) |

## Scope

Round 4 covers catalog and inventory. Later rounds will extend this catalog with booking, pricing, coupons, refunds and other rules. Enforce every rule on the server, including ownership checks. Use hotel-local stay dates and store event timestamps in UTC.

## Catalog and uploads

| Rule | Decision | Requirement |
|---|---|---|
| BR-CAT-01 | DEC-051 | Admin can create, edit and deactivate Indian cities. Require city name, state, country India and active status. Record creation and update timestamps. Compare the city and state pair case-insensitively for uniqueness. |
| BR-CAT-02 | DEC-052 | Refuse deactivation if any hotel in the city is APPROVED. A city edit must respect the approved hotel field restrictions in DEC-041. |
| BR-CAT-03 | DEC-053 | Admin manages a single amenity catalog. Only HOTEL and BOTH entries may be attached to hotels. Only ROOM_TYPE and BOTH entries may be attached to room types. |
| BR-CAT-04 | DEC-054 | Partners upload files for their own listings. Require at least one hotel image at submission. Room type images are optional. Validate file type and size before storing accepted images in object storage. Preserve DEC-028 and DEC-041 restrictions on approved hotel images. |
| BR-CAT-05 | DEC-055 | Require a partner-defined room type name unique within its hotel, description, base nightly price, maximum adults, maximum children and active status. Support amenities, optional images and a derived count. |
| BR-CAT-06 | DEC-056 | Require a physical room number unique across the hotel, room type in the same hotel and active status. Support optional floor and maintenance schedules. Preserve identifiers such as 101, A-101 and G01 as text. |
| BR-CAT-07 | DEC-057 | Derive each room type's count from its active physical rooms. A maintenance block temporarily reduces sellable inventory without changing that count. |

Storage options are local MinIO or a free cloud object store. Select the deployment provider and image limits during architecture planning. Hosted uploads must remain available to the public application without relying on a developer workstation.

## Nightly inventory

**BR-INV-01 (DEC-058).** For each type and night, count rooms in units of physical rooms, including every room in a multi-room booking. A stay consumes nights from check-in inclusive to check-out exclusive.

| Metric | Calculation |
|---|---|
| Total | Active physical rooms of this type for the night |
| Blocked | Distinct active rooms unavailable for maintenance that night |
| Sellable | Total minus blocked |
| Held | Rooms on unexpired PENDING_PAYMENT holds for the night |
| Sold | Rooms on CONFIRMED or CHECKED_IN stays still consuming the night |
| Free | Sellable minus held minus sold |

All counts must be nonnegative. For example, ten active rooms with two blocked, two held and five sold leave one free. Confirmation changes held to one and sold to six if one held room is paid for. Free remains one. Expiry of the other hold raises free to two. Historical occupancy and financial reporting are separate from live availability.

**BR-INV-02 (DEC-059).** Store one unique record per room type and stay date with total, blocked, held and sold counts. Derive sellable and free. Keep physical room schedules and booking commitments available for continuity checks. Changes to room data must preserve historical dates.

Within one database transaction, protect the affected types, dates and physical schedules against concurrent changes. Evaluate all requested rooms and nights together, including existing commitments that constrain room choices beyond the requested dates. Apply the changes only if every count and continuity check passes. A failed check leaves all inventory unchanged. Locking must cover competing changes to physical feasibility even when their requested dates differ.

- Booking creation reserves inventory for ten minutes. Confirming payment converts a hold to a sale exactly once. Immediate pay-at-hotel confirmation consumes sold inventory once.
- At the ten-minute deadline the hold stops consuming availability. Reconcile expired holds under the same concurrency controls so a scheduler retry cannot release inventory twice or allow late payment.
- Recheck availability for date changes without double-counting the original booking. Preserve the original stay on failure. Cancellation, expiry, no-show and early checkout release inventory according to the applicable master rules.
- When two eligible guests race for the last available room, exactly one succeeds. Return a clear sold-out response to the other.

**BR-INV-03 (DEC-066).** For every reserved room, one active room of the right type must be usable for the entire stay. All commitments must be feasible simultaneously, including unexpired holds. Overlapping stays cannot share a room. Preserve existing check-in assignments. Feasibility testing does not assign a room number to the guest. The Partner assigns the actual number at check-in.

Recheck after any proposed booking, date change, block, room change or front-desk assignment. Reject a choice that would strand another reservation, even if the selected room is currently vacant.

| Example | Night 1 | Night 2 |
|---|---|---|
| Room 101 | Available | Maintenance |
| Room 102 | Maintenance | Available |
| Free count | 1 | 1 |

A new two-night stay fails because neither room spans both nights. A single-night stay can still succeed.

For a second example, remove room 102's block. One guest needs both nights and another needs only night 1. Both can stay if the one-night guest takes 101. Assigning that guest 102 first would strand the two-night guest. Refuse that assignment and keep 102 available for the longer stay.

## Maintenance and catalog changes

| Rule | Decision | Requirement |
|---|---|---|
| BR-MNT-01 | DEC-060 | Refuse a block conflicting with a physical assignment, reducing sellable capacity below held plus sold, or breaking continuity. Show the owning Partner affected dates and booking references. Never cancel or relocate a guest automatically. |
| BR-MNT-02 | DEC-061 | Record physical room, local start and exclusive end, mandatory reason, creator and creation timestamp. Allow early removal. Recalculate affected nights without erasing history. A block from January 10 to 13 covers nights 10, 11 and 12. |
| BR-INV-04 | DEC-062 | Reject deactivation of an occupied room. Reject deactivation or room type reassignment if it invalidates commitments or existing assignments. Check both old and new types on transfer. Retain historical assignments and prevent deletion of referenced rooms. |
| BR-INV-05 | DEC-063 | Apply type edits prospectively. Preserve booking snapshots, including agreed price, capacities and amenities. Reject capacity reductions that invalidate outstanding bookings. Enforce adult and child limits per booked room. |
| BR-PRC-01 | DEC-064 | Allow the owning Partner to set a room type override for a single date or range on future unbooked inventory. Confirm before replacing overrides. Removing one restores the base price. Use the override or base as the starting amount before the ordered nightly adjustments in master section 02 C. Preserve locked booking prices except for the explicit date-change repricing rule. |
| BR-INV-06 | DEC-065 | Show each owned room type for today through today plus 29 days in hotel-local time. Include total, blocked, held, sold, free, base or override price and a sold-out flag when free is zero. |

## Verification scenarios

| Check | Expected outcome |
|---|---|
| Two bookings race for one free room across three nights | One complete hold, one sold-out response, no partial writes. |
| A block and a booking compete for the same last room | At most one succeeds. No commitment is displaced. |
| Maintenance on alternating rooms leaves one free each night | Refuse the two-night request in BR-INV-03. |
| A check-in choice prevents another stay from fitting | Reject that number and preserve the other commitment. |
| A room transfer would leave its original type short next month | Neither room type changes. |
| Partner replaces a rate after payment hold creation | Existing quote locked at creation stays unchanged. New bookings use the new starting price. |
| Same hotel contains 101 in Standard and a Partner adds 101 to Deluxe | Reject duplicate across types. A different hotel may use 101. |

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 4 catalog, inventory, maintenance, rate overrides and continuity. |
