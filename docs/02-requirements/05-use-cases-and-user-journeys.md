# Use cases and user journeys

| Field | Value |
|---|---|
| Doc ID | REQ-005 |
| Status | Draft |
| Version | 0.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 02 A-D, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [SRS](01-srs.md), [rules](02-business-rules.md), [acceptance](06-acceptance-criteria.md) |

## UC-01 Find a hotel

A visitor or Guest selects a city, dates and occupants per room. The server checks the request and returns matching hotels with full-stay starting totals. The user changes filters, sort or page and opens a hotel. Returning to the results restores the criteria. If no complete combination fits, the user can change the search. No inventory is held. Covers FR-SRC-01 through FR-SRC-06.

## UC-02 Choose rooms

The visitor or Guest reads policies, reviews and room details. They select a type for each requested room, inspect the nightly breakdown and continue. If they change occupancy, dates or a type, recalculate eligible choices and prices before allowing them to proceed. No room number is assigned. Covers FR-SRC-07 through FR-SRC-09.

## UC-03 Continue to booking

An authenticated Guest proceeds to review. A visitor signs in or completes registration and returns to review with the selection preserved. Revalidate on return. The Guest can apply one eligible coupon before creation. Recheck on submission. A changed price requires reconfirmation. Lost availability returns a sold-out message. Only successful booking creation locks the price and consumes inventory. Covers FR-SRC-10 and FR-SRC-11.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 5 discovery journeys. |
