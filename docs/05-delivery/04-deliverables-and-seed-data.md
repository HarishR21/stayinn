# Application deliverables and seed data

| Field | Value |
|---|---|
| Doc ID | DEL-004 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Operations](../03-architecture/06-deployment-and-operations.md), [verification](02-testing-and-qa-strategy.md), [open choices](../01-product/05-assumptions-and-open-questions.md) |

## Sequence

Prepare the release dataset in US11-02 after full feature implementation. Agree the remaining dataset choices at that stage. During feature work use isolated, disposable test fixtures and records created through normal workflows. Keep demo accounts and final booking history out of schema migrations and ordinary startup.

## Required release dataset

| Item | Fixed expectation | Verify on the running application |
|---|---|---|
| Cities | Chennai and Coimbatore in Tamil Nadu, Bengaluru in Karnataka | Exactly three seed cities. Search by city and state and inspect available hotels. |
| Hotels | At least ten hotels with three room types each | Verify approved, searchable listings with valid property images, ownership, capacities, nightly prices and physical inventory. |
| Accounts | One Admin, two approved Partners and five Guests, all email verified | Each demo account can sign in by password. Cross-hotel and cross-Guest access is denied. |
| Coupons | Three coupons | Verify the configured eligibility and limits using booking preview and creation. |
| Booking history | Two months of past and future bookings under master section 04 | Verify both directions relative to the load date with valid local dates, transitions, payments, room commitments and reports. |
| Scheduler examples | Time-relative holds near expiry and overdue confirmed arrivals in controlled scenarios | Verify normal deadlines and one SYSTEM effect per record. No alternative clock or forced state endpoint. |

The final count and distribution beyond the minimum, room type names, prices, inventory mix, detailed booking scenarios and exact demo email addresses remain for the final seed discussion. Use predictable demo email addresses and supply passwords through environment variables. Never commit real credentials. The release data must satisfy every master minimum regardless of those choices.

Use a deliberate, repeatable load operation with stable record identities and validated relationships. Refuse to overwrite existing business changes. Verify repeat execution and restart against counts, unique references, historical totals and inventory. Keep load-test data and temporary accounts separate. Avoid sending test notifications to real recipients.

## Application handover checklist

- [ ] Record the exact release commit, deployment target, image pair and successful Jenkins run. Verify an external HTTPS request to the app, Swagger UI and OpenAPI JSON. The proposed hostname remains pending until tested.
- [ ] Verify the final dataset with the table above and run the three-role smoke journeys. Supply access for one Admin, one Partner and two Guests privately. Never include passwords in a tracked checklist.
- [ ] Verify local startup from a clean checkout with Docker Compose and external configuration, migrations, API routes and persistence after restart. Confirm private services and job triggers stay private.
- [ ] Include source, versioned migrations, both Dockerfiles, Compose configuration, Jenkinsfile, helper scripts, tests and the generated Angular client. Verify repository access separately before sharing.
- [ ] Complete the repository README with prerequisites, setup, safe environment variable examples, local and hosted operation, tests, architecture, assumptions, known issues and links to planning documents.
- [ ] Record completed, partial and outstanding work with test evidence in [implementation status](../06-implementation/01-implementation-status.md). Verify the post-feature restore exercise before release.

This checklist tracks the application and source. Harish R manages assessment material separately.

## US11-03 Automated demo seeding

DEC-286 supersedes DEC-224 only for local US11-03 on feature/ep11-seeder-and-release-verification. US01-02 remains mandatory before US11-01 and US11-02. Harish R manages integration. Only the root demo Compose stack seeds automatically on a fresh database. Hosted loading remains separate.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 final-stage data constraints and application handover. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.2 | 2026-12-31 | Harish R | Apply DEC-286 to local demo seeding. |
