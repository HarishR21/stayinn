# Security architecture

| Field | Value |
|---|---|
| Doc ID | ARC-008 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Account policies](../02-requirements/03-auth-and-rbac-matrix.md), [non-functional requirements](../02-requirements/04-non-functional-requirements.md) |

## Browser and API

- Present one HTTPS browser origin for Angular, API and documentation. Keep the local tunnel origin loopback-only. Set trusted proxy handling explicitly and reject untrusted forwarded host or scheme data. Prevent caching of authenticated responses.
- Spring Security maintains server sessions in PostgreSQL through Spring Session JDBC. Rotate session identity on authentication. Use Secure, HttpOnly session cookies and CSRF validation on state-changing browser operations. Supply the CSRF token separately to Angular and refresh it after login and logout. Test cookie behavior on the local development origin before deployment.
- Apply role, account state and resource ownership checks in backend services. Session records must support idle and absolute timeouts plus revocation across sessions. Guard Angular routes for navigation. Require authorization again for every linked resource, including notification targets.
- Publish API documentation while retaining endpoint authorization. Never expose administrative monitoring or manual job triggers on the public deployment. Do not embed secrets or live customer data in API examples.

## Sensitive operations

Verify account and email flows under REQ-003. Use adaptive password hashing, expiring single-use challenges and account and IP throttling. Do not put raw challenges or credentials into business outbox messages. Authenticate payment outcomes server-side before applying any state change. Preserve original booking ownership throughout retries, cancellations and date moves.

Use server-side file checks under NFR-UPL-01. Keep objects private and use generated keys. Only expose authorized images. Restrict credential access to the corresponding service. Validate inputs, encode rendered text including reviews, constrain CORS and apply security headers compatible with the approved test checkout.

## Verification

Use isolated test accounts to exercise denied access, expired sessions, CSRF, wrong hotel and booking ownership, replay handling and redaction. Check that a failed SMTP or payment call cannot bypass verification or release a committed booking incorrectly. Verify environment secrets, dependency scans and non-public operational endpoints before deployment.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 trust boundaries and session controls. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
