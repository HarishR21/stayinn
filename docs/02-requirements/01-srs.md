# Software requirements specification

| Field | Value |
|---|---|
| Doc ID | REQ-001 |
| Status | Draft |
| Version | 0.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 02 A-D, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [Rules](02-business-rules.md), [access](03-auth-and-rbac-matrix.md), [journeys](05-use-cases-and-user-journeys.md), [acceptance](06-acceptance-criteria.md) |

## Scope

This draft covers public discovery through the handoff to booking. See [the decision register](../06-implementation/02-decisions-and-flows-log.md) for DEC-067 through DEC-087. Later rounds will extend the SRS.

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

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 5 search and hotel details. |
