# Use cases and user journeys

| Field | Value |
|---|---|
| Doc ID | REQ-005 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 02 A-H, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [SRS](01-srs.md), [rules](02-business-rules.md), [acceptance](06-acceptance-criteria.md) |

## UC-01 Find a hotel

A visitor or Guest selects a city, dates and occupants per room. The server checks the request and returns matching hotels with full-stay starting totals. The user changes filters, sort or page and opens a hotel. Returning to the results restores the criteria. If no complete combination fits, the user can change the search. No inventory is held. Covers FR-SRC-01 through FR-SRC-06.

## UC-02 Choose rooms

The visitor or Guest reads policies, reviews and room details. They select a type for each requested room, inspect the nightly breakdown and continue. If they change occupancy, dates or a type, recalculate eligible choices and prices before allowing them to proceed. No room number is assigned. Covers FR-SRC-07 through FR-SRC-09.

## UC-03 Continue to booking

An authenticated Guest proceeds to review. A visitor signs in or completes registration and returns to review with the selection preserved. Revalidate on return. The Guest can apply one eligible coupon before creation. Recheck on submission. A changed price requires reconfirmation. Lost availability returns a sold-out message. Only successful booking creation locks the price and consumes inventory. Covers FR-SRC-10 and FR-SRC-11.

## UC-04 Create a booking

The authenticated Guest checks the proposed dates, room occupants and price, supplies primary guest details and selects a payment method. The server checks the full request under lock. An online booking with a positive balance appears under Pending Payment with a reference and deadline. Eligible Pay at Hotel bookings appear under Upcoming immediately. Repeating a successful request after a lost response recovers the original booking. An overlapping stay, unavailable room or unaccepted price change creates no new booking. Covers FR-BKG-01 through FR-BKG-06.

## UC-05 Manage a payment hold

The Guest opens their pending booking in My Trips. A failed payment leaves the original time remaining. Success before the deadline moves the booking to Upcoming. Cancelling while pending releases the rooms without charge. If the deadline passes first, the system expires the booking and releases the hold once. Both cancelled and expired bookings appear under Cancelled & Others with their distinct states. Covers FR-BKG-06 and FR-BKG-07.

## UC-06 Apply a coupon

The Guest previews a code during review. Display the discount and updated tax per room-night. Preview makes no reservation. If another Guest takes the last use before submission, reject the attempt without a booking or hold. Allow the Guest to review a new quote. If the discount covers the full subtotal, return a confirmed stay with zero due and no gateway interaction. Otherwise follow UC-04 and UC-05. Covers FR-PRC-01, FR-PRC-02, FR-CPN-01, FR-CPN-02 and FR-CPN-04.

## UC-07 Manage a coupon

Admin creates and activates a capped percentage or flat coupon with eligibility and usage limits. After a reservation or redemption the financial terms are protected. Deactivation stops new uses without altering existing bookings. Covers FR-CPN-03.

## UC-08 Cancel a stay

The Guest opens an eligible booking, sees the exact refund and amount due and confirms cancellation of all rooms. If the charge changes between preview and confirmation, show the new preview before proceeding. If check-in or the no-show cutoff intervenes, refuse cancellation. The Guest sees the cancellation and separate refund status. Covers FR-CAN-01, FR-CAN-02 and FR-PAY-01.

## UC-09 Move a stay

The Guest selects a new arrival. StayInn retains the original night count and shows the derived checkout, availability, coupon treatment and repriced total. For an unpaid Pay at Hotel booking update the desk balance after consent. For a prepaid stay collect any required additional payment against a temporary hold. If that attempt fails, keep the old dates and the right to try again. If a prepaid total falls, confirm the move before initiating the paid difference refund. The completed move remains on the same booking. Covers FR-CHG-01 through FR-CHG-03.

## UC-10 Recover a late payment

A payment success reaches the system after the booking hold expired. The system records the receipt and initiates a full refund once. The Guest sees the expired booking and separate refund outcome. Covers FR-PAY-01 and FR-PAY-02.

## UC-11 Receive arrivals

The Partner selects an owned hotel and locates the reservation by name or reference. Review the suggested room numbers and select alternatives if needed. Record full desk settlement where applicable and confirm all assignments together. If any choice is unavailable, leave the stay confirmed and request eligible alternatives. Covers FR-DSK-01 through FR-DSK-03.

## UC-12 Complete departure

The Partner opens the checked-in stay. For an early departure, review the release dates and choose a full unused-night refund or none. For an overdue departure, complete checkout without charging a late fee. Record actual departure and release only eligible nights. Covers FR-DSK-04 and FR-DSK-05.

## UC-13 Process a missed arrival

At the arrival cutoff the system applies the no-show policy to an unarrived confirmed booking. The Guest receives a notification and can see NO_SHOW in My Trips. The Partner sees the remaining desk charge if unpaid. Repeated sweeps have no additional effect. Covers FR-NSH-01.

## UC-14 Review a completed stay

The Guest opens a checked-out booking in My Trips, selects a rating and optionally writes feedback. Before accepting the submission the server verifies eligibility and validates the fields. Success publishes the review immediately and updates the hotel's rating. The booking no longer offers submission. Covers FR-REV-01 and FR-REV-02.

## UC-15 Compare hotel and city results

The Admin selects a date range, compares daily occupancy and rates, and filters by city or hotel. The dashboard shows revenue, commission, payouts and outstanding payments alongside the operating metrics. The Admin can inspect the breakdown of retained charges without treating them as occupied stays. Covers FR-RPT-01 through FR-RPT-03.

## UC-16 Update a hotel commission

The Admin selects a hotel and submits a valid rate. The system records the change and applies it to subsequent booking creation. A booking already created retains its rate even when its dates change. Covers FR-COM-02.

## UC-17 Read a notification

After a business event commits, the affected user sees a bell count on the next poll. They open their paginated list, mark an entry or all entries read and follow an authorized link. If access has changed, the destination enforces current permissions. Covers FR-NTF-01 and FR-NTF-03.

## UC-18 Recover a failed delivery

An email attempt fails after booking confirmation. The booking and successful in-app delivery remain intact. The worker retries the failed email only, stopping at success or recording terminal failure. Covers FR-NTF-02 and FR-JOB-01.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 5 discovery journeys. |
| 0.2 | 2026-12-29 | Harish R | Round 6 booking and payment hold journeys. |
| 0.3 | 2026-12-29 | Harish R | Round 7 coupon and zero balance journeys. |
| 0.4 | 2026-12-29 | Harish R | Round 8 cancellation, moves and late payment recovery. |
| 0.5 | 2026-12-29 | Harish R | Round 9 arrival, departure and no-show journeys. |
| 0.6 | 2026-12-29 | Harish R | Round 10 review and Admin reporting journeys. |
| 0.7 | 2026-12-29 | Harish R | Round 11 inbox and asynchronous delivery. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
