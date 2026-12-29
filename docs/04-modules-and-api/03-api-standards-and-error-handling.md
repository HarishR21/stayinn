# API standards and error handling

| Field | Value |
|---|---|
| Doc ID | API-002 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Catalog](02-api-specification.md), [integration](../03-architecture/10-integration-architecture.md), [security](../03-architecture/08-security-architecture.md), [quality requirements](../02-requirements/04-non-functional-requirements.md) |

## HTTP conventions

DEC-194 through DEC-202 define the contract. Use resource names under `/api/v1`. Enforce role, account state and ownership independently of the URL. Publish the hosted documentation at `/swagger-ui.html` and the OpenAPI description at `/v3/api-docs`. Treat detailed parameter names, page numbering and example schemas below as draft integration conventions for the scaffold.

| Method | Contract |
|---|---|
| GET | Read a resource, collection or preview without business mutations. |
| POST | Create, run a complex quote or invoke an explicit action such as approve, cancel or check-in. Validate the current state at execution. |
| PUT | Replace the complete addressed resource, including a rate or bounded set of overrides. |
| PATCH | Update only supplied, permitted fields. Reject unknown, immutable and unauthorized fields. |
| DELETE | Remove the addressed session or override. Preserve required history. |

Use JSON with camelCase properties. Represent an individual success as its typed DTO at the root. Use 200 for a returned result, 201 with Location for an addressable creation, 202 for accepted asynchronous work and 204 for no body. Use multipart form data for a submission with image files and a structured metadata part. Apply NFR-UPL-01 across both new and retained files. Return permitted image content with its correct media type.

### Values and collections

- Public resource IDs are UUID strings. Keep database keys internal. Show the separate unique booking reference, for example `STY-7K4M9Q2X`, in confirmations, trips and desk lookup. Neither identifier grants access.
- Encode INR amounts as decimal strings, for example `"7425.00"`. Express final monetary amounts with two fractional digits and preserve precision for intermediate amounts. Use BigDecimal with BR-PRC-04 rounding. No floating-point conversion in storage, calculation or client presentation.
- Use ISO calendar dates such as `2027-01-08` for stay nights and UTC instants such as `2027-01-07T13:05:00Z` for events. Include the hotel's IANA time zone for local display. Use inclusive start and exclusive end for nights, maintenance and proposed rate override intervals. One night ends the following date.
- For paged queries use `page`, `size` and an allowed `sort` field and direction. Proposed convention uses zero-based pages and `sort=totalPrice,asc`. Return `items`, `page`, `size`, `sort` and `totalElements` after filtering. Search uses ten hotels per page. Apply BR-SRC-04 tie breaks. Reject invalid ranges and unsupported sorts. Keep the 30-day calendar complete.
- For reporting use the same date range, city and hotel across requests. Return underlying counts and a null metric for a zero denominator. Render that metric as N/A.

## Request and response design

| Flow | Request | Result and safeguards |
|---|---|---|
| Search | cityId, checkIn, checkOut, repeated room counts, optional minPrice, maxPrice, minRating and amenityIds, sort and page | Use one ordered room entry per requested room. A proposed query encoding is `room=2,0&room=0,1` for two adults and a child in separate rooms. Enforce BR-SRC-01 to 04. Return recommended types, counts, totalPrice and GST with FR-SRC-04 details. |
| Quote | Dates and ordered rooms with roomTypeId, adults and children. Coupon preview also includes hotelId and one code. | Return a quote identifier and the price breakdown with base, override, adjustments, subtotal, discount, net, GST rate, tax and total per room-night. No hold or redemption. |
| Create | Hotel, dates, typed rooms, primary name and mobile, optional occupants and requests, payment method, accepted quote and optional coupon. Derive Guest and email from session. | Require Idempotency-Key. Recompute under locks. Return bookingId, bookingReference, state, amount due and any expiry. Retrieve full details through API-BKG-03. |
| Pay | Identify the original hold or pending date change. Submit the returned attempt ID and provider evidence for verification. | Validate order, amount, ownership, provider outcome and deadline on the backend. Return the verified outcome and current booking or move status. Reconcile late or repeated results under BR-PAY-01. |
| Cancel | Request a preview, then submit the matching preview identifier with consent. | Return exact retained, refundable and due amounts. Check deadlines, state and payment balance again. A stale amount requires fresh consent. |
| Move | Preview a new check-in only. Submit the accepted preview to change dates. | Derive checkout, reprice and show old and new total, coupon effect and settlement. Keep the existing confirmation during a ten-minute replacement hold for a paid increase. Preserve the original on failure. |
| Desk | Submit confirmed booked-room to physical-room pairs at check-in. At checkout submit the preview and full or zero unused-night refund choice. | Validate full collection and assignment together at check-in. Recheck local cutoffs at checkout. Return resulting state, actual time, release and settlement details as applicable. |

Example of a pending creation result with an illustrative clock and identifiers

```json
{
  "bookingId": "ab91565c-1b01-4f13-bb0b-51217e94eb29",
  "bookingReference": "STY-7K4M9Q2X",
  "state": "PENDING_PAYMENT",
  "currency": "INR",
  "totalPrice": "5600.00",
  "amountDue": "5600.00",
  "createdAt": "2027-01-07T13:05:00Z",
  "expiresAt": "2027-01-07T13:15:00Z"
}
```

## Authentication and retries

Use the session cookie and separate CSRF token under ARC-008. Reacquire the token after login and logout. Keep credentials, reset tokens, OTPs and provider evidence out of query strings and logs. Disable caching of private responses. Check supplied nested IDs against stored ownership.

For API-BKG-01 serialize each Guest's creation attempts. Return the same booking for an identical successful replay under the same key, even if availability has changed. Reject different content under that key. Use a new key after changing the accepted request. Never extend a deadline on retry. Deduplicate payments, refunds, desk collection, notifications and scheduled transitions by their stored operation identities. On an uncertain result read the current state before repeating a financial action.

## Problem Details

Use `application/problem+json` consistently, including security and validation failures. Use a stable code for client branching, safe detail for the user, UTC timestamp and correlationId for support. Include fieldErrors for input failures. The HTTP status and body status must agree. Keep exception text, credentials, private data and raw rejected values out of the response.

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Check the highlighted fields.",
  "code": "VALIDATION_FAILED",
  "fieldErrors": [
    { "field": "rooms[0].adults", "code": "MIN_VALUE", "message": "Enter zero or more adults." }
  ],
  "timestamp": "2027-01-07T13:05:00Z",
  "correlationId": "95cdd525-ec13-4925-b872-162c80125c85"
}
```

| Status | Example codes | UI behavior |
|---|---|---|
| 400 | VALIDATION_FAILED | Identify affected fields and focus the first error. |
| 401 | AUTHENTICATION_REQUIRED, AUTHENTICATION_FAILED | Prompt sign-in with a generic failure. Preserve public selections. |
| 403 | ACCESS_DENIED, CSRF_INVALID | Prevent the action and reload authorized session context. |
| 404 | RESOURCE_NOT_FOUND | Show a safe unavailable message. |
| 409 | SOLD_OUT, GUEST_OVERLAP, MAINTENANCE_CONFLICT | Explain the conflict. For SOLD_OUT offer another type or dates. Show affected references only to an authorized owner. |
| 409 | PRICE_CHANGED, PREVIEW_STALE | Refresh the breakdown or preview and request explicit acceptance again. |
| 409 | HOLD_EXPIRED, INVALID_TRANSITION, IDEMPOTENCY_CONFLICT | Refresh authoritative state and prevent blind replay. |
| 409 | COUPON_UNAVAILABLE | Explain eligibility or exhausted limits and keep the room selection. |
| 413, 415 | UPLOAD_TOO_LARGE, UNSUPPORTED_MEDIA_TYPE | State upload limits and accepted formats. |
| 429 | RATE_LIMITED | Respect retry timing without revealing account existence. |
| 500, 503 | INTERNAL_ERROR, SERVICE_UNAVAILABLE | Show a safe message and correlation ID. Reconcile uncertain outcomes first. |

## Contract verification

Give each operation a stable OpenAPI operationId and link it to its catalog ID. Describe path and query inputs, body schemas, session and CSRF requirements, allowed roles, successful outcomes and Problem Details. Expose only enabled routes. Generate and commit the typed Angular models and services with `npm run api:generate` once scaffolded. Jenkins checks regeneration drift, compilation and contract tests. Verify decimal strings, timestamps, pagination, errors, denial, stale quotes and replay behavior with the actual application.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 14 REST conventions, contract examples and Problem Details. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
