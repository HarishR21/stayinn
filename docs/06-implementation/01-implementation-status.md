# Implementation status

Updated 2026-12-29 | Planning | Submission due 31 December 2026 evening

| Area | Status | Next action |
|---|---|---|
| Round 1 product scope | Decisions confirmed, product documents in draft | See DEC-021 through DEC-023 and SES-001 |
| Round 2 actors and onboarding | Decisions recorded | See DEC-024 through DEC-032 and PRD-004 |
| Round 3 identity and authorization | Round 3.1 decisions recorded | REQ-003 v0.2, DEC-044 through DEC-050 |
| Round 4 catalog and inventory | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md), DEC-051 through DEC-066 |
| Round 5 search and discovery | Decisions recorded | [REQ-001](../02-requirements/01-srs.md), REQ-002, REQ-005 and REQ-006, DEC-067 through DEC-087 |
| Round 6 booking and inventory | Awaiting discussion | Resolve date boundaries, overlap and hold behavior |
| Requirements, architecture, modules and delivery | Planned in [index](../README.md) | Specify in subsequent rounds |
| Backend, API, web portals, tests, seed data and hosting | No implementation verified | Track by module and test as work proceeds |

## Pending review before implementation

- DEC-054. Select local MinIO or a free cloud object store and define hosted persistence and upload limits in architecture planning.
- DEC-066. Design and test whole-stay feasibility under concurrent inventory updates, including front-desk choices.
- Section 02 A.1, DEC-014. Clarify the 180-day boundary and same-day cutoff.
- Section 02 E.1-2, DEC-017. Exactly 24 hours falls within the first-night charge rule. Align pay-at-hotel wording.
- Sections 01 and 02 B/F, DEC-018/019. Resolve standard check-in and early departures. Enforce deadlines even between scheduler runs.
- Section 03, DEC-018/020. Reconcile demo job triggers with admin permissions.
