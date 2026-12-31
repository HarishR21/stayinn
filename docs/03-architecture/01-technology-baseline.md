# Technology baseline

| Field | Value |
|---|---|
| Doc ID | ARC-001 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [System](02-system-architecture.md), [quality targets](../02-requirements/04-non-functional-requirements.md) |

## Technology choices

| Area | Baseline | Reason |
|---|---|---|
| Repository | One Git repository with backend, frontend, infrastructure, scripts and docs | Review a contract and its consumers together. |
| Server | Java 25 LTS, Spring Boot 4.x, Spring MVC, Maven Wrapper | One transaction boundary for reservations and settlement, with a reproducible build. |
| Access | Spring Security, Spring Session JDBC, PostgreSQL | Server-side revocation and persistent sessions without an additional cache service. |
| Data | PostgreSQL 17, Flyway, Spring Data JPA and Spring JDBC | Version schema changes and use explicit locks and relational reporting. |
| API | Jakarta Bean Validation, MapStruct, Lombok, springdoc OpenAPI and Swagger UI | Validate input, map DTOs and derive the public contract from controllers. |
| Web | Angular 22, TypeScript, standalone components, Angular Material, Tailwind CSS and custom components | Share forms, accessible controls and layout primitives across three responsive portals. |
| UI state | Signals, computed signals, feature services and RxJS | Keep local state close to screens and coordinate asynchronous requests. |
| Connections | Generated typed Angular clients, Spring Mail, Spring Scheduler, Actuator | Keep API types aligned and run email, timed tasks and diagnostics in the backend. |
| External services | Razorpay Test Mode, Mailpit locally, Gmail SMTP when hosted, local MinIO and compatible cloud storage | Exercise test payments and isolate file and mail providers behind server interfaces. |
| Delivery | Separate frontend and backend images, local Docker Compose, Jenkins only, manual deployment and Cloudflare Tunnel | Use the existing host and one public browser origin. |
| Tests | JUnit Jupiter, Mockito, MockMvc, Spring Boot Test, PostgreSQL Testcontainers, JaCoCo, Vitest, Playwright and k6 | Cover business rules, transactions, UI flows and load separately. |

## Version selection and verification

These are planning baselines. No application dependencies have been installed by this round. Pin reproducible versions in the scaffold after a clean build and tests.

- Start with Spring Boot 4.2.1, available in the local Maven cache. Check Java and Maven against [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html). The [Spring release note](https://spring.io/blog/2026/12/18/spring-cloud-2026-0-1-has-been-released/) identifies 4.2.1 as a release baseline. Select springdoc 3.2.1 as the first candidate from the [compatibility matrix](https://springdoc.org/). Use Boot dependency management where applicable. Compile MapStruct and Lombok together in CI.
- Local Node 24.18.0 and Angular CLI 22.3.1 are available. Target TypeScript 6.0.x and RxJS 7.x within the [Angular compatibility ranges](https://angular.dev/reference/versions). Match the Material major to Angular. Validate the [Angular client generator](https://openapi-generator.tech/docs/generators/typescript-angular/) against the pinned frontend build.
- Record exact plugin and generator versions, npm lockfile, Maven Wrapper and image digests with the scaffold. Verify migration startup, database sessions, exported OpenAPI, generated client compilation, image upload and test-mode integration before claiming compatibility.
- The [upstream MinIO repository](https://github.com/minio/minio) is archived. Keep MinIO private to development, verify the source and pin the build before use. Select the hosted S3-compatible provider separately. Do not expose the local object service through the tunnel.

## Repository layout at implementation

```text
backend/          Spring Boot sources, Maven Wrapper, Flyway migrations and Dockerfile
frontend/         Angular workspace, generated clients, proxy configuration and Dockerfile
infrastructure/   Deployment configuration, private service setup and environment overlays
scripts/          Repeatable contract generation, test and deployment checks
docs/             Decisions, specifications and handoffs
infrastructure/compose.yml      Base runtime topology
infrastructure/Jenkinsfile.dev  Jenkins pipeline entry point
infrastructure/ci.groovy        Shared pipeline helpers
infrastructure/deploy.ps1       Manual rollout and smoke tests
.env.example                    Safe placeholders for the ignored root .env
.gitignore        Excludes secrets and build output
README.md         Setup, test and run instructions
```

The scaffold will supply these runtime files. See [the deployment contract](06-deployment-and-operations.md).

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 technology choices and verification boundaries. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-31 | Harish R | Record DEC-287 and local configuration boundaries. |
