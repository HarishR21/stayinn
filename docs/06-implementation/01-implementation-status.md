# Implementation status

Updated 2026-12-29 | Planning | Application delivery due 31 December 2026 evening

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
| Round 9 front desk and no-shows | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#front-desk-and-no-shows), DEC-123 through DEC-134 |
| Round 10 reviews and reports | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#reporting-and-settlement), DEC-135 through DEC-147 |
| Round 11 notifications and automation | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#notifications-and-automation), DEC-148 through DEC-157 |
| Round 12 non-functional requirements | Targets recorded | [REQ-004](../02-requirements/04-non-functional-requirements.md), DEC-158 through DEC-169 |
| Round 13 technology and architecture | Awaiting discussion | Choose stack, architecture, storage and hosting for application features |
| Backup and recovery | Deferred until features are complete | Verify restore before release under DEC-164 |
| Requirements, architecture, modules and delivery | Planned in [index](../README.md) | Specify in subsequent rounds |
| Backend, API, web portals, tests, seed data and hosting | No implementation verified | Track by module and test as work proceeds |

## Pending review before implementation

- DEC-054. Select local MinIO or a free cloud object store and define hosted persistence. Image limits are set by DEC-165.
- DEC-066. Design and test whole-stay feasibility under concurrent inventory updates, including front-desk choices.
- DEC-089 retains checkout by day 180. BR-BKG-01 interprets the 22:00 hotel-local cutoff as exclusive for same-day creation.
