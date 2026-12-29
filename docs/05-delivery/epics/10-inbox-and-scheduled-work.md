# Inbox and scheduled work

| Field | Value |
|---|---|
| Doc ID | EP-10 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep10-inbox-and-scheduled-work`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

Recipients can follow events while workers safely catch up after outages.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US10-01 Notification center

As an Account holder, I can read only my notifications and follow permitted links.

- **Start after** US09-03.
- **Technical tasks** — Finish the bell, polling, inbox paging, read actions and authorized links. Reconcile the 18 event rows against the outbox and email delivery built alongside producers.
- **Contracts** — API-NTF-01, API-NTF-02, API-NTF-03.
- **Acceptance criteria** — AC-NTF-01, AC-NTF-02, AC-NTF-03, AC-NTF-04.
- **TC-US10-01** — Check every recipient and channel, rollback, read isolation and the three retry intervals. A failed email leaves the booking and inbox intact.

## US10-02 Scheduled work controls

As an Admin in private development or demo, I can request an eligible sweep without forcing any booking change.

- **Start after** US10-01.
- **Technical tasks** — Verify all seven schedules, worker claims, run history, restart recovery and cleanup. Expose audited Admin sweeps only in private development and demo.
- **Contracts** — API-JOB-01.
- **Acceptance criteria** — AC-JOB-01, AC-JOB-02, AC-JOB-03, AC-NFR-06, AC-NFR-07.
- **TC-US10-02** — Run two workers, retry a failed sweep and inspect SYSTEM attribution. Reject altered time and targeted commands. Confirm the public route and operation are absent.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
