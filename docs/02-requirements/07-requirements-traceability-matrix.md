# Requirements traceability matrix

| Field | Value |
|---|---|
| Doc ID | REQ-007 |
| Status | Approved |
| Version | 1.26 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Rules](02-business-rules.md), [SRS](01-srs.md), [identity](03-auth-and-rbac-matrix.md), [NFRs](04-non-functional-requirements.md), [API catalog](../04-modules-and-api/02-api-specification.md), [acceptance](06-acceptance-criteria.md) |

## Planned application coverage

Read each row from the [master](../requirements/hotel-booking-platform.md) to the test case in the linked story. The two tables join on story ID. Where the master sets an engineering requirement directly, the decision column cites its implementation policy. API entries include affected read paths for internal jobs. Job execution stays internal except for the restricted sweep request. Apply authorization, audit, security and persistence across features. No row claims a passing test.

| Master section | Rules or decisions | Requirements | Story |
|---|---|---|---|
| 04 Application, Database, Config, API docs | DEC-170 to DEC-185, DEC-216 | NFR-DAT-01, NFR-API-01 | [US01-01](../05-delivery/epics/01-foundation-and-local-runtime.md#us01-01-project-scaffold) |
| 04 Hosting, Config, Version control | DEC-185, DEC-214, DEC-215 | NFR-SEC-02, NFR-OBS-01, NFR-TST-01 | [US01-02](../05-delivery/epics/01-foundation-and-local-runtime.md#us01-02-verified-deployment) |
| 03 Auth, 04 Security | DEC-033 to 050 | FR-AUT-01, FR-AUT-04, FR-AUT-07, FR-AUT-08, FR-AUT-09, FR-AUT-10, FR-AUT-11, FR-AUT-12 | [US02-01](../05-delivery/epics/02-identity-and-sessions.md#us02-01-guest-registration) |
| 03 Auth, 04 Security | DEC-033 to 050 | FR-AUT-02, FR-AUT-04, FR-AUT-07, FR-AUT-08, FR-AUT-09, FR-AUT-11, FR-AUT-12, FR-JOB-01 | [US02-02](../05-delivery/epics/02-identity-and-sessions.md#us02-02-secure-sign-in) |
| 03 Auth, 04 Security | DEC-033 to 050 | FR-AUT-04, FR-AUT-05, FR-AUT-07, FR-AUT-09 | [US02-03](../05-delivery/epics/02-identity-and-sessions.md#us02-03-account-recovery) |
| 03 Auth, 04 Security | DEC-033 to 050 | FR-AUT-01, FR-AUT-06, FR-AUT-08, FR-AUT-09, FR-AUT-13 | [US02-04](../05-delivery/epics/02-identity-and-sessions.md#us02-04-account-administration) |
| 01 Roles, 03 Auth and Partner | DEC-026 | FR-AUT-01, FR-AUT-03, FR-AUT-08, FR-AUT-09, FR-AUT-10 | [US03-01](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-01-partner-approval) |
| 01 Hierarchy, 03 Guest and Admin | BR-CAT-01, BR-CAT-02, BR-CAT-03 | FR-CAT-01 | [US03-02](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-02-city-and-amenity-catalogs) |
| 01 Hierarchy, 03 Partner and Admin | DEC-027, BR-CAT-04, BR-CAT-05, BR-CAT-06, BR-CAT-07, BR-INV-01, BR-INV-02, BR-INV-03 | FR-HTL-01, FR-BKG-01, NFR-UPL-01 | [US03-03](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-03-hotel-submission-and-review) |
| 03 Partner and Admin | DEC-028, DEC-029, DEC-041, DEC-048, DEC-243, BR-CAT-04 | FR-HTL-02, FR-AUT-06, FR-AUT-08, NFR-UPL-01 | [US03-04](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-04-hotel-controls) |
| 01 Hierarchy, 02 A and B5, 03 Partner | BR-CAT-04, BR-CAT-05, BR-CAT-06, BR-CAT-07, BR-INV-01, BR-INV-02, BR-INV-03, BR-INV-04, BR-INV-05 | FR-INV-01, FR-BKG-01 | [US04-01](../05-delivery/epics/04-inventory-and-rates.md#us04-01-room-management) |
| 02 A2 and F4, 03 Partner | BR-INV-01, BR-INV-02, BR-INV-03, BR-INV-04, BR-INV-05, BR-INV-06, BR-MNT-01, BR-MNT-02, BR-JOB-01 | FR-INV-02, FR-JOB-01 | [US04-02](../05-delivery/epics/04-inventory-and-rates.md#us04-02-availability-and-maintenance) |
| 02 C1, 03 Partner | BR-PRC-01 | FR-INV-03 | [US04-03](../05-delivery/epics/04-inventory-and-rates.md#us04-03-nightly-overrides) |
| 02 A and B5 and C, 03 Guest | BR-SRC-01, BR-SRC-02, BR-SRC-03, BR-SRC-04, BR-INV-01, BR-INV-02, BR-INV-03, BR-PRC-01, BR-PRC-02, BR-PRC-03, BR-PRC-04 | FR-SRC-01, FR-SRC-02, FR-SRC-03, FR-SRC-04, FR-SRC-05, FR-SRC-06, FR-PRC-01, FR-PRC-02 | [US05-01](../05-delivery/epics/05-discovery-and-pricing.md#us05-01-live-hotel-search) |
| 02 A and C, 03 Guest | BR-SRC-01, BR-SRC-02, BR-SRC-03, BR-SRC-04, BR-SRC-05, BR-PRC-01, BR-PRC-02, BR-PRC-03, BR-PRC-04 | FR-SRC-07, FR-SRC-08, FR-SRC-09, FR-SRC-10, FR-SRC-11, FR-PRC-01, FR-PRC-02 | [US05-02](../05-delivery/epics/05-discovery-and-pricing.md#us05-02-hotel-details-and-quote) |
| 02 D, 03 Admin and Guest | BR-CPN-01, BR-CPN-02, BR-CPN-03, BR-CPN-04, BR-CPN-05, BR-PRC-04 | FR-CPN-01, FR-CPN-03, FR-PRC-02 | [US06-01](../05-delivery/epics/06-bookings-and-coupons.md#us06-01-coupon-administration) |
| 02 A, B4 to B6, C, D, E1 to E3, G2 and F2 and H | BR-BKG-01, BR-BKG-02, BR-BKG-03, BR-BKG-04, BR-BKG-05, BR-SRC-05, BR-INV-01, BR-INV-02, BR-INV-03, BR-INV-04, BR-INV-05, BR-CPN-01, BR-CPN-02, BR-CPN-03, BR-CPN-04, BR-CPN-05, BR-CAN-01, BR-REF-01, BR-COM-01, BR-NSH-01 | FR-NSH-01, FR-BKG-01, FR-BKG-02, FR-BKG-03, FR-BKG-04, FR-BKG-05, FR-BKG-06, FR-BKG-07, FR-SRC-10, FR-CPN-02, FR-CPN-04, FR-COM-01, FR-CAN-01, FR-CAN-02, FR-AUT-06, FR-AUT-09, NFR-CON-01 | [US06-02](../05-delivery/epics/06-bookings-and-coupons.md#us06-02-book-and-manage-a-stay) |
| 02 B1 to B3, D, E1 to E3 and F2 and H | BR-BKG-03, BR-BKG-04, BR-BKG-05, BR-CPN-03, BR-PAY-01, BR-CAN-01, BR-REF-01, BR-JOB-01, BR-NSH-01 | FR-NSH-01, FR-BKG-06, FR-BKG-07, FR-PAY-01, FR-PAY-02, FR-CAN-01, FR-CAN-02, FR-JOB-01 | [US07-01](../05-delivery/epics/07-payments-and-trip-changes.md#us07-01-online-payment-and-expiry) |
| 02 E1 to E3 and H | BR-CAN-01, BR-REF-01, BR-PAY-01 | FR-CAN-01, FR-CAN-02, FR-PAY-01, FR-PAY-02 | [US07-02](../05-delivery/epics/07-payments-and-trip-changes.md#us07-02-refund-settlement) |
| 02 E4 and H | BR-CHG-01, BR-CHG-02, BR-CHG-03, BR-BKG-02, BR-CPN-03, BR-REF-01, BR-PAY-01, BR-DSK-02 | FR-CHG-01, FR-CHG-02, FR-CHG-03, FR-PAY-01, FR-JOB-01 | [US07-03](../05-delivery/epics/07-payments-and-trip-changes.md#us07-03-move-dates) |
| 02 F1 and F4 and H, 03 Partner | BR-DSK-01, BR-DSK-02, BR-INV-03, BR-MNT-01 | FR-DSK-01, FR-DSK-02, FR-DSK-03 | [US08-01](../05-delivery/epics/08-front-desk-and-no-shows.md#us08-01-arrivals-and-room-assignment) |
| 02 F3 and H | BR-DSK-03, BR-DSK-04, BR-REF-01 | FR-DSK-04, FR-DSK-05 | [US08-02](../05-delivery/epics/08-front-desk-and-no-shows.md#us08-02-departures) |
| 02 F2 and H, 03 System | BR-NSH-01, BR-REF-01, BR-JOB-01 | FR-NSH-01, FR-JOB-01 | [US08-03](../05-delivery/epics/08-front-desk-and-no-shows.md#us08-03-missed-arrivals) |
| 02 G1, 03 Guest | BR-REV-01, BR-REV-02, BR-SRC-04 | FR-REV-01, FR-REV-02, FR-SRC-05 | [US09-01](../05-delivery/epics/09-reviews-and-reports.md#us09-01-verified-reviews) |
| 02 G2, 03 Admin | BR-COM-01, BR-COM-02, BR-COM-03 | FR-COM-01, FR-COM-02 | [US09-02](../05-delivery/epics/09-reviews-and-reports.md#us09-02-hotel-commission) |
| 03 Reports, 02 G2 | BR-RPT-01, BR-RPT-02, BR-RPT-03, BR-COM-01, BR-COM-02, BR-COM-03 | FR-RPT-01, FR-RPT-02, FR-RPT-03 | [US09-03](../05-delivery/epics/09-reviews-and-reports.md#us09-03-platform-reports) |
| 03 System | BR-NTF-01, BR-NTF-02, BR-NTF-03, BR-JOB-01 | FR-NTF-01, FR-NTF-02, FR-NTF-03, FR-JOB-01 | [US10-01](../05-delivery/epics/10-inbox-and-scheduled-work.md#us10-01-notification-center) |
| 03 System, 02 B3 and F2 | BR-JOB-01, BR-JOB-02 | FR-JOB-01, FR-JOB-02, NFR-OBS-01, NFR-RET-01 | [US10-02](../05-delivery/epics/10-inbox-and-scheduled-work.md#us10-02-scheduled-work-controls) |
| 04 Standards, 05 Hosted application and Source code | DEC-158 to 169 | NFR-PER-01, NFR-CON-01, NFR-UI-01, NFR-ACC-01, NFR-SEC-01, NFR-SEC-02, NFR-DAT-01, NFR-DAT-02, NFR-UPL-01, NFR-OBS-01, NFR-RET-01, NFR-AVL-01, NFR-TST-01, NFR-TST-02, NFR-REC-01, NFR-API-01 | [US11-01](../05-delivery/epics/11-release-verification-and-delivery.md#us11-01-release-rehearsal) |
| 04 Seed data and Hosting, 05 Hosted application and Source code | DEC-156, DEC-210, DEC-211 | FR-AUT-14, FR-JOB-02, NFR-AVL-01 | [US11-02](../05-delivery/epics/11-release-verification-and-delivery.md#us11-02-seed-and-publish) |

## Verification paths

| Story | API operations | Acceptance criteria | Planned case |
|---|---|---|---|
| US01-01 | API-DOC-01, API-DOC-02 | AC-NFR-04, AC-NFR-06, AC-OPS-01 | [TC-US01-01](../05-delivery/epics/01-foundation-and-local-runtime.md#us01-01-project-scaffold) |
| US01-02 | API-DOC-01, API-DOC-02, DEC-288, DEC-289 | AC-OPS-02 (standard DEPLOY), AC-NFR-03 | [TC-US01-02](../05-delivery/epics/01-foundation-and-local-runtime.md#us01-02-verified-deployment) |
| US02-01 | API-AUT-01, API-AUT-02, API-AUT-03, API-AUT-04, API-AUT-08, API-AUT-09, API-USR-01 | AC-AUT-01, AC-NFR-03 | [TC-US02-01](../05-delivery/epics/02-identity-and-sessions.md#us02-01-guest-registration) |
| US02-02 | API-AUT-01, API-AUT-05, API-AUT-06, API-AUT-07, API-AUT-08, API-AUT-09 | AC-AUT-02, AC-NFR-03, AC-NFR-07 | [TC-US02-02](../05-delivery/epics/02-identity-and-sessions.md#us02-02-secure-sign-in) |
| US02-03 | API-USR-01, API-USR-02, API-USR-03, API-AUT-10, API-AUT-11 | AC-AUT-03 | [TC-US02-03](../05-delivery/epics/02-identity-and-sessions.md#us02-03-account-recovery) |
| US02-04 | API-AUT-12, API-AUT-13, API-USR-04, API-USR-05, API-USR-06 | AC-AUT-04 | [TC-US02-04](../05-delivery/epics/02-identity-and-sessions.md#us02-04-account-administration) |
| US03-01 | API-AUT-02, API-AUT-03, API-AUT-04, API-PRT-01, API-PRT-02, API-PRT-03, API-PRT-04, API-PRT-05 | AC-PRT-01 | [TC-US03-01](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-01-partner-approval) |
| US03-02 | API-CAT-01, API-CAT-02, API-CAT-03, API-CAT-04, API-CAT-05, API-CAT-06, API-CAT-07 | AC-CAT-01 | [TC-US03-02](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-02-city-and-amenity-catalogs) |
| US03-03 | API-HTL-01, API-HTL-02, API-HTL-03, API-HTL-04, API-HTL-05, API-HTL-06, API-HTL-10 | AC-HTL-01, AC-NFR-05, AC-BKG-01 | [TC-US03-03](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-03-hotel-submission-and-review) |
| US03-04 | API-HTL-02, API-HTL-03, API-HTL-07, API-HTL-08, API-HTL-09, API-HTL-10 | AC-HTL-02, AC-AUT-04 | [TC-US03-04](../05-delivery/epics/03-partner-and-hotel-onboarding.md#us03-04-hotel-controls) |
| US04-01 | API-INV-01, API-INV-02, API-INV-03, API-INV-04, API-INV-05, API-INV-06, API-HTL-10 | AC-INV-01, AC-BKG-01, AC-NFR-05 | [TC-US04-01](../05-delivery/epics/04-inventory-and-rates.md#us04-01-room-management) |
| US04-02 | API-INV-07, API-INV-08, API-INV-09, API-INV-10 | AC-INV-02, AC-JOB-02 | [TC-US04-02](../05-delivery/epics/04-inventory-and-rates.md#us04-02-availability-and-maintenance) |
| US04-03 | API-PRC-01, API-PRC-02, API-PRC-03 | AC-INV-03 | [TC-US04-03](../05-delivery/epics/04-inventory-and-rates.md#us04-03-nightly-overrides) |
| US05-01 | API-CAT-01, API-CAT-05, API-SRC-01 | AC-SRC-01, AC-SRC-02, AC-SRC-03, AC-SRC-04, AC-SRC-05, AC-SRC-06, AC-SRC-07, AC-PRC-01, AC-PRC-02, AC-PRC-03, AC-PRC-04 | [TC-US05-01](../05-delivery/epics/05-discovery-and-pricing.md#us05-01-live-hotel-search) |
| US05-02 | API-SRC-02, API-SRC-03, API-SRC-04, API-HTL-10, API-REV-01 | AC-SRC-08, AC-SRC-09, AC-SRC-10, AC-SRC-11 | [TC-US05-02](../05-delivery/epics/05-discovery-and-pricing.md#us05-02-hotel-details-and-quote) |
| US06-01 | API-CPN-01, API-CPN-02, API-CPN-03, API-CPN-04, API-CPN-05, API-CPN-06 | AC-CPN-01, AC-CPN-02, AC-CPN-05 | [TC-US06-01](../05-delivery/epics/06-bookings-and-coupons.md#us06-01-coupon-administration) |
| US06-02 | API-BKG-01, API-BKG-02, API-BKG-03, API-CAN-01, API-CAN-02, API-CPN-01 | AC-NSH-02, AC-BKG-01, AC-BKG-02, AC-BKG-03, AC-BKG-04, AC-BKG-05, AC-BKG-06, AC-BKG-09, AC-BKG-10, AC-BKG-11, AC-CPN-03, AC-CPN-04, AC-CPN-05, AC-CPN-06, AC-COM-01, AC-CAN-02, AC-CAN-03, AC-CAN-04, AC-AUT-04 | [TC-US06-02](../05-delivery/epics/06-bookings-and-coupons.md#us06-02-book-and-manage-a-stay) |
| US07-01 | API-BKG-01, API-BKG-02, API-BKG-03, API-PAY-01, API-PAY-02, API-PAY-03, API-CAN-01, API-CAN-02 | AC-NSH-01, AC-BKG-08, AC-BKG-10, AC-CPN-04, AC-PAY-01, AC-PAY-02, AC-JOB-01 | [TC-US07-01](../05-delivery/epics/07-payments-and-trip-changes.md#us07-01-online-payment-and-expiry) |
| US07-02 | API-CAN-01, API-CAN-02, API-PAY-03 | AC-CAN-01, AC-CAN-02, AC-CAN-03, AC-CAN-04, AC-PAY-01, AC-PAY-02 | [TC-US07-02](../05-delivery/epics/07-payments-and-trip-changes.md#us07-02-refund-settlement) |
| US07-03 | API-CHG-01, API-CHG-02, API-PAY-01, API-PAY-02, API-PAY-03, API-BKG-03 | AC-CHG-01, AC-CHG-02, AC-CHG-03, AC-CHG-04, AC-CHG-05, AC-DSK-04, AC-JOB-01, AC-HTL-02 | [TC-US07-03](../05-delivery/epics/07-payments-and-trip-changes.md#us07-03-move-dates) |
| US08-01 | API-DSK-01, API-DSK-02, API-DSK-03, API-DSK-04 | AC-DSK-01, AC-DSK-02, AC-DSK-03, AC-DSK-04, AC-BKG-07 | [TC-US08-01](../05-delivery/epics/08-front-desk-and-no-shows.md#us08-01-arrivals-and-room-assignment) |
| US08-02 | API-DSK-01, API-DSK-05, API-DSK-06 | AC-DSK-05, AC-DSK-06 | [TC-US08-02](../05-delivery/epics/08-front-desk-and-no-shows.md#us08-02-departures) |
| US08-03 | API-DSK-01, API-DSK-03, API-BKG-03 | AC-NSH-01, AC-NSH-02, AC-NSH-03, AC-JOB-01 | [TC-US08-03](../05-delivery/epics/08-front-desk-and-no-shows.md#us08-03-missed-arrivals) |
| US09-01 | API-REV-01, API-REV-02, API-SRC-01, API-SRC-02 | AC-REV-01, AC-REV-02, AC-REV-03 | [TC-US09-01](../05-delivery/epics/09-reviews-and-reports.md#us09-01-verified-reviews) |
| US09-02 | API-COM-01, API-COM-02 | AC-COM-01, AC-COM-02, AC-RPT-05 | [TC-US09-02](../05-delivery/epics/09-reviews-and-reports.md#us09-02-hotel-commission) |
| US09-03 | API-RPT-01, API-RPT-02, API-RPT-03, API-RPT-04 | AC-RPT-01, AC-RPT-02, AC-RPT-03, AC-RPT-04, AC-RPT-05 | [TC-US09-03](../05-delivery/epics/09-reviews-and-reports.md#us09-03-platform-reports) |
| US10-01 | API-NTF-01, API-NTF-02, API-NTF-03 | AC-NTF-01, AC-NTF-02, AC-NTF-03, AC-NTF-04 | [TC-US10-01](../05-delivery/epics/10-inbox-and-scheduled-work.md#us10-01-notification-center) |
| US10-02 | API-JOB-01 | AC-JOB-01, AC-JOB-02, AC-JOB-03, AC-NFR-06, AC-NFR-07 | [TC-US10-02](../05-delivery/epics/10-inbox-and-scheduled-work.md#us10-02-scheduled-work-controls) |
| US11-01 | API-DOC-01, API-DOC-02 | AC-NFR-01, AC-NFR-02, AC-NFR-03, AC-NFR-04, AC-NFR-05, AC-NFR-06, AC-NFR-07, AC-NFR-08, AC-NFR-09, AC-NFR-10, AC-OPS-02 | [TC-US11-01](../05-delivery/epics/11-release-verification-and-delivery.md#us11-01-release-rehearsal) |
| US11-02 | API-DOC-01, API-DOC-02, API-SRC-01 | AC-OPS-03, AC-AUT-05, AC-NFR-08 | [TC-US11-02](../05-delivery/epics/11-release-verification-and-delivery.md#us11-02-seed-and-publish) |

For each case implement the linked positive, refusal and boundary scenarios in [QA](../05-delivery/02-testing-and-qa-strategy.md). Record actual test names, revision, evidence and gaps against the story. For master section 05 application delivery see [release checklist](../05-delivery/04-deliverables-and-seed-data.md). The four section 03 bonuses stay in [future scope](../01-product/02-future-scope.md).

### US03-01 verification scope

DEC-234 to DEC-236 and BR-NTF-01 to BR-NTF-03 extend the Partner submission and review checks. See [PartnerTests](../../backend/src/test/java/com/stayinn/PartnerTests.java), [Angular checks](../../frontend/src/app/features/partner/partner.spec.ts) and [TC-US03-01](../../frontend/e2e/partner.spec.ts). Recheck pending denial and approved submission with the real API-HTL-01 handler in US03-03. Verify inbox access under US10-01.

### US03-02 verification scope

See [CatalogTests](../../backend/src/test/java/com/stayinn/CatalogTests.java), [catalog UI tests](../../frontend/src/app/features/catalog/catalog.spec.ts) and [TC-US03-02](../../frontend/e2e/catalog.spec.ts) for API-CAT-01 through 07. AC-CAT-01 uses test doubles for approved hotels and existing assignments. In US03-03 connect CityUsage and AmenityUsage to live hotel data and exercise concurrent approval and assignment changes under the catalog locks.

### US03-03 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) covers AC-HTL-01, active Partner submission, live AC-CAT-01 dependencies, occupancy and storage rollback. [PhotoLimitsTests](../../backend/src/test/java/com/stayinn/hotel/PhotoLimitsTests.java) checks decoder availability and dimension guards with simulated metadata. [UI tests](../../frontend/src/app/features/hotel/hotel.spec.ts) and [TC-US03-03](../../frontend/e2e/hotel.spec.ts) exercise correction, version checks and publication. Repeat AC-BKG-01 through search and booking in US05-01 and US06-02. See [implementation status](../06-implementation/01-implementation-status.md) for AC-NFR-05 fixture limits.

### US03-04 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java), [hotel UI tests](../../frontend/src/app/features/hotel/hotel.spec.ts) and [TC-US03-04](../../frontend/e2e/hotel.spec.ts) cover approved and suspended gallery edits, switching, Admin controls and account dependencies. Recheck discovery in US05-01, concurrent booking and deactivation in US06-02, and existing stays in US07-03.

### US04-01 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) exercises API-INV-01 to 06, API-HTL-10, AC-INV-01, gallery validation and commitment fixtures. [RoomScheduleTests](../../backend/src/test/java/com/stayinn/inventory/RoomScheduleTests.java) covers continuity. [Management tests](../../frontend/src/app/features/inventory/management.spec.ts) and [TC-US04-01](../../frontend/e2e/hotel.spec.ts) exercise editing, occupancy suggestions and transfer counts. Repeat AC-BKG-01 in US05-01 and US06-02. See implementation status for AC-NFR-05 fixture limits and real allocation dependencies.

### US04-02 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) exercises API-INV-07 to 10, AC-INV-02 and inventory preparation under AC-JOB-02 with existing holds, blocks and missing rows. [HotelDateTests](../../backend/src/test/java/com/stayinn/inventory/HotelDateTests.java) covers local midnight, leap day and year boundaries. [Calendar tests](../../frontend/src/app/features/inventory/availability.spec.ts) and [TC-US04-02](../../frontend/e2e/hotel.spec.ts) check the Partner journey. Repeat commitment checks at booking integration and complete non-inventory job checks in US10-02.

### US04-03 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) covers API-PRC-01 to 03 and AC-INV-03 with PostgreSQL fixtures for held and sold nights, concurrent edits, ownership, rate history and current base restoration. [Rate editor tests](../../frontend/src/app/features/inventory/rates.spec.ts) and [TC-US04-03](../../frontend/e2e/hotel.spec.ts) cover Friday selection, range preview, confirmation and removal. Verify guest search and quote calculations in US05-01 and US05-02 and real booking snapshots in US06-02.

### US05-01 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java), [SearchTests](../../backend/src/test/java/com/stayinn/search/SearchTests.java) and [StayPricingTests](../../backend/src/test/java/com/stayinn/pricing/StayPricingTests.java) cover API-SRC-01, occupancy, whole-stay matching, rating fixtures, ordering, price adjustments and GST. [Angular tests](../../frontend/src/app/features/search/search.spec.ts), [shared navigation](../../frontend/e2e/search.spec.ts) and the [live hotel journey](../../frontend/e2e/hotel.spec.ts) exercise AC-SRC-01 to 07. See DEC-253 to 255. Complete Back from details in US05-02, real coupon and booking replay for AC-PRC-03 in EP-06 and published ratings in US09-01.

### US05-02 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) covers API-SRC-02 to 04 and API-REV-01 visibility, live selections, AC-SRC-09 amounts, CSRF, price changes and sold-out quotes. [Stay tests](../../frontend/src/app/features/stay/stay.spec.ts) cover manual selection and renewed acceptance. [Search navigation](../../frontend/e2e/search.spec.ts) covers AC-SRC-07 Back from details. [Hotel journeys](../../frontend/e2e/hotel.spec.ts) cover API-HTL-10 galleries, live inventory and AC-SRC-11 Guest return. Verify actual price locking at creation under AC-SRC-10 in US06-02 and published reviews in US09-01.

### US06-01 verification scope

[DiscountTests](../../backend/src/test/java/com/stayinn/coupon/DiscountTests.java) covers AC-CPN-01 and AC-CPN-02 with exact allocation, eligibility boundaries and the weekend pricing example. [CatalogTests](../../backend/src/test/java/com/stayinn/CatalogTests.java) covers API-CPN-02 to 06, concurrent writes, protected terms under AC-CPN-05 and audit rollback. [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) checks API-CPN-01, zero due and no preview effects. [Admin controls](../../frontend/src/app/features/coupons/coupons.spec.ts), [Guest review](../../frontend/src/app/features/stay/stay.spec.ts) and [TC-US06-01](../../frontend/e2e/coupons.spec.ts) cover the UI. Verify booking-level concurrency, retained prices, redemption and zero-value confirmation with US06-02. See [implementation evidence](../06-implementation/01-implementation-status.md).

### US06-02 verification scope

[HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) exercises API-BKG-01 to 03, API-CPN-01 and API-CAN-01 to 02. The booking tests cover room and date limits, authorization, locked quotes, simultaneous room sales, overlap, deactivation, duplicate submissions, coupon consumption, commission, cancellation and missed arrivals. [SettlementTests](../../backend/src/test/java/com/stayinn/booking/SettlementTests.java) covers the exact 24-hour boundary and the two-room refund calculation.

[Checkout](../../frontend/src/app/features/booking/checkout.spec.ts) and [My Trips](../../frontend/src/app/features/booking/trips.spec.ts) cover eligibility, retries, state grouping and preview consent. [TC-US06-02](../../frontend/e2e/coupons.spec.ts) exercises both supported payment outcomes and cancellation. US07-01 links [PaymentHolds](../../backend/src/main/java/com/stayinn/booking/PaymentHolds.java), [Payments](../../backend/src/main/java/com/stayinn/booking/Payments.java) and [Refunds](../../backend/src/main/java/com/stayinn/booking/Refunds.java) to API-PAY-01 through 03. See [RazorpayTests](../../backend/src/test/java/com/stayinn/booking/RazorpayTests.java), the online cases in [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java), [payment UI tests](../../frontend/src/app/features/booking/payments.spec.ts) and [TC-US07-01](../../frontend/e2e/coupons.spec.ts). Date-change holds remain with US07-03. EP-08 supplies physical check-in and desk collection. See [verification evidence](../06-implementation/01-implementation-status.md) for the actual scope of each check.

### US07-02 settlement evidence

BR-REF-01 and DEC-267 link API-CAN-01/02 and API-PAY-03 to [PaidBalance](../../backend/src/main/java/com/stayinn/booking/PaidBalance.java), V18 and [SettlementTests](../../backend/src/test/java/com/stayinn/booking/SettlementTests.java). For AC-CAN-01 through 04 see [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) settlementWeekendRequiresFreshConsent, settlementTwoRoomsWholeStayOnly, bookingCancellationTimeBoundaries, settlementDeskExactlyOneDayBeforeArrival and bookingAllTripGroupsAndZeroCancellation. For AC-PAY-01/02 see settlementPriorObligationsAndChangedSource, settlementConcurrentCancellationAndReplay, settlementRetryWithEarlierRefund and onlineExpiryRacesCaptureAndRecovery. [TC-US07-02](../../frontend/e2e/coupons.spec.ts) checks the provider-backed Guest journey. See [execution evidence](../06-implementation/01-implementation-status.md).

### US07-03 move evidence

BR-CHG-01 through 03 and DEC-268 link API-CHG-01/02, API-BKG-03 and API-PAY-01 through 03 to [DateMoves](../../backend/src/main/java/com/stayinn/booking/DateMoves.java) and [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java). For AC-CHG-01/02, AC-HTL-02 and the revised desk balance in AC-DSK-04 see moveDeskPreviewConsentAndSuspension, moveEqualCutoffAndPreviewTimeout and moveSavedCouponThresholdAndUsage. US08-01 covers collection at check-in. For AC-CHG-03 through 05 and AC-JOB-01 see movePaidOverlapAndCapture, moveExpiryAndLateCapture, moveFailureAbandonAndCancel, moveConcurrentProposals, moveProtectsContinuousStayDuringMaintenance and moveCheaperThenCancel. [MoveTests](../../backend/src/test/java/com/stayinn/booking/MoveTests.java) verifies additional nights. See [TC-US07-03](../../frontend/e2e/coupons.spec.ts) and [verification results](../06-implementation/01-implementation-status.md).

### US08-01 arrival verification

For BR-DSK-01/02, BR-INV-03 and BR-MNT-01 see [DeskController](../../backend/src/main/java/com/stayinn/frontdesk/DeskController.java), [Arrivals](../../backend/src/main/java/com/stayinn/booking/Arrivals.java) and [ArrivalRooms](../../backend/src/main/java/com/stayinn/inventory/ArrivalRooms.java). [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) links AC-DSK-01 to deskAccessSearchAndReceipt, AC-DSK-02 to deskCutoffAndRetainedDebt and ArrivalsTests.localWindow, AC-DSK-03 and AC-BKG-07 to deskPairAndConcurrentCheckIn, deskPrepaidAndOverdueRoom and deskBlockedRoomAndMaintenanceRace, and AC-DSK-04 to deskMovedBalanceAndSuspension and deskMovedLowerBalanceSettlesOnceWithoutRefund. See [desk.spec.ts](../../frontend/src/app/features/partner/desk.spec.ts), [TC-US08-01](../../frontend/e2e/hotel.spec.ts) and [actual verification](../06-implementation/01-implementation-status.md).

SES-045 adds HotelTests.twoPendingMovesMustFitTogether for BR-INV-03 and BR-CHG-03, plus quoteIgnoresExpiredPaymentBeforeSweep and quoteIgnoresExpiredMoveBeforeSweep for BR-INV-02. For BR-JOB-01 and BR-PAY-01 see [Payments](../../backend/src/main/java/com/stayinn/booking/Payments.java), DEC-273, paymentPollBatchIsBoundedAndFair and paymentPollRequiresFreshFailureAndAcceptsLateEvidence.

### US08-02 departure verification

BR-DSK-03/04 and DEC-271 link API-DSK-05/06 to [Departures](../../backend/src/main/java/com/stayinn/booking/Departures.java) and [DepartureSettlement](../../backend/src/main/java/com/stayinn/booking/DepartureSettlement.java). AC-DSK-05 uses DepartureAmountsTests.inclusiveBoundaryAndRetainedNights and [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) departureManualReceiptAndOwnership, departureCutoffAndStaleConsent, departureNoRefundAtEleven and departureOnlineFullRefund. AC-DSK-06 uses departureOverdueUntilActualCheckout and the maintenance checks. See [Partner tests](../../frontend/src/app/features/partner/departure.spec.ts), [TC-US08-02](../../frontend/e2e/hotel.spec.ts) and [verification](../06-implementation/01-implementation-status.md).

### US08-03 missed arrival verification

BR-NSH-01 and FR-NSH-01 link the [sweep](../../backend/src/main/java/com/stayinn/booking/NoShows.java), [settlement](../../backend/src/main/java/com/stayinn/booking/Cancellation.java) and [desk queues](../../backend/src/main/java/com/stayinn/frontdesk/DeskQueries.java) to API-DSK-01/03 and API-BKG-03. In [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java), AC-NSH-01 uses onlineNoShowAndBrowserRecovery. AC-NSH-02 uses bookingUnpaidWeekendNoShow, missedArrivalOneNightPrepaid and missedArrivalTwoRoomDeskAfterMidnight. AC-NSH-03 and the overdue sweep cases of AC-JOB-01 use missedArrivalCheckInWinsBeforeCutoff, missedArrivalRaceAtCutoffAndDebt and bookingNoShowSweepAndCutoff. See [TC-US08-03](../../frontend/e2e/hotel.spec.ts) and [execution evidence](../06-implementation/01-implementation-status.md).

### US09-01 Verified reviews

BR-REV-01/02 and BR-SRC-04 connect [publication](../../backend/src/main/java/com/stayinn/review/Reviews.java) and [V23](../../backend/src/main/resources/db/migration/V23__verified_reviews.sql) to API-REV-01/02, API-BKG-02/03 and API-SRC-01/02. [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) covers AC-REV-01/02 in verifiedReviewRejectsIncompleteStays and verifiedReviewOwnershipAndContent. For AC-REV-01/03 see verifiedReviewRaceAndPublicRating and verifiedReviewConcurrentPages. See [trip form tests](../../frontend/src/app/features/booking/trips.spec.ts), [TC-US09-01](../../frontend/e2e/reviews.spec.ts) and [execution evidence](../06-implementation/01-implementation-status.md).

### US09-02 Hotel commission

BR-COM-01 to 03, FR-COM-01/02 and UC-16 link API-COM-01/02 to [Commissions](../../backend/src/main/java/com/stayinn/commission/Commissions.java), [V24](../../backend/src/main/resources/db/migration/V24__commission_history.sql) and the [Admin editor](../../frontend/src/app/features/hotel/commission.ts). In [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java), commissionAccessHistoryAndDelivery, commissionConcurrentEditorsAndRollback and commissionBookingRaceAndBoundaryRates cover AC-COM-02 and the commission event in AC-NTF-01/02. For AC-COM-01/02 see commissionSnapshotAcrossMoveAndNewBooking and bookingConcurrentReplayZeroAndCommission. For AC-RPT-05 settlement facts see commissionEarlyRefundAndRetention and onlineRetryAndPrepaidCancellation. US09-03 verifies report projections. See [editor tests](../../frontend/src/app/features/hotel/commission.spec.ts), [TC-US09-02](../../frontend/e2e/hotel.spec.ts) and [execution evidence](../06-implementation/01-implementation-status.md).

### US09-03 Platform reports

BR-RPT-01 through 03 and BR-COM-01 through 03 link [V25](../../backend/src/main/resources/db/migration/V25__reporting_facts.sql), [Operations](../../backend/src/main/java/com/stayinn/reporting/Operations.java) and [CityAccounts](../../backend/src/main/java/com/stayinn/reporting/CityAccounts.java) to API-RPT-01 through 04. In [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java), see reportAuthorizationAndFilters for AC-RPT-01, reportCapacityAndWeightedTotals and reportRecognizesConsumedNightsAndRounding for AC-RPT-02, reportArrivalCohorts for AC-RPT-03, bookingUnpaidWeekendNoShow and bookingCancellationTimeBoundaries for AC-RPT-04, and commissionEarlyRefundAndRetention and onlineRetryAndPrepaidCancellation for AC-RPT-05. See the [dashboard tests](../../frontend/src/app/features/reports/reports.spec.ts), [TC-US09-03](../../frontend/e2e/hotel.spec.ts) and [verification record](../06-implementation/01-implementation-status.md).

### US10-01 Notification center

BR-NTF-01 to 03 and FR-NTF-01 to 03 link the [delivery worker and inbox](../../backend/src/main/java/com/stayinn/notification/) to API-NTF-01 to 03 and the [Angular notification center](../../frontend/src/app/features/notifications/). For AC-NTF-01 see [NotificationChecks](../../backend/src/test/java/com/stayinn/NotificationChecks.java), HotelTests and PartnerTests. AC-NTF-02/03 use bookingNotificationRollbackAndMailRecovery, concurrentWorkersDeliverOncePerRecipientAndChannel and independentChannelsAndRetryDeadlines. AC-NTF-04 uses inboxPagingOwnershipAndReadIsolation, pollingDoesNotExtendAdminIdleTime, notifications.spec.ts and TC-US10-01 in [registration](../../frontend/e2e/registration.spec.ts), [Partner review](../../frontend/e2e/partner.spec.ts) and [hotel booking](../../frontend/e2e/hotel.spec.ts). See [execution evidence](../06-implementation/01-implementation-status.md).

### US10-02 Scheduled work controls

BR-JOB-01/02 and FR-JOB-01/02 connect [Schedules, Sweeps, JobRuns and JobController](../../backend/src/main/java/com/stayinn/jobs/) to [V26](../../backend/src/main/resources/db/migration/V26__scheduled_job_runs.sql), API-JOB-01 and [private Admin controls](../../frontend/src/app/features/jobs/). [SchedulesTests](../../backend/src/test/java/com/stayinn/jobs/SchedulesTests.java) checks seven schedules, startup and profile restrictions.

- AC-JOB-01/02 use [HotelTests](../../backend/src/test/java/com/stayinn/HotelTests.java) onlineExpiryAndCancelReleaseOnlyOnce, moveExpiryAndLateCapture, missedArrivalRaceAtCutoffAndDebt, missedArrivalTwoRoomDeskAfterMidnight, concurrentBlocksReleasesAndDailyPreparation, onlineExpiryRacesCaptureAndRecovery and onlineRefundRejectionAndRetry. RecoveryTests.expiresAtFifteenMinutesAndCleansUp checks expiry before deletion.
- AC-JOB-03 uses manualJobAuthorizationAndDeadlines, AdministrationTests.productionOmitsManualRunsEvenWithFlag, jobs.spec.ts and [TC-US10-02](../../frontend/e2e/administration.spec.ts).
- AC-NFR-06/07 use [BackendApplicationTests](../../backend/src/test/java/com/stayinn/BackendApplicationTests.java) validationAndServerErrorsAreSafe, everyWorkerReportsDurationAndResult and failedRunSurvivesAndRetryHasIndependentHistory, plus PartnerTests.abandonedDeliveryAndCleanupPreserveInboxAndAudit. See [runtime checks](../06-implementation/01-implementation-status.md).

## Shared operational workspaces

- DEC-283 links the unified API-INV-07 inventory tabs and hotel context to [workspace navigation](../../frontend/e2e/workspace.spec.ts) and [inventory workflows](../../frontend/e2e/hotel.spec.ts).
- DEC-284 extends US08-01. API-DSK-04 and API-DSK-07 use [Arrivals](../../backend/src/main/java/com/stayinn/booking/Arrivals.java) and [DeskQueries](../../backend/src/main/java/com/stayinn/frontdesk/DeskQueries.java). See HotelTests.deskAccessSearchAndReceipt, [room board tests](../../frontend/src/app/features/partner/occupancy.spec.ts) and TC-US08-01.
- DEC-285 links API-USR-04 and the existing review, notification and report APIs to AdministrationTests.filteringOwnershipAndDecisionAudit, [dashboard tests](../../frontend/src/app/features/admin-dashboard.spec.ts) and [TC-US02-04](../../frontend/e2e/administration.spec.ts).

## US11-03 Automated demo seeding

DEC-286 supersedes DEC-224 only for local US11-03 on feature/ep11-seeder-and-release-verification. US01-02 remains mandatory before US11-01 and US11-02. Harish R manages integration. Only the root demo Compose stack seeds automatically on a fresh database. Hosted loading remains separate.

As an operator I can start a populated local demo with docker compose up --build -d after external settings setup.

- TC-US11-03 covers master 04 seed data, FR-AUT-14, AC-AUT-05 and local portions of AC-OPS-03. Check eight demo logins, search and images, desk operations, trips, cancellation, simulated refunds, reviews, inbox and report totals.
- Require three cities, twelve searchable hotels plus three moderation cases, three room types each, two approved Partners, one Admin, 150 Guests, three coupons and 2,400 stays across seven states spanning two calendar months each way from load time.
- Verify inventory continuity, money, histories, no external side effects, rollback and restart preservation. Leave image boundary and burst testing to US11-01.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 master to test mapping for planned application work. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-29 | Harish R | Map API-USR-01 to the US02-01 landing page and retain recovery coverage. |
| 1.2 | 2026-12-29 | Harish R | Trace US03-01 approval and delivery tests and dependent scenarios. |
| 1.3 | 2026-12-30 | Harish R | Trace catalog checks and real hotel dependencies. |
| 1.4 | 2026-12-30 | Harish R | Trace hotel review, inventory, upload and dependent booking checks. |
| 1.5 | 2026-12-30 | Harish R | Trace hotel controls and owner gallery verification. |
| 1.6 | 2026-12-30 | Harish R | Trace room management tests and deferred integrations. |
| 1.7 | 2026-12-30 | Harish R | Trace availability, maintenance and repeatable daily preparation. |
| 1.8 | 2026-12-30 | Harish R | Trace nightly override tests and dependent pricing checks. |
| 1.9 | 2026-12-30 | Harish R | Trace live hotel search tests and later integrations. |
| 1.10 | 2026-12-30 | Harish R | Trace hotel detail, room selection and quote checks and dependent verification. |
| 1.11 | 2026-12-30 | Harish R | Trace coupon controls, Guest previews and dependent booking checks. |
| 1.12 | 2026-12-30 | Harish R | Trace Guest booking, settlement, cancellation, missed arrivals and shared scenarios. |
| 1.13 | 2026-12-30 | Harish R | Trace US07-01 payment, expiry and refund checks. |
| 1.14 | 2026-12-30 | Harish R | Trace US07-02 settlement and retry verification. |
| 1.15 | 2026-12-30 | Harish R | Trace fixed-duration moves, inventory and top-up outcomes. |
| 1.16 | 2026-12-30 | Harish R | Trace arrival checks and room assignment to the Partner desk. |
| 1.17 | 2026-12-30 | Harish R | Trace whole-stay checkout, settlement and overdue occupancy. |
| 1.18 | 2026-12-30 | Harish R | Trace no-show processing, races and payment collection. |
| 1.19 | 2026-12-30 | Harish R | Trace review eligibility, publication, privacy and discovery ratings. |
| 1.20 | 2026-12-30 | Harish R | Trace commission controls, audit, Partner deliveries and settlement snapshots. |
| 1.21 | 2026-12-31 | Harish R | Trace platform reporting, historical metrics and city reconciliation. |
| 1.22 | 2026-12-31 | Harish R | Trace notification producers, delivery failures, inbox operations and authorized navigation. |
| 1.23 | 2026-12-31 | Harish R | Trace seven schedules, recovery, private execution, observability and retention. |
| 1.24 | 2026-12-31 | Harish R | Trace workspace navigation, occupancy and administrator directory controls. |
| 1.25 | 2026-12-31 | Harish R | Apply DEC-286 to local demo seeding. |
| 1.26 | 2026-12-31 | Harish R | Trace manual modes to the verified deployment case. |
