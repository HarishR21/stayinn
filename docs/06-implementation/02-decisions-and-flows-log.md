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
| `DEC-013` | `2026-12-29` | Booking | Guest capacity validated **aggregate per room-type line** (`qty × maxAdults`, `qty × maxChildren`) | Simple API/UX while enforcing room-type limits | `SUPERSEDED by DEC-069` |
| `DEC-014` | `2026-12-29` | Booking | Booking window: **`checkOut <= today + 180 days`** (hotel local date); **same-day check-in allowed until `22:00`** hotel local time | Prevents stays extending past 180 days and late-night same-day ambiguity | `Locked` |
| `DEC-015` | `2026-12-29` | Booking | Anti-overlap check applies to active holding states (`PENDING_PAYMENT`, `CONFIRMED`, `CHECKED_IN`) using half-open `[checkIn, checkOut)` intervals (back-to-back allowed) | Allows checkout Jan 5 + checkin Jan 5 at same hotel | `Locked` |
| `DEC-016` | `2026-12-29` | Payments | Failed payment keeps booking in `PENDING_PAYMENT` for retry until 10-min hold expires; guest may manually cancel `PENDING_PAYMENT` to release rooms immediately (₹0 charge) | Clean retry UX without prematurely dropping inventory | `Locked` |
| `DEC-017` | `2026-12-29` | Payments | **Pay at Hotel** (≤ 3 nights): allows coupons and same-day bookings; <24h cancel or `NO_SHOW` records 1st-night charge as **`amount_due`**; partner has **"Mark Paid at Desk"** action | Handles unpaid online bookings consistently | `SUPERSEDED by DEC-109` |
| `DEC-018` | `2026-12-29` | Schedulers | Hold-expiry runs every **30s**; No-show sweep runs every **5 min** (hotel local `23:59` cut-off); include Admin/ops trigger endpoints for reliable testing & demo | Avoids waiting until midnight during demo/tests | `SUPERSEDED by DEC-154 and DEC-155` |
| `DEC-019` | `2026-12-29` | Operations | Check-in allowed anytime on check-in date (never before); early check-out releases nights strictly after hotel-local checkout date, with partner toggle to refund unused room + tax | Matches front-desk reality and brief | `SUPERSEDED by DEC-123, DEC-130 and DEC-131` |
| `DEC-020` | `2026-12-29` | RBAC | **Strict Admin separation:** Admin cannot manage or force-cancel hotel bookings; only approves/rejects/suspends hotels, manages coupons & commission, and views platform reports | Clean separation of duties | `Locked` |
| `DEC-021` | 2026-12-29 | Ownership | A partner may own multiple hotels. Each hotel has exactly one owner and independent approval. | Supports 10 or more hotels with two seeded partners. Supersedes DEC-004. | `Locked` |
| `DEC-022` | 2026-12-29 | Web | One responsive English web application with Guest, Partner and Admin portals. | Shared application with role-specific navigation and server authorization. | `Locked` |
| `DEC-023` | 2026-12-29 | Delivery | Assessment-ready release by 31 December 2026 evening, strict deadline. Complete all mandatory requirements and comprehensive planning documentation. | Keep the four bonuses in future scope under DEC-003. | `Locked` |
| `DEC-024` | 2026-12-29 | Access | Public visitors can search, see hotels, availability, prices, ratings and reviews. Booking requires Guest login. | Visitor is an access state. | `Locked` |
| `DEC-025` | 2026-12-29 | Identity | One role per account and one account per unique email across all roles. | Separate role permissions. | `Locked` |
| `DEC-026` | 2026-12-29 | Onboarding | Partners self-register. Admin approval of the partner precedes submission of each hotel for independent review. | Extends DEC-005. | `Locked` |
| `DEC-027` | 2026-12-29 | Submission | Require the hotel profile and inventory specified in PRD-004. Start at PENDING_APPROVAL without a DRAFT state. | Keep the DEC-006 rejection and resubmission flow. | `Locked` |
| `DEC-028` | 2026-12-29 | Changes | For approved hotels, partners can immediately update only prices, inventory, room management, descriptions and amenities. | Server enforces ownership, field restrictions and business rules. | `Image restriction superseded by DEC-243` |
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
| `DEC-041` | 2026-12-29 | Hotel fields | No Partner or Admin corrections to restricted fields after approval. | DEC-028 allowlist remains in force. | `Image restriction superseded by DEC-243` |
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
| `DEC-067` | 2026-12-29 | City | Autocomplete active cities by case-insensitive partial name. Display city and state. | Choose a catalog entry. | `Locked` |
| `DEC-068` | 2026-12-29 | Defaults | Start with no city, today where eligible, tomorrow for checkout, one room, two adults and no children. | Keep dates editable. | `Locked` |
| `DEC-069` | 2026-12-29 | Occupancy | Capture and enforce adult and child counts per requested room on the server. | Supersedes DEC-013 under master 02 B.5. | `Locked` |
| `DEC-070` | 2026-12-29 | Adults | At least one adult per booking. Child-only rooms allowed within capacity. | Apply the adult minimum across the booking. | `Locked` |
| `DEC-071` | 2026-12-29 | Children | Use counts only, without ages or child surcharges. | Price by room. | `Locked` |
| `DEC-072` | 2026-12-29 | Combinations | Support mixed room types at one hotel. | Match the complete party. | `Locked` |
| `DEC-073` | 2026-12-29 | Availability | Only show approved hotels that can accommodate every room for the full stay. | Enforce DEC-066. | `Locked` |
| `DEC-074` | 2026-12-29 | Price display | Display total stay price including GST with tax, room and night counts. | Quote the entire request. | `Locked` |
| `DEC-075` | 2026-12-29 | Starting price | Choose the cheapest feasible combination satisfying the requested occupancy and amenities. | Guest still chooses room types manually. | `Locked` |
| `DEC-076` | 2026-12-29 | Cards | Show cover, name, city and location, rating and count, amenities, recommended rooms, total, GST, stay length, room count and details action. | Support comparison. | `Locked` |
| `DEC-077` | 2026-12-29 | Price filter | Filter on the displayed total including tax before coupons. | Match price ordering. | `Locked` |
| `DEC-078` | 2026-12-29 | Ratings | Five-point scale. Offer all, 3+, 3.5+, 4+ and 4.5+. | Unrated hotels show New and fail minimum filters. | `Locked` |
| `DEC-079` | 2026-12-29 | Amenities | Require all selected amenities at the applicable hotel or room type level. | Each room must qualify. | `Locked` |
| `DEC-080` | 2026-12-29 | Sorting | Price or rating in either direction, default lowest price. Then hotel name and ID. | Unrated last in both rating orders. | `Locked` |
| `DEC-081` | 2026-12-29 | Pagination | Return 10 hotels per page on the server. | Page after filtering and sorting. | `Locked` |
| `DEC-082` | 2026-12-29 | Search state | Preserve search criteria, filters, order and page in URL query parameters. | Support refresh, back and sharing. | `Locked` |
| `DEC-083` | 2026-12-29 | Details | Show hotel information, policies, editable criteria, room options, live prices, reviews and booking summary. | See FR-SRC-07. | `Locked` |
| `DEC-084` | 2026-12-29 | Selection | Guest manually selects a type per room. Recalculate remaining choices after edits. | No automatic selection. | `Locked` |
| `DEC-085` | 2026-12-29 | Breakdown | Expand each room and night to show all applied adjustments, discounts, GST and totals. | Explain the quoted price. | `Locked` |
| `DEC-086` | 2026-12-29 | Reconfirmation | Revalidate on creation. Require explicit acceptance of any changed price or return sold out if unavailable. | Lock the price only on successful creation. | `Locked` |
| `DEC-087` | 2026-12-29 | Guest login | Preserve the selection across login or registration and revalidate on return. | No hold before booking creation. | `Locked` |
| `DEC-088` | 2026-12-29 | Occupancy | Require maxOccupancy, maxAdults and maxChildren per room type. Default both category limits to the total for partner confirmation or customization. | Extends DEC-055 and DEC-069. Enforce all three per room. | `Locked` |
| `DEC-089` | 2026-12-29 | Dates | Retain DEC-014. Checkout by hotel-local today + 180 days and same-day booking cutoff at 22:00. | Round 6 Q1 and Q2. | `Locked` |
| `DEC-090` | 2026-12-29 | Guest details | Require primary name, account email, mobile and per-room adult and child counts. Occupant names and requests optional. | No government ID collection. | `Locked` |
| `DEC-091` | 2026-12-29 | Owner | The authenticated Guest must be the primary guest. | No booking on behalf of another person. | `Locked` |
| `DEC-092` | 2026-12-29 | Reference | Generate a unique random readable public reference separate from the internal ID. | Always authorize access independently. | `Locked` |
| `DEC-093` | 2026-12-29 | Retries | Scope creation keys to Guest. Replay the same booking for identical retries and reject different payloads under the same key. | Avoid duplicate holds and coupon use. | `Locked` |
| `DEC-094` | 2026-12-29 | Allocation | Keep a provisional full-stay room allocation internally. Allow safe reshuffling before check-in. | Partner assigns actual room numbers at check-in under DEC-066. | `Locked` |
| `DEC-095` | 2026-12-29 | Hold deadline | Accept payment only before the ten-minute deadline. Enforce expiry in payment and inventory operations and sweep every 30 seconds. | Release once despite races or retries. | `Locked` |
| `DEC-096` | 2026-12-29 | My Trips | Group owned bookings under Pending Payment, Upcoming, Active Stay, Past and Cancelled & Others. | Use booking state for membership. | `Locked` |
| `DEC-097` | 2026-12-29 | Concurrency | Use pessimistic database locking and atomic writes for booking, inventory, allocations, coupon usage and history. | Consistent lock order. External payment and email calls outside the transaction. | `Locked` |
| `DEC-098` | 2026-12-29 | Pricing occupancy | Sold divided by sellable for each type and night. | Exclude holds from sold and maintenance from sellable. | `Locked` |
| `DEC-099` | 2026-12-29 | Pricing snapshot | Measure sales before adding the current request. | All rooms of the same type on that night share the snapshot. | `Locked` |
| `DEC-100` | 2026-12-29 | Last minute | Check-in today, tomorrow or two hotel-local dates ahead qualifies. | Only nights below 50% sold receive 10% off. | `Locked` |
| `DEC-101` | 2026-12-29 | Rounding | Use BigDecimal with full intermediate precision and HALF_UP to paise for final room-night net and GST. | Do not round after individual adjustments. | `Locked` |
| `DEC-102` | 2026-12-29 | Allocation | Allocate one discount proportionally across adjusted room-night amounts. | Reconcile residual paise deterministically. | `Locked` |
| `DEC-103` | 2026-12-29 | GST | Choose the GST band on each discounted room-night net. | 12% below INR 7,500 and 18% at or above. | `Locked` |
| `DEC-104` | 2026-12-29 | Eligibility | One case-insensitive code. Validate at creation against adjusted pre-coupon subtotal, stay length and validity. | Cap discount at eligible subtotal. | `Locked` |
| `DEC-105` | 2026-12-29 | Coupon usage | Reserve while pending, consume on confirmation and release on expiry or pending cancellation. | Confirmed cancellations, no-shows and checkout retain usage. | `Locked` |
| `DEC-106` | 2026-12-29 | Administration | Admin manages activation. Restrict financial edits after the first reservation or redemption. | Preserve snapshots. | `Locked` |
| `DEC-107` | 2026-12-29 | Zero balance | Immediately confirm a fully discounted stay with a recorded zero-value payment outcome. | No external gateway call. | `Locked` |
| `DEC-108` | 2026-12-29 | Commission | Apply the per-hotel rate, default 15%, to discounted room revenue before GST. | Payout equals that revenue less commission. | `Locked` |
| `DEC-109` | 2026-12-29 | Cancellation | More than 24 hours before local noon gives a full refund. At 24 hours or less retain the first night. Pay at Hotel remains available for up to three nights including same-day stays and coupons. | Supersedes DEC-017. Record unpaid late cancellation or no-show charges as amount_due. Partner retains Mark Paid at Desk. | `Locked` |
| `DEC-110` | 2026-12-29 | First night | Use every room on the first night, including locked adjustments, allocated coupon and GST. | Do not reprice cancellations. | `Locked` |
| `DEC-111` | 2026-12-29 | Eligibility | A Guest may cancel a confirmed stay before actual check-in and before the hotel-local no-show cutoff. | Enforce the earlier event even between sweeps. | `Locked` |
| `DEC-112` | 2026-12-29 | Scope | Cancel the whole booking only. | No partial room cancellation. | `Locked` |
| `DEC-113` | 2026-12-29 | Refunds | Use Razorpay Test Mode refunds for eligible gateway payments with internal tracking. | No refund of unpaid or zero amounts. | `Locked` |
| `DEC-114` | 2026-12-29 | Transactions | Store payment attempts and refunds separately from the booking and each other. | Keep distinct status histories and transaction references. | `Locked` |
| `DEC-115` | 2026-12-29 | Late success | Record successful payment after expiry and automatically initiate a full refund. | Never restore expired inventory or booking. | `Locked` |
| `DEC-116` | 2026-12-29 | Date changes | Move the entire stay once without changing duration, hotel, room types, quantities or occupants. | Reprice at current rates. | `Locked` |
| `DEC-117` | 2026-12-29 | Change window | Only confirmed stays before scheduled check-in qualify. Only a completed change consumes the entitlement. | Failure preserves the original booking. | `Locked` |
| `DEC-118` | 2026-12-29 | Coupon on move | Re-evaluate the original saved coupon terms for the new stay. Keep the discount if eligible and remove it otherwise. | No second redemption or replacement coupon. | `Locked` |
| `DEC-119` | 2026-12-29 | Higher price | Protect the original booking and hold replacement capacity for ten minutes while collecting the difference. | Switch atomically on success. Release incremental holds on failure or expiry. | `Locked` |
| `DEC-120` | 2026-12-29 | Lower price | Commit the new dates and release obsolete capacity atomically before initiating the refund of the paid difference. | Track the refund independently. | `Locked` |
| `DEC-121` | 2026-12-29 | Pay at Hotel | Keep the original number of nights on every change. | No conversion to online payment triggered by stay length. | `Locked` |
| `DEC-122` | 2026-12-29 | Coupon rounding | Distribute residual paise by largest fractional remainder, then stay date and stable booking room order. | Completes DEC-102. | `Locked` |
| `DEC-123` | 2026-12-29 | Arrival | Check in on the scheduled arrival date from 12:00 inclusive to 23:59 exclusive, hotel local time. | With DEC-130 and DEC-131 supersedes DEC-019. | `Locked` |
| `DEC-124` | 2026-12-29 | Desk | Show arrivals, departures, current stays, overdue departures and pending desk payments. Search by reference or Guest name. | Scope every query to the selected owned hotel. | `Locked` |
| `DEC-125` | 2026-12-29 | Check-in | Assign all rooms and check in the entire booking atomically. | No partial check-in. | `Locked` |
| `DEC-126` | 2026-12-29 | Assignment | Suggest provisional numbers. The Partner confirms or chooses eligible alternatives. | Revalidate all assignments together. | `Locked` |
| `DEC-127` | 2026-12-29 | Transfers | Exclude room transfers after check-in from v1. | Preserve actual assignments. | `Locked` |
| `DEC-128` | 2026-12-29 | Desk payment | Require full Pay at Hotel settlement at check-in before completing check-in. | No partial payment workflow. | `Locked` |
| `DEC-129` | 2026-12-29 | Desk repricing | On an unpaid Pay at Hotel move update the outstanding balance to the new total. | Collect at check-in. No online difference payment. | `Locked` |
| `DEC-130` | 2026-12-29 | Early departure | Through 11:00 release the departure night onward. After 11:00 release from the next night within the original stay. | Replaces the departure rule in DEC-019. | `Locked` |
| `DEC-131` | 2026-12-29 | Early refund | Partner chooses all or none of the unused nights at locked amounts including GST. | Always release unused inventory. | `Locked` |
| `DEC-132` | 2026-12-29 | Late departure | Flag overdue stays after 11:00 on the scheduled departure date. No extra fee or automatic checkout. | Prevent assignment while occupied. | `Locked` |
| `DEC-133` | 2026-12-29 | No-show | At 23:59 apply NO_SHOW to unarrived confirmed stays. Charge first night, refund paid excess, release later nights and notify Guest. | Retain coupon use, audit the system action and block check-in. | `Locked` |
| `DEC-134` | 2026-12-29 | Housekeeping | No housekeeping state or cleaning approval in v1. | Availability still depends on bookings and maintenance. | `Locked` |
| `DEC-135` | 2026-12-29 | Review content | Require an integer rating of 1 to 5. Written feedback is optional up to 1,000 characters. | Rating-only reviews count. | `Locked` |
| `DEC-136` | 2026-12-29 | Review edits | Published reviews are immutable. | No edit workflow. | `Locked` |
| `DEC-137` | 2026-12-29 | Review eligibility | Allow one review per owned CHECKED_OUT booking with no time limit. | Includes early checkout. | `Locked` |
| `DEC-138` | 2026-12-29 | Publication | Publish immediately with first name, stay month, rating and any text. | No moderation queue. | `Locked` |
| `DEC-139` | 2026-12-29 | Rating | Use the arithmetic mean of all published ratings. Display one decimal place. | Recalculate on publication. | `Locked` |
| `DEC-140` | 2026-12-29 | Hotel metrics | Compute daily hotel occupancy, ADR and RevPAR from actual occupied room-nights, sellable capacity and occupied room revenue. | N/A for zero denominators. | `Locked` |
| `DEC-141` | 2026-12-29 | Booking rates | Group previously confirmed bookings by scheduled arrival. Exclude cancellations from the no-show denominator. | Exclude holds never confirmed. | `Locked` |
| `DEC-142` | 2026-12-29 | Recognition | Recognize occupied nights as consumed and applicable retained charges when incurred. | Show outstanding desk amounts separately. | `Locked` |
| `DEC-143` | 2026-12-29 | Commission base | Use retained discounted pre-tax amounts, including retained charges and excluding refunds. | No commission on a fully refunded or fully discounted stay. | `Locked` |
| `DEC-144` | 2026-12-29 | Rate snapshot | Preserve the commission rate at booking creation, including after date changes. | Later rate changes apply to new bookings. | `Locked` |
| `DEC-145` | 2026-12-29 | Rate controls | Admin maintains each hotel rate from 0% to 100% inclusive with up to two decimals and a 15% default. | Audit every change. | `Locked` |
| `DEC-146` | 2026-12-29 | Dashboard | Admin filters by date range, city and hotel. Present operational and financial metrics as cards, charts and detailed tables. | Includes daily hotel trends and city revenue and commission. | `Locked` |
| `DEC-147` | 2026-12-29 | Payouts | Calculate and display partner payouts in Admin reports only. | No transfer or manual payout processing. Monthly CSV remains FUT-03. | `Locked` |
| `DEC-148` | 2026-12-29 | Channels | Deliver business notifications by email and in-app inbox. | Authentication emails follow REQ-003. | `Locked` |
| `DEC-149` | 2026-12-29 | Recipients | Use the 18-event notification matrix in REQ-002. | Scope deliveries to affected recipients. | `Locked` |
| `DEC-150` | 2026-12-29 | SMTP | Use Mailpit locally and Gmail SMTP with an App Password for hosting. | Use environment variables for credentials. | `Locked` |
| `DEC-151` | 2026-12-29 | Outbox | Persist events with business changes and dispatch asynchronously after commit. | Delivery failure cannot undo a booking. | `Locked` |
| `DEC-152` | 2026-12-29 | Retry | Retry failed business deliveries after 1, 5 and 15 minutes, then mark FAILED. | Deduplicate by event, recipient and channel. | `Locked` |
| `DEC-153` | 2026-12-29 | Inbox | Poll every 30 seconds. Provide a bell, unread count, paged list, individual and bulk read actions and authorized links. | Only the recipient can access their inbox. | `Locked` |
| `DEC-154` | 2026-12-29 | Jobs | Use the seven job schedules in BR-JOB-01 with concurrent execution safeguards. | Supersedes DEC-018 with DEC-155. | `Locked` |
| `DEC-155` | 2026-12-29 | Manual triggers | Allow audited Admin requests for normal job runs only in development and demo environments. Disable in production. | No booking overrides or deadline changes. Preserves DEC-020. | `Locked` |
| `DEC-156` | 2026-12-29 | Seed data | Prepare time-relative expiry and overdue no-show records under normal rules. | No clock simulation or shortened business deadlines. | `Locked` |
| `DEC-157` | 2026-12-29 | Retention | Retain in-app notifications without automated deletion in v1. | Marking a message read preserves it. | `Locked` |
| `DEC-158` | 2026-12-29 | Performance | Use the per-operation p95 targets in NFR-PER-01. | Measure payment and email provider latency separately. | `Locked` |
| `DEC-159` | 2026-12-29 | Concurrency | Plan for 100 concurrent active users. | Inventory and coupon limits always apply. | `Locked` |
| `DEC-160` | 2026-12-29 | Compatibility | Responsive Guest, Partner and Admin portals on mobile, tablet and desktop. | Support the latest two major Chrome, Edge, Firefox and Safari versions. | `Locked` |
| `DEC-161` | 2026-12-29 | Accessibility | Target WCAG 2.2 AA for all portals. | Include keyboard and screen reader checks. | `Locked` |
| `DEC-162` | 2026-12-29 | Security | Apply NFR-SEC-01 and NFR-SEC-02 across the hosted application and API. | Retain REQ-003 access and authentication rules. | `Locked` |
| `DEC-163` | 2026-12-29 | Observability | Use structured logs, correlation IDs, centralized errors, health checks, metrics, job tracking and audit records. | Keep sensitive values out of logs. | `Locked` |
| `DEC-164` | 2026-12-29 | Recovery priority | Implement application features first. Defer backup and recovery work until features are complete, then verify restore before release. | Daily backups, seven-day retention, 24-hour RPO and four-hour RTO subject to hosting. Version migrations from the outset. | `Locked` |
| `DEC-165` | 2026-12-29 | Uploads | JPEG, PNG and WebP up to 5 MB and 4096 x 4096 per file. Allow 1-10 hotel and 0-5 room type images. | Validate content and assign unique filenames. | `Locked` |
| `DEC-166` | 2026-12-29 | Retention | Preserve business records in v1, retain application logs for 30 days and clean expired credentials on schedule. | Separate log rotation from audit history. | `Locked` |
| `DEC-167` | 2026-12-29 | Availability | Target 99.5% monthly availability subject to hosting. | Protect committed bookings and financial records during dependency failures. | `Locked` |
| `DEC-168` | 2026-12-29 | Testing | Target 90% backend business logic, 80% backend overall and 75% frontend business logic line coverage. | Include rule boundaries, database races, access integration and end-to-end journeys. | `Locked` |
| `DEC-169` | 2026-12-29 | API errors | Standardize machine-readable codes, safe messages, field errors, UTC timestamps and correlation IDs. | No stack traces in responses. | `Locked` |
| `DEC-170` | 2026-12-29 | Architecture | One modular Spring Boot backend with feature boundaries. | Keep inventory, payments and coupons in one database transaction where applicable. | `Locked` |
| `DEC-171` | 2026-12-29 | Backend | Java 25, Spring Boot 4.x, Maven Wrapper, Spring MVC and the ARC-001 stack. | Completes the backend direction in DEC-012. Verify patch versions with the scaffold. | `Locked` |
| `DEC-172` | 2026-12-29 | Database | PostgreSQL 17 and Flyway. Use Spring Data JPA and explicit JDBC where needed. | Persistent history and transactional locking. | `Locked` |
| `DEC-173` | 2026-12-29 | Packages | Feature-first layers under com.stayinn. | Controllers and DTOs, services and persistence per domain. | `Locked` |
| `DEC-174` | 2026-12-29 | Web | Angular 22 standalone components and TypeScript. | One application with three portals. | `Locked` |
| `DEC-175` | 2026-12-29 | UI | Angular Material, Tailwind CSS and shared custom components. | Consistent responsive controls. | `Locked` |
| `DEC-176` | 2026-12-29 | State | Signals, computed signals, RxJS and feature services. | Local state and asynchronous operations. | `Locked` |
| `DEC-177` | 2026-12-29 | Routing | Core, shared, layouts, lazy features and generated API folders. | Portal navigation and server-backed access checks. | `Locked` |
| `DEC-178` | 2026-12-29 | API | Versioned REST under /api/v1. Generate typed Angular services and models from Springdoc OpenAPI. | Keep client code in Git and check for drift in Jenkins. | `Locked` |
| `DEC-179` | 2026-12-29 | Sessions | Spring Session JDBC on PostgreSQL. | Persistent revocable sessions. | `Locked` |
| `DEC-180` | 2026-12-29 | Media | Private local MinIO and an S3-compatible cloud storage adapter. | Extends DEC-054. Cloud provider selection remains open. | `Locked` |
| `DEC-181` | 2026-12-29 | Testing | JUnit Jupiter, Mockito, MockMvc, Spring Boot Test, PostgreSQL Testcontainers, JaCoCo, Vitest, Playwright and k6. | Verify quality targets and database races. | `Locked` |
| `DEC-182` | 2026-12-29 | Repository | Single repository with backend, frontend, infrastructure, scripts and docs. | Coordinate application changes in one commit. | `Locked` |
| `DEC-183` | 2026-12-29 | Containers | Separate Angular frontend and Spring Boot backend containers under Docker Compose. | Proxy app, API and documentation behind one hostname. | `Locked` |
| `DEC-184` | 2026-12-29 | Hosting | Run on the local Docker host. Publish the app and API docs later via Cloudflare Tunnel on harishr.tech. | Public availability remains mandatory. Route still to be configured. | `Locked` |
| `DEC-185` | 2026-12-29 | Pipeline | Jenkins only for CI, with manual deployment of a verified image pair. | Use infrastructure/compose.yml, Jenkinsfile.dev, ci.groovy and deploy.ps1 with two application Dockerfiles at scaffold time. | `Locked` |
| `DEC-186` | 2026-12-29 | Visual design | Use a modern travel marketplace layout with large property photography and prominent search. | Keep stay details and prices easy to scan. | `Locked` |
| `DEC-187` | 2026-12-29 | Brand | Use the supplied stayinn-logo-001.png with sampled navy #09224E and blue #036EE4. | Use darker supporting blue for normal text on tinted backgrounds. | `Locked` |
| `DEC-188` | 2026-12-29 | Typography | Plus Jakarta Sans for headings and Inter for body and controls. | Shared typography across all three portals. | `Locked` |
| `DEC-189` | 2026-12-29 | Navigation | Use horizontal Guest navigation and collapsible Partner and Admin sidebars. | Keep the owned hotel switcher visible for Partners. | `Locked` |
| `DEC-190` | 2026-12-29 | Theme | Light theme with shared semantic tokens. | Leave dark theme for future consideration. | `Locked` |
| `DEC-191` | 2026-12-29 | Search UI | Horizontal desktop cards with left filters and a mobile filter drawer. | Preserve the current search across navigation. | `Locked` |
| `DEC-192` | 2026-12-29 | Checkout | Select rooms, review Guest and booking details, then pay and confirm. | Revalidate selections after login and show the server deadline. | `Locked` |
| `DEC-193` | 2026-12-29 | Charts | Use Chart.js for interactive Admin reports with equivalent tables. | Partners retain calendar and desk access only. | `Locked` |
| `DEC-194` | 2026-12-29 | Resources | Use resource-based /api/v1 paths without role prefixes. | Enforce role and ownership in the backend. | `Locked` |
| `DEC-195` | 2026-12-29 | Responses | Return typed success DTOs directly. | Generated Angular methods expose the result shape. | `Locked` |
| `DEC-196` | 2026-12-29 | Errors | Use Problem Details with stable codes, safe messages, field errors when applicable, UTC timestamps and correlation IDs. | Satisfy NFR-API-01. | `Locked` |
| `DEC-197` | 2026-12-29 | Identifiers | Use UUIDs for public resource IDs and separate readable booking references. | Internal keys remain private. | `Locked` |
| `DEC-198` | 2026-12-29 | Pagination | Use page, size, sort and total count for paged results. | Search stays at ten hotels per page. | `Locked` |
| `DEC-199` | 2026-12-29 | Updates | Use PUT for replacement and PATCH for partial changes. | Enforce allowed fields on the server. | `Locked` |
| `DEC-200` | 2026-12-29 | Actions | Use dedicated endpoints for lifecycle commands. | No arbitrary status writes or unverified payment confirmations. | `Locked` |
| `DEC-201` | 2026-12-29 | Money | Use decimal strings for monetary JSON fields. | Preserve exact amounts across clients and services. | `Locked` |
| `DEC-202` | 2026-12-29 | Dates | Use ISO calendar dates and UTC event timestamps. | Evaluate local cutoffs in each hotel time zone. | `Locked` |
| `DEC-203` | 2026-12-29 | Feature delivery | Implement one complete end-to-end outcome at a time. | Keep the app runnable, preserve earlier journeys and hide incomplete actions. | `Locked` |
| `DEC-204` | 2026-12-29 | Branches | Use development for integration, main for releases, feature/* for stories and fix/* for corrections. | Isolate unfinished work. | `SUPERSEDED by DEC-220` |
| `DEC-205` | 2026-12-29 | Naming | Name story branches feature/usNN-NN-short-description. | Example feature/us01-01-project-scaffold. | `SUPERSEDED by DEC-220` |
| `DEC-206` | 2026-12-29 | Sessions | Use one implementation conversation per user story. | Read context, discuss first and update the trackers before handoff. | `Locked` |
| `DEC-207` | 2026-12-29 | Commits | Make multiple coherent commits within a feature when appropriate. | Keep one focused commit per planning round. | `Locked` |
| `DEC-208` | 2026-12-29 | Backlog | Group stories by epic with technical tasks, acceptance criteria and test cases. | Maintain an index and one detailed file per epic. | `Locked` |
| `DEC-209` | 2026-12-29 | Order | Follow the eleven stages in DEL-001 with dependent tests and jobs in each feature. | Integrate completed capabilities incrementally. | `Locked` |
| `DEC-210` | 2026-12-29 | Seed cities | Use Chennai, Coimbatore and Bengaluru. | Exactly three cities as specified by the master. | `Locked` |
| `DEC-211` | 2026-12-29 | Seed timing | Prepare the final dataset after full implementation. Use predictable demo emails and environment-supplied passwords. Defer remaining dataset choices until then. | Use isolated fixtures for development. All master minima remain mandatory. | `Locked` |
| `DEC-212` | 2026-12-29 | Testing | Run relevant unit and integration checks per story, then full browser and performance suites before release. | Apply the existing coverage and mandatory concurrency requirements. | `Locked` |
| `DEC-213` | 2026-12-29 | Traceability | Link master sections, rules, requirements, stories, APIs, acceptance and tests. | Record actual evidence separately from planned coverage. | `Locked` |
| `DEC-214` | 2026-12-29 | Jenkins trigger | Start Jenkins manually from any branch. Run the full pipeline subject to passing prerequisites. | Supersedes the branch selection and trigger details of ARC-006 v0.1. No push or polling trigger. | `Locked` |
| `DEC-215` | 2026-12-29 | Deployment approval | Manual start approves that exact revision and target if checks pass. No second approval prompt. | Clarifies the manual deployment in DEC-185. No branch head substitution. | `Locked` |
| `DEC-216` | 2026-12-29 | Local run | Build and start the application in local Docker Compose independently of Jenkins. | Use separate local data and configuration. | `Locked` |
| `DEC-217` | 2026-12-29 | Completion | Require a usable outcome, passing relevant tests, access checks, API docs and implementation records before marking a story done. | Use DEL-006 and report missing checks. | `Locked` |
| `DEC-218` | 2026-12-29 | Delivery risk | Prioritize complete mandatory journeys, simplify optional visual polish first and report risks immediately. | No mandatory requirement may be cut. | `Locked` |
| `DEC-219` | 2026-12-29 | Approval | Approve sections 01 through 05 as the v1.0 planning baseline. | Implementation evidence, integration checks and final seed details remain open. | `Locked` |
| `DEC-220` | 2026-12-29 | Branches | Harish R creates one branch per epic from development and merges it back after every story is complete, verified and committed. | Supersedes DEC-204 and DEC-205. Keep separate story commits, main for releases and fix/* for corrections. Epic branch names are suggestions. | `EP-01 branch rule SUPERSEDED by DEC-224` |
| `DEC-221` | 2026-12-29 | Local development | Use https://localhost:8443 and an external C:\All\Config\stayinn\local.env with a locally trusted certificate. Keep 8090 available for the proposed tunnel origin. | Isolate development secrets, ports and persistent data. | `Locked` |
| `DEC-222` | 2026-12-29 | Delivery | Supply verification stages and smoke scripts in US01-01. Complete and prove the manual pipeline and recovery in US01-02. | Reconcile DEC-185 with EP-01 and DEL-005. | `Locked` |
| `DEC-223` | 2026-12-29 | Git | Use feat(US01-01-T01) style task references with descriptive bullets. Commit as each task is built. | Harish R requested numbered task commits within the story. | `Locked` |
| `DEC-224` | 2026-12-29 | Delivery order | Merge US01-01 before EP-02. Defer US01-02 until after EP-10 and require it before EP-11. Harish R creates the follow-up branch from updated development and handles both merges. | Prioritize feature delivery with local Compose. EP-01 stays open until deployment verification passes. | `Locked` |
| `DEC-225` | 2026-12-29 | Guest registration | Accept any ten mobile digits with +91. Tell the visitor when an account already exists. Limit the registration to 15 minutes and use API-USR-01 for the initial read-only profile. | Harish R accepted the email disclosure. Keep rate limits, five-minute OTP expiry and later profile editing. | `Locked` |
| `DEC-226` | 2026-12-29 | Secure sign-in | Password first and Email OTP tabs on /login. Generic sign-in failures, rolling throttles, two-minute warning, idle continuation only, redirect on expiry. | No remember-me. Recovery stays hidden until US02-03. |
| `DEC-227` | 2026-12-29 | Verification state | Existing accounts may lack a verification timestamp. Only a valid login OTP can verify such an account during sign-in. | Keep DEC-045. Never turn an abandoned public registration into an account through login. |
| `DEC-228` | 2026-12-29 | Account recovery | Edit only name and mobile inline. Require the current password for an ordinary change. Reject reuse of the current password on either path. Revoke every session, pending login code and reset link on success. | Return to sign-in and preserve email verification. |
| `DEC-229` | 2026-12-29 | Reset email | Send the latest single-use link by email with a 15-minute lifetime, 60-second cooldown, five requests per email per 15 minutes and IP limits. Store the digest only. | Generic acceptance. Keep tokens out of query strings, storage and logs. |
| `DEC-230` | 2026-12-29 | Recovery follow-up | Give neutral retry guidance for asynchronous mail. Record the visitor or signed-in actor separately from the recovery target and attribute delivery failures to SYSTEM. Preserve a different account’s active session and explain how to switch accounts. | FR-AUT-07, FR-AUT-09 and API-AUT-10/11. |
| `DEC-231` | 2026-12-29 | Admin invitations | An active Admin supplies name and email. Send a single-use link valid 24 hours. Replacement invalidates the preceding link. Wait 60 seconds and allow five sends per email per 15 minutes plus the shared IP limit. Collect ten digits with +91 and a confirmed password at activation. | DEC-047 and FR-AUT-13. Sign in separately. No public role selection. |
| `DEC-232` | 2026-12-29 | Account controls | Active Guests and Partners confirm self-deactivation with their current password. Admins must give a reason to deactivate them. Only Admins restore access. Exclude Admins as targets. Keep disabled sign-in failures generic. | Preserve DEC-048. Pending and rejected applications retain their review state. |
| `DEC-233` | 2026-12-29 | Admin directory and verification | Show 10 accounts per page with 25 and 50 available. Search name or email and filter by role and status. Use an opt-in development fixture with external credentials. | API-USR-04. Keep the final seed separate. |
| DEC-234 | 2026-12-29 | Partner registration | Separate Partner page, shared OTP. Require a trimmed business name of 1–150 characters. Allow duplicates. Rejected applicants may correct business name, full name and mobile only. | Preserve verified email and every submission. |
| DEC-235 | 2026-12-29 | Partner review | Dedicated searchable Admin queue by status with 10, 25 or 50 rows. Require a trimmed rejection reason of 5–500 characters. Review each revision independently. | Applicants refresh manually or return to the page. Approval ends restricted sessions and requires fresh sign-in to My hotels. |
| DEC-236 | 2026-12-29 | Application notifications | Notify the applicant and active Admins on initial submission and resubmission. Notify only the applicant on approval or rejection. | Deliver email and persist inbox messages under BR-NTF-01 to 03. Inbox UI follows in US10-01. |
| DEC-237 | 2026-12-30 | Cities | Fix country to India. Select a state or union territory from the [national directory](https://www.india.gov.in/directory/contact-directory/state-uts). Normalize whitespace and limit names to 100 characters. Allow reactivation by PATCH. | Keep inactive city and state pairs unique under DEC-051. |
| DEC-238 | 2026-12-30 | Amenities | Normalize whitespace and enforce globally unique case-insensitive names of 1–100 characters. Create or edit only. | Use BOTH when applicable to both levels. |
| DEC-239 | 2026-12-30 | Catalogs | One Admin page with two tabs, pages of 10, 25 or 50 and actor-attributed UTC audit records for changes. | Start empty. Keep verification fixtures separate from release data. |
| DEC-240 | 2026-12-30 | Hotel submission | Submit a complete listing in one multipart request with an owner-scoped creation key. No saved drafts. Corrections replace the rejected revision under a version check. | Preserve decisions and snapshots in hotel_history. |
| DEC-241 | 2026-12-30 | Photos | Keep original uploads private in object storage. Use ordered references with the first hotel image as cover. Retain existing image IDs only within the corrected listing. | Reuse existing repository photos for verification. Clean up unclaimed objects after failed submissions. |
| DEC-242 | 2026-12-30 | Inventory | During submission the form expands lists and numeric ranges into individual numbers for review. This qualifies DEC-057 for initial entry only. Keep counts derived and check uniqueness across types. | No bulk management endpoint. Initialize 180 hotel-local nights per type and extend the horizon at approval. |
| DEC-243 | 2026-12-30 | Owner gallery | Active Partners may upload, remove and reorder their own hotel photos after approval and during suspension. The first photo is the cover. Keep 1–10 valid images including retained photos. | Supersedes only the hotel image restriction in DEC-028 and DEC-041. No Admin photo edits or room gallery changes through API-HTL-09. |
| DEC-244 | 2026-12-30 | Hotel controls | Require a trimmed 5–500 character suspension reason. Permit optional remarks up to 500 characters on reactivation. Check owner, listing and city before restoring sales. | Serialize owner before hotel. Preserve the latest decision through content edits. Notify the owner by email and inbox. |
| DEC-245 | 2026-12-30 | Account changes | Suspend only approved hotels in the locked account deactivation transaction. Use the actual actor and a standard reason. Restore account access independently. | Keep existing commitments outside the new-sales view. Enforce the live reservation dependency in US06-02. |
| DEC-246 | 2026-12-30 | Hotel selection | Use searchable owned hotels and URL selection. Clear old details on switch and confirm before discarding edits. | Protect approved and suspended locations against indirect renames. |
| DEC-247 | 2026-12-30 | Room management | After approval allow empty types and withdrawal of the last room when commitments permit. Inactive types retain room flags and cannot sell. Reserve inactive numbers until renamed. | Individual additions only. Active owners manage separate 0–5 image type galleries during approval status APPROVED or SUSPENDED. |
| DEC-248 | 2026-12-30 | Room integrity | Use hotel version conflicts, owner-first locks and relational inventory to refresh the current profile atomically. Preserve history. Verify continuity with test commitments before booking integration. | Search and filter rooms with 10, 25 or 50 rows per page. |
| DEC-249 | 2026-12-30 | Maintenance | Active owners of approved or suspended hotels may block active rooms within the rolling 180-night window. Require 5–500 trimmed characters. Allow adjacent intervals and reject overlaps. | Confirm early release from today or cancel a future interval. Preserve history and expose conflicting dates and references only to the owner. |
| DEC-250 | 2026-12-30 | Availability | Show 30 local nights starting today with persistent labels and day details. Prepare missing inventory daily by hotel date and catch up on startup. | Preserve counts and schedules across retries. |
| DEC-251 | 2026-12-30 | Nightly rates | Active owners of approved or suspended properties can configure prospective rates on any of the 180 hotel-local nights starting today. Include inactive types, partially booked and sold-out dates. Keep existing sales restrictions and locked prices. | Interpret BR-PRC-01 as applying only to future sales. Require positive INR amounts with up to two decimal places. |
| DEC-252 | 2026-12-30 | Rate changes | Use inclusive start and exclusive end. Preview affected nights, confirm replacement and removal, and reject stale edits with 409. Record old and new prices, dates, actor and UTC time. | Base edits leave overrides intact. Removal restores the current base. |
| DEC-253 | 2026-12-30 | Search eligibility | Exclude same-day arrivals from 22:00 hotel time. Default to tomorrow after the cutoff. Reject malformed and globally invalid searches with 400. Omit individual properties that cannot fit a valid party. | Preserve per-room counts in repeated room parameters. Search makes no holds. |
| DEC-254 | 2026-12-30 | Recommendations | Break equal combination prices by room type name then ID in requested room order. Apply desktop filters immediately and use Apply and Clear on mobile. Reset page on criteria changes. | Keep DEC-080 for ordering hotels. |
| DEC-255 | 2026-12-30 | Search integrations | Hide the details action until US05-02. Use New until US09-01 publishes reviews. Exercise rating logic with fixtures and shared pricing with supplied discount allocations. | Verify details navigation, real reviews, coupon use and booking snapshots in their owning stories. |
| DEC-256 | 2026-12-30 | Manual selection | Keep compatible explicit choices through date and occupancy edits. Clear incompatible ones with an explanation. Never preselect the recommendation. | Display hotel and room galleries separately. Quote exactly the chosen types. |
| DEC-257 | 2026-12-30 | Guest return | Allow visitor quotes. Use tab-scoped storage to preserve the search, rooms and previous prices through Guest login or registration. Recheck before review and require acknowledgment of higher or lower prices. | End at review without a hold. Booking creation and locked prices follow in EP-06. |
| DEC-258 | 2026-12-30 | Coupon setup | Use immutable uppercase codes of 3–32 ASCII letters, digits, hyphens or underscores. Default to inactive. Accept positive flat INR or a positive percentage up to 100 with a positive INR cap. Allow two decimal places. | Admin may explicitly activate at creation. No deletion. |
| DEC-259 | 2026-12-30 | Coupon eligibility | Optional pre-tax adjusted spend, 1–30 nights, inclusive start and exclusive end in UTC displayed in IST. Optional positive usage limits, per Guest at most the configured total. | After first use including a released reservation, lock type, amount, cap and minima. Permit dates, activation and limits covering live reservations and consumption. |
| DEC-260 | 2026-12-30 | Guest review | Apply or remove one code explicitly. Return both quotes from one read snapshot. Clear the preview on selection changes or recheck. Reconfirm changed underlying prices. | No inventory or usage effects. US06-02 must check under lock and save accepted terms. |
| DEC-261 | 2026-12-30 | Checkout | Use an internal UUID, a unique STY- reference with ten random unambiguous characters and a Guest-scoped UUID submission key. Compare the selected quote with the recomputed room-night breakdown under locks. | Preserve an unchanged attempt key for retries. Require a new review after a price change. |
| DEC-262 | 2026-12-30 | Guest details | Prefill editable primary name and ten-digit mobile. Derive read-only email and identity from the account. Allow one optional name per additional occupant and requests up to 500 characters. | Require explicit acceptance of policy and total. Positive desk stays are limited to three nights. Zero due confirms without a gateway. |
| DEC-263 | 2026-12-30 | My Trips | Page ten trips per group with details at /my-trips/:id. Bind whole-stay cancellation consent to a five-minute preview and check the balance, revision, charge and cutoff again. | Retain consumed coupons. Record outstanding desk charges and notify both Guest and Partner on confirmation, cancellation and no-show. |
| DEC-264 | 2026-12-30 | Booked capacities | Under DEC-063 and BR-INV-05, BookingInventory.sell copies maxOccupancy, maxAdults and maxChildren from the locked type into each new room_commitment.snapshot. Keep actual party counts in their own columns. | Later edits cannot change the agreed limits. Leave historical snapshots without these keys unchanged because current limits may differ from the original ones. |
| DEC-265 | 2026-12-30 | Online payment | Use Razorpay Standard Web Checkout with external Test Mode keys, verified server-side capture and scheduled reconciliation for interrupted checkouts. | Preserve the original ten-minute deadline under DEC-095. |
| DEC-266 | 2026-12-30 | Late capture | Extend DEC-115 to pending cancellations. Record each unapplied receipt and request a full refund once. | Never restore a terminal booking or its resources. |
| DEC-267 | 2026-12-30 | Refund allocation | Return excess to the latest applied payment first, up to its remaining uncommitted amount. Continue to older payments until fully allocated. | Preserve exact per-payment settlement and support later top-ups without charging or refunding twice. |
| DEC-268 | 2026-12-30 | Guest date changes | Derive read-only checkout from arrival. Allow resuming or abandoning a pending top-up and cancelling the original with a settlement preview. Close the pending move in the cancellation transaction. | Keep the original confirmation until success and refund any late capture separately. |
| DEC-269 | 2026-12-30 | Front desk | API-DSK-04 records full manual Cash, UPI or Card receipt with optional reference and checks in all rooms together. API-DSK-03 collects retained debts. Recompute remaining choices after each selection. | No partial collection, transfer or gateway call. Preserve the current agreed stay and hotel-local cutoffs. |
| DEC-270 | 2026-12-30 | US08-01 commits | Group T01 through T24 into at most eight commits including documentation. | Story-specific exception to DEC-223. |
| DEC-271 | 2026-12-30 | Departures | Preview for five minutes and revalidate after locking. Confirm the whole stay with an explicit all-or-none decision if refundable. Reuse DEC-267 for online payments. Record full manual returns by Cash, UPI or Card with an optional reference. | End occupancy immediately and retain sold nights through the inclusive 11:00 rule regardless of settlement. |
| DEC-272 | 2026-12-30 | Missed arrivals | Keep classification and retry with SYSTEM. Include settled stays in a separate hotel-scoped No-shows queue. Allow collection of outstanding retained desk charges only. | No manual classification or reversal. Separate no-show refunds from earlier date-change refunds. |
| DEC-273 | 2026-12-30 | Payment polling | Every five minutes claim up to 100 due orders with row locks and skip locked. Stop polling a FAILED order after 24 hours only on fresh, exclusively failed matching provider results. Keep signed verification available. | Bound provider work and retry uncertain outcomes. A capture after retirement requires signed verification. |
| DEC-274 | 2026-12-31 | Notification center | Show recent messages in the shared bell and ten per page at /notifications. Poll every 30 seconds without extending idle sessions. Keep restricted Partners on their application page. | DEC-153 and BR-NTF-03. Recheck current permissions on linked resources. |
| DEC-275 | 2026-12-31 | Scheduled work | Share eligibility and run history across automatic and private Admin sweeps. Restore 30-second date change expiry. Keep prompt first refund submission separate from five-minute reconciliation. | DEC-154/155 and DEC-273. Admin requests preserve SYSTEM booking attribution. |
| DEC-276 | 2026-12-31 | UI enhancement | Harish R approved the enhance branch before US01-02. Retain DEC-186 through DEC-193, existing APIs and role boundaries. Start with Guest discovery, then booking and accounts, Partner and Admin. Use repository photos and keep the sourcing checklist local. | No deployment or release testing scope change. |
| DEC-277 | 2026-12-31 | Guest page content | Use the four supplied temporary JPEGs on enhance. A city photo is editorial until a name and state match an active catalog destination. Feature up to three live results for one city with explicit dates, room count, occupancy and GST-inclusive totals. | Keep account and operational guidance role-specific. No changes to booking rules. |
| DEC-278 | 2026-12-31 | Add Hotel and corrections | Keep the count derived from unique room numbers. Preview consecutive batches from a starting number and retain custom identifiers and ranges. Suggest new guest limits until individually edited. Preserve existing limits during corrections. | BR-CAT-05 to BR-CAT-07 and BR-SRC-01. |
| DEC-279 | 2026-12-31 | Shared Partner inbox | Omit hotelId for account-wide notifications. Apply hotel ownership and event association to hotel pages, unread counts and read actions. A single recipient message shares its first read time across both views. | API-NTF-01 to API-NTF-03. Account-only activity stays global. |
| DEC-280 | 2026-12-31 | Shared operational workspace | Active Partners with one owned property that is approved land in its overview. Others land on the portfolio dashboard. Switch hotels within eligible sections. Keep Add hotel in My hotels and first-listing onboarding. | Existing Partner access only. Preserve restricted application flows, hotel status restrictions and Admin reporting boundaries. |
| DEC-281 | 2026-12-31 | Guest experience | Personalize the public home for signed-in guests. Use plain language, Indian currency grouping, hotel-local stay dates, visible fees and actual payment deadlines. Retain the test-payment disclosure and all booking rules. | Keep My Trips separate from Partner operations. Show only published hotel covers. Direct API documentation remains available. |
| DEC-282 | 2026-12-31 | Account navigation | Open Explore stays after guest registration or sign-in unless a saved stay can resume. Use dialogs for contact details and password changes on all active profiles. | Separate self-deactivation from sign-out. Preserve DEC-048 and DEC-232 eligibility. |
| DEC-283 | 2026-12-31 | Operational navigation | Use a collapsible sidebar and account menu for active Partners and Admins. Combine availability, nightly pricing and maintenance under Availability & rates. | Keep hotel-scoped links and shared operations without new roles. |
| DEC-284 | 2026-12-31 | Front desk | Staff can enter occupants for each assigned room at check-in within the booked headcount. Only the owning Partner sees the live room board. | Keep contacts distinct from occupants and checkout at the booking level. Vacant does not guarantee availability. |
| DEC-285 | 2026-12-31 | Administration | Land on the dashboard with live counts, recent approvals, notifications and 30-day reporting. Separate hotel approvals and property management. | Explicitly request read-only Admin directory results. Preserve DEC-232 action restrictions. |

See [authentication flows and permissions](../02-requirements/03-auth-and-rbac-matrix.md) for DEC-033 through DEC-050.


---

## 2. Core Flows Summary

See [business rules](../02-requirements/02-business-rules.md) for catalog and inventory decisions DEC-051 through DEC-066.

### 2.1 Hotel Lifecycle (Locked)

Apply this lifecycle independently to each hotel owned by the partner (DEC-021).
After admin approval of the account, `PARTNER` submits → `PENDING_APPROVAL` → `ADMIN` approves (`APPROVED`) or rejects with reason (`REJECTED` → partner edits & resubmits → `PENDING_APPROVAL`). `ADMIN` can suspend (`APPROVED → SUSPENDED`) and reactivate (`SUSPENDED → APPROVED`). Only `APPROVED` hotels are searchable and bookable.

See [search requirements](../02-requirements/01-srs.md) for DEC-067 through DEC-087. Quote the cheapest valid combination including GST before coupons. Guests choose types manually. Check occupancy per room. Preserve selections across login and reconfirm price changes before creation.

### 2.2 Booking & Payment Hold Flow

Lock the affected inventory, check nightly counts and whole-stay feasibility together, then reserve all requested rooms or none. On confirmation convert held to sold once. Recheck feasibility when blocking rooms, changing inventory or assigning physical rooms at check-in. See [booking lifecycle and locking](../03-architecture/05-state-machines-and-concurrency.md) and [booking requirements](../02-requirements/01-srs.md) for DEC-088 through DEC-097. Each room must meet total, adult and child limits. Provisional allocations stay internal until the Partner assigns actual numbers.

### 2.3 Pricing, Coupon & GST Calculation Flow

See [pricing and worked example](../02-requirements/02-business-rules.md) and [coupon locking](../03-architecture/05-state-machines-and-concurrency.md) for DEC-098 through DEC-108. Apply adjustments per room-night using pre-request sales, allocate the coupon, then calculate GST. Reserve coupon capacity during holds, consume on confirmation and release only for unconfirmed expiry or cancellation. Fully discounted stays confirm immediately. Commission excludes GST and uses the discounted amount.

### 2.4 Cancellation, Refund & Date Change Flow

See [refund and change rules](../02-requirements/02-business-rules.md#cancellation-and-refunds) and [transaction design](../03-architecture/05-state-machines-and-concurrency.md) for DEC-109 through DEC-122. Exactly 24 hours incurs the first-night charge. Preview before whole-booking cancellation. One same-duration move before scheduled check-in retains CONFIRMED and only consumes the change on success. Track refunds separately.

### 2.5 Check-In, Check-Out & No-Show Flow

See [front desk rules](../02-requirements/02-business-rules.md#front-desk-and-no-shows) for DEC-123 through DEC-134. Update unpaid desk balances on date changes. Collect the full balance and assign all rooms together from noon until the 23:59 cutoff. Process no-shows once. Use the 11:00 boundary for early release regardless of refund. Never automatically check out an overdue stay.

### 2.6 Reviews and reporting

See [review and settlement rules](../02-requirements/02-business-rules.md#reviews-and-ratings) for DEC-135 through DEC-147. Publish one immutable review per completed booking. Use occupied nights for operating metrics and arrival dates for cancellation and no-show rates. Retained charges use the original booking commission rate. Calculate payouts without fund transfers.

### 2.7 Notifications and automation

See [recipient matrix and job schedule](../02-requirements/02-business-rules.md#notifications-and-automation) for DEC-148 through DEC-157. Persist events with business changes. Deliver email and inbox messages independently after commit. Admin requests in development and demo environments trigger normal job logic only. Production has no manual trigger.

### 2.8 Architecture and hosting

See [technology](../03-architecture/01-technology-baseline.md) and [operations](../03-architecture/06-deployment-and-operations.md) for DEC-170 through DEC-185. Use separate frontend and backend containers on the existing Docker host, one public hostname through the existing tunnel, and Jenkins-only CI with manual deployment. Generate the Angular client when the API changes.

### 2.9 Design and API contracts

See [ARC-009](../03-architecture/09-ui-ux-and-design-system.md), [modules](../04-modules-and-api/01-module-breakdown.md), [API operations](../04-modules-and-api/02-api-specification.md) and [standards](../04-modules-and-api/03-api-standards-and-error-handling.md) for DEC-186 through DEC-202. Use the supplied logo and light palette. Generate Angular clients for resource-based operations with typed results and Problem Details. Public resource UUIDs and display references never replace ownership checks.

### 2.10 Delivery workflow

See the [backlog](../05-delivery/05-product-backlog.md), [done criteria](../05-delivery/06-definition-of-done.md) and [operations](../03-architecture/06-deployment-and-operations.md) for DEC-203 through DEC-218. Under DEC-220 Harish R creates and merges each epic branch. One conversation covers one complete story. Commit each story on the same epic branch except for the EP-01 split under DEC-224. Keep the app runnable locally with Compose. Manual Jenkins start on any branch approves the selected revision and target subject to all checks. Defer final seed preparation until after feature implementation.

---

## 3. Non-Negotiable Engineering Invariants

See [REQ-004](../02-requirements/04-non-functional-requirements.md) for DEC-158 through DEC-169. Feature development takes priority over backup and recovery work. Implement persistence and migrations from the first feature.

1. **Zero overselling** enforced at DB/locking level (never check-then-insert).
2. **Zero coupon over-use** (total & per-user) enforced atomically at DB/locking level.
3. **Exact decimal money** (`BigDecimal`) everywhere — never `float` or `double`.
4. **UTC persistence**, hotel-local `timezone` for check-in, check-out, and no-show cut-offs.
5. **Server-side rule enforcement** for all business & RBAC rules.
6. **Immutable state-change audit trail** storing timestamp, from-state, to-state, actor type (`GUEST`/`PARTNER`/`ADMIN`/`SYSTEM`), actor ID, and reason/metadata.

### DEC-286 - 2026-12-31 - Harish R

DEC-286 supersedes DEC-224 only for local US11-03 on feature/ep11-seeder-and-release-verification. US01-02 remains mandatory before US11-01 and US11-02. Harish R manages integration. Only the root demo Compose stack seeds automatically on a fresh database. Hosted loading remains separate.

### DEC-287 - 2026-12-31 - Harish R

Keep HTTPS for the demo and other local stacks. Use the ignored project root .env and require the pair in infrastructure/certs. Mount both files read-only. Setup can generate missing credentials and a new pair when both files are absent. A partial pair must be corrected. Keep the public origin configurable and leave Cloudflare trust settings with the operator.

### DEC-288 - 2026-12-31 - Harish R

Partially supersedes DEC-214 and DEC-215 for private portfolio use. Manual VERIFY, BUILD, PUBLISH, DEPLOY, ROLLBACK and CUSTOM. Pin the first fetched branch tip or an explicit reachable SHA. CUSTOM may skip checks, adjust limits and deploy on either local target including HOSTED. Only a passing full DEPLOY counts for AC-OPS-02. Load testing remains pending under US11-01.

### DEC-289 - 2026-12-31 - Harish R

Separate loopback deployment alongside the demo. Reuse PostgreSQL with separate databases, local MinIO, Mailpit, existing localhost TLS and optional Razorpay test settings. Allow reset and reseed on both Jenkins targets with previous data retained. No public route. Publish harishr21/stayinn-frontend and harishr21/stayinn-backend with SHA and build tags, then stable after successful standard deployment. Anonymous public reads and existing dockerhub-credentials for writes.
