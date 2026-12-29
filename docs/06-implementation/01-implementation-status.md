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
| [Project README](../../README.md) | Local setup and tests documented | Add public URLs after release verification. |
| Backup and recovery | Deferred until features are complete | Verify restore before release under DEC-164 |
| Implementation scaffold | Local stack verified | Jenkins verification files present. Complete rollout and rollback in US01-02. |
| Business modules, portals, seed and hosting | Pending | See the backlog for feature order. |

## Implementation queue

**Next for discussion** is [US02-01 Guest registration](../05-delivery/epics/02-identity-and-sessions.md#us02-01-guest-registration). Harish R will merge the current scaffold branch into `development` and create `feature/ep02-identity-and-sessions` from it. Verify the branch and scaffold before editing. EP-01 remains partially complete under DEC-224.

| Stories | State | Evidence and next action |
|---|---|---|
| US01-01 | Done | TC-US01-01 passed. See SES-019 and verification below. |
| US02-01 through US10-02 | Planned | Start with Guest registration and follow the backlog in order. |
| US01-02 | Deferred | Resume from updated development after EP-10. OQ-02 and TC-US01-02 remain open. |
| US11-01 and US11-02 | Planned | Start release rehearsal after verified deployment is merged. |

**Schedule risk RSK-01** is high. Twenty-nine unverified stories remain against the 31 December evening deadline. Report any forecast miss immediately. Complete each outcome before moving on.

## US01-01 verification · Harish R · 2026-12-29

Branch `feature/ep01-foundation-and-local-runtime`. Tasks T01–T08 through 23d89fe cover the runtime and tests. T09 at 89e5905 adds verification scripts. Commands and external configuration are documented in [README](../../README.md).

- **TC-US01-01 / AC-OPS-01** — Docker Compose v5.8.1 with external settings, empty PostgreSQL 17 volume, then a clean git archive of 23d89fe built with Compose. Stop and up --wait preserved Flyway V1 checksum -584935514 and installation timestamp. All five services healthy. MinIO mc anonymous get confirmed private bucket access. Only HTTPS 8443 and Mailpit 8025 bind to loopback.
- **AC-NFR-04 / AC-NFR-06** — backend/mvnw.cmd -B -ntp verify passed five BackendApplicationTests with PostgreSQL Testcontainers. migrationRerunPreservesJdbcSession verified a populated rerun. validationAndServerErrorsAreSafe, csrfRequired and unknownApiReturnsJson covered 400, 500, 403 and 404. Correlation IDs appeared in ECS logs and matched response headers and bodies. Internal metrics returned 200 and the proxy denied access. Monetary snapshots, hotel deadlines, job history and business audits await the owning features.
- **API-DOC-01 / API-DOC-02** — exportContract produced OpenAPI 3.1. npm run api:generate and api:check passed with OpenAPI Generator 7.17.0. No domain operations yet. Verify OQ-03 as operations arrive. Frontend build and two app.spec.ts tests passed. Playwright e2e/scaffold.spec.ts passed four Chromium tests including keyboard focus, 360/768/1440 widths, /about reload, Swagger, JSON errors and blocked metrics. Reviewed desktop and mobile renders. Full accessibility and cross-browser coverage remain release checks.
- **OQ-01** — Java 25, Boot 4.2.1, springdoc 3.2.1, Angular 22.3.4, Material 22.3.5 and Node 24 verified for this scope. See image digests in both Dockerfiles and infrastructure/compose.yml. Use the isolated Bitnami legacy MinIO 2025.5.24 build only for development. Hosted storage and external integration tests remain pending.
- **OQ-02** — infrastructure/deploy.ps1 -SmokeOnly passed all four routes. No Jenkins, registry, rollout, tunnel, DNS or rollback exercise. Discuss the trusted pipeline source, agent, access, target, retention and scan settings before editing US01-02.

## Checks during implementation

- See [PRD-005](../01-product/05-assumptions-and-open-questions.md) for open implementation checks. Confirm remaining dataset details in US11-02. Seed Chennai, Coimbatore and Bengaluru only after implementation.
- DEC-214 to DEC-216. Manual Jenkins start on any branch approves the pinned revision and target if checks pass. Developers can start local containers independently.

- DEC-194 through DEC-202. Check draft parameter names, page numbering and schemas against generated OpenAPI as business endpoints arrive. Verify rendered contrast and accessibility once UI components exist.
- DEC-180. Select a maintained compatible cloud store for hosted images.
- DEC-183 to DEC-185. Confirm the public hostname, hosted proxy port and Jenkins agent Docker access. No deployment or DNS changes yet.
- DEC-066. Design and test whole-stay feasibility under concurrent inventory updates, including front-desk choices.
- DEC-089 retains checkout by day 180. BR-BKG-01 interprets the 22:00 hotel-local cutoff as exclusive for same-day creation.
