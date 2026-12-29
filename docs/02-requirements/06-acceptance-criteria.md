# Acceptance criteria

| Field | Value |
|---|---|
| Doc ID | REQ-006 |
| Status | Draft |
| Version | 0.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 02 A-D, 03 and 04](../requirements/hotel-booking-platform.md) |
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

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 5 search and quote scenarios. |
