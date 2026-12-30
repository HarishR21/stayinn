# Business rules

| Field | Value |
|---|---|
| Doc ID | REQ-002 |
| Status | Approved |
| Version | 1.3 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-30 |
| Source Reference | [Master sections 01, 02 A-H, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [Business requirements](../01-product/04-business-requirements.md), [permissions](03-auth-and-rbac-matrix.md), [DEC-051 through DEC-157](../06-implementation/02-decisions-and-flows-log.md) |

## Scope

Rounds 4 through 11 cover catalog, inventory, search, booking, pricing, coupons, payments, cancellations, date changes, front desk operations, reviews, reporting, notifications and automation. Enforce every rule on the server, including ownership checks. Use hotel-local stay dates and store event timestamps in UTC.

## Catalog and uploads

| Rule | Decision | Requirement |
|---|---|---|
| BR-CAT-01 | DEC-051 | Admin can create, edit and deactivate Indian cities. Require city name, state, country India and active status. Record creation and update timestamps. Compare the city and state pair case-insensitively for uniqueness. |
| BR-CAT-02 | DEC-052 | Refuse deactivation if any hotel in the city is APPROVED. Protect city names and states referenced by approved or suspended hotels under DEC-041. |
| BR-CAT-03 | DEC-053 | Admin manages a single amenity catalog. Only HOTEL and BOTH entries may be attached to hotels. Only ROOM_TYPE and BOTH entries may be attached to room types. |
| BR-CAT-04 | DEC-054, DEC-165 | Partners upload files for their own listings. Require 1 to 10 hotel images at submission and allow up to 5 per room type. Enforce [NFR-UPL-01](04-non-functional-requirements.md#security-data-and-uploads) before storage. Under DEC-243 only active owners can change their approved or suspended hotel gallery. Count retained and new photos together. The first photo is the cover. Keep room galleries separate. |
| BR-CAT-05 | DEC-055, DEC-088 | Require a partner-defined room type name unique within its hotel, description, base nightly price, maximum total occupancy, maximum adults, maximum children and active status. Default both category limits to the total for Partner confirmation or customization. Support amenities, optional images and a derived count. |
| BR-CAT-06 | DEC-056 | Require a physical room number unique across the hotel, room type in the same hotel and active status. Support optional floor and maintenance schedules. Preserve identifiers such as 101, A-101 and G01 as text. |
| BR-CAT-07 | DEC-057 | Derive each room type's count from its active physical rooms. A maintenance block temporarily reduces sellable inventory without changing that count. |

Storage options are local MinIO or a free cloud object store. Select the deployment provider during architecture planning. Hosted uploads must remain available to the public application without relying on a developer workstation.

## Nightly inventory

**BR-INV-01 (DEC-058).** For each type and night, count rooms in units of physical rooms, including every room in a multi-room booking. A stay consumes nights from check-in inclusive to check-out exclusive.

| Metric | Calculation |
|---|---|
| Total | Active physical rooms of this type for the night |
| Blocked | Distinct active rooms unavailable for maintenance that night |
| Sellable | Total minus blocked |
| Held | Rooms on unexpired PENDING_PAYMENT holds for the night |
| Sold | Rooms consuming this night, including retained nights under BR-DSK-03 and BR-NSH-01. Exclude released nights. |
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
| BR-INV-05 | DEC-063 | Apply type edits prospectively. Preserve booking snapshots, including agreed price, capacities and amenities. Reject capacity reductions that invalidate outstanding bookings. Enforce total, adult and child limits per booked room. |
| BR-PRC-01 | DEC-064, DEC-251, DEC-252 | Allow the owning Partner to set a positive INR rate for one night or a range within 180 hotel-local nights starting today. Exclude the end date. Even on sold-out nights the rate applies only to future sales if inventory becomes available. Confirm replacements and removals. Removal restores the current base price. Use the override or base before the ordered nightly adjustments in master section 02 C. Preserve locked hold and booking prices except for the explicit date-change repricing rule. |
| BR-INV-06 | DEC-065 | Show each owned room type for today through today plus 29 days in hotel-local time. Include total, blocked, held, sold, free, base or override price and a sold-out flag when free is zero. |

## Search, room selection and quotes

**BR-SRC-01 (DEC-069 to DEC-071, DEC-088).** Capture nonnegative whole adult and child counts per occupied room. Require at least one adult across the booking. A child-only room is eligible within its limits. At matching, selection and creation require `adults <= maxAdults`, `children <= maxChildren` and `adults + children <= maxOccupancy` for each room. With limits of 8 total, 8 adults and 4 children, five adults fit. With an explicit four-adult limit they do not. Spare capacity in one room cannot absorb an excess in another. Do not collect ages or add child surcharges.

**BR-SRC-02 (DEC-072 to DEC-077).** Evaluate combinations of active room types at a single approved hotel against each requested occupancy, the selected amenities and simultaneous full-stay availability. Allow repeated or mixed types. Exclude hotels without a feasible combination. For each hotel, choose the minimum full-stay total across qualifying combinations after nightly adjustments and GST, before coupons. Display that combination as a recommendation. Use the same total for the price filter and price ordering. The guest chooses types manually and sees the actual selection total.

For example, assume three weekday nights at INR 2,000 for Standard and INR 3,000 for Deluxe, with no other adjustments. Both types fit each of the two requested rooms. GST is 12% for each room-night.

| Feasible starting combination | Subtotal (INR) | GST (INR) | Starting total (INR) |
|---|---:|---:|---:|
| Two Standards when both are available | 12,000 | 1,440 | 13,440 |
| One Standard and one Deluxe when only one Standard is available | 15,000 | 1,800 | 16,800 |

**BR-SRC-03 (DEC-079).** Match every selected amenity. HOTEL requires the hotel to provide it. ROOM_TYPE requires it in every selected type. BOTH is satisfied by the hotel or by all selected types. Apply these checks before choosing the cheapest combination.

**BR-SRC-04 (DEC-078, DEC-080, DEC-081).** Compare the five-point average against inclusive minimums of 3, 3.5, 4 or 4.5. All ratings includes unrated hotels labeled New. Exclude them when a minimum is set and sort them last in either rating direction. Resolve equal sort values by hotel name then hotel ID. Filter and sort across the complete result set before pagination.

**BR-SRC-05 (DEC-084 to DEC-087).** Search and review prices are provisional. Recheck eligibility and recalculate the chosen combination after authentication and at creation. If unavailable, report sold out without substitution. If the price increases or decreases, require acceptance of the new breakdown before proceeding. Revalidate on retry. Neither a stale quote nor a sold-out response creates a booking or hold. The server locks the accepted amount when booking creation succeeds.

## Booking eligibility and holds

**BR-BKG-01 (DEC-089 to DEC-091).** A Guest books for themselves at one approved hotel, choosing one to four rooms across one or more eligible types. Apply BR-SRC-01 to each room. Evaluate dates in the hotel's time zone. Check-in cannot precede today. Checkout must be one to 30 calendar nights after check-in and no later than today plus 180 days, inclusive. The 22:00 cutoff applies to same-day creation. Boundary convention for testing: at 22:00 the cutoff has been reached. A previously created hold keeps its own deadline.

**BR-BKG-02 (DEC-015).** Reject a second active stay for the same Guest and hotel when requested check-in is before existing checkout and existing check-in is before requested checkout. Include unexpired PENDING_PAYMENT, CONFIRMED and CHECKED_IN. Allow adjacent intervals. Apply the rule to date changes while excluding the booking being changed. Serialize the check with creation even when the Guest chooses different room types.

**BR-BKG-03 (DEC-092, DEC-093).** Use a database-unique public reference. A Guest's successful creation key identifies one booking and its original request. An identical replay returns that booking without reapplying pricing, extending the deadline or consuming another room or coupon. Reject conflicting reuse. Serialize simultaneous submissions of the same key before overlap validation.

**BR-BKG-04 (DEC-016, DEC-095).** For online payment, set expiresAt to the server creation instant plus ten minutes. Payment failure leaves the booking pending for retry within the original hold. Guest cancellation while pending releases the hold at zero charge. At or after expiresAt, reject payment and reconcile expiry even if the 30-second sweep has not run. Protect the state change and release together so they occur once. Pay at Hotel is available for one to three nights and goes straight to CONFIRMED.

**BR-BKG-05 (DEC-096, DEC-097).** Persist an immutable history entry for creation and each state change, including booking, prior and new state, UTC timestamp, actor type, actor ID where applicable and trigger. Keep the history consistent with My Trips and the inventory transaction. See [state diagram and concurrency](../03-architecture/05-state-machines-and-concurrency.md).

## Pricing, GST and commission

**BR-PRC-02 (DEC-098, DEC-099).** For each room type and hotel-local night use the BR-INV-01 counts before including any room in the request. Divide sold by sellable. Pending holds reduce free inventory but do not count as sold. If sellable is zero, the night is unavailable. Compare counts directly to avoid rounding percentages at the boundaries.

**BR-PRC-03 (DEC-100).** Use the date override when present, otherwise the base rate. Apply the following multipliers in order to the running amount for each room-night.

| Step | Condition | Multiplier |
|---|---|---|
| Weekend | Friday or Saturday in hotel time | 1.20 |
| High occupancy | Sold exceeds 80% of sellable on that night | 1.15 |
| Last minute | Arrival is today, tomorrow or two local dates ahead and that night is below 50% sold | 0.90 |

Determine the arrival condition once per stay. Test occupancy separately on every night, including later nights outside the two-day arrival window. At exactly 80% or 50% the corresponding adjustment does not apply.

**BR-PRC-04 (DEC-101 to DEC-103).** Use exact decimal arithmetic with BigDecimal. Preserve precision through adjustments. Subtract the allocated coupon before tax. Round each final room-night net to two decimals using HALF_UP. Apply 12% GST below INR 7,500.00 or 18% from INR 7,500.00 to that net, rounding each tax amount HALF_UP to two decimals. Sum the line nets and taxes for the booking. Store the inputs, adjustments, discount shares, nets, rates and taxes at creation. Subsequent rate or occupancy changes cannot reprice an existing booking. A permitted date change requires a new quote.

**BR-COM-01 (DEC-108).** Apply the hotel's commission percentage captured at booking creation, default 15%, to the sum of discounted room amounts before GST. Subtract commission from that base for the Partner payout. Do not include taxes in either amount. See BR-COM-02 for settlement adjustments.

## Coupon rules

**BR-CPN-01 (DEC-104).** Accept one case-insensitive code per booking. Validate active status, validity window and available global and per-Guest usage at creation. Check minimum value against the sum of adjusted room amounts before coupon and tax. Minimum nights uses checkout minus check-in, independent of the room count. A percentage coupon is limited by its maximum discount. A flat coupon deducts its stated amount. Neither can exceed the eligible subtotal.

**BR-CPN-02 (DEC-102).** Allocate the booking discount in proportion to each adjusted room-night's share of the eligible subtotal, across all booked rooms. For a zero subtotal allocate zero. Preserve the full booking discount, prevent negative lines and reconcile any residual paise deterministically.

**Reconciliation (DEC-122).** Express the discount in whole paise with HALF_UP. Allocate whole paise by rounding each proportional share down, then give remaining paise to the largest fractional remainders first. Break ties by stay date and then stable booking room order. Respect each line's available amount. A fully covered subtotal leaves every net and tax at zero.

**BR-CPN-03 (DEC-105).** Count each reservation or redemption once per booking against both usage limits. A preview guarantees no usage slot. See [transaction controls](../03-architecture/05-state-machines-and-concurrency.md).

| Event | Usage effect |
|---|---|
| Preview, invalid submission or rolled-back creation | None |
| PENDING_PAYMENT | Reserve one use |
| Payment failure while still pending | Keep the same reservation until the original deadline |
| Confirmation | Convert reserved to consumed once, or consume directly for immediate confirmation |
| EXPIRED or cancellation while pending | Release the reservation once |
| Cancellation after confirmation, NO_SHOW or CHECKED_OUT | Retain the consumed use, even on a full refund |

**BR-CPN-04 (DEC-106).** Admin can create, activate and deactivate coupons. Restrict changes to financial terms once any reservation or redemption has occurred. Deactivation prevents new applications. Preserve accepted terms and price snapshots for existing bookings.

**BR-CPN-05 (DEC-107).** When a coupon covers the entire booking, immediately record successful zero-value payment and confirm without an external gateway call. Consume the coupon and sell the inventory once. No payment action remains for the Guest. This is independent of Pay at Hotel eligibility.

## Worked example for the Stage 2 plan

One room booked on Wednesday 6 January 2027 for Friday 8 January through Monday 11 January, hotel-local dates. Each night starts at INR 6,000 with no override. Ten rooms are sellable each night. The stay starts two days ahead. The Guest applies an eligible 5% coupon capped at INR 1,500. All amounts below are INR.

| Night | Sold | Ordered calculation | Adjusted | Coupon | Net | GST | Total |
|---|---:|---|---:|---:|---:|---:|---:|
| Fri 8 Jan | 9/10 | 6,000 x 1.20 x 1.15 | 8,280.00 | 414.00 | 7,866.00 | 18% = 1,415.88 | 9,281.88 |
| Sat 9 Jan | 8/10 | 6,000 x 1.20 | 7,200.00 | 360.00 | 6,840.00 | 12% = 820.80 | 7,660.80 |
| Sun 10 Jan | 4/10 | 6,000 x 0.90 | 5,400.00 | 270.00 | 5,130.00 | 12% = 615.60 | 5,745.60 |
| **Stay** | | | **20,880.00** | **1,044.00** | **19,836.00** | **2,852.28** | **22,688.28** |

Saturday is exactly 80% sold. Sunday qualifies for the last-minute discount because the arrival date qualifies and Sunday's occupancy is below 50%. At 15%, commission is INR 2,975.40 and payout is INR 16,860.60.

## Cancellation and refunds

**BR-CAN-01 (DEC-109 to DEC-112).** The owning Guest can cancel a whole CONFIRMED booking until the earlier of actual check-in and 23:59 on the arrival date in hotel time. Reject a cancellation at the cutoff even if the no-show job has not run. For an unpaid pending hold use BR-BKG-04 instead.

Measure the exact time remaining until 12:00 on the currently confirmed arrival date in the hotel's time zone. Convert the scheduled time to an instant before comparing with server time. Never round to hours or calendar days.

| Time at cancellation | Charge retained |
|---|---|
| More than 24 hours before scheduled check-in | Zero |
| Exactly 24 hours before or later while still eligible | Sum of all first-night room totals, including GST |

Use the latest accepted booking snapshot, including nightly adjustments and allocated coupon shares. Do not apply current prices. The first-night charge for a one-night stay is the whole amount. Use the revised snapshot after a successful date change.

**BR-REF-01.** Before confirmation, show the exact refund, retained charge and any outstanding amount. Compare the retained charge with payments collected for this stay, accounting for previous and already committed refunds. Refund only the positive excess. Record a shortfall as amount_due. For an unpaid Pay at Hotel stay this means zero refund and either no debt or the first-night charge. The same first-night charge applies to a Pay at Hotel no-show. The Partner can mark desk payment received. A fully discounted stay has no refundable payment.

**Allocation (DEC-267).** Return the refundable excess to the most recently received applied payment first. Break ties by higher stay revision and then descending payment ID. Subtract every prior refund obligation on that payment, including those awaiting delivery or retry, before assigning another portion. Never apply a late or duplicate capture to the stay. Renew cancellation consent if the source balances, charge, refund or debt change.

Recheck eligibility and the preview under lock on confirmation. If the cutoff, booking version or payment balance changes the amounts, require a fresh preview and consent. Refuse an ineligible cancellation. On success cancel once, release inventory, retain consumed coupon usage, record history and initiate any refund due.

### Worked cancellation example

Use the fully paid three-night example above. Scheduled check-in is Friday 8 January 2027 at 12:00 local time. The locked Friday total is INR 9,281.88 including GST.

| Cancellation in hotel time | Charge (INR) | Refund (INR) |
|---|---:|---:|
| Thursday 7 January, 11:59:59 | 0.00 | 22,688.28 |
| Thursday 7 January, 12:00:00 | 9,281.88 | 13,406.40 |
| Friday 8 January, 14:00, still confirmed and awaiting arrival | 9,281.88 | 13,406.40 |

**BR-PAY-01 (DEC-113 to DEC-115).** Store each payment attempt and refund separately. Link each refund to its payment and booking. Track exact amount, method, internal and gateway references where applicable, timestamps, status history and failure details. Use Razorpay Test Mode for eligible gateway refunds. A refund request is not evidence of completion. Prevent duplicate refunds and never refund more than collected.

| Record | Supported statuses |
|---|---|
| Payment | CREATED, PENDING, SUCCESS, FAILED, CANCELLED |
| Refund | PENDING, PROCESSING, SUCCESS, FAILED |

When successful payment is reported after the original hold deadline, record the payment, enforce EXPIRED and initiate a full refund automatically. Never confirm the expired booking or reacquire its inventory. Repeated delivery of the same result cannot start another refund.

## One-time date change

**BR-CHG-01 (DEC-116, DEC-117, DEC-121).** The owning Guest may move a CONFIRMED booking once before its scheduled check-in. Interpret the master's date change as moving an existing stay of the same duration. Preserve hotel, room types, room counts and occupants. Derive the new checkout from the requested arrival and original night count. Reject any duration change, including a two-night to five-night Pay at Hotel request. Pay at Hotel stays therefore remain within the three-night limit.

**BR-CHG-02 (DEC-118).** Recheck date boundaries, guest overlap, per-room capacity, nightly counts and continuous feasibility. Exclude the original commitment from its own availability and sales calculations. Reprice all replacement room-nights at current rates. Re-evaluate the original coupon using its saved terms. If eligible, recalculate its discount on the new stay without another redemption. Otherwise remove the discount and show the revised total. Do not restore or double-count the original consumed use. Apply BR-CPN-02 and BR-PRC-04 to the replacement quote.

**BR-CHG-03 (DEC-119, DEC-120).** Show the old and new totals, discount changes and settlement difference before consent. For a fully paid stay the difference equals the new total less the current locked total.

| Result for a prepaid stay | Action |
|---|---|
| Higher | Preserve the original confirmation. Hold the replacement for ten minutes without double-counting shared nights. Collect the difference. Apply the move atomically on timely success. |
| Equal | Apply the move atomically without payment or refund. |
| Lower | Apply the move atomically and release obsolete inventory. Initiate the refundable difference after commit. |

A move from INR 5,000 paid to INR 6,500 requires INR 1,500. Moving from INR 6,500 paid to INR 5,000 initiates an INR 1,500 refund. Never refund an uncollected desk balance. For an unpaid Pay at Hotel move, update the desk balance atomically instead of collecting a difference online. See BR-DSK-02.

Only a successful move consumes the entitlement. Keep the booking CONFIRMED, store the new snapshot and preserve the previous dates, prices and change history. Payment failure or expiry releases only the replacement hold. A failed refund after a committed move does not undo that move. See [transaction controls](../03-architecture/05-state-machines-and-concurrency.md).

## Front desk and no-shows

**BR-DSK-01 (DEC-123 to DEC-127).** The Partner operates only the selected owned hotel. Compute today and all cutoffs in that hotel's time zone. Persist actual event timestamps in UTC. A CONFIRMED stay can check in only on its scheduled arrival date from 12:00:00 inclusive until 23:59:00 exclusive. Recheck server time when processing the transition.

Suggest provisional numbers to the Partner. Accept the suggested set or eligible alternatives only after Partner confirmation. Require one distinct active number of the correct type per booked room, free of occupants and maintenance and feasible under BR-INV-03. Validate the complete set together. Assign every room and transition to CHECKED_IN in one operation or leave every room unassigned. No room transfers after check-in.

**BR-DSK-02 (DEC-128, DEC-129).** For an unpaid Pay at Hotel reservation, collect and record the entire outstanding balance at the desk before completing check-in. A successful same-duration move updates the outstanding balance to the new total. For example, moving an unpaid INR 5,000 stay to INR 6,500 leaves INR 6,500 due at arrival. A decrease reduces the balance without issuing an unfunded refund. Do not request an online difference payment for either move. Do not collect an already settled amount again.

**BR-DSK-03 (DEC-130, DEC-131).** On actual early checkout, release the unused nights of every booked room. Through 11:00:00 inclusive the first unused night starts on the local departure date. After 11:00:00 it starts on the next local date. Release only booked nights before the scheduled checkout date. Never extend the stay or add a fee with this calculation.

For a stay from 10 January to 15 January, the scheduled nights are 10 through 14 January.

| Actual local departure | Retained nights | Released nights |
|---|---|---|
| 12 January, 09:00 or 11:00 | 10, 11 | 12, 13, 14 |
| 12 January, 11:00:01 or 15:00 | 10, 11, 12 | 13, 14 |
| 15 January, 13:00 | 10 through 14 | None |

Show the Partner the unused nights and their total from the current locked snapshot, including allocated discounts and GST. Record the Partner's choice to refund the entire unused amount or zero. Release the same nights either way. Preserve the retained nights even after the booking becomes CHECKED_OUT. Refund processing is separate from the inventory release.

**BR-DSK-04 (DEC-132, DEC-134).** A stay still CHECKED_IN after 11:00 on its scheduled checkout date is overdue. Flag it until the Partner completes checkout. Never automatically check it out or charge an extra fee. An occupied room cannot be assigned again, even if its planned checkout has passed. On actual departure end physical occupancy. No cleaning status is required. Respect retained nights, maintenance and other reservations before offering the room.

**BR-NSH-01 (DEC-133).** A booking still CONFIRMED at 23:59 on its arrival date becomes NO_SHOW. The cut-off applies independently of the five-minute sweep. Reject subsequent check-in and cancellation even before the next run. Process overdue arrivals across midnight. Retain the first night for every room and release all later nights. Free provisional room allocations for the released nights.

Use the locked first-night charge including discounts and GST under BR-CAN-01. Automatically refund the prepaid excess under BR-REF-01. For an unpaid desk stay replace the outstanding stay total with just the first-night amount due. A one-night prepaid stay has no refundable remainder. Retain consumed coupon usage, audit the SYSTEM transition and notify the Guest once.

## Reviews and ratings

**BR-REV-01 (DEC-135 to DEC-137).** Only the Guest who owns a CHECKED_OUT booking may submit a review. Normal and early checkout qualify indefinitely. Permit exactly one review per booking regardless of room count. Require an integer from 1 to 5 and allow optional text of up to 1,000 characters. Reject edits and duplicate submissions. A separate completed booking at the same hotel earns its own review.

**BR-REV-02 (DEC-138, DEC-139).** Publish immediately with first name, stay month, rating and any review text. Keep contact details and booking references private. Update the hotel's rating count and arithmetic mean on publication, including ratings without text. Display one decimal place. Use the underlying mean for filtering and sorting under BR-SRC-04. Preserve New for hotels without reviews.

## Reporting and settlement

**BR-RPT-01 (DEC-140).** Calculate daily results by hotel-local stay date. Use historical active capacity and distinct maintenance blocks for that night. Count one occupied room-night per room actually used during a stay. Unused holds, unarrived reservations, cancellations, no-shows and unused nights after early checkout contribute no occupied room-nights. A retained charge alone cannot establish physical occupancy.

| Measure | Calculation |
|---|---|
| Available room-nights | Active room-nights less blocked room-nights, including sold rooms in the available capacity |
| Occupied room revenue | Discounted pre-tax amounts attributable to occupied nights, net of refunds. Exclude charges for unused nights, cancellations and no-shows. |
| Occupancy percentage | 100 x occupied room-nights / available room-nights |
| Average daily rate (ADR) | Occupied room revenue / occupied room-nights |
| Revenue per available room (RevPAR) | Occupied room revenue / available room-nights |

Use N/A whenever a denominator is zero. For combined totals, sum the underlying numerators and denominators before division. For example, 100 active rooms less 10 blocked leaves 90 available. With 72 occupied rooms and INR 180,000 in occupied room revenue, occupancy is 80%, ADR is INR 2,500 and RevPAR is INR 2,000.

**BR-RPT-02 (DEC-141).** Group by the booking's scheduled hotel-local arrival date, using the revised date after a completed move. Count bookings once, independent of room count. Use transition history to identify bookings that reached CONFIRMED. Include immediate confirmations and omit pending holds that expired or were cancelled before confirmation.

| Rate | Calculation |
|---|---|
| Cancellation | 100 x cancellations after confirmation / bookings ever confirmed in the arrival group |
| No-show | 100 x no-shows / (bookings ever confirmed in the group less cancellations after confirmation) |

For 100 previously confirmed bookings, 20 cancellations and 8 no-shows, the rates are 20% and 10%. Apply the same N/A rule to empty denominators.

**BR-RPT-03 (DEC-142, DEC-146).** Recognize room revenue on the consumed night. Recognize a retained charge when it becomes applicable, even if unpaid. Show desk receivables separately. Collection of an already recognized amount reduces the receivable without adding revenue again. Report discounts, refunds, retained charges and GST separately. Sum recognized pre-tax revenue and the corresponding commission by city. Do not count a retained amount both as occupied revenue and as a separate charge.

**BR-COM-02 (DEC-143 to DEC-145).** Snapshot the hotel's commission rate when the booking is created. Keep that rate through payment, date changes and settlement. The Admin can set 0% through 100% inclusive with up to two decimal places. Default to 15%. Audit the hotel, prior and new rates, actor and UTC timestamp. Apply BR-COM-01 to the retained discounted pre-tax base below.

| Outcome | Commission base |
|---|---|
| Completed stay | Discounted room revenue before GST |
| Fully refunded cancellation or fully discounted stay | Zero |
| Late cancellation or no-show | Retained first-night net for all rooms |
| Early checkout with unused nights refunded | Retained net after the refund |
| Early checkout without a refund | Full retained net, including charges for unused nights |

**BR-COM-03 (DEC-147).** Show calculated payout as the retained base less commission. Admin reports do not transfer funds or mark payouts paid. Monthly CSV statements remain in future scope.

### Settlement example

For a no-show on the [weekend booking](#worked-example-for-the-stage-2-plan), retain INR 9,281.88 including INR 1,415.88 GST. The base is INR 7,866.00. At 15% commission is INR 1,179.90 and calculated payout is INR 6,686.10. Recognize the charge without adding occupied nights or occupied revenue to ADR or RevPAR. If the same charge is unpaid at the desk, report INR 9,281.88 outstanding.

## Notifications and automation

**BR-NTF-01 (DEC-148, DEC-149).** Each committed event below produces email and in-app delivery for each indicated recipient. Guest means the booking owner. Partner means the affected applicant or hotel owner. Admin means the platform Admin recipients. A dash means no delivery for that role.

| Event | Guest | Partner | Admin |
|---|---|---|---|
| Booking confirmed | Yes | Yes | - |
| Booking cancelled | Yes | Yes | - |
| Payment hold expired | Yes | - | - |
| Payment successful | Yes | - | - |
| Payment failed | Yes | - | - |
| Refund initiated | Yes | - | - |
| Refund completed | Yes | - | - |
| Refund failed | Yes | - | Yes |
| Date modification successful | Yes | Yes | - |
| Check-in completed | Yes | - | - |
| Checkout completed | Yes | - | - |
| No-show | Yes | Yes | - |
| Partner registration submitted | - | Yes | Yes |
| Partner approved or rejected | - | Yes | - |
| Hotel submitted | - | Yes | Yes |
| Hotel approved or rejected | - | Yes | - |
| Hotel suspended or reactivated | - | Yes | - |
| Commission changed | - | Yes | - |

Generate the confirmation event for every transition to CONFIRMED, including immediate confirmation. A failed payment attempt and final expiry are distinct events. A date change hold expiring does not expire the original booking. Deliveries do not give recipients access to resources outside their current permissions.

**BR-NTF-02 (DEC-150 to DEC-152).** Store business events in a transactional outbox. The first delivery is due immediately after commit. Retry only the failed channel after 1, 5 and 15 minutes respectively, measured from each preceding failure. After four failed attempts mark that delivery FAILED and record the error. Preserve successful deliveries. Use one logical delivery per event ID, recipient and channel. Use Mailpit locally and Gmail SMTP with an App Password for hosted email. Read credentials from environment variables.

Authentication messages stay separate. Apply [authentication expiry and retry controls](03-auth-and-rbac-matrix.md) to OTP, password reset and invitation email. Never publish credentials or one-time links in the business inbox.

**BR-NTF-03 (DEC-153, DEC-157).** Keep inbox entries without automatic deletion in v1. Reading one or all messages changes only the signed-in recipient's read state. Recheck authorization when opening a linked resource. Pending and rejected Partners retain their existing status-only access under FR-AUT-03.

**BR-JOB-01 (DEC-154).** Use server time and hotel-local deadlines as applicable. The schedule determines when a worker looks for work. It never extends a business deadline.

| Job | Frequency | Eligible work |
|---|---|---|
| Payment hold expiry | Every 30 seconds | Expire overdue unpaid bookings and release the original holds once. |
| Date change hold expiry | Every 30 seconds | Release overdue replacement holds only. Preserve the original stay and remaining entitlement. |
| No-show processing | Every 5 minutes | Apply BR-NSH-01 to still-confirmed overdue arrivals, including missed runs across midnight. |
| Notification delivery | Every 10 seconds | Claim due initial deliveries and eligible retries. |
| OTP and token cleanup | Hourly | Clean up expired authentication records. Reject expired credentials immediately even before cleanup. |
| Future inventory preparation | Daily | Prepare missing nightly rows through the booking window for each hotel. Preserve existing counts, blocks and holds. |
| Payment and refund reconciliation | Every 5 minutes | Recheck failed transactions against recorded and provider outcomes. Apply each verified outcome once without repeating a charge or refund. |

**BR-JOB-02 (DEC-155, DEC-156).** Only development and demo environments expose protected manual job triggers to Admins. Run the same eligibility checks as a scheduled sweep. Record the requesting Admin and result. System-generated state transitions keep SYSTEM attribution. Never accept a forced transition or an alternative current time. Production disables these triggers. Use normal timestamps for seeded holds near expiry and overdue confirmed arrivals.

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
| 0.2 | 2026-12-29 | Harish R | Round 5 occupancy, discovery and quote rules. |
| 0.3 | 2026-12-29 | Harish R | Round 6 occupancy, booking rules and holds. |
| 0.4 | 2026-12-29 | Harish R | Round 7 pricing, GST, coupon lifecycle, commission and worked weekend example. |
| 0.5 | 2026-12-29 | Harish R | Round 8 payment, cancellation and same-duration changes. Confirm coupon rounding. |
| 0.6 | 2026-12-29 | Harish R | Round 9 desk balances, check-in, departures and no-shows. |
| 0.7 | 2026-12-29 | Harish R | Round 10 review rules, operating metrics, revenue recognition and settlement. |
| 0.8 | 2026-12-29 | Harish R | Round 11 recipient matrix, delivery, retention and job schedules. |
| 0.9 | 2026-12-29 | Harish R | Round 12 confirmed image upload limits. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-30 | Harish R | Define gallery changes and protect suspended hotel locations. |
| 1.2 | 2026-12-30 | Harish R | Clarify prospective rates and protected prices under DEC-251 and DEC-252. |
| 1.3 | 2026-12-30 | Harish R | Specify latest-first refund allocation and refreshed consent under DEC-267. |
