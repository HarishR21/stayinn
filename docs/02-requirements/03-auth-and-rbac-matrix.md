# Authentication and role-based access

| Field | Value |
|---|---|
| Doc ID | REQ-003 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-30 |
| Source Reference | [Master sections 01, 02 H, 03 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [Actors](../01-product/03-actors-and-responsibilities.md), [DEC-033 through DEC-050](../06-implementation/02-decisions-and-flows-log.md) |

## Account and login flows

- FR-AUT-01. Separate Guest and Partner forms require full name, unique email across all roles, mobile, password and matching confirmation. Require a business name for Partners. Reject public Admin registration or role escalation. Seed one Admin. Any Admin may create another with the same permissions.
- FR-AUT-02. All roles share login. For unverified email, deny password login even with a matching password. A valid single-use email OTP verifies the address and authenticates the account in one flow. Verified accounts can choose OTP or email and password. A password reset cannot verify an email. Verified Admins have the same login choices. Reject expired or reused codes. Both login paths enforce account status and route by server-held role.
- FR-AUT-03. Partner registration starts at PENDING_APPROVAL with status-only access. Admin approval moves the account to ACTIVE. Rejection moves it to REJECTED with reason and correction access. Resubmission returns to PENDING_APPROVAL. Each hotel has a separate approval process. Email verification changes neither approval.
- FR-AUT-04. Require 12 through 128 characters including uppercase, lowercase, number and special character on password creation, change and reset. Store adaptive hashes only. Return generic authentication failures. Temporarily throttle after five failures within 15 minutes using account and IP controls with automatic recovery.
- FR-AUT-05. Allow users to edit their own name and mobile. Email and role cannot be edited. Require current password for a normal password change. Forgotten-password recovery uses a single-use email link expiring after 15 minutes.
- FR-AUT-06. Guests and Partners can deactivate themselves. Admins can deactivate or reactivate eligible Guests and Partners. Check for PENDING_PAYMENT, CONFIRMED or CHECKED_IN bookings belonging to the Guest or any hotel of the Partner. Block deactivation if any exist. Suspend only APPROVED hotels before deactivation. PENDING_APPROVAL, REJECTED and SUSPENDED hotels do not block it. Deny hotel approval or reactivation while the owner is deactivated. Prevent concurrent bookings from bypassing these checks. Preserve history. DEACTIVATED denies both login methods and revokes access. Admin reactivation restores ACTIVE access independently of hotel suspension.

## Verification and provisioning

- FR-AUT-10. After Guest or Partner form submission, send a registration OTP. Only successful verification in that registration flow creates the account and activates its password. Abandoned attempts cannot supply credentials for another registration. Open the Guest portal or the pending Partner status page as appropriate.
- FR-AUT-11. For registration and login, generate six decimal digits with a cryptographically secure generator. Store only a keyed hash of the code. Expire it at five minutes or after five failed verification attempts. Consume it atomically on success. Resending invalidates the previous code. Wait at least 60 seconds between sends and permit at most five requests per account in 15 minutes, using the registration email before account creation.
- FR-AUT-12. On delivery failure show a generic error and permit retries within the limits. Preserve account and booking data. Verified users may choose password login. Never bypass verification.
- FR-AUT-13. An existing Admin provides name and email for a new Admin. A single-use invitation link verifies that email and allows password setup. Complete activation before granting Admin access. The invitation is separate from routine login.
- FR-AUT-14. Seed one Admin, two Partners and five Guests with verified emails. Approve both seeded Partners. Permit demo password login without inbox access. Keep regular registration checks intact.

## Sessions

FR-AUT-07. Spring Security maintains server sessions with Secure, HttpOnly cookies and CSRF protection. Enforce both timeouts server-side, ending a session at the earlier limit.

| Role | Idle | Absolute |
|---|---|---|
| Guest | 30 minutes | 24 hours |
| Partner | 30 minutes | 12 hours |
| Admin | 15 minutes | 8 hours |

Allow concurrent sessions. Logout ends the current session. Password change, reset or deactivation ends all sessions. Session expiry never changes a booking or extends the ten-minute payment hold.

## Authorization matrix

FR-AUT-08. Protect routes and API operations. Public discovery is available without a session. All other permissions require the specified role, current account state, resource ownership and applicable business rules. Deny unlisted actions. A dash means no permission.

| Operation | Guest | Active Partner | Admin | System |
|---|---|---|---|---|
| View and edit profile, change password | Own | Own | Own | - |
| Deactivate subject to eligibility | Own | Own | Guest or Partner | - |
| Reactivate account | - | - | Guest or Partner | - |
| Create Admin, approve or reject Partner | - | - | Yes | - |
| Submit or resubmit hotel | - | Own | - | - |
| Approve, reject, suspend or reactivate hotel | - | - | Yes | - |
| Edit prices, rooms, inventory, descriptions and amenities | - | Own hotels | - | - |
| Add, remove or reorder hotel images after approval or during suspension | - | Own hotels | - | - |
| Edit other approved hotel fields | - | - | - | - |
| Manage cities, amenity catalog, coupons and commissions | - | - | Yes | - |
| Calendar, maintenance, arrivals, departures, room assignment, desk payments and checkout | - | Own hotels | - | - |
| Book, apply coupon, pay online, view trips, preview refund, cancel or change dates | Own | - | - | - |
| Review after checkout | Own booking once | - | - | - |
| Platform reports | - | - | Yes | - |
| Read notifications and mark one or all read | Own | Own | Own | - |
| Request normal scheduled job run | - | - | Development and demo only, audited | - |
| Expire holds, mark no-shows and dispatch notifications | - | - | - | Internal jobs |

For every request resolve ownership from stored relationships. Check nested IDs against the same hotel. Never rely on a client-supplied owner or role. Apply [suspension rules](../01-product/04-business-requirements.md) independently. Pending and rejected Partner exceptions are limited to FR-AUT-03. Admins cannot override bookings or perform desk work. Manual triggers run only normal SYSTEM eligibility checks under BR-JOB-02 and are disabled in production. Inbox links confer no additional permissions.

Apply [NFR-API-01](04-non-functional-requirements.md#operations-and-error-handling) to access failures. Under the [Problem Details mapping](../04-modules-and-api/03-api-standards-and-error-handling.md#problem-details), return HTTP 401 for missing or expired authentication and 403 for denied access. Do not expose another account's data or perform any mutation on denial.

## Audit and verification

FR-AUT-09. Record login successes and failures, password changes and resets, account decisions, hotel decisions, coupon and commission changes, inventory and price updates, booking and payment transitions, room assignments and maintenance blocks. Capture UTC time, actor type and identity where known, action, target and outcome. Every booking transition includes previous state, new state and trigger. Exclude passwords, OTPs, tokens, session identifiers and other credentials.

| Check | Expected result |
|---|---|
| Correct password before verification, then valid OTP | Password denied. OTP verifies email and grants only state-appropriate access. |
| Verified user chooses either method | Same portal and permissions for both methods. |
| Pending Partner submits hotel by direct API call | Denied even with verified email. |
| Partner substitutes another owner's room ID or Guest swaps booking ID | No access or mutation. |
| Admin attempts to change approved hotel address | Denied. |
| Password reset link replay or use at expiry | Denied. Successful reset invalidates previous sessions. |
| Deactivation during an active stay | Denied for both self-service and Admin actions. |
| Idle timeout while booking is pending | Session ends and original hold deadline remains unchanged. |
| Expired, replaced, consumed or exhausted OTP | Deny verification. Concurrent submissions can succeed only once. |
| Resend before 60 seconds or sixth request within 15 minutes | Do not send another code. |
| Abandoned registration or delivery failure | No usable registration password or verification bypass. |
| Replayed Admin invitation | Deny activation and password setup. |
| Seeded Admin uses password | Allow login without OTP when active. |
| Partner with only pending hotels and no active bookings deactivates | Allow deactivation. Deny hotel approval while owner is inactive. |

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 3 authentication and authorization |
| 0.2 | 2026-12-29 | Harish R | Round 3.1 verification, invitations, demo access and deactivation |
| 0.3 | 2026-12-29 | Harish R | Round 11 recipient isolation and environment-restricted job requests. |
| 0.4 | 2026-12-29 | Harish R | Round 12 shared API error and security requirements. |
| 0.5 | 2026-12-29 | Harish R | Round 14 Reference the shared Problem Details contract. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-30 | Harish R | Authorize the active owner to edit the hotel gallery. |
