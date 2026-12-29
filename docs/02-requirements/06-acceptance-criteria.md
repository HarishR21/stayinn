# Acceptance criteria

| Field | Value |
|---|---|
| Doc ID | REQ-006 |
| Status | Draft |
| Version | 0.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 02 A-H, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [SRS](01-srs.md), [rules](02-business-rules.md), [journeys](05-use-cases-and-user-journeys.md) |

## Search and discovery

These scenarios define expected behavior for later tests. They do not record implementation results.

| ID | Requirement | Scenario and expected result |
|---|---|---|
| AC-SRC-01 | FR-SRC-01 | On an eligible day, open search with no city. Expect today to tomorrow for two adults in one room. Mixed-case partial input finds active city and state matches only. |
| AC-SRC-02 | FR-SRC-02 | For two rooms allowing two adults each, reject three adults in one and one in the other even on direct API submission. Allow two adults in one and two children alone in the other if capacity permits. Reject an all-child booking. |
| AC-SRC-03 | FR-SRC-03 | Include a hotel needing one Standard and one Deluxe if both fit. Exclude a suspended hotel and the alternating maintenance example from BR-INV-03 even with positive nightly counts. |
| AC-SRC-04 | FR-SRC-04 | Use BR-SRC-02. Verify card fields and INR 13,440 including 1,440 GST. With one Standard left show the mixed recommendation at INR 16,800 including 1,800 GST. |
| AC-SRC-05 | FR-SRC-05 | Only Deluxe has the selected room amenity. With two Deluxes available in the example, show INR 20,160. A maximum of INR 20,000 excludes this hotel. Missing a required hotel amenity also excludes it. |
| AC-SRC-06 | FR-SRC-05 | A 4+ filter includes 4.0 and excludes 3.9 and New. With no filter New sorts last for either rating direction. With 11 matches expect ten then one, breaking ties by name and ID. |
| AC-SRC-07 | FR-SRC-06 | Share a filtered page two URL with different room occupancies. Reload and navigate back from details. Preserve criteria, order and page, allowing fresh prices. |
| AC-SRC-08 | FR-SRC-07, FR-SRC-08 | Inspect all detail sections. No type is preselected. Selecting the last Standard removes it from other room choices. Editing dates rechecks the selection. |
| AC-SRC-09 | FR-SRC-09 | For one qualifying weekend night with a base of INR 3,000, override of 3,500 and sales over 80%, show weekend +700, occupancy +630, subtotal 4,830, GST 579.60 and total 5,409.60 without a coupon. |
| AC-SRC-10 | FR-SRC-10 | Test both higher and lower replacement prices. Neither creates a hold before renewed acceptance. A sold-out selection never silently switches types. Successful creation locks the accepted amount. |
| AC-SRC-11 | FR-SRC-11 | Complete login and registration in separate runs. Restore the same selection for Guest review, revalidate it and verify no booking or hold exists yet. |

## Booking and concurrency

Use an independent database transaction per concurrent request and a controlled server clock for deadline tests. Inspect committed bookings, allocations, inventory, coupon counters and history after each race.

| ID | Requirement | Scenario and expected result |
|---|---|---|
| AC-BKG-01 | FR-BKG-01 | Set total occupancy to 8. Verify initial adult and child suggestions of 8. Confirm 8 adults and 4 children as limits. Accept 5 adults alone, 4 adults plus 4 children, and 6 plus 2. Reject 5 plus 4 on total and 2 plus 5 on children. Lower the adult limit to 4 and reject 5 adults even with 3 unused places. Repeat via search and direct booking. |
| AC-BKG-02 | FR-BKG-02 | Require primary name, account email, mobile and counts. Reject another primary account. Permit missing extra names and requests. |
| AC-BKG-03 | FR-BKG-03 | Accept an otherwise valid 30-night, four-room stay ending on local day 180. Reject day 181 checkout, past check-in, zero or 31 nights, five rooms or mixed hotels. For same-day check-in accept 21:59:59 and reject 22:00 under the documented cutoff convention. |
| AC-BKG-04 | FR-BKG-03 | Race overlapping stays for one Guest at the same hotel in different room types with distinct keys. Only one succeeds. A back-to-back stay is eligible. An expired hold must not block a new request. |
| AC-BKG-05 | FR-BKG-04 | Send identical requests concurrently and retry after a lost response. Expect one booking, one public reference, one deadline and one inventory and coupon effect. Reject changed data with that key. Deny another Guest access via the known reference. |
| AC-BKG-06 | FR-BKG-05 | Race two eligible Guests for the last room. Expect one winner and one sold-out result. Verify no partial allocations, extra coupon usage or booking for the loser. Repeat with the final night unavailable and expect neither to succeed. |
| AC-BKG-07 | FR-BKG-05 | With two free interchangeable rooms, permit the Partner to choose the other room at check-in if the remaining allocation still fits. Refuse the unsafe choice in BR-INV-03. Never move checked-in occupants. |
| AC-BKG-08 | FR-BKG-06 | For a hold at 10:00:00, a failed retry at 10:09:00 keeps the 10:10:00 deadline. In separate runs accept success at 10:09:59 and reject at 10:10:00 or later. Race late payment with the sweep and verify one expiry and one release. |
| AC-BKG-09 | FR-BKG-06 | Confirm a three-night Pay at Hotel stay without a pending hold. Reject that method for four nights. Verify one creation history entry for each successful creation. |
| AC-BKG-10 | FR-BKG-07 | Exercise every state in My Trips. Each owned booking appears in exactly one mapped tab. Other Guests' references and details never appear. |
| AC-BKG-11 | FR-BKG-05 | With enough rooms, race two eligible Guests for one remaining coupon use. At most one redemption succeeds. A rejected transaction leaves no partial inventory or history. |

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 5 search and quote scenarios. |
| 0.2 | 2026-12-29 | Harish R | Round 6 capacity, booking and concurrency checks. |
