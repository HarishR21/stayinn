# Data model and ER diagram

| Field | Value |
|---|---|
| Doc ID | ARC-004 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Business rules](../02-requirements/02-business-rules.md), [locking](05-state-machines-and-concurrency.md) |

## Logical relationships

PostgreSQL 17 is the source of record. The diagrams group relationships by workflow. Names are logical until Flyway migrations are written. Repeated entities denote the same records. Preserve internal relational keys. Give each independently addressable resource a unique, stable public UUID. Keep the booking reference separately unique under FR-BKG-04 and [DEC-197](../04-modules-and-api/03-api-standards-and-error-handling.md).

```mermaid
erDiagram
    ACCOUNT ||--o| PARTNER_PROFILE : registers
    PARTNER_PROFILE ||--o{ HOTEL : owns
    CITY ||--o{ HOTEL : contains
    HOTEL ||--o{ HOTEL_DECISION : receives
    HOTEL ||--o{ COMMISSION_HISTORY : configures
    HOTEL ||--|{ ROOM_TYPE : offers
    ROOM_TYPE ||--|{ ROOM : contains
    ROOM ||--o{ MAINTENANCE_BLOCK : blocks
    ROOM_TYPE ||--o{ INVENTORY_NIGHT : tracks
    ROOM_TYPE ||--o{ PRICE_OVERRIDE : prices
    HOTEL }o--o{ AMENITY : provides
    ROOM_TYPE }o--o{ AMENITY : includes
    HOTEL ||--|{ HOTEL_IMAGE : displays
    ROOM_TYPE ||--o{ ROOM_TYPE_IMAGE : displays
    INVENTORY_NIGHT {
        bigint room_type_id PK,FK
        date stay_date PK
        int total
        int blocked
        int held
        int sold
    }
```

```mermaid
erDiagram
    ACCOUNT ||--o{ BOOKING : books
    HOTEL ||--o{ BOOKING : hosts
    BOOKING ||--|{ BOOKING_ROOM : requests
    ROOM_TYPE ||--o{ BOOKING_ROOM : selects
    BOOKING_ROOM ||--|{ BOOKING_NIGHT : prices
    BOOKING_ROOM ||--o{ ROOM_ALLOCATION : requires
    ROOM ||--o{ ROOM_ALLOCATION : covers
    BOOKING ||--|{ BOOKING_EVENT : records
    BOOKING ||--o{ DATE_CHANGE : attempts
    BOOKING ||--o| COUPON_USE : applies
    COUPON ||--o{ COUPON_USE : limits
    BOOKING ||--o{ PAYMENT : receives
    PAYMENT ||--o{ REFUND : returns
    BOOKING ||--o| REVIEW : permits
    BOOKING {
        bigint id PK
        uuid public_id UK
        string public_reference UK
        bigint guest_id FK
        bigint hotel_id FK
        date check_in
        date check_out
        string status
        timestamptz hold_expires_at
        decimal commission_rate
    }
```

## Integrity and history

| Records | Required data and constraints |
|---|---|
| Account and access | Unique normalized email, password hash, role, activation and verification state. Store partner approval history, expiring authentication challenges and JDBC sessions separately. |
| Property catalog | One owner per hotel. Unique city and state pair, room type name per hotel and physical number per hotel. Persist adult, child and total capacities. Use junction tables for amenities and object keys for images. |
| Nightly controls | Unique override and inventory row per type and local date. Maintain distinct room blocks and half-open schedules. Count active physical rooms and enforce nonnegative counters with blocked + held + sold at most total. Derive free. Preserve historical counts. |
| Booking | Unique public reference and unique Guest plus creation key with request identity for safe replay. Store primary details, method, original commission rate, accepted totals, hold deadline and state. Enforce one hotel, one to four requested rooms and one to 30 nights. |
| Booking room and night | One requested room per position, including type, occupants and capacity snapshot. Version each room's nightly amounts by accepted stay revision and local date. Keep inputs, ordered adjustments, allocated discount, net, GST and total. |
| Allocations and moves | Store provisional and actual room assignments, covered dates and release history. Track change attempts independently with proposed dates, difference, hold deadline and outcome. Allow one successful change. Keep the original revision until the switch commits. |
| State and audit | Append before and after states with UTC time, actor identity, role and trigger. Preserve actual arrival and departure times and the early refund decision. Store administrative changes separately from diagnostic logs. |
| Coupon | Unique case-insensitive code, saved terms, reservation or consumption state per booking. Guard total and per-Guest limits under the coupon lock. Preserve consumed uses through date changes. |
| Payment and refund | Separate attempts, gateway and internal references, amounts and status history. Link refunds to source payments. Deduplicate external events and keep desk receivables distinct from collected amounts. |
| Review and reports | Unique booking on review with integer rating 1 to 5. Aggregate published ratings. Derive reports from historical inventory, actual stays and retained pre-tax charges without duplicating revenue across payment attempts. |
| Delivery | Outbox event, per-recipient channel delivery, retry state and inbox read timestamp. Enforce unique event, recipient and channel. Track scheduled job outcomes and manual trigger audits. |

## Availability example

For one Deluxe night with 10 active rooms, 2 blocked, 2 held and 5 sold, free is 1. The pricing ratio is 5 divided by 8. For a three-night request lock all affected rows and room schedules. Each night must have enough free rooms and the full stay must fit simultaneously with existing commitments. Only then update holds, allocations, booking, audit and coupon effects in one transaction. See ARC-005 for races and retries.

## Migrations and queries

Use Flyway versioned migrations. Separate schema migrations from repeatable environment-specific fixtures. Use exact numeric money columns, local DATE values for stays and UTC instants for events. Index city and approval search, type and night lookups, guest and hotel intervals, deadline and state queues, arrival and departure searches, coupon use by Guest and due outbox deliveries. Verify indexes against the actual PostgreSQL query plans during implementation.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 logical schema and nightly storage. |
| 0.2 | 2026-12-29 | Harish R | Round 14 Distinguish public UUIDs, booking references and internal keys. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
