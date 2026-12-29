# Assumptions and open questions

| Field | Value |
|---|---|
| Doc ID | PRD-005 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Rules](../02-requirements/02-business-rules.md), [operations](../03-architecture/06-deployment-and-operations.md), [release data](../05-delivery/04-deliverables-and-seed-data.md) |

## Implemented in the plan

These interpretations apply where the master leaves details open. The full [decision history](../06-implementation/02-decisions-and-flows-log.md) identifies superseded entries. Discuss any incompatible finding before changing the flow.

| Area | Interpretation | Reference |
|---|---|---|
| Market | English web portals, India, INR and hotel-specific IANA time zones defaulting to Asia/Kolkata | DEC-002, DEC-022 |
| Ownership | One owner per hotel. A Partner may own multiple independently approved properties. | DEC-021, DEC-026 |
| Capacity | Check total, adult and child limits separately in each room. Permit a child-only room if an adult is elsewhere in the same booking. | BR-SRC-01 |
| Stay dates | Checkout by day 180 inclusive. Same-day creation closes at 22:00 local time. Checkout date consumes no night. | BR-BKG-01, BR-INV-01 |
| Inventory | Each room needs continuous feasibility for every night. Final numbers are assigned at check-in. | BR-INV-03 |
| Pricing | Compare complete GST-inclusive stays before coupons. Use pre-request sales and allocate discounts before calculating tax. | BR-SRC-02, BR-PRC-04 |
| Cancellation | Exactly 24 hours retains the first night. An unpaid charge creates a debt. Refund only collected excess. | BR-CAN-01, BR-REF-01 |
| Changes | One successful move preserves duration, rooms and occupants. Keep the original stay during top-up. | BR-CHG-01 to BR-CHG-03 |
| Operations | Check-in begins at noon and stops at 23:59. Early checkout uses the inclusive 11:00 boundary. Overdue rooms remain occupied. | BR-DSK-01 to BR-DSK-04 |
| Revenue | Distinguish occupied nights, retained charges and actual payments. Preserve the booking commission rate. | BR-RPT-01 to BR-RPT-03, BR-COM-02 |

## Outstanding implementation checks

| ID | Decision or evidence still needed | Resolve by |
|---|---|---|
| OQ-01 | Confirm compatible dependency and generator pins, private local MinIO build, HTTPS origin and available host ports. | US01-01 |
| OQ-02 | Confirm Windows agent access, image registry namespace, credential IDs, scan thresholds, retention and target configuration. Prove a pinned manual run. | US01-02 |
| OQ-03 | Validate draft API parameter names, zero-based paging and returned types against actual generated clients. | First affected contract in each story |
| OQ-04 | Prove whole-stay assignment under maintenance, competing holds, transfers and check-in choices. | US04-02, US06-02 and US08-01 |
| OQ-05 | Select a maintained hosted image provider. Verify SMTP, test payment, proposed hostname and tunnel readiness before public release. | Probe early, recheck in US11-01 |
| OQ-06 | Agree hotel distribution, room inventory examples, booking scenarios and specific demo email addresses within fixed master constraints. | US11-02 after implementation |

Harish R owns open choices. Record each resolution in the decision log and update affected documents. Keep credentials outside these records.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 document assumptions and remaining implementation checks. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
