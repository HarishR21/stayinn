# Partner and hotel onboarding

| Field | Value |
|---|---|
| Doc ID | EP-03 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-30 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep03-partner-and-hotel-onboarding`

Harish R creates the branch from `development` and merges it back after every story below is complete, verified and committed. Continue on the same branch across story conversations.

## Delivery outcome

A verified Partner can submit a valid property and obtain an independent decision.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US03-01 Partner approval

As a Partner, I can register and obtain an independent account decision.

- **Start after** US02-04.
- **Technical tasks** — Extend verified registration with business name, restricted status page and Admin queue. Support reasoned rejection, correction, resubmission and approval. Commit notification events with decisions.
- **Contracts** — API-AUT-02, API-AUT-03, API-AUT-04, API-PRT-01, API-PRT-02, API-PRT-03, API-PRT-04, API-PRT-05.
- **Acceptance criteria** — AC-PRT-01.
- **TC-US03-01** — Deny hotel submission while pending. Refuse rejection without a reason. Correct and approve, then sign in to an empty owned hotel list.

## US03-02 City and amenity catalogs

As an Admin, I can maintain valid Indian destinations and scoped amenities.

- **Start after** US03-01.
- **Technical tasks** — Deliver catalog forms, lists and validation. Restrict mutations to Admins and expose active city lookup. Enforce dependent hotel restrictions with US03-03.
- **Contracts** — API-CAT-01, API-CAT-02, API-CAT-03, API-CAT-04, API-CAT-05, API-CAT-06, API-CAT-07.
- **Acceptance criteria** — AC-CAT-01.
- **TC-US03-02** — Add a city and amenity, reject a case-only duplicate and invalid scope. Verify inactive cities disappear and cross-role writes fail.

## US03-03 Hotel submission and review

As a Partner, I can submit a complete listing and receive a hotel decision.

- **Start after** US03-02.
- **Technical tasks** — Submit profile, images, one or more types and numbered rooms atomically. Initialize nightly stock. Provide Admin review, rejection with reason, corrected resubmission, approval and scoped previews.
- **Contracts** — API-HTL-01, API-HTL-02, API-HTL-03, API-HTL-04, API-HTL-05, API-HTL-06, API-HTL-10.
- **Acceptance criteria** — AC-HTL-01, AC-NFR-05, AC-BKG-01.
- **TC-US03-03** — Refuse missing images or empty types without leaving a draft. Submit a valid hotel, reject it, correct it and approve it. Verify approval of one listing has no effect on another.

## US03-04 Hotel controls

As a Partner, I can switch between owned hotels and update permitted fields.

- **Start after** US03-03.
- **Technical tasks** — Build a hotel switcher, description, amenity and hotel photo editing, Admin suspension and reactivation. Centralize sales eligibility and account dependencies.
- **Contracts** — API-HTL-02, API-HTL-03, API-HTL-07, API-HTL-08, API-HTL-09, API-HTL-10.
- **Acceptance criteria** — AC-HTL-02, AC-AUT-04.
- **TC-US03-04** — Switch hotels without data leakage. Deny approved identity changes for everyone. Allow owner photo additions and removals, deny Admin photo changes. Block suspension bypass and approval for a deactivated owner. Retest existing stays in US07-03.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
| 1.1 | 2026-12-30 | Harish R | Include owner hotel gallery controls in US03-04. |
