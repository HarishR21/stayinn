# Acceptance criteria

| Field | Value |
|---|---|
| Doc ID | REQ-006 |
| Status | Approved |
| Version | 1.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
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

## Pricing and coupon scenarios

| ID | Requirement | Expected result |
|---|---|---|
| AC-PRC-01 | FR-PRC-01 | With ten active, two blocked, six sold and one held, the pricing ratio is 6/8. No high-occupancy charge applies to the next booking. With zero sellable, return unavailable. |
| AC-PRC-02 | FR-PRC-01 | At 80% sold skip the surcharge. At 90% apply it after any weekend increase. At 50% skip the discount. At 40% apply it for arrivals zero, one or two local days ahead but skip it at three days. |
| AC-PRC-03 | FR-PRC-02 | Reproduce the three-night REQ-002 example. Verify INR 1,044 discount, 19,836 net, 2,852.28 GST and 22,688.28 total. Replay after a rate change and verify the stored booking is unchanged. |
| AC-PRC-04 | FR-PRC-02 | A net of INR 7,499.99 uses 12%. INR 7,500 uses 18%. An INR 8,000 night discounted by 1,000 incurs INR 840 GST. An unrounded net of 7,499.995 rounds to 7,500.00 before band selection. |
| AC-CPN-01 | FR-CPN-01 | Match code case-insensitively. Reject two codes, inactive or expired codes and failed minima. Two rooms for one night fail a two-night minimum. A 20% coupon capped at INR 500 on INR 4,000 discounts only INR 500. |
| AC-CPN-02 | FR-PRC-02 | Allocate INR 1,000 across adjusted amounts 2,000, 3,000 and 5,000 as 200, 300 and 500. Across three equal room-nights, allocate one paise to the earliest date and then first room in stable booking order. |
| AC-CPN-03 | FR-CPN-02 | Run AC-BKG-11 with sufficient stock and valid prices. Exactly one request gets the last use. Repeat for one Guest with distinct creation keys and nonoverlapping dates at the per-Guest limit of one. Neither race exceeds its limit. |
| AC-CPN-04 | FR-CPN-02 | Preview uses nothing. Failure preserves one pending reservation. Race expiry and pending cancellation, then verify one release. Confirming consumes once. Later cancellation, no-show or checkout never restores a consumed use. |
| AC-CPN-05 | FR-CPN-03 | After the first reservation, refuse changes to the discount amount. Deactivate the code, reject new use and preserve the existing locked price. |
| AC-CPN-06 | FR-CPN-04 | A flat coupon above the subtotal of a four-night stay reduces it to zero. Verify confirmation, zero GST, one zero payment outcome, no gateway call, no outstanding hold and one coupon use even after replay. |
| AC-COM-01 | FR-COM-01 | For INR 10,000 less a 1,000 coupon, verify default commission of 1,350 and payout of 7,650. At a hotel rate of 10% expect 900 and 8,100. |

## Cancellation, payment and date changes

| ID | Requirement | Expected result |
|---|---|---|
| AC-CAN-01 | FR-CAN-01 | Reproduce the REQ-002 example. At 24 hours plus one second refund INR 22,688.28. At exactly 24 hours refund INR 13,406.40. Cross the boundary after preview and require renewed confirmation before cancellation. |
| AC-CAN-02 | FR-CAN-01 | Two rooms have locked first-night totals of INR 2,240 and 3,360 including coupon and GST. From INR 9,000 paid, retain 5,600 and refund 3,400 on late cancellation. Reject cancelling just one room. |
| AC-CAN-03 | FR-CAN-02 | While confirmed and awaiting arrival, allow cancellation at 23:58:59. Reject at 23:59 even before the sweep. Reject after actual check-in at any time. |
| AC-CAN-04 | FR-CAN-02 | For an unpaid one-night Pay at Hotel stay cancelled exactly 24 hours before noon, show zero refund and first-night amount due. No gateway refund. A fully discounted stay has zero refund and zero due. |
| AC-PAY-01 | FR-PAY-01 | Retry a cancellation request and replay a refund result. Expect one release, one refund for each intended payment portion and no second financial effect. A failed refund leaves cancellation intact. |
| AC-PAY-02 | FR-PAY-02 | A successful INR 5,000 receipt arrives after expiry. Replay it. Expect one recorded receipt and one full INR 5,000 refund request, with no restored booking, coupon or room. |
| AC-CHG-01 | FR-CHG-01 | Reject a two-night to five-night move for online and desk bookings. Allow an eligible two-night to two-night move. Reject a second successful move or a request at scheduled check-in. |
| AC-CHG-02 | FR-CHG-02 | Test a saved coupon both meeting and missing minimum value on the new quote. Recalculate or remove the discount respectively, then recompute GST. Preserve exactly one consumed use. |
| AC-CHG-03 | FR-CHG-03 | Move a paid INR 5,000 stay to INR 6,500. Timely payment of 1,500 commits once. In separate runs fail payment or expire at ten minutes. Preserve original dates, allocations and remaining entitlement. |
| AC-CHG-04 | FR-CHG-03 | Move 10-13 January to 11-14 January at the same hotel. Count nights 11 and 12 once. Protect night 10 until commit and hold night 13. On failure release only night 13. On success release only night 10. |
| AC-CHG-05 | FR-CHG-03 | Move a paid INR 6,500 booking to INR 5,000. Confirm before requesting INR 1,500 back. On a failed refund retain the moved dates and consumed entitlement. For equal totals no money moves. |

## Front desk and no-shows

| ID | Requirement | Expected result |
|---|---|---|
| AC-DSK-01 | FR-DSK-01 | With two owned hotels, list each dashboard section and search by reference and Guest name. Return only the selected hotel's stays. Deny another Partner's hotel even via direct API calls. |
| AC-DSK-02 | FR-DSK-02 | In independent runs for an eligible arrival, reject 11:59:59, accept noon and 23:58:59 and reject 23:59:00. Repeat with server and hotel in different time zones. |
| AC-DSK-03 | FR-DSK-02 | For two rooms submit a duplicate number or one blocked alternative. Neither room is assigned. Accept two distinct feasible choices together. Refuse a later transfer. |
| AC-DSK-04 | FR-DSK-03 | Move an unpaid two-night stay from INR 5,000 to 6,500. Expect 6,500 due at desk and no online payment. Refuse check-in with only 5,000 settled. Record full settlement once across retries. Test a decrease to 4,000 without a refund. |
| AC-DSK-05 | FR-DSK-04 | For 10-15 January at INR 1,120 per night including GST, a 12 January 11:00 departure releases three nights worth 3,360. At 11:00:01 release two worth 2,240. Repeat both with no refund and verify identical releases. |
| AC-DSK-06 | FR-DSK-05 | At 11:00 on the scheduled departure date the stay is not overdue. At 11:00:01 flag it. Keep the room occupied until actual checkout. No fee, automated transition or cleaning gate. A maintenance block still prevents assignment. |
| AC-NSH-01 | FR-NSH-01 | For the prepaid weekend example at 23:59, retain INR 9,281.88 and refund INR 13,406.40. Release two nights. Repeat the sweep after midnight. Expect one SYSTEM transition, refund obligation and notification, and no restored coupon use. |
| AC-NSH-02 | FR-NSH-01 | For the same unpaid three-night desk stay, record only INR 9,281.88 due and no refund. A one-night prepaid no-show releases no later nights and creates no refund. |
| AC-NSH-03 | FR-NSH-01 | Race check-in and the no-show sweep. A committed check-in before the cutoff excludes no-show. If the cutoff has arrived while still confirmed, reject check-in even when the sweep is delayed. |

## Reviews and reporting

| ID | Requirement | Expected result |
|---|---|---|
| AC-REV-01 | FR-REV-01 | Accept one review by the owner after normal or early checkout, even months later. Reject a different Guest and all other booking states. A multi-room stay permits one submission. Race two submissions and verify exactly one persists. Reject edits. |
| AC-REV-02 | FR-REV-01 | Accept integer ratings 1 and 5 with no text or 1,000 characters. Reject 0, 6, a fractional rating, a missing rating and 1,001 characters. |
| AC-REV-03 | FR-REV-02 | A hotel with published ratings 5 and 4 receives a rating-only 4 from another completed booking. Show three reviews and 4.3 immediately. Verify public first name and stay month without contact details or booking reference. |
| AC-RPT-01 | FR-RPT-01 | Select one city, hotel and date range. Verify consistent cards, charts and tables. Deny Guest and Partner access to platform report endpoints. |
| AC-RPT-02 | FR-RPT-02 | With 100 active, ten blocked, 72 occupied and INR 180,000 occupied revenue, expect 80%, INR 2,500 ADR and INR 2,000 RevPAR. With available stock and no stays, show zero occupancy, N/A ADR and zero RevPAR. With zero capacity show N/A for all three. |
| AC-RPT-03 | FR-RPT-02 | Of 100 previously confirmed arrivals, 20 cancelled and eight missed arrival. Expect 20% cancellation and 10% no-show. Adding expired or cancelled unpaid holds does not change either rate. All cancelled gives N/A for no-show. Count a moved stay only under its revised arrival. |
| AC-RPT-04 | FR-RPT-03 | For the BR-COM-03 no-show example show INR 7,866 revenue, 1,179.90 commission and 6,686.10 payout in the hotel's city, with zero occupied revenue. Collecting an outstanding INR 9,281.88 later clears the receivable without adding revenue. |
| AC-RPT-05 | FR-RPT-03 | On an early departure with INR 4,000 occupied net and INR 2,000 unused net, the 15% commission is 600 if unused nights are refunded or 900 if retained. Occupied revenue remains 4,000 in both cases. A fully refunded cancellation and a zero-value booking each yield zero commission. |
| AC-COM-02 | FR-COM-02 | Accept 0%, 12.75% and 100%. Reject negative rates, over 100% and more than two decimal places. Verify the audit record. Change 15% to 20% after booking. On INR 10,000 retained net the existing moved booking earns INR 1,500 commission and a new booking earns INR 2,000. |

## Notifications and jobs

| ID | Requirement | Expected result |
|---|---|---|
| AC-NTF-01 | FR-NTF-01 | Exercise all 18 matrix rows and both outcomes of paired events. Verify both channels for each intended recipient and no unrelated inbox entries. A refund failure reaches Guest and Admin. A commission change reaches only the affected Partner. |
| AC-NTF-02 | FR-NTF-02 | Roll back booking creation and verify no delivery. Commit and simulate SMTP failure. The booking and inbox entry survive. Replaying the event or running two workers cannot create a second logical delivery. |
| AC-NTF-03 | FR-NTF-02 | If the initial attempt fails at 10:00 and retries run immediately when due, retry at 10:01, 10:06 and 10:21. After the fourth failure record FAILED with no further automatic attempts. A success ends retries for that channel. Never retry expired OTPs on this schedule. |
| AC-NTF-04 | FR-NTF-03 | Verify polling, unread count, pagination, individual and bulk read actions. Repeating mark read preserves the count. Other users' entries stay untouched. Reject cross-account access and unauthorized destinations. |
| AC-JOB-01 | FR-JOB-01 | Run concurrent sweeps after both kinds of hold expire. Release each hold once. The date change expiry preserves the confirmed stay. Catch overdue arrivals after midnight without duplicating charges or notifications. |
| AC-JOB-02 | FR-JOB-01 | Repeat inventory preparation with existing blocks and holds. Verify one row per type and date and unchanged counts. Reject an expired token before cleanup. Reconcile a late payment twice with one refund obligation. |
| AC-JOB-03 | FR-JOB-02 | Deny Guest and Partner triggers everywhere. Deny production triggers even for Admins. In development or demo, run an authorized sweep with eligible and ineligible records. Only due records change. Verify Admin request audit and SYSTEM transition history. |

## Non-functional verification

Use [REQ-004](04-non-functional-requirements.md) for target values. Record measured outcomes when the application is available.

| ID | Requirements | Verification |
|---|---|---|
| AC-NFR-01 | NFR-PER-01, NFR-CON-01 | Exercise 100 concurrent active users. Compare each operation's p95 with its own budget, report provider time and failures separately, and inspect committed inventory and coupon counters after competing requests. |
| AC-NFR-02 | NFR-UI-01, NFR-ACC-01 | Verify all portals across the device and browser matrix. Combine automated accessibility checks with keyboard, focus, contrast, form error and screen reader walkthroughs. |
| AC-NFR-03 | NFR-SEC-01, NFR-SEC-02 | Inspect hosted transport, headers and cookie flags. Verify CSRF, origin, role, ownership, validation and throttling controls. Review dependency scan results and check that test credentials never reach logs or the repository. |
| AC-NFR-04 | NFR-DAT-01, NFR-DAT-02 | Apply migrations to empty and populated databases. Restart and verify persisted state, exact monetary totals and deadlines when server and hotel time zones differ. |
| AC-NFR-05 | NFR-UPL-01 | Accept valid permitted images at the limits. Reject mismatched content, unsupported formats, a file above 5 MB or either axis above 4096 pixels. Reject an eleventh hotel or sixth room type image. Reject hotel submission without an image. Different uploads with the same original filename must not overwrite one another. |
| AC-NFR-06 | NFR-OBS-01, NFR-API-01 | Trigger a validation failure and an internal exception. Match each safe response to its log by correlation ID. Verify field errors where applicable and no stack trace or secret in responses. Check health, metrics, job outcomes and audit history. |
| AC-NFR-07 | NFR-RET-01 | Verify expired credential cleanup and 30-day diagnostic log rotation leave retained business records and the inbox intact. |
| AC-NFR-08 | NFR-AVL-01 | Record availability by month. Simulate payment and email interruptions. Verify committed state survives and reconciliation or redelivery does not duplicate business effects. |
| AC-NFR-09 | NFR-TST-01, NFR-TST-02 | Report all three coverage measures, rule scenarios, real-database concurrency outcomes, access integration tests and cross-role end-to-end results. |
| AC-NFR-10 | NFR-REC-01 | After feature completion, verify backup retention and restore before release. Record recoverable data age and elapsed restore time against the targets. |

## Identity, catalog and deployment verification

| ID | Requirement | Scenario and expected result |
|---|---|---|
| AC-AUT-01 | FR-AUT-01, FR-AUT-04, FR-AUT-10 to FR-AUT-12 | Before a valid registration code there is no usable account. Reject a resend before 60 seconds, an old code and a code at five minutes. Concurrent verification creates one account. |
| AC-AUT-02 | FR-AUT-02, FR-AUT-04, FR-AUT-07 to FR-AUT-09 | Deny password access before verification. Accept either method after verification. Enforce account and IP limits, expire sessions at the earlier timeout, deny out-of-role operations and audit without secrets. |
| AC-AUT-03 | FR-AUT-05, FR-AUT-07 | Keep email and role fixed. Reject a reset link at 15 minutes or after use. Password changes revoke all sessions without verifying email. |
| AC-AUT-04 | FR-AUT-06, FR-AUT-13 | Reject a reused invitation. Prevent deactivation while any active stay exists, including a concurrent booking. Block approval for an inactive owner and keep suspended hotels suspended on reactivation. |
| AC-AUT-05 | FR-AUT-14 | Each of the eight verified seed accounts can use password login for the correct portal. Both Partners are approved. New registrations still require OTP. |
| AC-PRT-01 | FR-AUT-03 | Pending Partners see status only. Rejected applicants can see the reason and correct their own application. Approval permits submission without automatically approving hotels. |
| AC-CAT-01 | FR-CAT-01 | Reject duplicate city and state ignoring case. Refuse deactivation with approved hotels. Enforce amenity applicability for both hotel and type. |
| AC-HTL-01 | FR-HTL-01 | Reject incomplete inventory or images. Require an Admin rejection reason. A corrected submission goes back to review. Approving one hotel leaves the others untouched. |
| AC-HTL-02 | FR-HTL-02 | Verify owner upload, deletion and cover changes on approved and suspended hotels. Refuse an empty gallery, foreign references, Admin edits, identity changes and cross-owner access. Suspension prevents discovery and creation while preserving existing payments, eligible changes, cancellations, desk actions, reviews and reports. |
| AC-INV-01 | FR-INV-01 | Reject repeated room numbers across types at one hotel, unsafe transfers and capacity reductions. Preserve type history and derive count from active rooms. |
| AC-INV-02 | FR-INV-02 | Display today through day 29. Block and release a dated interval, recompute counts and reject a competing block that invalidates a commitment. Show affected dates and references only to its owner. |
| AC-INV-03 | FR-INV-03 | Require confirmation to replace overrides. Removal restores the base price for new quotes. Existing booked nights retain their original amounts. |
| AC-OPS-01 | NFR-DAT-01, NFR-API-01 | Start the local stack without Jenkins, load the app and both documentation routes, restart and confirm migration state and persistent data survive. |
| AC-OPS-02 | NFR-SEC-02, NFR-OBS-01 | Standard manual DEPLOY from any branch deploys only the selected passing revision. CUSTOM portfolio deployments do not satisfy this criterion. Branch movement cannot substitute code. A failed scan stops promotion and a failed smoke test starts compatible recovery. |
| AC-OPS-03 | FR-AUT-14, NFR-AVL-01 | Verify all master seed counts and date coverage against the hosted build, public app and API documentation over HTTPS and repeated startup without duplication. |

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 5 search and quote scenarios. |
| 0.2 | 2026-12-29 | Harish R | Round 6 capacity, booking and concurrency checks. |
| 0.3 | 2026-12-29 | Harish R | Round 7 pricing and coupon boundary and concurrency scenarios. |
| 0.4 | 2026-12-29 | Harish R | Round 8 payment, cancellation and modification checks. |
| 0.5 | 2026-12-29 | Harish R | Round 9 desk and no-show boundary checks. |
| 0.6 | 2026-12-29 | Harish R | Round 10 review concurrency, report calculations and commission cases. |
| 0.7 | 2026-12-29 | Harish R | Round 11 recipient, retry, concurrency and trigger checks. |
| 0.8 | 2026-12-29 | Harish R | Round 12 non-functional verification and deferred recovery checks. |
| 0.9 | 2026-12-29 | Harish R | Round 15. Add acceptance IDs for identity, listings, inventory and deployment. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-30 | Harish R | Verify owner photo changes and restricted access. |
| 1.2 | 2026-12-31 | Harish R | Clarify AC-OPS-02 under DEC-288. |
