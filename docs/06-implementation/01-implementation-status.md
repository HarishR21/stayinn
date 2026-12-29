# Implementation status

Updated 2026-12-29 | Planning baseline v1.0 approved | Application delivery due 31 December 2026 evening

| Area | Status | Next action |
|---|---|---|
| Round 1 product scope | Product documents approved | See DEC-021 through DEC-023 and SES-001 |
| Round 2 actors and onboarding | Decisions recorded | See DEC-024 through DEC-032 and PRD-004 |
| Round 3 identity and authorization | Round 3.1 decisions recorded | REQ-003, DEC-044 through DEC-050 |
| Round 4 catalog and inventory | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md), DEC-051 through DEC-066 |
| Round 5 search and discovery | Decisions recorded | [REQ-001](../02-requirements/01-srs.md), REQ-002, REQ-005 and REQ-006, DEC-067 through DEC-087 |
| Round 6 booking and inventory | Decisions recorded | [ARC-005](../03-architecture/05-state-machines-and-concurrency.md), DEC-088 through DEC-097 |
| Round 7 pricing, GST and coupons | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md), DEC-098 through DEC-108 |
| Round 8 payments and refunds | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#cancellation-and-refunds), DEC-109 through DEC-122 |
| Round 9 front desk and no-shows | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#front-desk-and-no-shows), DEC-123 through DEC-134 |
| Round 10 reviews and reports | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#reporting-and-settlement), DEC-135 through DEC-147 |
| Round 11 notifications and automation | Decisions recorded | [REQ-002](../02-requirements/02-business-rules.md#notifications-and-automation), DEC-148 through DEC-157 |
| Round 12 non-functional requirements | Targets recorded | [REQ-004](../02-requirements/04-non-functional-requirements.md), DEC-158 through DEC-169 |
| Round 13 technology and architecture | Design documented | [ARC-001](../03-architecture/01-technology-baseline.md) through ARC-008 plus ARC-010, DEC-170 through DEC-185 |
| Round 14 design, modules and APIs | Design and planned operations documented | [ARC-009](../03-architecture/09-ui-ux-and-design-system.md), [MOD-001](../04-modules-and-api/01-module-breakdown.md), [API-001](../04-modules-and-api/02-api-specification.md), [API-002](../04-modules-and-api/03-api-standards-and-error-handling.md), DEC-186 through DEC-202 |
| Round 15 delivery and planning review | Application plan documented | [DEL-001](../05-delivery/01-delivery-roadmap.md) through DEL-006, PRD-005, PRD-006, [REQ-007](../02-requirements/07-requirements-traceability-matrix.md), DEC-203 through DEC-218 |
| Final planning review | 43 planning documents approved at v1.0 | DEC-219, DEC-220 and SES-018. Harish R manages branch creation and merges. |
| [Project README](../../README.md) | Planning overview published in the repository | Replace proposed setup with verified commands and environment names in US01-01. Update tests and public URLs as available. |
| Backup and recovery | Deferred until features are complete | Verify restore before release under DEC-164 |
| Implementation scaffold | Planned only | Supply both Dockerfiles, infrastructure/compose.yml, Jenkinsfile.dev, ci.groovy, deploy.ps1 and client tooling with the app |
| Backend, API, web portals, tests, seed data and hosting | No implementation verified | Track by module and test as work proceeds |

## Implementation queue

**Next for discussion** is [US01-01 Project scaffold](../05-delivery/epics/01-foundation-and-local-runtime.md#us01-01-project-scaffold). Harish R will merge the planning branch into `development` and create the EP-01 branch. Use it for both US01-01 and US01-02, with separate commits. No application story has started. No deployment or environment changes are authorized by this planning record. Read the [backlog](../05-delivery/05-product-backlog.md) and [definition of done](../05-delivery/06-definition-of-done.md) before implementation.

| Stories | State | Evidence and next action |
|---|---|---|
| US01-01 | Planned | Confirm scaffold details and Docker Compose startup. TC-US01-01 has not run. |
| US01-02 through US11-02 | Planned | Track each story separately as work starts. Include branch, revision, tests, results, gaps and next step. |

**Schedule risk RSK-01** is high. Thirty unverified stories remain against the 31 December evening deadline. Report any forecast miss immediately. Complete each outcome before moving on.

## Checks during implementation

- See [PRD-005](../01-product/05-assumptions-and-open-questions.md) for open implementation checks. Confirm remaining dataset details in US11-02. Seed Chennai, Coimbatore and Bengaluru only after implementation.
- DEC-214 to DEC-216. Manual Jenkins start on any branch approves the pinned revision and target if checks pass. Developers can start local containers independently.

- DEC-194 through DEC-202. Check draft parameter names, page numbering and schemas against generated OpenAPI when scaffolding. Verify rendered contrast and accessibility once UI components exist.
- DEC-180. Verify a pinned local MinIO build and select a maintained compatible cloud store for hosted images.
- DEC-183 to DEC-185. Confirm the public hostname, local proxy port, agent Docker access and compatible dependency pins when scaffolding. No deployment or DNS changes yet.
- DEC-066. Design and test whole-stay feasibility under concurrent inventory updates, including front-desk choices.
- DEC-089 retains checkout by day 180. BR-BKG-01 interprets the 22:00 hotel-local cutoff as exclusive for same-day creation.
