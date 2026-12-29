# Implementation status

Updated 2026-12-29 | Planning | Submission due 31 December 2026 evening

| Area | Status | Next action |
|---|---|---|
| Round 1 product scope | Decisions confirmed, product documents in draft | See DEC-021 through DEC-023 and SES-001 |
| Round 2 actors and onboarding | Decisions recorded | See DEC-024 through DEC-032 and PRD-004 |
| Round 3 identity and authorization | Round 3.1 decisions recorded | REQ-003 v0.2, DEC-044 through DEC-050 |
| Round 4 catalog and inventory | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md), DEC-051 through DEC-066 |
| Round 5 search and discovery | Decisions recorded | [REQ-001](../02-requirements/01-srs.md), REQ-002, REQ-005 and REQ-006, DEC-067 through DEC-087 |
| Round 6 booking and inventory | Decisions recorded | [ARC-005](../03-architecture/05-state-machines-and-concurrency.md), DEC-088 through DEC-097 |
| Round 7 pricing, GST and coupons | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md), DEC-098 through DEC-108 |
| Round 8 payments and refunds | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#cancellation-and-refunds), DEC-109 through DEC-122 |
| Round 9 front desk and no-shows | Awaiting discussion | Arrival, departure, unpaid desk balance and operational cutoffs |
| Requirements, architecture, modules and delivery | Planned in [index](../README.md) | Specify in subsequent rounds |
| Backend, API, web portals, tests, seed data and hosting | No implementation verified | Track by module and test as work proceeds |

## Pending review before implementation

- DEC-119 and DEC-121. Clarify whether an unpaid Pay at Hotel price increase is collected online during the move or added to the desk balance. Duration stays fixed.
- DEC-054. Select local MinIO or a free cloud object store and define hosted persistence and upload limits in architecture planning.
- DEC-066. Design and test whole-stay feasibility under concurrent inventory updates, including front-desk choices.
- DEC-089 retains checkout by day 180. BR-BKG-01 interprets the 22:00 hotel-local cutoff as exclusive for same-day creation.
- Sections 01 and 02 B/F, DEC-018/019. Resolve standard check-in and early departures. Enforce deadlines even between scheduler runs.
- Section 03, DEC-018/020. Reconcile demo job triggers with admin permissions.
