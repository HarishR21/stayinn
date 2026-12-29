# Decisions and Core Flows Log

Fast-read summary of **locked decisions** and **critical flows/invariants** for Codex sessions. Full context lives in the linked docs.

---

## 1. Locked Decisions Register

| ID | Date | Category | Decision | Rationale / Impact | Status |
|---|---|---|---|---|---|
| `DEC-001` | `2026-12-29` | Brand | Project name is **StayInn** | Matches repository name | `Locked` |
| `DEC-002` | `2026-12-29` | Scope / Locale | India-focused (`INR`), per-hotel IANA `timezone` column (default `Asia/Kolkata`), all timestamps stored in UTC | Matches GST/₹ brief while staying timezone-correct | `Locked` |
| `DEC-003` | `2026-12-29` | Scope | All 4 bonus features (Map view, Waitlist, Monthly CSV Payout, Search Caching) are **Future Scope — Priority 1** | Complete core MVP deliverables first within 3-day window | `Locked` |
| `DEC-004` | `2026-12-29` | Product / Data | **1 Partner owns exactly 1 Hotel** (`1:1`) in v1.0 | Simplifies authorization, onboarding, and `City → Hotel` hierarchy | `SUPERSEDED by DEC-021` |
| `DEC-005` | `2026-12-29` | Onboarding | Partner self-signup creates a `PARTNER` account; submitted hotel starts in `PENDING_APPROVAL` and is searchable only when `APPROVED` | Clean marketplace onboarding | `Locked` |
| `DEC-006` | `2026-12-29` | Onboarding | Rejecting a hotel **requires a reason**; partner can edit & resubmit; Admin can **suspend/deactivate** an `APPROVED` hotel (hides from new searches, preserves existing bookings) | Prevents dead-end rejections and supports compliance actions | `Locked` |
| `DEC-007` | `2026-12-29` | Actors | Explicit 4th actor `SYSTEM` for scheduled/automated transitions | Matches audit-trail requirement for every state change | `Locked` |
| `DEC-008` | `2026-12-29` | Payments | Integrate **Razorpay Test Mode** (`rzp_test_...` Orders API + Checkout.js) — minimal real test-mode flow | Simpler and cleaner than building a custom fake gateway | `Locked` |
| `DEC-009` | `2026-12-29` | Email | Use **Mailpit** locally/initially, swappable via Spring Mail SMTP config to **Gmail App Password** | Zero-cost dev capture with clean production switch | `Locked` |
| `DEC-010` | `2026-12-29` | Exclusions | Exclude real SMS, real GST invoicing/filing, channel managers, loyalty/wallets, corporate B2B, i18n, native mobile apps | Protects 3-day delivery deadline | `Locked` |
| `DEC-012` | `2026-12-29` | Tech | Backend framework is **Java Spring Boot** (exact versions, DB, frontend, hosting TBD) | User choice | `Locked` |
| `DEC-013` | `2026-12-29` | Booking | Guest capacity validated **aggregate per room-type line** (`qty × maxAdults`, `qty × maxChildren`) | Simple API/UX while enforcing room-type limits | `Locked` |
| `DEC-014` | `2026-12-29` | Booking | Booking window: **`checkOut <= today + 180 days`** (hotel local date); **same-day check-in allowed until `22:00`** hotel local time | Prevents stays extending past 180 days and late-night same-day ambiguity | `Locked` |
| `DEC-015` | `2026-12-29` | Booking | Anti-overlap check applies to active holding states (`PENDING_PAYMENT`, `CONFIRMED`, `CHECKED_IN`) using half-open `[checkIn, checkOut)` intervals (back-to-back allowed) | Allows checkout Jan 5 + checkin Jan 5 at same hotel | `Locked` |
| `DEC-016` | `2026-12-29` | Payments | Failed payment keeps booking in `PENDING_PAYMENT` for retry until 10-min hold expires; guest may manually cancel `PENDING_PAYMENT` to release rooms immediately (₹0 charge) | Clean retry UX without prematurely dropping inventory | `Locked` |
| `DEC-017` | `2026-12-29` | Payments | **Pay at Hotel** (≤ 3 nights): allows coupons and same-day bookings; <24h cancel or `NO_SHOW` records 1st-night charge as **`amount_due`**; partner has **"Mark Paid at Desk"** action | Handles unpaid online bookings consistently | `Locked` |
| `DEC-018` | `2026-12-29` | Schedulers | Hold-expiry runs every **30s**; No-show sweep runs every **5 min** (hotel local `23:59` cut-off); include Admin/ops trigger endpoints for reliable testing & demo | Avoids waiting until midnight during demo/tests | `Locked` |
| `DEC-019` | `2026-12-29` | Operations | Check-in allowed anytime on check-in date (never before); early check-out releases nights strictly after hotel-local checkout date, with partner toggle to refund unused room + tax | Matches front-desk reality and brief | `Locked` |
| `DEC-020` | `2026-12-29` | RBAC | **Strict Admin separation:** Admin cannot manage or force-cancel hotel bookings; only approves/rejects/suspends hotels, manages coupons & commission, and views platform reports | Clean separation of duties | `Locked` |
| `DEC-021` | 2026-12-29 | Ownership | A partner may own multiple hotels. Each hotel has exactly one owner and independent approval. | Supports 10 or more hotels with two seeded partners. Supersedes DEC-004. | `Locked` |
| `DEC-022` | 2026-12-29 | Web | One responsive English web application with Guest, Partner and Admin portals. | Shared application with role-specific navigation and server authorization. | `Locked` |
| `DEC-023` | 2026-12-29 | Delivery | Assessment-ready release by 31 December 2026 evening, strict deadline. Complete all mandatory requirements and comprehensive planning documentation. | Keep the four bonuses in future scope under DEC-003. | `Locked` |
| `DEC-024` | 2026-12-29 | Access | Public visitors can search, see hotels, availability, prices, ratings and reviews. Booking requires Guest login. | Visitor is an access state. | `Locked` |
| `DEC-025` | 2026-12-29 | Identity | One role per account and one account per unique email across all roles. | Separate role permissions. | `Locked` |
| `DEC-026` | 2026-12-29 | Onboarding | Partners self-register. Admin approval of the partner precedes submission of each hotel for independent review. | Extends DEC-005. | `Locked` |
| `DEC-027` | 2026-12-29 | Submission | Require the hotel profile and inventory specified in PRD-004. Start at PENDING_APPROVAL without a DRAFT state. | Keep the DEC-006 rejection and resubmission flow. | `Locked` |
| `DEC-028` | 2026-12-29 | Changes | For approved hotels, partners can immediately update only prices, inventory, room management, descriptions and amenities. | Server enforces ownership, field restrictions and business rules. | `Locked` |
| `DEC-029` | 2026-12-29 | Suspension | Block discovery and new bookings. Preserve existing holds to their deadline, cancellation, one eligible date change, front desk, reviews, inventory operations and historical reports under normal permissions. | Only Admin reactivates. | `Locked` |
| `DEC-030` | 2026-12-29 | Admin | Admin manages cities and amenities and approves partner accounts in addition to DEC-020 duties. | Extends DEC-020 without granting booking powers. | `Locked` |
| `DEC-031` | 2026-12-29 | Reports | Partner reporting is limited to the 30-day calendar and front desk. | Platform reports remain Admin-only. | `Locked` |
| `DEC-032` | 2026-12-29 | Retention | Deactivate accounts and suspend hotels. Preserve referenced records, transactions, reviews and audit history. | Unsubmitted forms can be discarded. No persisted hotel draft exists. | `Locked` |
| `DEC-033` | 2026-12-29 | Sessions | Spring Security server sessions, secure HttpOnly cookies and CSRF protection. | One web application. | `Locked` |
| `DEC-034` | 2026-12-29 | Registration | Shared login, separate Guest and Partner forms. Require full name, email, mobile, password and confirmation, plus partner business name. | Route by server-assigned role. | `Locked` |
| `DEC-035` | 2026-12-29 | Email | Email OTP verifies email and signs in. Until verified, OTP is the only login method. Afterwards allow OTP or email and password. | Verification never grants partner approval. | `Locked` |
| `DEC-036` | 2026-12-29 | Partners | Pending partners see status only. Rejected partners see reasons and can correct and resubmit. Active partners manage owned hotels. | Account and hotel approvals are separate. | `Locked` |
| `DEC-037` | 2026-12-29 | Credentials | 12 to 128 characters, upper and lower case, number and special character. Adaptive hashing. Throttle after five failures in 15 minutes by account and IP with automatic recovery. | Generic failures. Never store plaintext. | `Locked` |
| `DEC-038` | 2026-12-29 | Timeouts | Idle and absolute limits in minutes: Guest 30/1440, Partner 30/720, Admin 15/480. Multiple sessions allowed. | Logout ends current session. Credential changes and deactivation revoke all. | `Locked` |
| `DEC-039` | 2026-12-29 | Recovery | One-use email reset link valid 15 minutes. Current password required for ordinary password changes. Edit name and mobile only. | Immutable email. | `Locked` |
| `DEC-040` | 2026-12-29 | Deactivation | Guest and Partner self-deactivation or Admin action only without active bookings. Suspend partner hotels first. Admin reactivates eligible accounts. | Preserve operational access for ongoing obligations. | `SUPERSEDED by DEC-048` |
| `DEC-041` | 2026-12-29 | Hotel fields | No Partner or Admin corrections to restricted fields after approval. | DEC-028 allowlist remains in force. | `Locked` |
| `DEC-042` | 2026-12-29 | Admins | Seed one Admin. Admins can create other Admins with equal authority. | No public Admin registration. | `Locked` |
| `DEC-043` | 2026-12-29 | Audit | Record security and operational changes per REQ-003, excluding credentials, codes and tokens. | Preserve mandatory booking transition history. | `Locked` |
| `DEC-044` | 2026-12-29 | OTP | Six random decimal digits, keyed hash, five-minute lifetime, five verification attempts, 60-second resend delay and five requests per account per 15 minutes. | Single use. Resend invalidates the old code. | `Locked` |
| `DEC-045` | 2026-12-29 | Registration | Verify the email by OTP in the registration flow before creating the account and activating its password. | Abandoned registration grants no credentials. | `Locked` |
| `DEC-046` | 2026-12-29 | Demo | Preverify seeded accounts and approve seeded Partners. | Reviewers can use passwords. | `Locked` |
| `DEC-047` | 2026-12-29 | Admin invitation | Admin supplies name and email. A single-use email activation link verifies the address and allows password setup. | No public Admin registration. | `Locked` |
| `DEC-048` | 2026-12-29 | Deactivation | Guest or Partner self-deactivation and Admin deactivation require no active bookings. Suspend only APPROVED hotels before deactivation. PENDING_APPROVAL, REJECTED and SUSPENDED hotels do not block it. Deny hotel approval or reactivation while the owner is deactivated. | Admin reactivates eligible accounts. Supersedes DEC-040. | `Locked` |
| `DEC-049` | 2026-12-29 | Delivery | On OTP delivery failure show a generic error, allow rate-limited retries and preserve account and booking data. | Only verified users can use passwords. | `Locked` |
| `DEC-050` | 2026-12-29 | Login | All verified roles including Admin choose email OTP or email and password. | No mandatory second step. | `Locked` |
| `DEC-051` | 2026-12-29 | Cities | Admin manages Indian cities with case-insensitive city and state uniqueness. | Avoid duplicate search destinations. | `Locked` |
| `DEC-052` | 2026-12-29 | Deactivation | Refuse city deactivation while any hotel in it is APPROVED. | Protect published listings. | `Locked` |
| `DEC-053` | 2026-12-29 | Amenities | One Admin catalog with HOTEL, ROOM_TYPE or BOTH applicability. | Enforce applicability on selection. | `Locked` |
| `DEC-054` | 2026-12-29 | Images | Validate file uploads for hotel and optional room type images. Use local MinIO or a free cloud object store. | Basic uploads move into v1. Provider choice remains open. | `Locked` |
| `DEC-055` | 2026-12-29 | Room types | Partner defines room type names unique within each hotel. | See BR-CAT-05 for fields. | `Locked` |
| `DEC-056` | 2026-12-29 | Rooms | Room numbers are alphanumeric identifiers unique across the hotel, including formats like A-101. | Keep leading zeros. | `Locked` |
| `DEC-057` | 2026-12-29 | Room count | Derive the room count from active physical rooms. | No independent count entry or bulk creation in scope. | `Locked` |
| `DEC-058` | 2026-12-29 | Availability | Track holds separately from sold rooms. Free equals active less blocked, held and sold. | Protect unexpired holds. | `Locked` |
| `DEC-059` | 2026-12-29 | Storage | Maintain one inventory record per room type and stay date. Lock changes in database transactions. | Derive free rather than entering it. | `Locked` |
| `DEC-060` | 2026-12-29 | Maintenance | Refuse conflicting blocks and show affected dates and bookings to the owner. | No automatic cancellation or relocation. | `Locked` |
| `DEC-061` | 2026-12-29 | Block dates | Use hotel-local maintenance dates with an exclusive end, mandatory reason and optional early removal. | Record creator and timestamp. | `Locked` |
| `DEC-062` | 2026-12-29 | Room changes | Protect assignments, existing commitments and history on room deactivation and type changes. | Check both types when moving a room. | `Locked` |
| `DEC-063` | 2026-12-29 | Type changes | Apply edits prospectively and preserve snapshots. Refuse incompatible capacity reductions. | Protect existing bookings. | `Locked` |
| `DEC-064` | 2026-12-29 | Overrides | Allow single-date and range overrides, confirm replacements and restore base price on removal. | Protect locked prices. | `Locked` |
| `DEC-065` | 2026-12-29 | Calendar | Show 30 hotel-local nights starting today for each room type. | Include counts, starting price and sold-out indicator. | `Locked` |
| `DEC-066` | 2026-12-29 | Continuity | Require a feasible uninterrupted physical room for every room in every concurrent commitment. Assign room numbers at check-in. | Nightly totals alone cannot guarantee continuity. | `Locked` |

See [authentication flows and permissions](../02-requirements/03-auth-and-rbac-matrix.md) for DEC-033 through DEC-050.


---

## 2. Core Flows Summary

See [business rules](../02-requirements/02-business-rules.md) for catalog and inventory decisions DEC-051 through DEC-066.

### 2.1 Hotel Lifecycle (Locked)

Apply this lifecycle independently to each hotel owned by the partner (DEC-021).
After admin approval of the account, `PARTNER` submits → `PENDING_APPROVAL` → `ADMIN` approves (`APPROVED`) or rejects with reason (`REJECTED` → partner edits & resubmits → `PENDING_APPROVAL`). `ADMIN` can suspend (`APPROVED → SUSPENDED`) and reactivate (`SUSPENDED → APPROVED`). Only `APPROVED` hotels are searchable and bookable.

### 2.2 Booking & Payment Hold Flow

Lock the affected inventory, check nightly counts and whole-stay feasibility together, then reserve all requested rooms or none. On confirmation convert held to sold once. Recheck feasibility when blocking rooms, changing inventory or assigning physical rooms at check-in. Booking details remain for Round 6.

### 2.3 Pricing, Coupon & GST Calculation Flow
`[Pending]`

### 2.4 Cancellation, Refund & Date Change Flow
`[Pending]`

### 2.5 Check-In, Check-Out & No-Show Flow
`[Pending]`

---

## 3. Non-Negotiable Engineering Invariants

1. **Zero overselling** enforced at DB/locking level (never check-then-insert).
2. **Zero coupon over-use** (total & per-user) enforced atomically at DB/locking level.
3. **Exact decimal money** (`BigDecimal`) everywhere — never `float` or `double`.
4. **UTC persistence**, hotel-local `timezone` for check-in, check-out, and no-show cut-offs.
5. **Server-side rule enforcement** for all business & RBAC rules.
6. **Immutable state-change audit trail** storing timestamp, from-state, to-state, actor type (`GUEST`/`PARTNER`/`ADMIN`/`SYSTEM`), actor ID, and reason/metadata.
