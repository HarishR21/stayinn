# Identity and sessions

| Field | Value |
|---|---|
| Doc ID | EP-02 |
| Status | Approved |
| Version | 1.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep02-identity-and-sessions`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

A Guest can register, return and recover access. Protected account administration is available.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US02-01 Guest registration

As a Guest, I can create a verified account and sign out safely.

- **Start after** Harish R merges the verified US01-01 scaffold into `development` and creates the EP-02 branch from it (DEC-224).
- **Technical tasks** — Implement the Guest form, temporary registration, OTP delivery to local Mailpit, verification, scoped session, profile landing and logout. Include challenge cleanup and throttling.
- **Contracts** — API-AUT-01, API-AUT-02, API-AUT-03, API-AUT-04, API-AUT-08, API-AUT-09 and API-USR-01 for the read-only profile.
- **Registration choices** — DEC-225. Display +91 and accept exactly ten digits. Show an existing-account message for a duplicate email. The temporary registration lasts 15 minutes. Each code expires after five minutes or when the registration ends, whichever comes first.
- **Acceptance criteria** — AC-AUT-01, AC-NFR-03.
- **TC-US02-01** — Reject an invalid password and expired or replaced codes. Verify a single successful account and session under competing submissions. Sign out and deny access on refresh.

## US02-02 Secure sign in

As an Account holder, I can sign in again by OTP or verified password.

- **Start after** US02-01.
- **Technical tasks** — Connect both login methods to session rotation, route guards and server checks. Enforce idle and absolute limits, throttling, generic failures and audit logging.
- **Contracts** — API-AUT-01, API-AUT-05, API-AUT-06, API-AUT-07, API-AUT-08, API-AUT-09.
- **Acceptance criteria** — AC-AUT-02, AC-NFR-03, AC-NFR-07.
- **TC-US02-02** — Verify unverified email requires OTP. Test the fifth failure, send and expiry limits, logout and both session limits. Try a protected API with the wrong role.

## US02-03 Account recovery

As an Account holder, I can maintain my profile and recover access.

- **Start after** US02-02.
- **Technical tasks** — Implement profile editing, current-password change and single-use reset mail with session revocation. Keep verification independent.
- **Contracts** — API-USR-01, API-USR-02, API-USR-03, API-AUT-10, API-AUT-11.
- **Acceptance criteria** — AC-AUT-03.
- **TC-US02-03** — Update name and mobile, refuse an email or role change, expire a link at 15 minutes, reject reuse and invalidate both open sessions.

## US02-04 Account administration

As an Admin, I can invite another Admin and control eligible accounts.

- **Start after** US02-03.
- **Technical tasks** — Implement protected invitation and activation, eligible self-deactivation and Admin account controls. Use an isolated test Admin for verification until final seed. Extend eligibility checks as hotel and booking records arrive.
- **Contracts** — API-AUT-12, API-AUT-13, API-USR-04, API-USR-05, API-USR-06.
- **Acceptance criteria** — AC-AUT-04.
- **TC-US02-04** — Reject public Admin creation and replayed invitations. Revoke access after deactivation and require Admin reactivation. Recheck against live reservations in US06-02.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
| 1.1 | 2026-12-29 | Harish R | Use the local scaffold as the prerequisite for Guest registration. |
| 1.2 | 2026-12-29 | Harish R | Record Guest registration choices and bring forward read-only profile access. |
