# Actors and Responsibilities

| Field | Value |
|---|---|
| **Doc ID** | `PRD-003` |
| **Title** | Actors and Responsibilities |
| **Status** | `Approved` |
| **Version** | `1.0` |
| **Owner** | StayInn Project Owner |
| **Last Updated** | `2026-12-29` |
| **Source Reference** | [requirements/hotel-booking-platform.md](../requirements/hotel-booking-platform.md) |
| **Related Docs** | [01-product-vision-and-scope.md](./01-product-vision-and-scope.md) |

---

## 1. System Actors

StayInn defines **four explicit actors**, recorded verbatim in booking and hotel state-change audit trails (`actor_type`: `GUEST`, `PARTNER`, `ADMIN`, `SYSTEM`).

| Actor | Role Code | Description | Account Creation |
|---|---|---|---|
| **Guest** | `GUEST` | End customer who discovers hotels, books stays, applies coupons, pays, manages bookings, and submits post-stay reviews | Self-registration |
| **Hotel Partner** | `PARTNER` | Property owner/manager who may own multiple hotels (DEC-021). Each hotel has one owner. Manages catalog, pricing, inventory blocks, and front-desk operations | Self-registration, Admin account approval, then submits each hotel for Admin approval |
| **Platform Admin** | `ADMIN` | StayInn operator who governs hotel onboarding/compliance, coupons, commissions, and platform-wide reporting | One seeded Admin and additional accounts created by Admins only |
| **System / Scheduler** | `SYSTEM` | Automated background jobs that expire unpaid holds, mark no-shows, and dispatch notifications | Internal service actor (not a login user) |

> **Unauthenticated Visitor:** Can browse public city/hotel listings, search availability, and view live room pricing/breakdowns, but must sign in as `GUEST` to create a booking or view trips. Ratings and reviews are public (DEC-024).

Every account has one role and a globally unique email (DEC-025).

---

## 2. Detailed Responsibilities

### 2.1 Guest (`GUEST`)
- Register and authenticate securely.
- Search approved, active hotels by city, dates, rooms, and guest counts; filter and sort results.
- View hotel details, amenities, ratings, and per-night price/tax breakdowns.
- Book as the primary guest (Pay Online via Razorpay mock/test mode or Pay at Hotel where eligible).
- Preview and apply one valid code before booking. Fully discounted stays confirm immediately.
- Review exact refunds and charges before cancelling an entire eligible booking.
- Move a confirmed stay once before scheduled check-in, keeping the same duration, rooms and occupants, subject to availability and repricing.
- View "My Trips" (Pending Payment, Upcoming, Active Stay, Past, Cancelled & Others).
- After normal or early checkout, submit one immutable rating and optional written review per booking at any time.

### 2.2 Hotel Partner (`PARTNER`)
- Register, obtain Admin account approval and submit each owned hotel profile separately for approval (starts as `PENDING_APPROVAL`).
- Edit and resubmit hotel details if `REJECTED` (reviewing Admin's rejection reason).
- Manage room types (base price, maximum total occupancy, adult and child limits, amenities, derived room count) and physical rooms (room numbers).
- Configure date-wise price overrides per room type.
- Block/unblock physical rooms for maintenance (subject to conflict rules).
- View the 30-day availability calendar (sold vs free per room type per night).
- Search the selected hotel by booking reference or Guest name. Monitor arrivals, departures, current stays, overdue departures and unpaid balances.
- Collect full desk payment and confirm all room assignments together. Complete checkout manually and select a full unused-night refund or none for early departures.
- Reporting is limited to the calendar and front desk. Apply the [approved hotel edit restrictions](04-business-requirements.md) to every owned hotel.

### 2.3 Platform Admin (`ADMIN`)
- Create equal-access Admin accounts and manage eligible Guest and Partner deactivation and reactivation.
- Approve partner accounts and manage city and amenity lists.
- Review `PENDING_APPROVAL` hotels and **Approve** or **Reject** (rejection **requires a reason**).
- **Suspend / Deactivate** an already `APPROVED` hotel (hides it from new searches without affecting existing bookings) and optionally reactivate it.
- Create, activate and deactivate coupons. Restrict financial edits after the first reservation or redemption.
- Manage audited hotel commission rates from 0% to 100% (default 15%). Existing bookings retain their original rates.
- View platform-wide reports: occupancy %, ADR, RevPAR, cancellation & no-show rates, revenue and commission per city, receivables and calculated payouts.
- Request audited job runs in development and demo environments only. All deadlines and eligibility rules still apply.
- **Explicit boundary:** Admin does **not** manage or force-cancel individual hotel bookings or perform front-desk operations (strictly separated to the Hotel Partner).

### 2.4 System / Scheduler (`SYSTEM`)
- Expire `PENDING_PAYMENT` bookings whose 10-minute hold has elapsed → transition to `EXPIRED` and release inventory.
- Mark `CONFIRMED` bookings at 23:59 (hotel local time) on check-in date as `NO_SHOW`, charge the first night, release later nights, refund paid excess or record unpaid debt and notify the Guest.
- Deliver email and in-app notifications using the [recipient matrix](../02-requirements/02-business-rules.md#notifications-and-automation). Retry failed channels independently.
- Expire date change holds, clean expired tokens, prepare inventory and reconcile payment and refund outcomes.
- Record `SYSTEM` as actor in state-change audit logs.

---

## 3. Hotel Approval & Lifecycle (v1.0)

```mermaid
stateDiagram-v2
    [*] --> PENDING_APPROVAL : Approved partner submits hotel
    PENDING_APPROVAL --> APPROVED : Admin approves
    PENDING_APPROVAL --> REJECTED : Admin rejects (reason required)
    REJECTED --> PENDING_APPROVAL : Partner edits & resubmits
    APPROVED --> SUSPENDED : Admin suspends / deactivates
    SUSPENDED --> APPROVED : Admin reactivates
```

- **Search visibility rule:** Only hotels in `APPROVED` status appear in guest search results and accept new bookings.
- Block discovery and new bookings. Preserve existing holds to their deadline, cancellation, one eligible date change, front desk, reviews, inventory operations and historical reports under normal permissions. Only Admin reactivates. See [PRD-004](04-business-requirements.md).

---

## 4. High-Level RACI Matrix

*(R = Responsible, A = Accountable, C = Consulted, I = Informed)*

| Process | Guest | Partner | Admin | System |
|---|---|---|---|---|
| Search hotels & view prices | R | I | I | — |
| Partner approval and city and amenity management | - | I | R/A | - |
| Hotel submission & resubmit | — | R | A | I |
| Hotel approval / reject / suspend | — | I | R/A | I |
| Room types, rooms, price overrides, maintenance | — | R/A | I | — |
| Booking creation & inventory hold | R | I | I | A (lock enforcement) |
| Payment confirmation (Razorpay mock) | R | I | I | A (state transition) |
| Hold expiry & inventory release | I | I | — | R/A |
| Check-in, room assignment & check-out | I | R/A | I | — |
| No-show marking & partial release | I | I | I | R/A |
| Cancellation & date change | R | I | I | A (rules & refund calc) |
| Coupon & commission configuration | — | I | R/A | — |
| Post-checkout review | R | I | I | A (rating update) |
| Platform reports | — | — | R/A | — |

---

## Revision History

| Version | Date | Author | Summary of Change |
|---|---|---|---|
| `0.1` | `2026-12-29` | Harish R | Initial draft |
| 0.2 | 2026-12-29 | Harish R | Align scope and responsibilities with DEC-021 |
| 0.3 | 2026-12-29 | Harish R | Round 2 access, onboarding and hotel operations (DEC-024 to DEC-032) |
| 0.4 | 2026-12-29 | Harish R | Round 3 account and access rules |
| 0.5 | 2026-12-29 | Harish R | Round 6 primary Guest, trip groups and capacity settings. |
| 0.6 | 2026-12-29 | Harish R | Round 7 coupon management and confirmation responsibilities. |
| 0.7 | 2026-12-29 | Harish R | Round 8 Guest cancellation and change permissions. |
| 0.8 | 2026-12-29 | Harish R | Round 9 front desk and scheduler duties. |
| 0.9 | 2026-12-29 | Harish R | Round 10 review, commission and dashboard responsibilities. |
| 0.10 | 2026-12-29 | Harish R | Round 11 notification and job responsibilities. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
