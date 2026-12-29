# Product Vision and Scope

| Field | Value |
|---|---|
| **Doc ID** | `PRD-001` |
| **Title** | Product Vision and Scope |
| **Status** | `Approved` |
| **Version** | `1.0` |
| **Owner** | StayInn Project Owner |
| **Last Updated** | `2026-12-29` |
| **Source Reference** | [requirements/hotel-booking-platform.md](../requirements/hotel-booking-platform.md) |
| **Related Docs** | [02-future-scope.md](./02-future-scope.md), [03-actors-and-responsibilities.md](./03-actors-and-responsibilities.md) |

---

## 1. Product Vision

**StayInn** is an OYO-style multi-hotel booking marketplace where partner hotels list room inventory and guests search, price, and book stays online. Every booking passes through strict server-side availability, pricing, coupon, tax, and state-transition rules so the platform **never oversells a room** and **never over-redeems a coupon**, even under concurrent load.

The platform earns a configurable per-hotel commission on discounted room revenue before tax and provides operational visibility through partner front-desk workflows and platform-wide analytics reports.

## 2. Product Objectives

1. **Zero overselling & zero coupon abuse:** Enforce inventory and coupon invariants at the database/locking level.
2. **Accurate, auditable commerce:** Exact decimal money (`BigDecimal`), locked booking prices, transparent per-night price/tax breakdowns, and full state-transition audit trails.
3. **Complete three-role web experience:** One responsive English web application (DEC-022) with RBAC-protected workflows for **Guest**, **Hotel Partner**, and **Platform Admin**, plus automated **System** schedulers.
4. **India-first, timezone-safe design:** Single currency `INR`, India-focused seed data, UTC timestamp persistence, and per-hotel IANA `timezone` (default `Asia/Kolkata`) for check-in, check-out, and no-show cut-offs.
5. **Deliverable within 3 days:** Clean, well-tested, hosted MVP shipped by **31 Dec 2026 evening**.

## 3. In-Scope (v1.0 MVP)

| Area | Included Capabilities |
|---|---|
| **Identity & Access** | One role per unique email, public discovery, Guest and Partner self-registration, Admin approval of Partner accounts, email OTP or verified email and password, RBAC for `GUEST`, `PARTNER`, `ADMIN`, protected UI routes and API endpoints |
| **Hotel Hierarchy & Onboarding** | `City → Hotel → Room Type → Room`; one partner may own multiple hotels, each with one owner (DEC-021); approved partner submits hotel (`PENDING_APPROVAL`); admin approves, rejects (with reason), or suspends; partner edits & resubmits rejected hotel |
| **Guest Search & Discovery** | Search by city, check-in/check-out dates, rooms, guests; filter by price, rating, amenities; sort by price or rating; hotel details with live per-night price breakdown |
| **Booking & Hold** | Multi-room-type bookings (1 hotel, up to 4 rooms, 1–30 nights, checkout by hotel-local today + 180 days, per-room total and category limits); 10-minute `PENDING_PAYMENT` inventory hold; `Pay at Hotel` (≤ 3 nights); coupon application; anti-overlap check |
| **Payments (Test Mode)** | **Razorpay Test Mode** (`rzp_test_...` API + Checkout.js modal) to transition bookings `PENDING_PAYMENT → CONFIRMED` or leave pending on failure. Fully discounted stays confirm immediately without a gateway call |
| **Post-Booking Lifecycle** | Exact refund preview, whole-booking cancellation and test refunds, one same-duration date change with repricing; "My Trips" (upcoming & past stays); post-checkout review & rating aggregation |
| **Partner Operations** | Manage hotels, room types, image uploads, physical rooms, date-specific prices and maintenance. View the 30-day calendar, arrivals, departures, active stays, overdue departures and pending payments. Collect desk balances, assign rooms together and process departures. |
| **Admin Operations** | Create additional Admins, manage cities and amenities, approve partners, approve/reject/suspend hotels; manage coupons; configure per-hotel commission % (default 15%) |
| **Reports & Analytics** | Admin dashboard with date, city and hotel filters, daily occupancy per hotel, ADR, RevPAR, cancellation and no-show rates, revenue and commission per city, tax, discounts, refunds, retained charges, receivables and calculated payouts |
| **Automation & Notifications** | Email and in-app notifications with persistent retries. Scheduled hold expiry, no-show processing, delivery, token cleanup, inventory preparation and payment reconciliation. |
| **Engineering Standards** | Versioned DB migrations, OpenAPI/Swagger docs hosted publicly, automated unit/integration/concurrency tests, env-var config, seed data, public hosted URL |

## 4. Explicit Exclusions (Out of Scope for v1.0)

| Excluded Area | Reason / Note |
|---|---|
| Partner fund transfers and manual payout processing | Admin reports show calculated payouts. Monthly CSV remains in future scope. |
| Room transfers after check-in and housekeeping workflows | Initial scope uses fixed assignments and availability checks at checkout. |
| SMS gateway and phone OTP | Not required for v1.0; email OTP is in scope |
| Real payment settlement / live Razorpay production keys | Razorpay is integrated in mock/test mode only |
| Real GST invoicing / e-invoicing / tax filing | GST % is calculated for display/pricing rules only |
| Third-party channel managers / OTA sync (Booking.com, Agoda, etc.) | Outside marketplace MVP scope |
| Loyalty points, wallets, referral credits | Adds accounting complexity beyond 3-day window |
| Corporate B2B accounts & negotiated rates | Focus is B2C guests and individual hotel partners |
| Shared ownership and hotel staff sub-roles | Each hotel has one owner (DEC-021) |
| Multi-currency / multi-country tax regimes | Scoped strictly to `INR` and Indian GST rules (`DEC-002`) |
| Multi-language / i18n | English only for v1.0 |
| Native mobile apps (iOS / Android) | Responsive web application only |

See [business requirements](04-business-requirements.md) for submission fields, editing restrictions, suspension and retention.

## 5. Key Delivery Constraints

- **Timeline:** 29 Dec 2026 → 31 Dec 2026 evening (strict delivery deadline, DEC-023).
- **Guiding Principle:** *A smaller scope that works end-to-end scores higher than a large scope that is half working.* Bonus items are strictly deferred to [02-future-scope.md](./02-future-scope.md) until all MVP deliverables are complete.
- **Implementation Workflow:** Solo build assisted by Codex using context-continuity docs in [../06-implementation/](../06-implementation/README.md).

---

## Revision History

| Version | Date | Author | Summary of Change |
|---|---|---|---|
| `0.1` | `2026-12-29` | Harish R | Initial draft |
| 0.2 | 2026-12-29 | Harish R | Align scope and responsibilities with DEC-021 |
| 0.3 | 2026-12-29 | Harish R | Round 2 access, onboarding and hotel operations (DEC-024 to DEC-032) |
| 0.4 | 2026-12-29 | Harish R | Round 3 account and access rules |
| 0.5 | 2026-12-29 | Harish R | Include uploads and continuous room availability. |
| 0.6 | 2026-12-29 | Harish R | Round 6 booking window and room limits. |
| 0.7 | 2026-12-29 | Harish R | Round 7 discounted commission base and zero-value payments. |
| 0.8 | 2026-12-29 | Harish R | Round 8 same-duration changes and test refunds. |
| 0.9 | 2026-12-29 | Harish R | Round 9 desk workflow and exclusions. |
| 0.10 | 2026-12-29 | Harish R | Round 10 reporting and calculated payouts. |
| 0.11 | 2026-12-29 | Harish R | Round 11 notification channels and automated operations. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
