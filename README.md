<p align="center">
  <img src="docs/templates/stayinn-logo-001.png" width="420" alt="StayInn — Find your place. Feel at home.">
</p>

# StayInn

StayInn is a hotel booking platform for India. Guests compare stays and book rooms, hotel partners manage inventory and the front desk, and platform admins approve listings and monitor revenue.

**Current status — planning baseline approved, implementation pending.** This repository contains the requirements, design and delivery plan. The application, Docker configuration, Jenkins pipeline and automated tests have yet to be built. No public deployment is available.

[Documentation index](docs/README.md) · [Product backlog](docs/05-delivery/05-product-backlog.md) · [Implementation status](docs/06-implementation/01-implementation-status.md)

## Planned experience

| Role | What the application will support |
|---|---|
| Guest | Search by city, dates and guests per room. Compare GST-inclusive totals, apply a coupon, book, pay in test mode or at the hotel when eligible, manage trips and review completed stays. |
| Hotel Partner | Submit properties, manage room types and physical rooms, set nightly rates, block maintenance dates, view 30 days of availability and handle arrivals and departures. |
| Platform Admin | Approve Partners and hotels, manage cities, amenities, coupons and commission, and report on occupancy, ADR, RevPAR, cancellations, no-shows and city revenue. |

The central booking rule is that **every requested room must be available for the entire stay**. Two Guests competing for the last room must produce exactly one successful booking. The other Guest receives a clear sold-out response. The [transaction design](docs/03-architecture/05-state-machines-and-concurrency.md) explains how inventory, coupon use and booking history stay consistent.

## Architecture

The planned system uses two application containers behind one browser origin. The frontend serves Angular and proxies API requests to a single Spring Boot backend. PostgreSQL stores business records and sessions. Keeping the booking modules together allows inventory, coupon and audit updates to commit in one database transaction.

| Layer | Technology |
|---|---|
| Web | Angular 22, TypeScript, Angular Material, Tailwind CSS and generated API clients |
| Backend | Java 25, Spring Boot 4, Spring Security, Spring Scheduler and Maven Wrapper |
| Data | PostgreSQL 17, Flyway, Spring Data JPA and JDBC |
| Integrations | Razorpay Test Mode, Mailpit for local email and private S3-compatible image storage |
| Delivery | Docker Compose, Jenkins and Cloudflare Tunnel for public HTTPS |

See the [system diagram](docs/03-architecture/02-system-architecture.md), [technology baseline](docs/03-architecture/01-technology-baseline.md) and [data model](docs/03-architecture/04-data-model-and-er-diagram.md).

## Local setup

**Available after [US01-01](docs/05-delivery/epics/01-foundation-and-local-runtime.md#us01-01-project-scaffold).** The commands below describe the planned PowerShell workflow. The referenced Compose file does not exist yet.

1. Install Git and Docker Desktop with Linux containers and Docker Compose. Open PowerShell at the repository root.
2. Copy the planned `infrastructure/.env.example` to a private location outside the repository. Fill in the local settings and configure the trusted local HTTPS origin.
3. Set `STAYINN_ENV_FILE` to that file's absolute path, then start the local stack. Jenkins and Cloudflare Tunnel are unnecessary for local development.

```powershell
$env:STAYINN_ENV_FILE = "C:\path\to\stayinn-local.env"
docker compose --project-name stayinn-local --env-file "$env:STAYINN_ENV_FILE" -f infrastructure/compose.yml --profile development up --build --wait
docker compose --project-name stayinn-local --env-file "$env:STAYINN_ENV_FILE" -f infrastructure/compose.yml --profile development ps
```

Open the configured local origin. Check the landing page, `/swagger-ui.html` and `/v3/api-docs`. To stop the containers while preserving their data, run the following from the same shell.

```powershell
docker compose --project-name stayinn-local --env-file "$env:STAYINN_ENV_FILE" -f infrastructure/compose.yml --profile development stop
```

### Configuration

The scaffold will define the application variable names and defaults. Keep credentials outside Git, images, logs and browser bundles.

| Group | Required settings |
|---|---|
| Runtime and database | Active profile, browser origin, database URL, username and password |
| Authentication and mail | OTP hashing secret, local Mailpit or hosted SMTP configuration |
| Payments and images | Razorpay test credentials, storage endpoint, bucket, region and credentials |
| Final seed | Demo passwords supplied through the environment after feature completion |

## API and tests

Browse the [planned API catalog](docs/04-modules-and-api/02-api-specification.md) and [error conventions](docs/04-modules-and-api/03-api-standards-and-error-handling.md). Business endpoints use `/api/v1`. The hosted app will expose Swagger UI and OpenAPI JSON while enforcing access checks on protected operations.

No test commands are executable in this revision. The scaffold will supply the Maven Wrapper and frontend scripts. The [QA strategy](docs/05-delivery/02-testing-and-qa-strategy.md) defines the required checks.

- Run focused unit and integration tests for each feature. Verify pricing, GST, coupons, refunds and time boundaries.
- Use independent PostgreSQL transactions for last-room and last-coupon races. Inspect the committed records after both requests finish.
- Exercise Guest, Partner and Admin journeys in Playwright. Run accessibility, performance and recovery checks before release.

## Delivery and known gaps

One implementation conversation covers one [user story](docs/05-delivery/05-product-backlog.md). Each completed story must leave a runnable application and preserve earlier workflows. See the [definition of done](docs/05-delivery/06-definition-of-done.md) and [traceability matrix](docs/02-requirements/07-requirements-traceability-matrix.md).

Harish R creates one branch per epic from `development`. Commit each verified story on that branch. Harish R merges it into `development` after all the epic's stories are complete and committed. Use `main` for releases and `fix/*` for corrections. The planned [Jenkins pipeline](docs/03-architecture/06-deployment-and-operations.md) starts manually from any branch. Starting the run approves deployment of the selected commit to the selected target only if all checks pass.

| State | Scope |
|---|---|
| Documented | Product scope, business rules, access matrix, architecture, API catalog, 11 epics and 30 stories |
| In progress | No implementation story has started |
| Pending | All application features, executable infrastructure, tested setup, final seed data and public hosting |

The delivery target is **31 December 2026 evening, India time**. The [risk register](docs/05-delivery/03-risk-register.md) flags the schedule. Dependency versions, hosting and storage still need verification. The [final dataset](docs/05-delivery/04-deliverables-and-seed-data.md) will cover Chennai, Coimbatore and Bengaluru. Use isolated fixtures for development until then.

## Project references

- [Master requirements](docs/requirements/hotel-booking-platform.md) govern the project and must remain unchanged.
- [Business rules and worked pricing example](docs/02-requirements/02-business-rules.md) define calculation and lifecycle behavior.
- [Assumptions and open questions](docs/01-product/05-assumptions-and-open-questions.md) track decisions pending implementation.
- [Implementation session guide](docs/06-implementation/README.md) explains how to resume from the latest verified work.

**Author** — Harish R
