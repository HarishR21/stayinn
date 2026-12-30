# Implementation status

Updated 2026-12-30 | Planning baseline v1.0 approved | Application delivery due 31 December 2026 evening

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
| Business modules, portals, seed and hosting | Identity, account administration, Partner approval, catalogs, hotel controls, room management, calendar, maintenance, nightly overrides and live hotel search verified locally | Hotel details, quotes, other features, seed and hosting pending. |

## Implementation queue

**Next** Discuss US05-02 Hotel details and quote before editing on feature/ep05-discovery-and-pricing. EP-05 remains open.

| Stories | State | Evidence and next action |
|---|---|---|
| US01-01 | Done | TC-US01-01 passed. See SES-019 and verification below. |
| US02-01 | Done | TC-US02-01 passed locally. See SES-021. |
| US02-02 | Done | TC-US02-02 passed locally. See SES-022. |
| US02-03 | Done | TC-US02-03 passed locally. See SES-023. |
| US02-04 | Done | TC-US02-04 passed locally. AC-AUT-04 hotel behavior passed in US03-04. Active booking checks follow in US06-02. See SES-025. |
| US03-01 | Done | TC-US03-01 and AC-PRT-01 passed locally. API-HTL-01 verified in US03-03. See SES-026. |
| US03-02 | Done | TC-US03-02 passed locally. Live AC-CAT-01 dependencies verified in US03-03. See SES-027. |
| US03-03 | Done | TC-US03-03 and AC-HTL-01 passed locally. See SES-028 and shared acceptance checks below. |
| US03-04 | Done | TC-US03-04 passed. EP-03 verified locally. See SES-029 and the remaining shared scenarios below. |
| US04-01 | Done | TC-US04-01 passed locally. See SES-030 and the remaining shared scenarios below. |
| US04-02 | Done | TC-US04-02 passed locally. See SES-031 and shared job checks below. |
| US04-03 | Done | TC-US04-03 passed locally. EP-04 verified together. See SES-032 and dependent checks below. |
| US05-01 | Done | TC-US05-01 passed locally. See SES-033 and the integration and performance checks below. |
| US05-02 through US10-02 | Planned | Follow the backlog in order. |
| US01-02 | Deferred | Resume from updated development after EP-10. OQ-02 and TC-US01-02 remain open. |
| US11-01 and US11-02 | Planned | Start release rehearsal after verified deployment is merged. |

**Schedule risk RSK-01** is high. Seventeen unverified stories remain against the 31 December evening deadline. Report any forecast miss immediately. Complete each outcome before moving on.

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

## US02-01 verification · Harish R · 2026-12-29

Branch `feature/ep02-identity-and-session`, T01–T11 bab4e39 through 8e19954. See DEC-225 and ERR-006 through ERR-008.

- **TC-US02-01 / AC-AUT-01** — backend/mvnw.cmd -B -ntp verify passed 12/12 on PostgreSQL Testcontainers. GuestRegistrationTests covered boundariesAndCleanup, failedDeliveryCannotActivateAccount, fiveFailuresInvalidateCode, competingVerificationCreatesOneSession, replacingRegistrationCannotReuseAbandonedDetails, validateAndDenyAccess and rejectRoleAndUntrustedOrigin. BackendApplicationTests retained the five scaffold checks including Flyway and JDBC persistence.
- **API-AUT-01 to 04, 08, 09 and API-USR-01** — npm run api:generate and api:check passed. npm test -- --watch=false passed 4/4 including guest-form.spec.ts. Local Compose built both images. All five services healthy. A verified fixture remained after backend recreation. infrastructure/deploy.ps1 -SmokeOnly passed four routes.
- **TC-US02-01 / local AC-NFR-03** — npx playwright test e2e --workers=1 passed 5/5 Chromium tests. registration.spec.ts checked 360/768/1440 widths, invalid form focus, Mailpit, cookie flags, private caching, profile refresh, logout, anonymous denial and duplicate email. scaffold.spec.ts retained navigation and API documentation checks. CSRF, forbidden role, origin and rate controls covered in backend tests. No sensitive markers found in current backend logs.
- **Remaining** — hosted transport, dependency scans, cross-browser and full accessibility review are later checks. The screenshot review was blocked by the no-image-generation instruction. US02-02 must exercise both session limits, standalone login and future roles. Registration state in the browser is transient. Restart after a page reload and observe the send cooldown. Local Mailpit and PostgreSQL contain isolated test fixtures.

## US02-02 verification · Harish R · 2026-12-29

Branch `feature/ep02-identity-and-session` from 9f0d52f. Tasks T01–T12 f93ae43 through df5ba43. See DEC-226, DEC-227, ERR-009 and ERR-010.

- **TC-US02-02 / AC-AUT-02** — backend/mvnw.cmd -B -ntp verify -Djacoco.append=false passed 22 tests with PostgreSQL. LoginTests covered unverifiedAccountNeedsEmailCodeBeforePassword, sessionLimits for Guest, Partner and Admin, pendingPartnerHasStatusOnly, throttleByAccountAndIpAcrossMethodsThenRecover, genericUnknownAndMailFailure, expiryReplacementSendLimitsAndCleanup and oneCodeHasOneWinner. GuestRegistrationTests added registrationContractAndResend. BackendApplicationTests preserved all scaffold checks.
- **Local AC-NFR-03** — test fixtures exercised restricted and deactivated access, simultaneous sessions, current-session logout, both deadlines, audit fields and secret exclusion. No tested sensitive markers appeared in local backend logs. npm run api:generate and api:check passed for API-AUT-01 and API-AUT-05 through 09. All five Compose services healthy. infrastructure/deploy.ps1 -SmokeOnly passed four HTTPS routes.
- **AC-NFR-07** — V3 and the hourly cleanup removed expired login challenges in tests while account and audit records survived. An isolated stayinn-backend:local container with networking disabled used a temporary log path and clean-history-on-start. A 31-day-old diagnostic archive was removed and a 29-day-old archive remained. The running backend writes /app/logs/stayinn.log. Check inbox retention with EP-10 and hosted log configuration at deployment.
- **NFR-TST-01** — scripts/Measure-BackendCoverage.ps1 measured 343/358 lines overall (95.81%) and 230/235 business lines (97.87%). npm test -- --watch=false --coverage passed 14 tests covering 262/266 core and authentication lines (98.49%). Extend both source selections as new modules arrive. Generated API code is excluded.
- **TC-US02-01 / TC-US02-02** — npx playwright test e2e --workers=1 passed five Chromium tests including registration.spec.ts, both sign-in methods with Mailpit, incorrect password, keyboard switching, widths 360/768/1440, profile refresh and logout. Partner and Admin used isolated backend fixtures. Their full portals, correction flow, hosted security scans and browser matrix remain future checks.

## US02-03 verification · Harish R · 2026-12-29

- On `feature/ep02-identity-and-session` from 6c0f47f, T01–T12 span f2c17f6 through e6ef2d5. FR-AUT-04, FR-AUT-05, FR-AUT-07 and FR-AUT-09 map to the profile and recovery work in API-USR-01 through API-USR-03 and API-AUT-10/11. AC-AUT-03 and TC-US02-03 passed locally.
- Backend `mvnw.cmd -B -ntp verify "-Djacoco.append=false"` passed 31/31 including nine RecoveryTests with PostgreSQL. Verified profile ownership for all three roles, current password checks, revocation across sessions, generic acceptance, throttling, mail failure, expiry, cleanup, replacement, replay and concurrent reset. scripts/Measure-BackendCoverage.ps1 reported 455/478 lines (95.19%) overall and 317/327 (96.94%) in business logic.
- Frontend `npm test -- --watch=false --coverage` passed 20/20 including recovery.spec.ts. Lines 436/442 (98.64%), functions 69/93 (74.19%). Generated client check `npm run api:check` passed.
- `npx playwright test e2e --workers=1` passed 5/5 in Chromium. frontend/e2e/registration.spec.ts covers profile persistence, password change, Mailpit reset, fragment removal, sign-in and logout. Checked 360, 768 and 1440 px. All five Compose services healthy. HTTPS smoke passed for /, /about, /swagger-ui.html and /v3/api-docs. No sensitive markers found in checked diagnostics. Hosted and cross-browser checks remain pending.

### US02-03 follow-up verification · Harish R · 2026-12-29

- T14–T16 on `feature/ep02-identity-and-session` through 8b05333. DEC-230, ERR-012 and ERR-013 cover the recovery review. AC-AUT-03 and TC-US02-03 passed. V5 adds actor_id without modifying existing rows.
- Backend `mvnw.cmd -B -ntp verify "-Djacoco.append=false"` passed 38/38. The 16 RecoveryTests include resetOnlyRevokesTargetAndAuditsSignedInCaller, anonymousRequestTargetsAccountWithoutImpersonatingIt, failedMailLeavesNoUsableReset and resetIpLimitRecoversAtFifteenMinutesAcrossAddresses. Guest, Partner and Admin fixtures passed both credential change paths and session revocation. scripts/Measure-BackendCoverage.ps1 measured 462/485 (95.26%) overall and 325/335 (97.01%) business logic.
- Angular `npm test -- --watch=false --coverage` passed 21/21 including recovery.spec.ts. Lines 447/453 (98.67%), functions 69/93 (74.19%). `npm run api:check` passed.
- Chromium `npx playwright test e2e --workers=1` with STAYINN_RESTART_CHECK=1 passed 5/5. frontend/e2e/registration.spec.ts checked keyboard operation and horizontal fit at 360/768/1440 px for edit, change, request and reset forms, then signed in with the new password and checked the saved name and mobile after restarting the local backend. Guest browser journey only. Five healthy services, four HTTPS smoke checks passed and no selected sensitive markers in backend logs. Hosted and other browser checks remain pending.

## US02-04 and EP-02 verification · Harish R · 2026-12-29

- `feature/ep02-identity-and-session` from 31151e7. T01–T11 span 398b24e through 9c11cf5. T12 records verification. FR-AUT-01, FR-AUT-06, FR-AUT-08, FR-AUT-09 and FR-AUT-13 cover API-AUT-12/13 and API-USR-04/05/06. See DEC-231 through DEC-233 and ERR-014/015.
- `./mvnw.cmd -B -ntp verify "-Djacoco.append=false"` from backend passed 46/46 with PostgreSQL. AdministrationTests passed eight cases including invitationExpiresIsReplacedAndActivatesExactlyOnce, rejectAt24HoursAndCleanUp, invitationCannotPromoteAnAccountCreatedInTheMeantime, failedDeliveryRevokesLinkAndAllowsLimitedRetry, filteringOwnershipAndDecisionAudit, accountActionsCannotApproveApplicants and selfDeactivationRequiresPasswordAndOnlyAdminCanRestore for Guest and Partner. GuestRegistrationTests.rejectRoleAndUntrustedOrigin rejects public Admin creation. scripts/Measure-BackendCoverage.ps1 reported overall 586/624 (93.91%) and business logic 425/435 (97.70%).
- Frontend `npm run api:generate`, `npm run api:check` and `npm test -- --watch=false --coverage` passed. Angular 26/26 including administration.spec.ts, 603/613 business lines (98.36%), 80/111 functions (72.07%). Production images built in Compose. Five healthy services, no selected sensitive markers found in backend logs and all four local HTTPS checks in infrastructure/deploy.ps1 -SmokeOnly passed.
- `npx playwright test e2e --workers=1` with the external development Admin passed 6/6 in Chromium. frontend/e2e/administration.spec.ts verified activation via Mailpit, replay denial, Guest redirect and deactivation, Admin decisions, restored login, Escape and directory fit at 360/768/1440 px. registration.spec.ts and scaffold.spec.ts passed earlier journeys on the combined build. Partner accounts used backend fixtures. Other browsers and hosting remain pending.
- TC-US02-04 and current AC-AUT-04 scenarios passed. Live hotel and reservation safeguards cannot run yet. US03-04 must suspend only approved hotels, block approval and hotel reactivation for inactive owners, and leave hotels suspended on account restoration. US06-02 must block both self and Admin deactivation for PENDING_PAYMENT, CONFIRMED and CHECKED_IN stays of Guests or Partner hotels, including concurrent bookings. Extend the locked transition in AccountService.change and verify with real records.

## US03-01 verification · Harish R · 2026-12-30

- feature/ep03-partner-and-hotel-onboarding from 534b485. T01–T12 span a6906ce through 0e17120. T13 records the handoff. DEC-234 through DEC-236, ERR-016 and ERR-017. V7 and V8 migrated the existing Compose database. API-AUT-02/03/04 and API-PRT-01 through 05 cover FR-AUT-01/03/08/09/10.
- Backend ./mvnw.cmd -B -ntp verify "-Djacoco.append=false" passed 52/52 with PostgreSQL. PartnerTests includes registrationBoundariesAndResend, restrictedAccessAndReview, concurrentDecisionsAndRollback, concurrentCorrectionsAndRepeatedApproval, concurrentWorkersDeliverOncePerRecipientAndChannel and independentChannelsAndRetryDeadlines. scripts/Measure-BackendCoverage.ps1 reported overall 738/776 (95.10%) and business logic 559/569 (98.24%).
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. 31/31 tests including features/partner/partner.spec.ts. Frontend business logic 754/769 (98.04%). All three NFR-TST-01 thresholds passed.
- Docker Compose development rebuild and infrastructure/deploy.ps1 -SmokeOnly passed all four HTTPS routes. npx playwright test e2e --workers=1 passed 7/7 Chromium checks including EP-01 and EP-02 regressions. frontend/e2e/partner.spec.ts also passed separately with STAYINN_RESTART_CHECK=1. Verified Mailpit, independent Admin review, rejection, correction, restart persistence, approval, session revocation, fresh sign-in and empty portfolio at 360/768/1440 px.
- Pending POST /api/v1/hotels returned 403 under default denial. US03-03 must test pending refusal and approved submission with the implemented handler. BR-NTF-01 to 03 delivery and inbox storage are present. Inbox UI and recipient access follow in US10-01. Hosted SMTP, browser matrix and release checks remain open.

## US03-02 verification · Harish R · 2026-12-30

- feature/ep03-partner-and-hotel-onboarding from d1dea0c. T01–T10 span a8585c6 through b7eedf3. T11 records the handoff. FR-CAT-01, BR-CAT-01 to 03 and API-CAT-01 to 07. See DEC-237 to DEC-239 and ERR-018.
- backend/mvnw.cmd -B -ntp verify "-Djacoco.append=false" passed 58/58 with PostgreSQL. CatalogTests covers cityLifecycleAndAudit, scopeAndAssignmentGuards, invalidAndImmutableFields, publicLookupAndAdminOnlyWrites, concurrentDuplicatesAndStaleEdits and paginationAndAtomicRollback. scripts/Measure-BackendCoverage.ps1 reported overall 844/882 (95.69%) and business logic 646/656 (98.48%).
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. 35/35 tests including features/catalog/catalog.spec.ts. Business logic 851/866 (98.26%). All NFR-TST-01 thresholds passed.
- Local Compose rebuild applied V9. infrastructure/deploy.ps1 -SmokeOnly passed four HTTPS routes. npx playwright test e2e/catalog.spec.ts --workers=1 passed TC-US03-02 with the isolated Admin and STAYINN_CATALOG_RESTART=1. Checked city edits, duplicate refusal, public visibility, reactivation, amenity scope, Escape and 360/768/1440 px. Separate Chromium run of administration, partner, registration and scaffold specs passed 7/7. See README.md for setup.
- AC-CAT-01 used test doubles for approved hotels and existing assignments. US03-03 must implement CityUsage and AmenityUsage against real tables, lock catalog rows during approval and assignment changes, and test concurrent changes. Public lookup is available. Guest autocomplete follows in US05-01.

## US03-03 verification · Harish R · 2026-12-30

- feature/ep03-partner-and-hotel-onboarding from 9d79ded. T01–T16 span 875e6bd through 3b65b56. T17 records this handoff. FR-HTL-01, BR-CAT-04 to 07, API-HTL-01 to 06 and 10. See DEC-240 to DEC-242 and ERR-019 to ERR-020.
- backend/mvnw.cmd -B -ntp verify "-Djacoco.append=false" passed 68/68 with PostgreSQL Testcontainers. scripts/Measure-BackendCoverage.ps1 reported overall 1111/1165 (95.36%) and business logic 883/902 (97.89%). HotelTests covers independentReviewAndRetainedPreview, permissionsAndInvalidSubmission, fileContentAndCleanup, sameFilenameAtBothPhotoCountLimits, correctedPhotosAreScopedAndReplacedOnlyOnCommit, limitsAndDuplicateInventory, concurrentReviewAndCityChange and concurrentScopeChangeAndSubmission. Rechecked API-HTL-01 with pending and active Partners, live AC-CAT-01 dependencies, transaction rollback, 180 nights of stock, audit and notification records.
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. 41/41 tests including features/hotel/hotel.spec.ts. Business lines 1176/1265 (92.96%). NFR-TST-01 thresholds passed.
- Compose applied V10. infrastructure/deploy.ps1 -SmokeOnly passed four routes. npx playwright test with --workers=1 passed administration, partner, registration and scaffold (7/7), then isolated catalog and hotel specs (2/2). TC-US03-03 used STAYINN_HOTEL_TEST=1 and STAYINN_CATALOG_RESTART=1. Chromium verified private previews, rejection, correction with retained photos, approval, public access, persistence after backend restart and 360/768/1440 px widths. See README.md.
- AC-NFR-05 used repository JPEG and PNG originals, a padded JPEG at and above 5 MiB, 10 hotel and 5 room photos, filename collisions and count overflow. PhotoLimitsTests.installedDecoders checks JPEG, PNG and WebP registration. bothAxesAreCheckedBeforeDecoding simulates 4096 and 4097 metadata. No WebP or exact-dimension original was available for a real upload. Repeat those file checks during release verification. AC-BKG-01 passed initial 8/8 suggestions and listed occupancy combinations. Repeat through search in US05-01 and booking in US06-02.

## US03-04 and EP-03 verification · Harish R · 2026-12-30

- Branch feature/ep03-partner-and-hotel-onboarding from 9c9dc8d. T01–T14 span e2bb91a through 5a1447b. T15 records verification and handoff. V11__hotel_controls.sql, HotelControls.java, HotelHistory.java, AccountService.java and frontend/src/app/features/hotel/. FR-HTL-02, FR-AUT-06, FR-AUT-08, API-HTL-02, 03, 07–10, DEC-243 through DEC-246.
- backend/mvnw.cmd -B -ntp verify "-Djacoco.append=false" passed 72/72. scripts/Measure-BackendCoverage.ps1 reported overall 1186/1241 (95.57%) and business logic 949/970 (97.84%). HotelTests.galleryChangesAreAtomicAndScoped, suspensionProtectsSalesAndKeepsOperationalData, accountDeactivationSuspendsOnlyApprovedProperties and editAndSuspensionSerializeOnOneRevision cover direct permissions, image retention, rollback, city identity, eligibility, notification events, self and Admin actions and concurrent writes.
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. 46/46 tests and 1333/1425 business lines (93.54%). features/hotel/hotel.spec.ts covers late responses, switching, stale revisions, allowed edit fields, duplicate decisions, unsaved changes and session loss.
- Local Compose rebuild and infrastructure/deploy.ps1 -SmokeOnly passed all four HTTPS probes. Chromium npx playwright test with --workers=1 passed 7 normal tests including TC-US03-01 and 2 isolated tests for TC-US03-02 and TC-US03-03 with the TC-US03-04 step in frontend/e2e/hotel.spec.ts. Verified real MinIO uploads and deletion using repository originals, denied public reads during suspension, restored visibility, multi-property selection, email, independent account restoration, 360/768/1440 px layouts and backend restart. See README.md for the opt-in flags.
- AC-HTL-02 and AC-AUT-04 cover the local hotel and account flows. Reuse sellable_hotel for discovery and new sales in US05-01 and US06-02. Recheck status under lock at booking time. US06-02 must enforce active reservation safeguards during deactivation, including concurrent bookings. US07-03 must exercise existing commitments during suspension. Verify desk, reviews and reports in their respective stories. Carry the AC-NFR-05 WebP and real dimension fixture checks from SES-028 into release testing.

## US04-01 verification · Harish R · 2026-12-30

- Branch feature/ep04-inventory-and-rates from 1835003. T01–T15 span 1f23ea9 through 7ee49ca. T16 records verification. DEC-247 and DEC-248. FR-INV-01 and FR-BKG-01, API-INV-01 to 06 and API-HTL-10. V12__room_management.sql, inventory/, hotel/InventoryManagement.java and frontend/src/app/features/inventory/.
- backend/mvnw.cmd -B -ntp verify "-Djacoco.append=false" passed 79/79 with PostgreSQL Testcontainers. scripts/Measure-BackendCoverage.ps1 measured overall 1397/1450 (96.34%) and business logic 1142/1164 (98.11%). HotelTests.manageTypesNumbersAndSnapshots, inventoryAccessAndValidation, protectCommitmentsAndReallocate, competingTransfersAndReductions and holdDeadlineAndConcurrentInventory cover AC-INV-01 including fixed assignments, expired holds, rollback, ownership, counters, snapshots and concurrent writes. RoomScheduleTests checks alternating blocks, half-open dates and backtracking.
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. 51/51 tests, 1552/1650 business lines (94.06%) including 97.29% inventory. management.spec.ts covers revision mismatches, stale responses, category defaults, filters, pagination, transfers and error states.
- Local Compose rebuild and infrastructure/deploy.ps1 -SmokeOnly passed all four HTTPS checks. Regular Chromium suite passed 7/7 with --workers=1. The isolated catalog test passed. After ERR-021 the hotel.spec.ts rerun passed TC-US03-03, TC-US03-04 and TC-US04-01 with restarts, 360/768/1440 px layouts, real MinIO uploads (including local room-valid.png), duplicate rejection, both transfer counts and room/type activity. Five development services healthy. Isolated stack stopped with volumes preserved.
- AC-BKG-01 setup and occupancy checks use the shared rules and fixture stays. Repeat through live search and booking in US05-01 and US06-02. AC-NFR-05 uses existing JPEG and PNG files and PhotoLimitsTests simulated 4096/4097 axis metadata. The four local PNGs measure 1254 × 1254, 887 × 1774, 1536 × 1024 and 1774 × 887 respectively in filename order. Real WebP and exact dimension uploads remain release checks.
- US04-02 must connect the maintenance workflow, calendar and daily horizon extension to the same locks and continuity checks. US06-02 must create and release the corresponding room_commitment rows with booking, coupon and expiry effects in one transaction. Preserve fixed assignments in US08-01. The current fixture checks do not verify those future integrations.

## US04-02 verification · Harish R · 2026-12-30

- Branch feature/ep04-inventory-and-rates from 88a6cac. T01–T16 span 0bdb102 through 0017e12. T17 records verification. DEC-249 and DEC-250. FR-INV-02 and inventory portion of FR-JOB-01, API-INV-07 to 10. V13__maintenance_history.sql, inventory/Availability.java, Maintenance.java, InventoryPreparation.java, NightlyStock.java and RoomSchedule.java.
- backend/mvnw.cmd -B -ntp verify "-Djacoco.append=false" passed 86/86. scripts/Measure-BackendCoverage.ps1 measured overall 1532/1591 (96.29%) and business logic 1262/1288 (97.98%). PostgreSQL HotelTests.calendarAndMaintenanceApi, maintenancePermissionsAndSuspension, continuityAndOwnerConflictDetails, concurrentBlocksReleasesAndDailyPreparation, earlyReleasePreservesPastAndRejectsInactiveRooms and maintenanceAndTransferSerialize passed. HotelDateTests.localMidnightLeapDayAndYearBoundary covers the date calculation with a fixed clock.
- AC-INV-02 covers owner-only conflicts, fixed and provisional stays, alternating blocks, overlapping attempts, adjacent dates, early and repeated releases, stale hotel revisions and rollback. AC-JOB-02 inventory preparation filled missing dates with existing blocks and holds, preserved prior counts and ran concurrently. Repeat real booking references and expiry transitions in US06-02. Complete shared job verification including token cleanup and late payment reconciliation in US10-02.
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. 56/56 tests, 1751/1853 business lines (94.49%) and inventory 97.87%. frontend/src/app/features/inventory/availability.spec.ts covers leap-day selection, stale responses, date and reason validation, conflict details and release confirmation.
- Local Compose rebuild passed. All four HTTPS checks in infrastructure/deploy.ps1 -SmokeOnly passed. Chromium with --workers=1 passed seven regular journeys plus the isolated catalog and hotel journeys. TC-US04-02 in frontend/e2e/hotel.spec.ts used STAYINN_MAINTENANCE_RESTART=1, checked 30 cells, 360/768/1440 px layouts, two blocked nights, exclusive end, overlap refusal, persistence after restart, cancellation of release and confirmed release. Isolated stack stopped with volumes preserved. All five development services healthy.

## US04-03 and EP-04 verification · Harish R · 2026-12-30

- Branch feature/ep04-inventory-and-rates. Combined US04-01 (88a6cac), US04-02 (ca8e082) and US04-03 (T01–T15, 6b29c55 through 1069016). T16 records verification. DEC-251, DEC-252, ERR-022, BR-PRC-01 and FR-INV-03. See V14__nightly_rates.sql, backend pricing/NightlyRates.java and PricingController.java, inventory/Availability.java and frontend/src/app/features/inventory/rates.ts.
- backend/mvnw.cmd -B -ntp "-Djacoco.append=false" verify passed 90/90. scripts/Measure-BackendCoverage.ps1 measured overall 1609/1670 (96.35%) and business logic 1325/1352 (98.00%). HotelTests.fridayReplacementAndCurrentBase, rateAuthorizationAndInputBoundaries, ratesPreserveHeldAndSoldSnapshots and rateEditsSerializeAndRespectHotelState cover API-PRC-01 to 03, concurrent writes, confirmation, audit history, stale revisions and AC-INV-03 with PostgreSQL fixtures. Verify guest search and quotes in US05-01 and US05-02, then booking snapshots and expiry in US06-02.
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. Angular 64/64, 1858/1961 business lines (94.74%), inventory 98.12% and rates.ts 99%. rates.spec.ts covers decimal precision, dates, cancellation, replacement, removal, incomplete and late previews, conflicts and duplicate submissions.
- Local Compose rebuild and infrastructure/deploy.ps1 -SmokeOnly passed all four HTTPS checks. Chromium npx playwright test --workers=1 passed seven regular tests and both isolated tests. frontend/e2e/hotel.spec.ts exercised TC-US04-01 through TC-US04-03 together at 360/768/1440 px. STAYINN_MAINTENANCE_RESTART=1 and STAYINN_RATE_RESTART=1 verified block and replacement persistence. Friday override, cancellation, overlapping replacement, exclusive end, base restoration and unchanged availability passed. Isolated stack stopped with volumes preserved. All five local services healthy.

## US05-01 verification · Harish R · 2026-12-30

- feature/ep05-discovery-and-pricing from bc974f5. T01–T16 span 401bed7 through 8ae3047. T17 records verification. DEC-253 to DEC-255 and ERR-023. API-CAT-01, API-CAT-05, API-SRC-01 and API-HTL-10. See backend search/, inventory/StayCapacity.java, pricing/StayPricing.java and frontend/src/app/features/search/.
- backend/mvnw.cmd -B -ntp "-Djacoco.append=false" verify passed 98/98 including PostgreSQL. scripts/Measure-BackendCoverage.ps1 measured overall 1798/1862 (96.56%) and business logic 1512/1542 (98.05%). HotelTests.liveSearchTotalsAndAmenities, searchBoundariesAndContinuity, SearchTests and StayPricingTests cover AC-SRC-01 to 07, AC-BKG-01 occupancy, AC-PRC-01 to 04 arithmetic, continuous availability, overrides and totals of INR 13,440, 16,800 and 20,160.
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. Angular 70/70, business lines 2087/2195 (95.07%), search 97.86%. search.spec.ts checks stale requests, page two, city paging, cutoff, per-room editing and decimal filters.
- Local Compose rebuild and infrastructure/deploy.ps1 -SmokeOnly passed all four HTTPS routes. npx playwright test e2e --workers=1 passed eight regular cases. Separate catalog.spec.ts and hotel.spec.ts passed 2/2 on the isolated stack. TC-US05-01 covered the mixed stay at 360/768/1440 px, mobile filtering, Back, reload and a Partner withdrawal changing INR 7,364.66 to 10,081.12. frontend/e2e/search.spec.ts used controlled responses for 11 matches across two pages. Stopped the isolated stack with volumes preserved.
- NFR-PER-01 remains open for US11-01. Local Node HTTPS timing against isolated Compose with both stacks running, one matching property, one Monday night and two rooms, 100 clients, search only. Zero errors. Unpaced p95 was 8,784 ms over 300 requests and 3,300 ms over 500 after warmup, above the 2,000 ms target. Staggering starts over four seconds with four seconds between requests gave 192 ms p95 over 500. Profile query and connection costs under bursts and repeat with k6 on release data.
- US05-02 must enable details and test Back from there. Verify live coupon and snapshot replay in EP-06, published ratings in US09-01 and real image boundaries in release testing. Current checks use supplied discounts, controlled rating fixtures and repository images.
