# API specification

| Field | Value |
|---|---|
| Doc ID | API-001 |
| Status | Approved |
| Version | 1.19 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Modules](01-module-breakdown.md), [standards and errors](03-api-standards-and-error-handling.md), [access matrix](../02-requirements/03-auth-and-rbac-matrix.md) |

## Reading this catalog

Planned contracts under DEC-194 through DEC-202. Each row maps one method and path to a stable documentation ID. Paths are relative to the hosted origin. Check the full [business rules](../02-requirements/02-business-rules.md) before implementing an operation. Public documentation grants no application permissions.

| Access | Required scope |
|---|---|
| Public | No login required. Restrict discovery to public records and validate challenges, links and CSRF where applicable. |
| Session | Any live session, including restricted Partner sessions. |
| Applicant | Signed-in pending or rejected Partner, limited to own application and eligible correction. |
| Member | Active Guest, Partner or Admin, own account or inbox only. |
| G | Active Guest, own requests and bookings only. |
| P | Active Partner, owned hotel and linked records only. |
| A | Active Admin within the stated operation. No booking or desk override. |

Commas mean any listed caller subject to the stated conditions. Preserve DEC-029 for suspended hotels. Restrict administrative views to required information. Deny mixed hotel IDs and unrelated resources. Resolve application ownership and profile identity from the session.

## Identity and account access

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-AUT-01 | GET | `/api/v1/csrf` | Public | Get the browser CSRF token for the current session context. |
| API-AUT-02 | POST | `/api/v1/registrations` | Public | Start Guest or Partner registration and send an OTP. No Admin role. |
| API-AUT-03 | POST | `/api/v1/registrations/{registrationId}/resend` | Public | Replace the registration code within send limits. |
| API-AUT-04 | POST | `/api/v1/registrations/{registrationId}/verify` | Public | Verify the bound challenge once, create the account and start its scoped session. |
| API-AUT-05 | POST | `/api/v1/sessions/password` | Public | Authenticate a verified account with email and password. |
| API-AUT-06 | POST | `/api/v1/login-challenges` | Public | Request or resend an email login OTP with a generic response. |
| API-AUT-07 | POST | `/api/v1/login-challenges/{challengeId}/verify` | Public | Verify the OTP, verify email if necessary and start a scoped session. |
| API-AUT-08 | GET | `/api/v1/sessions/current` | Session | Return current role, account state and session limits. |
| API-AUT-09 | DELETE | `/api/v1/sessions/current` | Session | End this session. |
| API-AUT-10 | POST | `/api/v1/password-resets` | Public | Request a single-use reset link without disclosing account existence. |
| API-AUT-11 | POST | `/api/v1/password-resets/complete` | Public | Validate link and password, revoke sessions and preserve email verification state. |
| API-AUT-12 | POST | `/api/v1/admin-invitations` | A | Invite an Admin by name and email. |
| API-AUT-13 | POST | `/api/v1/admin-invitations/accept` | Public | Consume the invitation, verify email and set the password. |
| API-USR-01 | GET | `/api/v1/users/me` | Member | Read own profile. |
| API-USR-02 | PATCH | `/api/v1/users/me` | Member | Change own name and mobile only. |
| API-USR-03 | POST | `/api/v1/users/me/change-password` | Member | Verify current password, replace it and revoke all sessions. |
| API-USR-04 | GET | `/api/v1/users` | A | Find Guest and Partner accounts for administration. Use role=ALL or role=ADMIN to include read-only Admin rows. Default search stays limited to Guests and Partners. |
| API-USR-05 | POST | `/api/v1/users/{userId}/deactivate` | G, P, A | Deactivate self or an eligible Guest or Partner as Admin. Enforce FR-AUT-06. |
| API-USR-06 | POST | `/api/v1/users/{userId}/reactivate` | A | Restore an eligible Guest or Partner account. Leave hotel suspension intact. |
| API-PRT-01 | GET | `/api/v1/partner-applications/mine` | Applicant | Read own status and any rejection reason. |
| API-PRT-02 | POST | `/api/v1/partner-applications/mine/resubmit` | Applicant | Correct and resubmit a rejected application. |
| API-PRT-03 | GET | `/api/v1/partner-applications` | A | List and inspect Partner submissions by status. |
| API-PRT-04 | POST | `/api/v1/partner-applications/{applicationId}/approve` | A | Activate the pending Partner independently of hotel approvals. |
| API-PRT-05 | POST | `/api/v1/partner-applications/{applicationId}/reject` | A | Reject the pending Partner with a reason. |

### Partner application details

API-AUT-02 defaults to Guest. For Partners send `registrationType` of `PARTNER` and a trimmed, nonblank `businessName` up to 150 characters. Names may repeat. Only API-AUT-04 creates the account and submits the first revision.

API-PRT-01 returns the current revision to its applicant. API-PRT-02 requires its `applicationId`, full name, ten mobile digits and business name. Each resubmission creates a new review ID. The verified email stays fixed. API-PRT-03 accepts `status` (default PENDING_APPROVAL, also REJECTED or APPROVED), `search` (business, name or email), zero-based `page` and `size` (10, 25 or 50). Results include revision history, oldest submissions first.

API-PRT-04 ends restricted sessions. API-PRT-05 requires a trimmed `reason` of 5–500 characters. Both return 204. A stale revision or invalid transition returns 409 APPLICATION_STATE. Refresh before reviewing the current revision. See DEC-234 through DEC-236.

## Catalog and hotel lifecycle

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-CAT-01 | GET | `/api/v1/cities` | Public | Search active cities by partial name. Admin may include inactive records. |
| API-CAT-02 | POST | `/api/v1/cities` | A | Add a unique Indian city and state. |
| API-CAT-03 | PATCH | `/api/v1/cities/{cityId}` | A | Edit city details within approved property restrictions. |
| API-CAT-04 | POST | `/api/v1/cities/{cityId}/deactivate` | A | Deactivate only when no approved hotel depends on this city. |
| API-CAT-05 | GET | `/api/v1/amenities` | Public | Read the catalog by applicability. |
| API-CAT-06 | POST | `/api/v1/amenities` | A | Define an amenity and its scope. |
| API-CAT-07 | PATCH | `/api/v1/amenities/{amenityId}` | A | Edit a definition while preserving valid assignments. |
| API-HTL-01 | POST | `/api/v1/hotels` | P | Submit profile, images, room types and physical rooms together for review. |
| API-HTL-02 | GET | `/api/v1/hotel-submissions` | P, A | List owned submissions or the Admin review queue by state, including approved hotels. |
| API-HTL-03 | GET | `/api/v1/hotel-submissions/{hotelId}` | P, A | Read the authorized property record, inventory submitted and decision reasons. |
| API-HTL-04 | POST | `/api/v1/hotels/{hotelId}/resubmit` | P | Correct and resubmit a rejected listing with complete required information. |
| API-HTL-05 | POST | `/api/v1/hotels/{hotelId}/approve` | A | Approve an eligible pending listing with an active owner. |
| API-HTL-06 | POST | `/api/v1/hotels/{hotelId}/reject` | A | Reject a pending listing with a reason. |
| API-HTL-07 | POST | `/api/v1/hotels/{hotelId}/suspend` | A | Stop discovery and new sales. Preserve existing commitments. |
| API-HTL-08 | POST | `/api/v1/hotels/{hotelId}/reactivate` | A | Restore a suspended listing after eligibility checks. |
| API-HTL-09 | PATCH | `/api/v1/hotels/{hotelId}` | P | Update description, hotel amenities and ordered hotel images. Manage rooms and prices separately. |
| API-HTL-10 | GET | `/api/v1/images/{imageId}` | Public, P, A | Serve a published image or an authorized private preview for its owner or reviewer. |

### City and amenity contract details

API-CAT-01 and 05 use case-insensitive partial `search`, zero-based `page`, `size` of 10, 25 or 50 and `sort` of `name,asc` or `name,desc`. City search includes state. Only Admins may request `status=ALL` or `INACTIVE`. The default is ACTIVE. The response includes the accepted states and union territories. Amenity `scope` matches exactly. `appliesTo=HOTEL` or `ROOM_TYPE` also matches BOTH.

API-CAT-02 and 06 accept a name plus state or scope and return 201. India and active city status are server defaults. Names use 1–100 characters after whitespace normalization. API-CAT-03 and 07 accept partial edits with the current `version`. For reactivation send `active=true` with that version. Deactivation requires API-CAT-04 with the version in the body. Changes return the updated record. Handle 409 CITY_EXISTS, AMENITY_EXISTS or CATALOG_STALE by reviewing the current catalog. See DEC-237 to DEC-239.

### Hotel submission details

- API-HTL-01 and 04 use multipart form data with a JSON `metadata` part containing a UUID `requestId` and complete `listing`. Supply the reviewed `version` only for corrections. In each ordered image list, `upload:0` refers to the first repeated `files` part. Use each upload exactly once. A correction may also use current image UUIDs from that listing once each. Omit files when retaining all images. The first hotel photo is the cover.
- Send an active city ID, scoped amenity IDs and decimal INR price strings with up to two fractional digits. Room numbers are strings unique across the property. Submit returns 201 with a Location and `hotelId`. A duplicate creation key for the owner returns 409. Correction returns 200 with the same hotel ID. Invalid uploads return 400 and storage failures return 503.
- API-HTL-02 supports `search` across name, city and business, exact `status`, zero-based `page` and `size` of 10, 25 or 50. Latest submissions appear first. API-HTL-03 returns current inventory, amenity labels and review history. Decisions take the pending version and return 204. Rejection requires a trimmed reason of 5–500 characters. Stale or ineligible transitions return 409.
- API-HTL-07 and 08 take a JSON version and return 204. Suspension requires a trimmed reason of 5–500 characters. Reactivation accepts optional remarks up to 500 characters and rechecks owner, city and listing. Stale or ineligible decisions return 409.
- API-HTL-09 uses multipart PATCH with a JSON `metadata` part containing exactly `version`, `description`, `amenities` and `images`. Send all four values. Reuse the upload syntax above with optional repeated `files`. Retain only UUIDs from the current hotel gallery and omit photos to remove them. Save 1–10 entries together. Only the active owner of an approved or suspended hotel may save. Return 204 on success, 400 for invalid fields, 404 for another owner's hotel and 409 on version or state conflict. A failed edit preserves the original gallery.
- API-HTL-10 returns the original image with no-store caching. While private, only the active owner and Admin may preview it. Unavailable private images return 404. Publication requires approval, an active approved owner and an active city.

## Inventory, maintenance and pricing

API-PRC-01 through 03 require an active Partner who owns the approved or suspended property. Use hotel-local startDate (inclusive) and endDate (exclusive) within today through checkout on day 180. GET accepts both dates as query parameters and returns version, rateVersion, basePrice and each night's price and overridden flag. API-INV-07 shows the same starting prices before adjustments.

PUT accepts JSON with version, rateVersion, price (positive INR decimal string, up to 13 integer digits and two decimal places) and confirmed. DELETE takes version, rateVersion and confirmed as query parameters. Send the reviewed revisions and confirm before replacing a different override or removing any override. Successful writes return 204. On 409 refresh and review again. Identical rates and empty removals leave the revision unchanged. These operations only affect prospective sales, including when an inactive or sold-out type becomes available later.

API-INV-07 through 10 require the active owner of an approved or suspended hotel. Calendar dates start today in the hotel zone. Rates are decimal strings. The calendar returns rooms, the hotel revision and the exclusive end of the 180-night window. Counts reflect physical inventory even for inactive types and suspended hotels. Status controls eligibility for new sales separately.

For API-INV-09 send JSON with version, starts and ends (local YYYY-MM-DD, end exclusive) and reason (5–500 trimmed characters). Only active rooms may be blocked. Adjacent intervals are valid. HTTP 409 BLOCK_OVERLAP and MAINTENANCE_CONFLICT include dates and references, without guest details. API-INV-10 takes no body and releases from the later of today and the original start. Repeating a release succeeds without a second effect. Completed intervals cannot be released. Both writes return 204. Reload calendar and room history on success.

API-INV-01 through 06 require an active owner and APPROVED or SUSPENDED hotel. Lists return the hotel version and all items for local filtering. Send the current version and complete editable fields on each write. Type writes accept multipart metadata (JSON) and optional files with ordered upload:N or same-type image IDs. Room writes accept JSON. Success returns 204. Refresh both lists after saving. Duplicate identifiers, stale revisions and unsafe changes return 409. DEC-247 and DEC-248 govern empty and inactive types.

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-INV-01 | GET | `/api/v1/hotels/{hotelId}/room-types` | P | List managed types, capacities, amenities, images, prices and derived room counts. |
| API-INV-02 | POST | `/api/v1/hotels/{hotelId}/room-types` | P | Add a room type and its optional images. |
| API-INV-03 | PATCH | `/api/v1/room-types/{roomTypeId}` | P | Edit allowed attributes or active flag with commitment checks. |
| API-INV-04 | GET | `/api/v1/hotels/{hotelId}/rooms` | P | List physical rooms by type, floor and activity. |
| API-INV-05 | POST | `/api/v1/hotels/{hotelId}/rooms` | P | Add a unique physical number to a type at this hotel. |
| API-INV-06 | PATCH | `/api/v1/rooms/{roomId}` | P | Edit, transfer within hotel or deactivate subject to continuity checks. |
| API-INV-07 | GET | `/api/v1/hotels/{hotelId}/availability-calendar` | P | Return all 30 local dates and BR-INV-06 values per type. Include active and upcoming maintenance blocks with physical room, type, start, exclusive end and reason. |
| API-INV-08 | GET | `/api/v1/rooms/{roomId}/maintenance-blocks` | P | Inspect scheduled blocks and their dates. |
| API-INV-09 | POST | `/api/v1/rooms/{roomId}/maintenance-blocks` | P | Block a dated interval with reason or return authorized conflict details. |
| API-INV-10 | POST | `/api/v1/maintenance-blocks/{blockId}/release` | P | End a block early and recalculate affected nights. |
| API-PRC-01 | GET | `/api/v1/room-types/{roomTypeId}/price-overrides` | P | Inspect override dates and rates for a range. |
| API-PRC-02 | PUT | `/api/v1/room-types/{roomTypeId}/price-overrides/{startDate}/{endDate}` | P | Replace the specified interval with a nightly rate after confirming any overwrite. |
| API-PRC-03 | DELETE | `/api/v1/room-types/{roomTypeId}/price-overrides/{startDate}/{endDate}` | P | Restore base pricing for the interval without changing locked bookings. |

## Discovery, quotes and coupons

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-SRC-01 | GET | `/api/v1/hotels` | Public | Search by city, dates and occupancy with filters, sort and paged cheapest feasible totals. |
| API-SRC-02 | GET | `/api/v1/hotels/{hotelId}` | Public | Read approved hotel details, gallery, policies and rating summary. |
| API-SRC-03 | GET | `/api/v1/hotels/{hotelId}/availability` | Public | Return eligible types and live nightly breakdowns for the dates and per-room counts. |
| API-SRC-04 | POST | `/api/v1/hotels/{hotelId}/quotes` | Public | Price selected room types together and return the full nightly quote without reservation. |
| API-REV-01 | GET | `/api/v1/hotels/{hotelId}/reviews` | Public | Page through published reviews with public author fields only. |
| API-CPN-01 | POST | `/api/v1/coupon-previews` | G | Evaluate one code for the chosen stay and return a revised quote or eligibility error. |
| API-CPN-02 | GET | `/api/v1/coupons` | A | List coupon terms, activity, usage and reservations. |
| API-CPN-03 | POST | `/api/v1/coupons` | A | Create a flat or capped percentage coupon with eligibility and usage limits. |
| API-CPN-04 | PATCH | `/api/v1/coupons/{couponId}` | A | Edit permitted terms under BR-CPN-04. |
| API-CPN-05 | POST | `/api/v1/coupons/{couponId}/activate` | A | Enable new applications within validity. |
| API-CPN-06 | POST | `/api/v1/coupons/{couponId}/deactivate` | A | Stop new applications and preserve accepted terms. |

### Live search (US05-01)

API-SRC-01 requires an active `cityId`, ISO local `checkIn` and exclusive `checkOut`, and one to four ordered pairs such as `room=2,0&room=0,1`. Use nonnegative counts with at least one guest per room and one adult overall. Enforce 1–30 nights, checkout through day 180 and the 22:00 same-day cutoff in hotel time.

Optional filters are inclusive decimal `minPrice` and `maxPrice` on the GST-inclusive stay before coupons, `minRating` (3, 3.5, 4 or 4.5) and repeated `amenityIds`. Sort by `totalPrice,asc` (default), `totalPrice,desc`, `rating,asc` or `rating,desc`. The zero-based `page` defaults to 0. Return ten items per full page with `totalElements`, `sort`, `page` and `size`. Each card includes a cover ID for API-HTL-10, recommended types in request order, `totalPrice` and included `gst` as INR strings. Zero reviews means New.

Malformed requests return 400. Valid searches without a complete match return 200 with empty items. A search never reserves rooms.

### Public hotel details and quote (US05-02)

API-SRC-02 returns the public profile, ordered gallery IDs for API-HTL-10, active type descriptions and limits, hotel amenities, local times, cancellation terms and rating summary. Gallery entries with a type ID belong to that room type. API-REV-01 accepts zero-based `page` and returns ten reviews per full page, newest first, with firstName, stayMonth, rating and optional text. Missing or ineligible hotels return 404 on all four operations.

API-BKG-02/03 expose canReview for an owned CHECKED_OUT stay without a review. API-REV-02 accepts integer rating 1–5 and optional text up to 1,000 characters. It returns 201 on publication, 400 for invalid input, 404 for unowned stays and 409 for duplicates or other states. Published reviews are permanent.

API-SRC-03 accepts the search dates, ordered `room` pairs and optional `amenityIds`. Repeat `selected=1:roomTypeUUID` for manual choices using one-based room positions. Each row lists choices compatible with the rest of the stay. Only compatible manual choices appear as selected. An empty option list means no complete match.

API-SRC-04 requires CSRF and a JSON body with `checkIn`, `checkOut`, optional `amenityIds` and ordered `rooms` containing `roomTypeId`, `adults` and `children`. Malformed input returns 400. A lost or incompatible selection returns 409 ROOMS_UNAVAILABLE. A new provisional `quoteId` identifies each calculation. The response includes date-ordered nightly amounts, per-room totals, included GST and the complete stay total. Adjustments retain exact intermediate precision. The quote creates no hold, booking or coupon use.

## Bookings, payment and settlement

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-BKG-01 | POST | `/api/v1/bookings` | G | Create all rooms under one idempotency key. Return booking state, reference, total and any deadline. |
| API-BKG-02 | GET | `/api/v1/bookings` | G | Page own My Trips bookings by group or state. |
| API-BKG-03 | GET | `/api/v1/bookings/{bookingId}` | G | Read own snapshot, allowed actions, balance, deadline, move and refund progress. |
| API-PAY-01 | POST | `/api/v1/bookings/{bookingId}/payment-attempts` | G | Omit moveId for an initial hold. Supply the exact pendingMove.moveId query parameter for a Razorpay Test Mode order covering only the difference. |
| API-PAY-02 | POST | `/api/v1/payment-attempts/{attemptId}/verify` | G | Submit checkout evidence. Verify the provider result server-side and reconcile once. |
| API-PAY-03 | GET | `/api/v1/bookings/{bookingId}/payments` | G | Read own attempts and applied flags. Each receipt has a newest-first refunds array with references, amounts, reasons, statuses, timestamps and failure details. Legacy scalar fields show the latest refund. |
| API-CAN-01 | GET | `/api/v1/bookings/{bookingId}/cancellation-preview` | G | Preview collected and previouslyCommitted amounts, retained charge, refund, amountDue and latest-first portions with paymentId and amount. INR strings. Valid for five minutes subject to revalidation. |
| API-CAN-02 | POST | `/api/v1/bookings/{bookingId}/cancel` | G | Revalidate previewId and consent. Reject changed allocations or charges with 409 PREVIEW_STALE. Cancel once, release capacity and any reserved coupon, and commit each refundable portion. Return trip totals collected, refundCommitted, refunded, retainedCharge and amountDue. |
| API-CHG-01 | POST | `/api/v1/bookings/{bookingId}/date-change-previews` | G | Send arrival only. Return previewId, expiresAt and plan with original and replacement quotes, discounts, GST, topUp, refund and deskBalance. The five-minute preview ends at original check-in if earlier. |
| API-CHG-02 | POST | `/api/v1/bookings/{bookingId}/change-dates` | G | Send previewId and consent=true. Revalidate the price and availability. Apply once or return the confirmed trip with pendingMove until payment. |
| API-CHG-02 | POST | `/api/v1/bookings/{bookingId}/change-dates/{moveId}/abandon` | G | Release only that replacement hold. A stale identifier cannot abandon a later proposal. |
| API-REV-02 | POST | `/api/v1/bookings/{bookingId}/reviews` | G | Publish one immutable rating and optional text after checkout. |

## Front desk

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-DSK-01 | GET | `/api/v1/hotels/{hotelId}/front-desk` | P | Select ARRIVALS, DEPARTURES, CURRENT, OVERDUE, BALANCES or NO_SHOWS. Filter all counts by reference or primary Guest name with search. Zero-based page of ten. NO_SHOWS lists newest arrival dates first and includes settled stays. |
| API-DSK-02 | GET | `/api/v1/bookings/{bookingId}/room-options` | P | Send hotelId and optional ordered selected room UUIDs. Each row offers choices consistent with preceding selections and suggests a feasible completion. |
| API-DSK-03 | POST | `/api/v1/bookings/{bookingId}/desk-payments` | P | Send hotelId, version and the full retained cancellation or no-show payment. Record one receipt. |
| API-DSK-04 | POST | `/api/v1/bookings/{bookingId}/check-in` | P | Send hotelId, booking version, every commitmentId and roomId pair and payment only if due. Commit receipt, actual assignments, Partner audit and check-in together. Optionally send occupants per assignment, up to the booked headcount, with nonblank names of at most 100 characters. |
| API-DSK-05 | GET | `/api/v1/bookings/{bookingId}/check-out-preview` | P | Send hotelId. Return previewId, expiresAt, actual check-in, zone, scheduled departure, payment method, unused nights with discounted net, GST and total, and refundable INR. |
| API-DSK-06 | POST | `/api/v1/bookings/{bookingId}/check-out` | P | Send hotelId, previewId and refundUnused. Include manualRefund only for a full desk refund using the desk payment fields. Return state, occurredAt, releasedNights per room, refund and retained amounts. A stale five-minute preview or changed settlement returns 409. |
| API-DSK-07 | GET | `/api/v1/hotels/{hotelId}/occupancy` | P | Active owner only. Return physical room status in hotel time, current fixed assignments with newline-separated names, and separate booking contact. Vacant means physically unoccupied and does not promise availability. |

## Commission and platform reports

API-COM-01/02 require an active Admin. GET returns the percentage as a decimal string, an independent commission version and history newest first with previousRate, newRate, actorId, actorName and occurredAt in UTC. PUT accepts the current version and a rate such as `{"version":0,"rate":"12.75"}`. Allow 0 to 100 inclusive with at most two decimal places. Return 400 for invalid input, 404 for a missing hotel and 409 for a stale version. Reload before retrying. An unchanged rate at the current version returns the same result without an audit entry or notification. Each change queues email and inbox delivery only to the hotel owner. Bookings already created retain their rate through moves and settlement.

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-COM-01 | GET | `/api/v1/hotels/{hotelId}/commission` | A | Read the effective rate and prior changes. |
| API-COM-02 | PUT | `/api/v1/hotels/{hotelId}/commission` | A | Replace the rate for future bookings and audit both values. |
| API-RPT-01 | GET | `/api/v1/reports/summary` | A | Return dashboard aggregates for the common date, city and hotel filters. |
| API-RPT-02 | GET | `/api/v1/reports/hotel-days` | A | Return daily occupancy, available and occupied counts, ADR and RevPAR by hotel. |
| API-RPT-03 | GET | `/api/v1/reports/arrivals` | A | Return cancellation and no-show counts, denominators and rates by scheduled arrival. |
| API-RPT-04 | GET | `/api/v1/reports/cities` | A | Return city revenue, discounts, retained charges, refunds, GST, receivables, commission and payouts. |

API-RPT-01 through 04 require an active Admin. Supply ISO local dates `start` inclusive and `end` exclusive, optionally `cityId` and `hotelId`. Invalid ranges or mismatched filters return 400 and unknown IDs return 404. Summary includes hotel choices. Use `includeDetails=true` to obtain the three breakdowns and weighted totals at a single repeatable-read snapshot. A zero denominator returns null. INR and percentages use decimal strings.

Capacity includes occupied rooms. Arrival counts use final dates and confirmation history. Revenue includes consumed nights and retained net charges on cancellation, missed arrival cutoff or early departure. Commission uses differences of rounded cumulative booking amounts. Outstanding desk debt is the current balance for charges in the selected interval. Refunds are grouped by obligation date and show both committed and completed amounts including GST. Do not subtract these again from revenue.

## Inbox and restricted operations

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-NTF-01 | GET | `/api/v1/notifications` | Member | Page the signed-in user's inbox with unread count. Poll every 30 seconds. |
| API-NTF-02 | POST | `/api/v1/notifications/{notificationId}/mark-read` | Member | Mark one owned item read without deleting it. |
| API-NTF-03 | POST | `/api/v1/notifications/mark-all-read` | Member | Mark the caller's items read and return the remaining count. |
| API-JOB-01 | POST | `/api/v1/scheduled-jobs/{jobName}/runs` | A | Request a normal sweep of one allowed job in private development or demo only. Audit the request. |

## Hosted documentation

| ID | Method | Path | Allowed | Purpose |
|---|---|---|---|---|
| API-DOC-01 | GET | `/swagger-ui.html` | Public | Open human-readable documentation for the enabled contract. |
| API-DOC-02 | GET | `/v3/api-docs` | Public | Read the OpenAPI description of enabled operations. |

## Internal processing

Only the backend confirms verified online payments. No client may set a booking state directly. Expiry, no-shows, reconciliation, refund execution and message delivery are internal work. For API-JOB-01 restrict jobName to the seven [BR-JOB-01 jobs](../02-requirements/02-business-rules.md#notifications-and-automation). Accept no target ID, synthetic time or forced outcome. Omit that operation from public routing and the production contract.

API-JOB-01 accepts `PAYMENT_HOLDS`, `DATE_CHANGE_HOLDS`, `NO_SHOWS`, `NOTIFICATIONS`, `AUTH_CLEANUP`, `INVENTORY` or `RECONCILIATION`. Use the session cookie and CSRF header. Send no query string or body. The private Admin session advertises `manualJobs=true`. The server checks access again on every request. Invalid job names and parameters return 400, missing sessions with valid CSRF return 401, denied roles or invalid CSRF return 403. The operation is absent in production.

A completed request returns 200 with `runId`, `jobName`, UTC `startedAt` and `finishedAt`, `durationMs`, `outcome`, `processed`, `skipped` and `failed`. Check the outcome for SUCCEEDED, PARTIAL or FAILED. Counts describe work handled by the sweep. A processed provider check can leave an uncertain transaction pending. Use the run ID to match the result to `scheduled_job_run`. Never automatically replay a request after a lost response.

Serve Swagger UI assets and configuration through the same proxy under [ARC-006](../03-architecture/06-deployment-and-operations.md). At implementation, compare registered application routes against the enabled catalog and generated OpenAPI document. Cover inputs, responses, role restrictions and errors for each enabled operation.

Under DEC-269, desk payment contains an exact two-decimal INR amount string, method CASH, UPI or CARD and an optional reference up to 80 characters. Never enter card details. Return state, occurredAt and receiptId when collected. A stale version, conflicting room selection, repeated receipt or invalid arrival window returns 409. Refresh the queues before retrying an uncertain result.

For US08-03, awaitingSweep indicates an arrival whose cutoff passed before settlement. Exclude that full balance from BALANCES. For NO_SHOW, retainedCharge and due distinguish the charge from the uncollected debt. The noShowRefund and noShowRefunded amounts include only NO_SHOW obligations and their completed portions. refundFailed indicates a failed portion. API-DSK-03 accepts only the outstanding full desk debt. API-BKG-03 continues to show totals across the entire stay, with individual refund reasons available through API-PAY-03.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 14 planned methods, resource paths, responsibilities and access scopes. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-29 | Harish R | Document Partner registration and review contracts for US03-01. |
| 1.2 | 2026-12-30 | Harish R | Describe catalog filters, version checks and city reactivation. |
| 1.3 | 2026-12-30 | Harish R | Specify hotel uploads, corrections, versioned decisions and image access. |
| 1.4 | 2026-12-30 | Harish R | Specify gallery edits and hotel status changes. |
| 1.5 | 2026-12-30 | Harish R | Document US04-01 writes and conflicts. |
| 1.6 | 2026-12-30 | Harish R | Specify calendar, maintenance conflicts and release behavior for US04-02. |
| 1.7 | 2026-12-30 | Harish R | Document preview, confirmation, revisions and removal for US04-03. |
| 1.8 | 2026-12-30 | Harish R | Specify live public search parameters, recommendations and results for US05-01. |
| 1.9 | 2026-12-30 | Harish R | Document public details, review pages, constrained choices and provisional quotes. |
| 1.10 | 2026-12-30 | Harish R | Describe cancellation allocation and independent refund history. |
| 1.11 | 2026-12-30 | Harish R | Document the move preview, acceptance, abandonment and top-up identifier. |
| 1.12 | 2026-12-30 | Harish R | Specify hotel-scoped queues, room choices, arrival receipts and retained debts. |
| 1.13 | 2026-12-30 | Harish R | Define checkout consent and manual refund acknowledgement. Guest trips include checkedOutAt, checkoutRefund and zone. |
| 1.14 | 2026-12-30 | Harish R | Add the historical no-show queue and settlement fields. |
| 1.15 | 2026-12-30 | Harish R | Document review eligibility, publication and public fields. |
| 1.16 | 2026-12-30 | Harish R | Define Admin commission history, validation and concurrency. |
| 1.17 | 2026-12-31 | Harish R | Define report filters, recognition dates and consistent dashboard responses. |
| 1.18 | 2026-12-31 | Harish R | Document private job names, input restrictions, run outcomes and session capability. |
| 1.19 | 2026-12-31 | Harish R | Document explicit administrator search, maintenance blocks and current room occupants. |
