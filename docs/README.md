# StayInn — Project Documentation

| Field | Value |
|---|---|
| **Project** | StayInn (Hotel Booking Platform) |
| **Tech Direction** | Spring Boot modular monolith, Angular 22, PostgreSQL 17, Docker Compose and Jenkins |
| **Timeline** | 29 Dec 2026 – 31 Dec 2026 (evening submission) |
| **Source Baseline** | [requirements/hotel-booking-platform.md](./requirements/hotel-booking-platform.md) |
| **Status** | Approved planning baseline (`v1.0`) |
| **Last Updated** | 2026-12-29 |

---

## Documentation Structure

The 43 product, requirements, architecture, API and delivery documents in sections 01 through 05 form the approved v1.0 baseline. Approval covers the plan. [Implementation checks](01-product/05-assumptions-and-open-questions.md) remain open until verified. See [implementation status](06-implementation/01-implementation-status.md) for progress. The [working agreement](06-implementation/00-project-working-agreement.md) governs discussion, verification and one commit per planning round.

```text
docs/
├── README.md                                  # This index & documentation standards
├── requirements/
│   └── hotel-booking-platform.md              # Original source brief (kept untouched)
├── 01-product/
│   ├── 01-product-vision-and-scope.md         # Vision, goals, in-scope MVP, explicit exclusions
│   ├── 02-future-scope.md                     # Prioritized bonus & post-v1 roadmap
│   ├── 03-actors-and-responsibilities.md      # Actors, lifecycle rules & RACI
│   ├── 04-business-requirements.md            # BRD: business objectives, flows, commission model
│   ├── 05-assumptions-and-open-questions.md   # Assumptions log & open questions register
│   └── 06-glossary-and-domain-terminology.md
├── 02-requirements/
│   ├── 01-srs.md                              # Software Requirements Specification (FRs, use cases)
│   ├── 02-business-rules.md                   # Formal rule catalog + worked pricing/refund example
│   ├── 03-auth-and-rbac-matrix.md             # Auth flows, RBAC permission matrix & security rules
│   ├── 04-non-functional-requirements.md      # Performance, concurrency, security, money, timezone
│   ├── 05-use-cases-and-user-journeys.md
│   ├── 06-acceptance-criteria.md
│   └── 07-requirements-traceability-matrix.md
├── 03-architecture/
│   ├── 01-technology-baseline.md              # Spring Boot stack, DB, frontend, hosting & rationale
│   ├── 02-system-architecture.md              # Architecture diagrams, schedulers, Razorpay mock, mail
│   ├── 03-frontend-architecture.md            # UI structure, role routing, state & API integration
│   ├── 04-data-model-and-er-diagram.md        # Schema, ER diagram, inventory-per-night, migrations
│   ├── 05-state-machines-and-concurrency.md   # Booking state diagram, audit trail, locking strategy
│   ├── 06-deployment-and-operations.md        # Hosting topology, env vars, CI/CD, seed data, ops
│   ├── 07-backend-architecture.md
│   ├── 08-security-architecture.md
│   ├── 09-ui-ux-and-design-system.md
│   ├── 10-integration-architecture.md
│   └── decisions/                             # Architecture Decision Records (ADRs)
├── 04-modules-and-api/
│   ├── 01-module-breakdown.md                 # Backend & frontend module boundaries & contracts
│   ├── 02-api-specification.md                # REST conventions, errors, full endpoint catalog
│   ├── 03-api-standards-and-error-handling.md
│   └── modules/
├── 05-delivery/
│   ├── 01-delivery-roadmap.md                 # Day-by-day plan (Dec 29–31), cut-line & milestones
│   ├── 02-testing-and-qa-strategy.md          # Unit, integration and concurrency tests
│   ├── 03-risk-register.md                    # Risks, mitigations & de-scope order
│   ├── 04-deliverables-and-seed-data.md       # Application delivery and seed data
│   ├── 05-product-backlog.md
│   ├── 06-definition-of-done.md
│   └── epics/                                 # 11 epic files with detailed stories and test cases
├── 06-implementation/
│   ├── README.md                              # Codex context-bootstrap prompt & maintenance rules
│   ├── 00-project-working-agreement.md           # Project workflow and governance
│   ├── 01-implementation-status.md            # Live build status across modules, APIs, UI, tests
│   ├── 02-decisions-and-flows-log.md          # Fast-read log of locked decisions & core flows
│   ├── 03-error-and-resolution-log.md         # Errors encountered, root cause, fix & guardrail
│   └── 04-session-handoff-log.md              # Per-session Codex handoff summary
└── templates/
    ├── stayinn-logo-001.png                   # Original StayInn artwork
    └── doc-template.md                        # Standard document metadata & revision template
```

---

## Naming & ID Conventions

| Artifact | Convention | Example |
|---|---|---|
| Folders | `NN-kebab-case` (reading/lifecycle order) | `02-requirements/` |
| Documents | `NN-kebab-case.md` | `02-business-rules.md` |
| ADRs | `adr-NNN-kebab-case.md` | `adr-002-concurrency-and-locking.md` |
| Business Rules | `BR-<AREA>-NN` | `BR-AVL-01`, `BR-PRC-02`, `BR-CPN-03` |
| Functional Requirements | `FR-<MOD>-NN` | `FR-BKG-01`, `FR-PRT-04` |
| Non-Functional Requirements | `NFR-<CAT>-NN` | `NFR-CON-01`, `NFR-SEC-02` |
| Use Cases | `UC-NN` | `UC-01` |
| API Endpoints | `API-<MOD>-NN` | `API-BKG-01` |
| Architecture Decisions | `ADR-NNN` | `ADR-001` |
| Design/Scope Decisions | `DEC-NNN` | `DEC-001` |
| Risks | `RSK-NN` | `RSK-01` |
| Errors / Issues | `ERR-NNN` | `ERR-001` |
| Acceptance criteria | AC-<MOD>-NN | AC-BKG-01 |
| Epics | EP-NN | EP-01 |
| Epic branch (suggested) | `feature/epNN-epic-name` | `feature/ep01-foundation-and-local-runtime` |
| User stories | US<epic>-<story> | US01-01 |
| Test cases | TC-<story ID> or TC-<AREA>-NN | TC-US01-01, TC-AVL-03 |
| Sessions | SES-NNN | SES-001 |

## Document Status Values

- **Draft:** Being authored; contains `[TBD]` items awaiting decisions.
- **In Review:** Content complete; awaiting final confirmation.
- **Approved:** Locked baseline for implementation. Changes must be logged in Revision History and `06-implementation/02-decisions-and-flows-log.md`.

## Quick Navigation

- [Roadmap](05-delivery/01-delivery-roadmap.md), [story backlog](05-delivery/05-product-backlog.md) and [definition of done](05-delivery/06-definition-of-done.md)
- [Assumptions and open checks](01-product/05-assumptions-and-open-questions.md), [glossary](01-product/06-glossary-and-domain-terminology.md) and [traceability](02-requirements/07-requirements-traceability-matrix.md)
- [QA](05-delivery/02-testing-and-qa-strategy.md), [risks](05-delivery/03-risk-register.md) and [release dataset](05-delivery/04-deliverables-and-seed-data.md)
- [Design system and logo palette](03-architecture/09-ui-ux-and-design-system.md)
- [Module ownership](04-modules-and-api/01-module-breakdown.md), [endpoint catalog](04-modules-and-api/02-api-specification.md) and [API conventions](04-modules-and-api/03-api-standards-and-error-handling.md)
- [Technology baseline](03-architecture/01-technology-baseline.md) and [system diagram](03-architecture/02-system-architecture.md)
- [Data model and ER diagrams](03-architecture/04-data-model-and-er-diagram.md)
- [Local Compose, Jenkins and public routing plan](03-architecture/06-deployment-and-operations.md)

- **For Codex / implementation sessions:** Start at [06-implementation/README.md](./06-implementation/README.md).
- **For original requirements:** [requirements/hotel-booking-platform.md](./requirements/hotel-booking-platform.md).
- **For locked decisions summary:** [06-implementation/02-decisions-and-flows-log.md](./06-implementation/02-decisions-and-flows-log.md).
