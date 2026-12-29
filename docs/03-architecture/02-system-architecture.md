# System architecture

| Field | Value |
|---|---|
| Doc ID | ARC-002 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Technology](01-technology-baseline.md), [deployment](06-deployment-and-operations.md), [concurrency](05-state-machines-and-concurrency.md) |

## Runtime topology

One responsive application has three portals. The frontend and backend run in separate containers. A single Spring Boot process owns the business modules and scheduled jobs. PostgreSQL provides a transaction boundary for inventory, bookings, coupons, money records and the outbox.

```mermaid
flowchart TB
  browser["Guest, Partner and Admin browsers"] -->|HTTPS| edge["stayinn.harishr.tech (proposed)"]
  edge -->|Cloudflare Tunnel| tunnel["Existing host cloudflared service"]
  tunnel -->|Loopback| ui
  local["Local browser"] -->|Loopback| ui
  subgraph compose["Local Docker Compose"]
    ui["Frontend container: Angular static files and reverse proxy"]
    subgraph app["Backend container: Spring Boot"]
      api["Spring MVC, Security and OpenAPI"]
      core["Business modules"]
      jobs["Spring Scheduler and outbox worker"]
      api --> core
      jobs --> core
    end
    ui -->|API and Swagger paths| api
    core --> db[("PostgreSQL 17")]
    jobs --> db
    core --> media["MinIO for development"]
    jobs --> mail["Mailpit for development"]
  end
  core --> pay["Razorpay Test Mode"]
  browser -->|Test checkout| pay
  jobs -->|Hosted email| smtp["Gmail SMTP"]
  core -->|Hosted images| store["S3-compatible cloud storage"]
```

Development and hosted storage and email are alternatives selected by environment. Jenkins builds and tests versioned artifacts outside the request path. Only an operator starts deployment. A running tunnel service alone does not publish the application.

## Booking and payment

```mermaid
sequenceDiagram
    actor G as Guest
    participant UI as Angular
    participant API as Spring Boot
    participant DB as PostgreSQL
    participant P as Razorpay Test Mode
    participant W as Scheduler
    G->>UI: Choose rooms and accept quote
    UI->>API: Create booking with idempotency key
    API->>DB: Lock, verify, persist booking, allocation and history
    alt Inventory lost or quote changed
        DB-->>API: Roll back
        API-->>UI: Sold out or fresh quote
    else Eligible desk payment or zero balance
        DB-->>API: Commit confirmation and outbox
        API-->>UI: Confirmed
    else Online amount due
        DB-->>API: Commit pending hold and deadline
        API->>P: Create test order after commit
        API-->>UI: Booking reference, order and deadline
        UI->>P: Open test checkout
        UI->>API: Return payment evidence
        API->>P: Verify payment outcome
        API->>DB: Recheck deadline under lock and settle once
        W->>DB: Expire overdue holds and reconcile late outcomes
    end
    W->>DB: Claim committed notification deliveries when due
```

Failures never extend the ten-minute deadline. Confirmation, expiry and reconciliation share state guards. No-show processing and date-change holds use the same transaction services as interactive requests. See [job schedules](../02-requirements/02-business-rules.md#notifications-and-automation) and [external integrations](10-integration-architecture.md).

## Failure boundaries

A mail outage leaves the booking and inbox intact. Slow payment calls run outside inventory locks. A disconnected tunnel removes public reachability while the local stack can still operate. A stopped host prevents scheduled processing. On restart, reconcile overdue work against original deadlines before trusting stale state. Measure the availability target against the externally reachable service.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 component and booking flows. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
