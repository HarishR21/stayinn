# Backend architecture

| Field | Value |
|---|---|
| Doc ID | ARC-007 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [System](02-system-architecture.md), [data model](04-data-model-and-er-diagram.md), [state transitions](05-state-machines-and-concurrency.md) |

## One Spring Boot application

Use a modular monolith under `com.stayinn`. A booking changes inventory, coupon usage and audit history together. A single local transaction can protect them without coordinating independent deployments.

| Feature packages | Responsibilities |
|---|---|
| auth, user, partner | Account identity, authentication, sessions, partner approval and ownership |
| hotel, inventory | Cities, amenities, hotel approval, images, room catalog, nightly capacity, maintenance and provisional allocations |
| search, pricing, coupon | Matching, cheapest feasible quote, nightly prices, GST and coupon limits |
| booking, payment, refund | Booking creation, state transitions, changes, attempts, settlement and refund obligations |
| frontdesk, review | Arrival and departure commands, desk collection, rating publication |
| commission, reporting | Rate history, retained revenue, city and hotel report projections |
| notification, audit | Outbox, delivery attempts, inbox and immutable audit events |
| config, shared | Wiring and narrowly shared primitives for time, money, identifiers and errors |

## Package conventions

Use `controller`, `service`, `repository`, `entity`, `dto.request`, `dto.response`, `mapper`, `validator`, `exception` and `event` inside a feature as needed. Controllers authenticate the request context, validate DTOs and delegate. Services enforce authorization, rules and transaction boundaries. Repositories encapsulate database access. Keep persistence entities out of API responses. Expose feature operations through services. Keep business policies with their owning feature.

## Execution model

- Use Spring Data JPA for aggregate persistence and Spring JDBC for explicit locks, set-based reports and inventory queries. Use the same PostgreSQL transaction for cooperating writes. Do not let a stale JPA entity overwrite rows changed through JDBC.
- The booking service orchestrates availability, pricing and coupons. Search and creation call the same calculation logic. Creation revalidates under locks. The frontend never submits authoritative prices, ownership or payment state.
- Use an injectable clock for deterministic boundary tests. Production uses server time. Use BigDecimal and exact decimal database columns. Keep calendar dates distinct from event timestamps.
- Spring Scheduler invokes the same services as eligible interactive operations. Persist durable delivery work before commit. Keep external calls outside locking transactions.
- Use centralized exception mapping under NFR-API-01. Log correlation IDs and emit metrics without exposing credentials or customer details.
- Verify module rules in unit tests, MVC access through MockMvc, and contention and migrations against PostgreSQL Testcontainers. Test full browser flows with Playwright.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 package boundaries and transaction ownership. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
