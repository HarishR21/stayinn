# Implementation status

Updated 2026-12-31 | Planning baseline v1.0 approved | Application delivery due 31 December 2026 evening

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
| Implementation scaffold | Local stack verified | US01-02 code present. Rollout and rollback unverified. |
| Business modules, portals, seed and hosting | EP-02 through EP-10 and local demo available | Verified deployment, release data and hosting pending. |

## Implementation queue

**Next** Harish R runs TC-US01-01 and TC-US01-02. See DEC-288, DEC-289 and SES-061.

| Stories | State | Evidence and next action |
|---|---|---|
| US01-01 | Done | TC-US01-01 passed. See SES-019 and verification below. |
| US02-01 | Done | TC-US02-01 passed locally. See SES-021. |
| US02-02 | Done | TC-US02-02 passed locally. See SES-022. |
| US02-03 | Done | TC-US02-03 passed locally. See SES-023. |
| US02-04 | Done | TC-US02-04 passed locally. AC-AUT-04 hotel behavior passed in US03-04. US06-02 covers active booking safeguards in HotelTests. See SES-025 and SES-036. |
| US03-01 | Done | TC-US03-01 and AC-PRT-01 passed locally. API-HTL-01 verified in US03-03. See SES-026. |
| US03-02 | Done | TC-US03-02 passed locally. Live AC-CAT-01 dependencies verified in US03-03. See SES-027. |
| US03-03 | Done | TC-US03-03 and AC-HTL-01 passed locally. See SES-028 and shared acceptance checks below. |
| US03-04 | Done | TC-US03-04 passed. EP-03 verified locally. See SES-029 and the remaining shared scenarios below. |
| US04-01 | Done | TC-US04-01 passed locally. See SES-030 and the remaining shared scenarios below. |
| US04-02 | Done | TC-US04-02 passed locally. See SES-031 and shared job checks below. |
| US04-03 | Done | TC-US04-03 passed locally. EP-04 verified together. See SES-032 and dependent checks below. |
| US05-01 | Done | TC-US05-01 passed locally. See SES-033 and the integration and performance checks below. |
| US05-02 | Done | TC-US05-02 and combined EP-05 journeys passed locally. See SES-034 and dependent checks below. |
| US06-01 | Done | TC-US06-01 passed locally. See SES-035 and dependent booking checks below. |
| US06-02 | Done | TC-US06-02 and both EP-06 journeys passed locally. See SES-036, SES-037 and the remaining payment and front-desk checks below. |
| US07-01 | Done | See SES-039 for provider verification and post-restart results. |
| US07-02 | Done | TC-US07-02 passed locally. See SES-040 and the verification below. |
| US07-03 | Done | See SES-041. EP-07 merged at 99a093c. |
| US08-01 | Done | TC-US08-01 passed. See SES-042 and the verification below. |
| US08-02 | Done | TC-US08-02 passed. See SES-043 and the verification below. |
| US08-03 | Done | TC-US08-03 and combined EP-08 verification passed. See SES-044. |
| US09-01 | Done | V23, API-REV-01/02, discovery ratings, My Trips and TC-US09-01 verified. See SES-046. |
| US09-02 | Done | API-COM-01/02, audit history, Partner delivery and rate snapshots verified. See SES-047. |
| US09-03 | Done | V25, API-RPT-01 to 04, Admin dashboard and combined EP-09 verification passed. See SES-048. |
| US10-01 | Done | API-NTF-01 to 03, AC-NTF-01 to 04 and TC-US10-01 verified locally. See SES-049. |
| US10-02 | Done | API-JOB-01, AC-JOB-01 to 03 and AC-NFR-06/07 verified locally. See SES-050. |
| US11-03 | Local demo | TC-US11-03 evidence below. Hosted AC-OPS-03 remains open. |
| US01-02 | In progress | Manual Jenkins implementation on feature/us01-02-jenkins-pipeline. Script checks passed at 9f90c13. Harish R will run Jenkins. OQ-02 and TC-US01-02 open. |
| US11-01 and US11-02 | Planned | Start release rehearsal after verified deployment is merged. |

**Schedule risk RSK-01** is high. Three unverified stories remain against the 31 December evening deadline, including US01-02. Report any forecast miss immediately. Complete each outcome before moving on.

## US01-01 verification · Harish R · 2026-12-29

Branch `feature/ep01-foundation-and-local-runtime`. Tasks T01–T08 through 23d89fe cover the runtime and tests. T09 at 89e5905 adds verification scripts. Commands and external configuration are documented in [README](../../README.md).

- **TC-US01-01 / AC-OPS-01** — Docker Compose v5.8.1 with external settings, empty PostgreSQL 17 volume, then a clean git archive of 23d89fe built with Compose. Stop and up --wait preserved Flyway V1 checksum -584935514 and installation timestamp. All five services healthy. MinIO mc anonymous get confirmed private bucket access. Only HTTPS 8443 and Mailpit 8025 bind to loopback.
- **AC-NFR-04 / AC-NFR-06** — backend/mvnw.cmd -B -ntp verify passed five BackendApplicationTests with PostgreSQL Testcontainers. migrationRerunPreservesJdbcSession verified a populated rerun. validationAndServerErrorsAreSafe, csrfRequired and unknownApiReturnsJson covered 400, 500, 403 and 404. Correlation IDs appeared in ECS logs and matched response headers and bodies. Internal metrics returned 200 and the proxy denied access. Monetary snapshots, hotel deadlines, job history and business audits await the owning features.
- **API-DOC-01 / API-DOC-02** — exportContract produced OpenAPI 3.1. npm run api:generate and api:check passed with OpenAPI Generator 7.17.0. No domain operations yet. Verify OQ-03 as operations arrive. Frontend build and two app.spec.ts tests passed. Playwright e2e/scaffold.spec.ts passed four Chromium tests including keyboard focus, 360/768/1440 widths, /about reload, Swagger, JSON errors and blocked metrics. Reviewed desktop and mobile renders. Full accessibility and cross-browser coverage remain release checks.
- **OQ-01** — Java 25, Boot 4.2.1, springdoc 3.2.1, Angular 22.3.4, Material 22.3.5 and Node 24 verified for this scope. See image digests in both Dockerfiles and infrastructure/compose.yml. Use the isolated Bitnami legacy MinIO 2025.5.24 build only for development. Hosted storage and external integration tests remain pending.
- **OQ-02** — infrastructure/deploy.ps1 -SmokeOnly passed all four routes. No Jenkins, registry, rollout, tunnel, DNS or rollback exercise. Confirm agent, plugins, storage, credentials and live execution using [the Jenkins guide](../../infrastructure/jenkins.md). Load tests pending for US11-01.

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

## US05-02 and EP-05 verification · Harish R · 2026-12-30

- Branch feature/ep05-discovery-and-pricing. US05-01 at 54d2f39 and US05-02 T01–T17 from 81e18bb through 47dae85 verified together. T18 records verification. See DEC-256/257, ERR-024 to 026, backend search/DiscoveryController.java, PublicHotel.java, StayOptions.java, pricing/StayPricing.java and frontend/src/app/features/stay/.
- backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" clean verify passed 100/100. scripts/Measure-BackendCoverage.ps1 reported 1899/1965 overall (96.64%) and 1605/1637 business lines (98.05%). HotelTests.publishedDetailsAndChoiceContinuity and exactRoomQuoteRepricesWithoutHolds cover API-SRC-02 to 04, API-REV-01 empty pages, publication checks, CSRF, manual constraints, BR-SRC-05, malformed counts, sold out and repricing. AC-SRC-09 yielded INR 5,409.60 including 579.60 GST.
- Frontend npm run api:generate, npm run api:check, npm run build and npm test -- --watch=false --coverage passed. Angular 79/79, business lines 2317/2444 (94.80%), features/stay 92.18%. stay.spec.ts covers stale and incomplete responses, occupancy, price changes in both directions, Guest return and gallery navigation.
- Docker Compose rebuild and infrastructure/deploy.ps1 -SmokeOnly passed all four HTTPS checks. npx playwright test e2e --workers=1 passed eight regular tests including AC-SRC-07 Back to filtered page two. The three isolated tests passed separately with npx playwright test e2e/catalog.spec.ts e2e/hotel.spec.ts --workers=1. TC-US05-01 and TC-US05-02 exercised API-HTL-10 photos, mixed selection, the last Standard, invalidated options, 360/768/1440 px layouts, date edits and AC-SRC-11 registration and password login in separate browser contexts. Isolated PostgreSQL after authentication had 5,580 nightly rows, zero held, zero sold and zero room commitments.
- Review ends at a provisional quote. The current implementation keeps one pending return per tab for up to 30 minutes. US06-02 must recompute under locks, verify actual creation and accepted-price persistence for AC-SRC-10 and integrate coupon previews. US09-01 supplies published reviews. Retain NFR-PER-01 burst timing and real image boundaries for release testing.

## US06-01 verification · Harish R · 2026-12-30

- Branch feature/ep06-bookings-and-coupons from development 0180411. T01–T15 f8fdaa5 through cb11ff5 implement API-CPN-01 to 06, Flyway V15, backend coupon/ and search/StayOptions.java, generated clients and frontend/src/app/features/coupons/ and stay/. See DEC-258 to 260 and ERR-027.
- backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" clean verify passed 107/107 with PostgreSQL Testcontainers. scripts/Measure-BackendCoverage.ps1 measured 2062/2131 overall (96.76%) and 1749/1782 business lines (98.15%). DiscountTests.capAndPaise, boundaries and workedWeekend cover AC-CPN-01/02 and INR 22,688.28. CatalogTests.couponLifecycleAndFirstUse, couponAccessAndValidation and couponConcurrentWritesAndRollback cover AC-CPN-05 financial protection with fixtures, authorization, audit, duplicates and concurrent revisions. HotelTests.couponPreviewWithoutReservations checks session roles, CSRF, repeated previews, expired reservations, deactivation and a fully discounted four-night stay.
- Frontend npm run api:generate, npm run api:check and npm run build passed. VITEST_MAX_WORKERS=1 npm test -- --watch=false --coverage passed 85/85, business lines 2389/2516 (94.95%). coupons.spec.ts checks forms, IST, conflicts and permissions. stay.spec.ts checks replacement, removal, stale requests and price reconfirmation. Local Compose rebuild, infrastructure/deploy.ps1 -SmokeOnly and eight regular Chromium journeys passed.
- T16 d378de2 adds frontend/e2e/coupons.spec.ts. With explicit approval, npx.cmd playwright test e2e/coupons.spec.ts --workers=1 passed 1/1 at ff05dec against the isolated stack on 8444. TC-US06-01 verified Admin creation, editing, deactivation and reactivation, Guest capped and flat previews, removal, zero GST, two rooms failing a two-night minimum for one night, zero used and reserved after reload, unchanged availability and 360/768/1440 px layouts. Local OpenAPI serves all six coupon operations and anonymous GET /api/v1/coupons returned 401.
- US06-02 must bind coupon_use.booking_id to the booking, recheck current eligibility under the coupon lock after inventory, reconcile expired reservations and persist accepted terms and room-night shares. Verify AC-CPN-03 through 06 with actual bookings including retained prices and zero-value confirmation. Keep the EP-03/04 real-image and EP-05 burst checks for release testing.

## US06-02 and EP-06 verification · Harish R · 2026-12-30

- Branch feature/ep06-bookings-and-coupons. T01–T26 from 07eda7c through de6ae55 build on US06-01 at 7e51e1e. See Flyway V16, backend booking/, coupon/CouponService.java and search/StayOptions.java, frontend/src/app/features/booking/ and stay/, DEC-261 to 263 and ERR-028/029.
- backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" clean verify passed 120/120 with PostgreSQL Testcontainers. scripts/Measure-BackendCoverage.ps1 measured 2308/2382 overall (96.89%) and 1974/2008 business lines (98.31%). The clean run replaced an incremental report with mismatched classes.
- HotelTests.bookingDeskAndOwnership, bookingValidationAndStalePrice, bookingFourRoomsThirtyNightsAndDates and bookingAllTripGroupsAndZeroCancellation cover API-BKG-01 to 03, ownership, capacity, 120 room-nights through local day 180, stored prices, consent, state filters and account safeguards. Later lifecycle states use fixtures. SearchTests covers the shared 22:00 same-day cutoff.
- HotelTests.bookingLastRoomRaceAndFinalNightRollback, bookingOverlapAcrossTypesAndMaintenanceRace, bookingVersusGuestDeactivation, bookingCouponRacesAndFirstUse and bookingConcurrentReplayZeroAndCommission exercise AC-BKG-04 to 06 and 11, AC-AUT-04, AC-CPN-03 to 06 and AC-COM-01. Independent transactions check a single winner, retry effects and one successful zero payment.
- HotelTests.bookingCancelPreviewReplayAndCouponRetention, bookingCancellationTimeBoundaries, bookingNoShowSweepAndCutoff and SettlementTests.cutoffAndPaidFirstNight cover API-CAN-01/02, BR-NSH-01, changed consent, exact 24-hour and 23:59 cutoffs, overdue sweeps, retained desk debt and the INR 3,400 refund calculation. US07-01 owns online holds, payment expiry, reserved-use release and prepaid refund integration. EP-08 owns check-in races, room assignment and desk collection.
- Frontend npm test -- --watch=false --coverage with VITEST_MAX_WORKERS=1 passed 92/92. Business lines 2546/2694 (94.5%). checkout.spec.ts covers eligibility, profile, duplicate submissions, conflicts and retry keys. trips.spec.ts covers grouped results, ownership failures, preview consent and stale recovery.
- Before and after restarting the isolated backend, PostgreSQL showed three cancelled stays with zero debt (including the interrupted ERR-029 fixture), six released room commitments, zero held or sold, one consumed coupon and one successful zero payment. History and the outbox each contained three confirmations and three cancellations. Stopped the isolated stack with volumes intact. Verified all five local services healthy and the five live booking and cancellation operations in OpenAPI.
- npm run api:generate, npm run api:check, npm run build, local Docker Compose rebuild and infrastructure/deploy.ps1 -SmokeOnly passed. npx playwright test e2e --workers=1 passed eight regular tests. The five isolated tests were excluded from this run. npx playwright test e2e/coupons.spec.ts --workers=1 passed both TC-US06-01 and TC-US06-02 on 8444 using an existing Bay City hotel. Tested Admin and Guest coupon flows, booking confirmation and reload, cancellation from My Trips, the four-night zero balance and 360/768/1440 px layouts. The separate catalog and hotel setup journeys were not rerun. Keep real-image boundaries and NFR-PER-01 search burst testing for release.

## US06-02 correction · Harish R · 2026-12-30

- T29–T32 on fix/ep06-bookings-and-coupons through 5ea26df. See DEC-264 and ERR-030/031. HotelTests.bookingPreservesCapacityAfterTypeEdit checks BR-INV-05. bookingRechecksAdultLimitAndHotelMembership and bookingSameDayCutoffInHotelZone check AC-BKG-01/03.
- bookingLastCouponAcrossIndependentHotels checks AC-BKG-11 and AC-CPN-03/05 with two owners and compares the entire booked stay after deactivation. bookingDeskAndOwnership and bookingVersusPartnerDeactivation cover AC-AUT-04. bookingUnpaidWeekendNoShow confirms INR 22,688.28 total and INR 9,281.88 due after a repeated no-show call (AC-NSH-02).
- Maven clean verify passed 126/126 with PostgreSQL. scripts/Measure-BackendCoverage.ps1 reported 2307/2382 overall (96.85%) and 1974/2008 business lines (98.31%). Angular passed 92/92 with 94.5% line coverage. API generation, drift check against the clean export, production build, Compose rebuild and four HTTPS smoke checks passed.
- Playwright passed 8 regular and 5 isolated journeys across runs. TC-US03-03 timed out waiting 20 seconds for Pending Approval. PostgreSQL confirmed the interrupted Bay View 5b42ae61 fixture remains pending on the isolated stack. Both hotel.spec.ts journeys passed on rerun without timeout changes. Both TC-US06 journeys passed. PostgreSQL confirmed all four new desk and zero-due room snapshots retained limits of 8/8/4 after cancellation, with all rooms released and zero due. Keep the EP-03/04 real-image boundaries and EP-05 search burst for release.

### US07-01 Online payment and expiry · 2026-12-30 · Harish R

- Branch feature/ep07-payments-and-trip-changes from 64d300f. See DEC-265/266, Flyway V17, backend booking/, frontend/src/app/features/booking/ and frontend/e2e/coupons.spec.ts. T01 through T21 from 4972625 through b3abd3f. The master stays unchanged.
- backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" verify passed 135/135 with PostgreSQL. scripts/Measure-BackendCoverage.ps1 measured 2487/2593 overall (95.91%) and 2147/2212 business lines (97.06%). RazorpayTests checks signature binding, test keys and exact paise. HotelTests.onlineApiOwnershipAndProviderFailures covers API-PAY-01 through 03, role, ownership, CSRF, mismatch and failure paths.
- HotelTests.onlineRetryAndPrepaidCancellation, onlineCancelBeforeCapture, onlineExpiryRacesCaptureAndRecovery and onlineExpiryAndCancelReleaseOnlyOnce exercise AC-BKG-08, AC-CPN-04, AC-PAY-01/02 and AC-JOB-01 for original holds. bookingAllTripGroupsAndZeroCancellation covers AC-BKG-10. onlineNoShowAndBrowserRecovery covers AC-NSH-01 with INR 13,406.40 refundable from INR 22,688.28. Provider outcomes in these integration tests are simulated. US07-02 owns multi-portion settlement and US07-03 owns change holds.
- Angular npm.cmd test -- --watch=false --coverage with VITEST_MAX_WORKERS=2 and NG_BUILD_MAX_WORKERS=2 passed 97/97, 2608/2774 lines (94.01%). See checkout.spec.ts, payments.spec.ts and trips.spec.ts. npm.cmd run build passed. BackendApplicationTests exported OpenAPI and npm.cmd run api:generate regenerated the Angular client.
- Isolated Chromium with STAYINN_COUPON_TEST, STAYINN_BOOKING_TEST and STAYINN_PAYMENT_TEST passed 3/3. TC-US07-01 checked the online booking, original hold after reload, responsive widths, zero-charge cancellation and restored availability. Provider mode checked separately. Real-image boundaries and the search burst remain release checks.

- T22 56f4df3. T23 incomplete before system restart. The first STAYINN_RAZORPAY_TEST=1 run returned HTTP 502 at API-PAY-01. Windows authenticated to Razorpay Test Mode and a standalone Java test order returned HTTP 200. No payment was submitted. The isolated Java probe was interrupted by Docker recovery. Verify Checkout.js, capture and refund after recovery. Do not infer provider settlement from mocked results.
- Regular Chromium with STAYINN_RESTART_CHECK=1 passed 5, failed 3, skipped 6 gated tests after ERR-033. Rerun regular tests, isolated provider mode, npm.cmd run api:check independently, HTTPS and restart persistence. Check payment/refund state across restart. No WSL-wide shutdown was issued. Harish R will reboot.

### US07-01 verification complete · Harish R · 2026-12-30

- SES-039 closes the SES-038 checkpoint. T25 db8b45d and T26 6e1cc84 on feature/ep07-payments-and-trip-changes. See ERR-034, RazorpayGateway, Refunds and frontend/e2e/coupons.spec.ts. The system reboot resolved ERR-033 and the earlier test-order 502 did not recur.
- Maven offline verify with jacoco.append=false passed 136/136. Measure-BackendCoverage.ps1 reported 2499/2607 overall (95.86%) and 2158/2226 business lines (96.95%). After tightening AC-PAY-02 to INR 5,000.00, HotelTests.onlineExpiryRacesCaptureAndRecovery and onlineRefundRejectionAndRetry passed 2/2 separately. npm.cmd run api:check passed on the final export. Angular 97/97 and production build from SES-038 remain applicable.
- Regular npx.cmd playwright test e2e --workers=1 with STAYINN_RESTART_CHECK=1 passed 8/8 enabled tests with six gated skips. Both restart checks passed. All four HTTPS routes returned 200 after applying the corrected image. Isolated e2e/coupons.spec.ts passed 4/4 with coupon, booking, payment, Razorpay and capture flags. TC-US07-01 exercised the test checkout modal, signed verification, paid cancellation, release, full refund and reload. With STAYINN_RECONCILE_TEST=1, blocking verification recovered a confirmed INR 22,178.46 stay through the worker in 2.9 minutes.
- Razorpay Test Mode reported one matching processed INR 20,162.24 refund for each of three cancelled test stays. Restarting the isolated backend preserved the three completed refunds, zero remaining commitments for those cancellations, two commitments for the recovered stay and one confirmation per booking. Stopped isolated services without removing volumes. All five regular services healthy. No real money moved.

### US07-02 verification complete · Harish R · 2026-12-30

- BR-REF-01 and DEC-267. Maven offline verify passed 141/141 before the final two integration cases. scripts/Measure-BackendCoverage.ps1 reported 2565/2671 overall (96.03%) and 2224/2290 business lines (97.12%). HotelTests#settlement* then passed all six including both additions after ERR-035.
- SettlementTests and HotelTests exercise the exact 24-hour cutoff, stale consent, desk amounts, cancellation races and retries with earlier refunds. settlementTwoRoomsWholeStayOnly verifies INR 9,000 paid, 5,600 retained and 3,400 refundable. Multiple payments use PostgreSQL fixtures and simulated gateway responses pending US07-03.
- Angular passed 100/100 across 18 files with 2643/2804 lines (94.25%). Production build, npm.cmd run api:check and Compose builds passed. Regular Chromium passed eight with seven gated skips, including successful Partner and registration restarts among the eight. HTTPS returned 200 for /, /about, /swagger-ui.html and /v3/api-docs.
- Isolated frontend/e2e/coupons.spec.ts passed 4/4. TC-US07-02 used a simulated stale response, fresh consent and one Razorpay Test Mode capture and processed refund of INR 20,162.24. Restart preserved four cancelled stays with one processed transition each and no active commitments, plus the prior confirmed stay with two commitments. Isolated services stopped with volumes preserved. All five regular services healthy.

### US07-03 provider verification · 2026-12-30 · Harish R

- T25 0a328d6. On the isolated Compose fixture, npx.cmd playwright test e2e/coupons.spec.ts --workers=1 passed 5/5 including TC-US06-01, TC-US06-02, TC-US07-01, TC-US07-02 and TC-US07-03. The desk case moved the arrival by one day with read-only checkout.
- Razorpay Test Mode captured INR 20,162.24. The Guest reloaded My Trips, paid INR 4,032.44 more and moved to 29 January 2027 for INR 24,194.68. Cancellation returned each receipt in full. After updating to the scheduling fix and restarting the isolated backend, SQL still showed one DATES_CHANGED event, one PROCESSED transition per refund and zero live room commitments. The frontend briefly failed its startup health check, recovered and returned HTTP 200 for /v3/api-docs. Stopped isolated services with volumes preserved.

### EP-07 combined verification · 2026-12-30 · Harish R

- On feature/ep07-payments-and-trip-changes, backend mvnw.cmd -B -o -ntp verify with jacoco.append=false passed 154/154. scripts/Measure-BackendCoverage.ps1 measured 2765/2881 overall lines (95.97%) and 2418/2492 business lines (97.03%). The combined HotelTests move, online and settlement cases plus MoveTests passed 24/24. After disabling the background job in tests, moveExpiryAndLateCapture and moveProtectsContinuousStayDuringMaintenance passed again (ERR-038).
- Frontend npm.cmd run api:check, npm.cmd test -- --watch=false --coverage (102/102, 2734/2901 lines, 94.24%) and npm.cmd run build passed. Both Compose images built. HTTPS returned 200 for /, /about, /swagger-ui.html and /v3/api-docs.
- With STAYINN_RESTART_CHECK=1, npx.cmd playwright test e2e --workers=1 passed all eight enabled cases with eight gated skips after ERR-039. The five isolated journeys are recorded above. All regular services healthy on completion.
- TC-US07-03 covers AC-CHG-01 through 05, AC-JOB-01 and the relevant AC-HTL-02 and AC-DSK-04 checks. Collection at check-in belongs to US08-01. Retain the EP-03/04 image boundaries and EP-05 search burst for release testing.

### US08-01 Arrivals and room assignment · 2026-12-30 · Harish R

- feature/ep08-front-desk-and-no-shows from 99a093c. DEC-269/270, V20, API-DSK-01 through 04. 0c52a32 and be32d26 cover queues and room planning, 7ab9b95 and 9c3aac6 cover commands and owner locking, 146f155 adds the Partner UI and generated client. See ERR-040/041.
- backend/mvnw.cmd -B -o -ntp verify "-Djacoco.append=false" passed 163/163 with PostgreSQL. scripts/Measure-BackendCoverage.ps1 measured 2918/3037 (96.08%) overall and 2562/2638 (97.12%) business lines. HotelTests passed 81/81 including deskUnsafePairStrandsLongStay, deskZeroDueCancellationRace, deskBlockedRoomAndMaintenanceRace and deskMovedBalanceAndSuspension. Tested the INR 4,000 decrease in preview and confirmed the INR 6,500 increase. ArrivalsTests.localWindow covers three hotel zones. See AC-DSK-01 through 04 and AC-BKG-07.
- In frontend, npm.cmd run api:generate, npm.cmd run api:check and npm.cmd run build passed. After ERR-027 recurred twice, VITEST_MAX_WORKERS=1 npm.cmd test -- --watch=false --coverage passed 106/106 with 2817/2985 lines (94.37%) and unchanged timeouts. desk.spec.ts passed 4/4 separately.

- 9e4acf9. Both Compose images built. On stayinn-catalog, STAYINN_DESK_TEST and STAYINN_DESK_RESTART enabled TC-US08-01 within npx.cmd playwright test e2e/hotel.spec.ts -g TC-US03-03 --workers=1. Passed 1/1 including alternative selection, two rooms, UPI confirmation and both roles after restart. Used public/resort.jpg and public/test/room-valid.png. Isolated services stopped with volumes retained.
- On stayinn-local, STAYINN_RESTART_CHECK=1 npx.cmd playwright test e2e --workers=1 passed 8 enabled cases with 8 gated skips. US08-02 owns departure actions. US08-03 owns the missed-arrival sweep race. Keep image boundaries and search burst for release testing.

### US08-02 Departures · 2026-12-30 · Harish R

- feature/ep08-front-desk-and-no-shows from dc06801. DEC-271, V21 and API-DSK-01/05/06. T01 d89bda7 through T04 d39e308 implement the locked quote calculation, settlement, occupancy release, Partner audit, API and generated client. T05 5640046 covers both portals. T06 c4e8c70 is the verified test revision.
- backend/mvnw.cmd -B -o -ntp verify "-Djacoco.append=false" passed 169/169 including 86 HotelTests. scripts/Measure-BackendCoverage.ps1 reported 3059/3176 overall lines (96.32%) and 2696/2771 business lines (97.29%). AC-DSK-05 uses DepartureAmountsTests.inclusiveBoundaryAndRetainedNights (INR 3,360 at 11:00 and INR 2,240 at 11:00:01), departureManualReceiptAndOwnership, departureNoRefundAtEleven, departureOnlineFullRefund and departureCutoffAndStaleConsent. AC-DSK-06 uses departureOverdueUntilActualCheckout and retained-night maintenance checks. Online refund obligations were checked with the test gateway fixture. No additional Razorpay Test Mode transaction was submitted.
- In frontend, npm.cmd run api:generate, npm.cmd run api:check and npm.cmd run build passed. VITEST_MAX_WORKERS=1 with npm.cmd test -- --watch=false --coverage passed 110/110 including departure.spec.ts with 2861/3032 frontend lines (94.36%) overall.
- Both Compose images built. In stayinn-catalog, npx.cmd playwright test e2e/hotel.spec.ts -g TC-US03-03 --workers=1 with the README departure and restart flags passed 1/1 including TC-US08-02. Verified two rooms, two unused nights per room, manual UPI acknowledgement, empty current stays and Guest refund after restart. Reused public/resort.jpg and public/test/room-valid.png. Isolated services stopped with volumes retained.
- On stayinn-local, STAYINN_RESTART_CHECK=1 npx.cmd playwright test e2e --workers=1 passed 8 enabled cases with 8 gated skips, including restart persistence and API documentation.

### US08-03 and combined EP-08 verification · 2026-12-30 · Harish R

- On feature/ep08-front-desk-and-no-shows from 6220f45, T01 744b758 added ordered sweeps and the stored cutoff guard. T02 8ceea1b covers API-DSK-01, T03 8c18cef covers Partner and Guest views. DEC-272 preserves SYSTEM classification and API-DSK-03 collection. No new migration.
- backend/mvnw.cmd -B -o -ntp verify "-Djacoco.append=false" passed 173/173 including 90 HotelTests. scripts/Measure-BackendCoverage.ps1 reported 3036/3157 overall (96.17%) and 2675/2754 business lines (97.13%). No sweep errors. AC-NSH-01/02 covered the INR 9,281.88 retained charge and INR 13,406.40 online refund with a test gateway, one-night prepaid and two-room desk cases. AC-NSH-03 and AC-JOB-01 covered both sides of 23:59, delayed and concurrent sweeps, retained coupon use and one SYSTEM transition and notification.
- In frontend, npm.cmd run api:generate, npm.cmd run api:check, npm.cmd run build and VITEST_MAX_WORKERS=1 with npm.cmd test -- --watch=false --coverage passed. 113/113 tests, 2868/3038 lines (94.40%). See desk.spec.ts and trips.spec.ts.
- Both Compose images built. On stayinn-catalog, npx.cmd playwright test e2e/hotel.spec.ts -g TC-US03-03 --workers=1 passed separately with STAYINN_NO_SHOW_TEST=1 (TC-US08-03) and STAYINN_DEPARTURE_TEST=1 with restart (TC-US08-01/02). Only the new isolated booking's deadline was advanced. The normal scheduler processed the missed arrival. Verified full desk receipt and both roles, two-room assignment, checkout and restart. Reused public/resort.jpg and public/test/room-valid.png. Isolated services stopped with volumes retained.
- On stayinn-local STAYINN_RESTART_CHECK=1 npx.cmd playwright test e2e --workers=1 passed all eight enabled cases with eight gated skips. The earlier EP-03/04 image boundaries and EP-05 burst checks remain release work.
- T04 edc2693 and T05 ac73f86 are the final test revisions. The additional 101-row test followed full verification. A focused Maven test run with HotelTests#missedArrival*+bookingNoShowSweepAndCutoff+onlineNoShowAndBrowserRecovery+bookingUnpaidWeekendNoShow passed 8/8 including missedArrivalBatchWithTiedDeadlines. That test uses PostgreSQL with a mock settlement handler to keep all rows visible and check traversal.

### EP-01 through EP-08 corrective verification · 2026-12-30 · Harish R

- On feature/ep08-front-desk-and-no-shows, EP08-T01 (9676e9a) passed 7/7 focused HotelTests for BR-INV-02/03 and BR-CHG-03. Search and writers check overlapping date changes together. Both types of hold cease affecting search at expiry before cleanup. See ERR-042/043.
- EP08-T02 adds V22, DEC-273 and ERR-044. For BR-PAY-01 and BR-JOB-01, paymentPollBatchIsBoundedAndFair exercises 101 orders. paymentPollRequiresFreshFailureAndAcceptsLateEvidence covers retries, retirement and one late refund using a mocked gateway. AC-DSK-04 deskMovedLowerBalanceSettlesOnceWithoutRefund confirms INR 5,000 to 4,000, one desk receipt, replay rejection and no refund.
- backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" verify passed 180/180 including 97 HotelTests on PostgreSQL 17. scripts/Measure-BackendCoverage.ps1 measured 3072/3190 overall (96.30%) and 2711/2787 business lines (97.27%).

- npm.cmd run api:check passed. Rebuilt only the stayinn-local backend with Compose and preserved volumes. All four infrastructure/deploy.ps1 -SmokeOnly HTTPS routes passed. In frontend, npx.cmd playwright test e2e --workers=1 passed six with ten skips. Repeating administration.spec.ts and partner.spec.ts with the development Admin passed TC-US02-04 and TC-US03-01. Eight isolated or provider-gated cases remain outside this run. No UI changes, new images or live gateway charges.

## US09-01 verification · Harish R · 2026-12-30

- On feature/ep09-reviews-and-reports from 307f504, 22ba50a adds V23, 7939f0f publishes owned reviews, f92f50a connects discovery, ddbff14 adds My Trips and d2bec11 covers tests. DEC-135 through DEC-139 apply. The hotel_rating view aggregates published rows directly. Stay month uses the final local arrival date. Only first name, month, rating and optional text are public.
- AC-REV-01 to 03 and BR-SRC-04 passed in HotelTests.verifiedReviewRejectsIncompleteStays, verifiedReviewOwnershipAndContent, verifiedReviewRaceAndPublicRating and verifiedReviewConcurrentPages. Includes early and normal checkout, six months later, same-stay races, 11 simultaneous reviews across pages, contact privacy and 4.3 from 5, 4, 4. The pagination fixture sets the checked-out state directly. Eligibility and rating checks exercise actual desk operations.
- After the interrupted run, backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" verify passed 184/184 on PostgreSQL. scripts/Measure-BackendCoverage.ps1 includes review logic. Overall 3129/3243 lines (96.48%), business 2763/2836 (97.43%). In frontend, npm.cmd run api:generate and api:check passed. VITEST_MAX_WORKERS=1 npm.cmd test -- --watch=false --coverage passed 116/116, 2908/3074 lines (94.59%), including trips.spec.ts and stay.spec.ts.
- Local Compose production build and all five service health checks passed. infrastructure/deploy.ps1 -SmokeOnly passed four HTTPS routes. npx.cmd playwright test e2e --workers=1 passed eight with nine gated cases skipped, including the separate review journey.
- TC-US09-01 passed separately via npx.cmd playwright test e2e/reviews.spec.ts --workers=1 with STAYINN_REVIEW_TEST and STAYINN_REVIEW_RESTART set to 1. At 360 px a fresh Guest published on an isolated copy of a two-room checkout, reloaded after backend restart and saw no second submission. Anonymous API checks verified the increased count and exact public fields. The hotel page displayed markup literally. This copied trip has no settlement history and is unsuitable for report reconciliation. Stopped stayinn-catalog, preserved volumes and confirmed stayinn-local healthy.

## US09-02 verification · Harish R · 2026-12-30

- On feature/ep09-reviews-and-reports from ec52f73, b7debe6 adds V24 and Commissions, 45552d5 adds Admin API-COM-01/02 and the client, 5d73e3b adds the hotel editor and 0d0ecae checks settlement. DEC-108 and DEC-143 to 145 apply. Rate changes lock the owner and hotel, check commission_version, persist both rates, actor and UTC time, and enqueue Partner email and inbox together. Unchanged saves do not create history. BookingLocks.hotel reads the same locked hotel row.
- HotelTests.commissionAccessHistoryAndDelivery, commissionConcurrentEditorsAndRollback and commissionBookingRaceAndBoundaryRates exercise AC-COM-02, authorization, precision, rollback, concurrency and both delivery rows. commissionSnapshotAcrossMoveAndNewBooking and bookingConcurrentReplayZeroAndCommission verify AC-COM-01/02. A moved INR 10,000 stay retained 15% while a new one used 20%. Discounted INR 9,000 yielded INR 1,350 at 15% and INR 900 at 10%.
- commissionEarlyRefundAndRetention verifies AC-RPT-05 settlement inputs with INR 600 or 900 commission for the same two occupied nights. See onlineRetryAndPrepaidCancellation, onlineExpiryAndCancelReleaseOnlyOnce, bookingCancellationTimeBoundaries and bookingUnpaidWeekendNoShow for zero, partial and missed-arrival retention. US09-03 owns the report projections.
- backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" verify passed 189/189 including 106 HotelTests. scripts/Measure-BackendCoverage.ps1 includes commission. Overall 3169/3283 lines (96.53%), business 2791/2864 (97.45%). In frontend, npm.cmd run api:generate and api:check passed. VITEST_MAX_WORKERS=1 npm.cmd test -- --watch=false --coverage passed 120/120 with 2977/3143 lines (94.71%). commission.spec.ts checks decimal boundaries, history, failed loads, duplicate saves and stale edits.
- Local Compose production build, five service health checks and four HTTPS routes via infrastructure/deploy.ps1 -SmokeOnly passed. npx.cmd playwright test e2e --workers=1 passed eight regular cases with nine gated skips. Ran npx.cmd playwright test e2e/hotel.spec.ts -g TC-US03-03 --workers=1 separately with STAYINN_HOTEL_TEST and STAYINN_COMMISSION_TEST set to 1. TC-US09-02 passed on a fresh isolated hotel. Verified the 15% to 12.75% change after reload, Admin layout at 360/768/1440 px, unauthorized API denial, Partner Mailpit email and one inbox record. A two-room booking moved a week retained 15%, while the new booking for the original dates used 12.75%. Both committed amounts and payouts reconciled in PostgreSQL. Stopped stayinn-catalog without deleting volumes. All local services healthy.

## US09-03 and EP-09 verification · Harish R · 2026-12-31

- On feature/ep09-reviews-and-reports from 75f7fa2, d200305 adds V25 and historical operations, e6f55a4 city accounts, 59071f6 API-RPT-01 to 04 and typed client, 942ae91 filters and tables, e754c75 Chart.js and 7982f7b tests. DEC-140 to 147 and DEC-193 apply. The dashboard reads all breakdowns in one repeatable-read transaction. The inclusive UI range maps to a local start and exclusive end. The default is 30 dates ending today in India.
- AC-RPT-01 to 03 passed in HotelTests.reportAuthorizationAndFilters, reportCapacityAndWeightedTotals, reportArrivalCohorts and reportRecognizesConsumedNightsAndRounding. Scaled PostgreSQL fixtures reproduce 100 active, 10 blocked and 72 occupied with INR 180,000 revenue, plus 100 confirmed, 20 cancelled and eight missed. Separate actual bookings cover the moved date, 11:00 boundary and commission across a rounding boundary.
- AC-RPT-04/05 passed in bookingUnpaidWeekendNoShow, bookingCancellationTimeBoundaries, commissionEarlyRefundAndRetention and onlineRetryAndPrepaidCancellation. Collecting INR 9,281.88 cleared the desk debt without changing INR 7,866 revenue or INR 1,179.90 commission. Refunds are grouped by obligation date. Outstanding debt reflects current collection status. Early checkout yielded INR 4,000 occupied revenue in both cases and commission of INR 600 or INR 900.
- backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" verify passed 193/193 including 110 HotelTests. scripts/Measure-BackendCoverage.ps1 measured 3264/3378 overall (96.63%) and 2875/2948 business lines (97.52%). npm.cmd run api:generate and api:check passed. With VITEST_MAX_WORKERS=1, npm.cmd test -- --watch=false --coverage passed 124/124 and 3079/3248 lines (94.79%) after ERR-045. Reports reached 97.14%.
- Production build and five local Compose service checks passed. infrastructure/deploy.ps1 -SmokeOnly passed four HTTPS routes. npx.cmd playwright test e2e --workers=1 passed eight regular Chromium cases with nine environment-gated skips.
- Combined isolated Chromium run passed 2/2 in 1.1 minutes. TC-US03-03 in e2e/hotel.spec.ts enabled TC-US09-02 and TC-US09-03 together for a fresh hotel. Verified commission delivery, two confirmed arrivals, 0 of 40 occupied room-nights, filter changes, keyboard controls, widths 360/768/1440 and Guest/Partner denial. TC-US09-01 in e2e/reviews.spec.ts used the separate copied checkout and checked publication across a backend restart. Stopped stayinn-catalog with volumes preserved. All five stayinn-local services remained healthy.

## US10-01 Notification center · Harish R · 2026-12-31

- On feature/ep10-inbox-and-scheduled-work from bb6950f, b23e4cf adds desk events and matrix tests, c0f17d9 covers delivery and recovery, 824a4c1 adds API-NTF-01 to 03 and the client, 25b897b adds the bell and /notifications and 09f3257 completes payment, manual refund and browser checks. Reused V8. DEC-148 to 153, DEC-157 and DEC-274 apply.
- AC-NTF-01 covers the 18 BR-NTF-01 rows and paired outcomes. NotificationChecks compares exact email and inbox obligations. See PartnerTests.restrictedAccessAndReview and HotelTests.independentReviewAndRetainedPreview, suspensionProtectsSalesAndKeepsOperationalData, onlineRetryAndPrepaidCancellation, onlineRefundRejectionAndRetry, onlineExpiryRacesCaptureAndRecovery, moveDeskPreviewConsentAndSuspension, bookingConcurrentReplayZeroAndCommission, departureManualReceiptAndOwnership, missed-arrival and commissionAccessHistoryAndDelivery cases. Zero-value success and desk collection notify the Guest. A completed manual refund has no pending provider phase.
- AC-NTF-02/03 passed in bookingNotificationRollbackAndMailRecovery, concurrentWorkersDeliverOncePerRecipientAndChannel and independentChannelsAndRetryDeadlines. A rolled-back booking left no event. SMTP failure retained confirmation and inbox delivery. Verified the 60, 300 and 900 second retry intervals, terminal failure and successful recovery. Logical deduplication cannot exclude a duplicate email after SMTP acceptance followed by a crash.
- AC-NTF-04 passed in inboxPagingOwnershipAndReadIsolation, pollingDoesNotExtendAdminIdleTime and features/notifications/notifications.spec.ts. Verified recipient isolation, tied timestamps, page controls, CSRF, restricted access, repeated reads, cancellation on logout and failure recovery.
- backend/mvnw.cmd -B -o -ntp clean verify "-Djacoco.append=false" passed 196/196. scripts/Measure-BackendCoverage.ps1 measured 3303/3417 overall (96.66%) and 2910/2983 business lines (97.55%). npm.cmd run api:generate and api:check passed. VITEST_MAX_WORKERS=1 npm.cmd test -- --watch=false --coverage passed 128/128, 3167/3341 lines (94.79%), notifications 94.62%. See ERR-047.
- Compose production build, five local services and four HTTPS checks via infrastructure/deploy.ps1 -SmokeOnly passed. STAYINN_RESTART_CHECK=1 npx.cmd playwright test e2e --workers=1 passed eight regular cases with nine gated skips. TC-US10-01 in registration.spec.ts and partner.spec.ts verified Guest authentication mail exclusion, Mailpit, restricted access, restart, four messages, read persistence, keyboard and Admin isolation at 360/768/1440 px.
- Isolated npx.cmd playwright test e2e/hotel.spec.ts e2e/reviews.spec.ts -g TC-US0[39]-0[13] --workers=1 passed 2/2 with hotel, commission, report, review and review restart flags. Verified Guest booking and Partner commission links, date move, platform reports and review persistence. Stopped stayinn-catalog with volumes intact. Hosted SMTP verification remains with deployment.

## US10-02 and combined EP-10 verification · Harish R · 2026-12-31

- On feature/ep10-inbox-and-scheduled-work after 787d12c, 6d32a22 adds V26 history, ee316cb coordinates workers, 77e2b3c adds API-JOB-01 and the generated client, ed82f3b provides Admin controls and 0c75970 completes tests. DEC-154, DEC-155, DEC-250, DEC-273 and DEC-275 apply. See backend jobs/Schedules, Sweeps and JobRuns, and frontend features/jobs.
- AC-JOB-01/02 passed in HotelTests.onlineExpiryAndCancelReleaseOnlyOnce, moveExpiryAndLateCapture, missedArrivalRaceAtCutoffAndDebt, missedArrivalTwoRoomDeskAfterMidnight, concurrentBlocksReleasesAndDailyPreparation, onlineExpiryRacesCaptureAndRecovery and onlineRefundRejectionAndRetry. Covered concurrent startup and scheduled work, repeated provider outcomes, separate initial refund submission and the existing hold and date change deadlines. Provider tests used fixtures.
- AC-JOB-03 passed in manualJobAuthorizationAndDeadlines, AdministrationTests.productionOmitsManualRunsEvenWithFlag and SchedulesTests.privateProfileAndExplicitEnablementMustAgree. Two manual sweeps expired only the overdue booking with one SYSTEM transition. Production returned 404 for Admin and omitted the operation from OpenAPI. See ERR-048 and ERR-049.
- AC-NFR-06/07 passed in BackendApplicationTests.validationAndServerErrorsAreSafe, everyWorkerReportsDurationAndResult and failedRunSurvivesAndRetryHasIndependentHistory, PartnerTests.abandonedDeliveryAndCleanupPreserveInboxAndAudit and RecoveryTests.expiresAtFifteenMinutesAndCleansUp. A disposable network-isolated backend removed a synthetic 31-day log and retained a 29-day log. Internal stayinn.job.duration reported all seven jobs. PostgreSQL showed all seven successful startup jobs, six recurring jobs and two attributed manual requests without failed or partial outcomes. Hourly cleanup was exercised on startup and in tests. SchedulesTests.allClocksDispatchTheSameWorkersAfterStartup verified all seven UTC schedules.
- backend/mvnw.cmd -B -o -ntp clean verify "-Djacoco.append=false" passed 203/203, including 112 HotelTests. scripts/Measure-BackendCoverage.ps1 measured 3403/3520 overall (96.68%) and 3001/3078 business lines (97.50%). npm.cmd run api:generate and api:check passed. VITEST_MAX_WORKERS=1 npm.cmd test -- --watch=false --coverage passed 132/132 with 3214/3388 business lines (94.86%) and 100% lines in features/jobs.
- Compose production build, five healthy local services and four HTTPS routes via infrastructure/deploy.ps1 -SmokeOnly passed. With STAYINN_RESTART_CHECK=1, npx.cmd playwright test e2e --workers=1 passed eight enabled cases with nine gated skips. TC-US10-02 in administration.spec.ts verified Guest exclusion, seven controls at 360/768/1440 px, keyboard execution and the returned run ID. Partner and registration journeys repeated TC-US10-01.
- The isolated npx.cmd playwright test e2e/hotel.spec.ts e2e/reviews.spec.ts -g TC-US0[39]-0[13] --workers=1 passed 2/2 with hotel, commission, reports, review and review restart flags. Confirmed notification links, booking, commission, reports and review persistence. Stopped stayinn-catalog and preserved volumes. Deployment and hosted checks remain open.

## UI enhancement · Harish R · 2026-12-31

UI-01 baseline on enhance at 83441df. Chromium at 360, 768 and 1440 px covered home, login, registration, search, trips, hotels and accounts with synthetic sessions and empty responses. Admin header heights were 205, 151 and 98 px. Guest and Partner links wrapped at 360 px. Search placed occupancy after submit. The local public city catalog is empty. Hide shortcuts without destinations and avoid invented inventory. Keep stayinn-image-list.md and frontend/public/test/ untracked.

UI-02/03 · Guest home and discovery. See frontend/src/app/features/home.ts, search/bar.css and search/results.ts. TC-US01-01 navigation and interface.spec.ts catalog shortcuts passed 6/6 in Chromium against Angular at 360/768/1440 px. Shortcut tests use fixtures.

UI-04 through UI-07 · Hotel section navigation, photo fallbacks, room choice and summary, auth and profile layout, checkout and confirmation, trips, reviews and inbox. See features/stay, auth, booking and notifications. Angular passed 133/133 with 3228/3405 lines (94.80%) including stay.spec.ts missing photo recovery before the operations shell changes.

UI-08/09 · Partner and Admin navigation, hotel controls, desk, availability, tables, filters, jobs and reports. See app.html, app.ts, app.css, features/ and interface.spec.ts. The sidebar collapses on desktop. Mobile uses a modal drawer. Chromium verified keyboard focus, role-specific links, hidden job controls and restricted Partner access. The final header has a 64 px minimum height. The production frontend and four HTTPS routes passed on stayinn-local.

UI-10 · Frontend at 58d077c with updated coverage and test assertions. Angular passed 135/135 in 24 files. Line coverage was 3262/3444 (94.71%). Compose rebuilt the local frontend and infrastructure/deploy.ps1 -SmokeOnly passed all four routes. Home fit at 320/360/768/1024/1440 px. Chromium passed 15 enabled cases with nine opt-in skips, including seven interface.spec.ts cases. See ERR-050. No backend code or API changes.
Isolated Chromium passed TC-US03-02/03, TC-US05-02, TC-US06-01/02 and TC-US09-01 on stayinn-catalog. Stopped all five isolated services with volumes preserved. The five regular services remained healthy. Three gated payment journeys, restarts, hosted checks and release-only checks were outside this run.

## UI content and imagery · 2026-12-31 · Harish R

Second pass on enhance from c971129, DEC-277. See frontend/src/app/features/home.html, home.ts, booking-guide.ts and about.ts. Four temporary JPEGs support the homepage and city cards. Additional city lookups resolve photographed destinations beyond page one. A single availability search uses the first active catalog city and default one-night stay for two adults. No results or a failed lookup hides featured listings. The FAQ and editorial sections stay available. The local sourcing checklist remains untracked.

Guest and workspace content · features/search and stay expose amenity lists, capacity comparisons, policies and empty search recovery. Auth and My Trips explain next actions. Notifications group each page by local day. Partner onboarding retains profile access, queues explain review scope and reports distinguish room-nights from arrivals. Angular passed 136/136 (3344/3534 lines, 94.62%). Production frontend built and infrastructure/deploy.ps1 -SmokeOnly passed four HTTPS checks. The running frontend contains the four new JPEGs and excludes test fixtures and collages.

At 4365639, npx.cmd playwright test e2e --workers=1 passed 17 enabled cases. The isolated catalog, coupons, hotel and reviews suites passed TC-US03-02/03, TC-US05-02, TC-US06-01/02 and TC-US09-01. Three gated online payment journeys were skipped. Stopped stayinn-catalog with volumes preserved and confirmed all five stayinn-local services healthy. See SES-052 and ERR-051.

## Partner Add Hotel and correction wizard · Harish R · 2026-12-31

On enhance from ff6711d. DEC-278 and ERR-052 cover BR-CAT-05/06/07 and BR-SRC-01. See frontend/src/app/features/hotel/room-draft.ts, rooms.html, wizard.ts and photos.ts. npm.cmd test -- --watch=false --coverage passed 141 tests with 3414/3579 lines (95.38%). Isolated e2e/hotel.spec.ts passed TC-US03-03 and TC-US05-02 before the final validation message adjustment. Final Chromium e2e/room-wizard.spec.ts verified generated and custom numbers, collisions, immediate warning clearance, removal, occupancy preservation, review and Back with a simulated Partner. Checked 320/360/768/1440 px. Production frontend, five local services and four HTTPS smoke checks passed.

## Shared Partner workspace · Harish R · 2026-12-31

On enhance from 38167f9. PW-01 compacts physical room and occupancy entry in Add Hotel and corrections. Browser coverage includes desktop alignment, steppers, mobile fit and custom limits. Harish R requested combined verification after the implementation commits.

PW-10 extends API-NTF-01 to API-NTF-03 with optional hotelId. Updated the Angular client and HotelTests for owned hotel filtering, page totals, booking destinations and shared read state. Backend verification was already underway before the verification order changed. It passed 204 tests.

PW-02 through PW-11 connect the shared Partner dashboard, portfolio filters, hotel operations and scoped inbox. See DEC-280, frontend/src/app/features/partner/workspace.ts and frontend/e2e/workspace.spec.ts. Combined verification is recorded below.

At 049d208 Angular passed 146 tests. Follow-up unit coverage exercises rendered dashboard retry, onboarding, inventory loading, route redirects, hotel selection and both guest limit adjustments.

### Shared workspace verification · 2026-12-31

Implementation c642c99 with corrections through 7ee5faf and browser coverage through 6bf2105. After committing the implementation, Maven clean verify passed 204 tests. Generated client consistency and TypeScript checks passed. Angular passed 149 tests with 3580/3755 lines covered (95.33%). The production Compose build, four HTTPS checks and all 19 enabled regular Chromium journeys passed together on the final regular run. Five-second profile checks timed out on earlier runs. Their original timeouts were preserved.

All six enabled isolated catalog, hotel, coupon, booking and review journeys passed across runs, including both hotel cases after ERR-056 and ERR-057. The three opt-in online payment journeys were skipped. Chromium also verified room controls at 320, 360, 768 and 1440 px, direct hotel-only notification requests and switching within Notifications. All five local services healthy. Isolated catalog stopped with volumes preserved. Master unchanged.

## Guest experience · Harish R · 2026-12-31

On ui/enhance-guest-dashboard from d46ab90 after Partner merge. GU-01 through GU-14 follow DEC-281. Combined verification follows the implementation commits.

GU-01 · Link to the booking FAQs and keep the developer documentation route available. Add shared loading and card styles with reduced motion support.

GU-02 - Group decimal prices without rounding and expose the public hotel cover on owned bookings.

GU-03 - Use the signed-in guest profile and first upcoming booking with independent fallbacks.

GU-04 - Emphasize full stay totals, ratings and photos with accessible mobile price actions.

GU-05 - Show arrival times and a direct path to room selection alongside gallery and hotel details.

GU-06 - Distinguish selected rooms and display price changes in guest language.

GU-07 - Offer explicit payment choices and show the ten-minute deadline for online payment.

GU-08 - Show a clear booking reference, deadline and payment recovery guidance.

GU-09 - Use property images, readable stay dates and context-specific actions and empty states.

GU-10 - Distinguish original dates, new payment deadlines, cancellation costs and refund progress.

GU-11 - Group security settings and explain verification and recovery in plain language.

GU-12 - Link stay updates directly to bookings and clarify price and cancellation errors.

GU-13 - Adapt trip facts and checkout fields to small screens and distinguish hotel links for screen readers.

GU-14 - Exercise deadlines, monetary precision, responsive trips and public cover access before combined verification.

### Guest verification · Harish R · 2026-12-31

On ui/enhance-guest-dashboard at 3862823 the final Angular run passed 152 tests with 3607/3786 lines (95.27%). Maven clean verify passed 204 tests. Client generation, API drift and TypeScript checks passed. Chromium completed all 20 enabled regular cases in one run, including guest-experience.spec.ts. Six enabled isolated cases passed across runs. The sign-in restoration check passed separately after ERR-061. Three opt-in payment-provider journeys were skipped. The original five-second password recovery check passed on rerun.

Desktop and mobile visual checks used mock guest data with repository images. The last guest copy and mobile header edits after visual review are covered by the final build and Angular rerun. The full browser suites used the previous frontend image. No release-only image boundaries or burst tests ran. No changes to the master or booking rules.

### 2026-12-31 · Guest landing and shared profile controls · Done

DEC-282 and ERR-062 on ui/enhance-guest-dashboard through 09bc6ee. All 44 focused Angular tests (auth, partner and stay) and both Playwright journeys (registration.spec.ts and administration.spec.ts, TC-US02-01 through TC-US02-04) passed. Production frontend built and stayinn-local frontend healthy. Unrelated suites and the isolated review journey were not run.

### 2026-12-31 · Admin and Partner workspaces

Branch ui/enhance-admin-partner-workspaces from ba4b26d. DEC-283 to DEC-285 and ERR-063 to ERR-064 cover the workspace shell, Admin dashboard and queues, inventory tabs and physical room board. Migration V27 and API-DSK-04/07 keep named occupants separate from the booking contact. No new role. See README.md and REQ-007.

The full Maven run passed 203 of 204 tests, including all 113 HotelTests. After restoring default search scope the nine AdministrationTests passed separately. The full Maven verify command was not repeated. Angular passed 158 tests with 3696/3923 lines (94.21%). The 12 focused dashboard, shell and inventory tests passed after the layout and tab adjustments. The final selector change is covered by the production build and browser verification. The regular browser suite passed 20 cases with 9 opt-in skips before the final layout and tab adjustments. Isolated catalog and two-room check-in passed separately. Desktop and mobile dashboard checks used sample data. Client regenerated from backend/target/openapi.json in 8faf53d.

Final isolated TC-US03-03 including TC-US04-01 through TC-US04-03 passed on bafef29 after ERR-064. Workspace implementation done. The regular development frontend and backend were rebuilt. No release-only tests were run.

### 2026-12-31 · Partner workspace refinement

Use the shared workspace-controls.css for Front desk, Availability & rates and Room management. Align Refresh with the page heading, leave inventory navigation in the sidebar and show a single Open hotel action on Partner tiles. Keep correction access in Hotel details for rejected submissions. See frontend/e2e/hotel.spec.ts for the updated paths.

The production frontend build passed and the local frontend is healthy. Both focused Playwright cases passed (workspace.spec.ts and room-wizard.spec.ts), including physical room actions and pagination at 360px and 1440px. A separate browser check with a simulated Partner reached Add hotel, Edit hotel and Explore stays. No full regression run for this layout change.

### US11-03 - TC-US11-03 - 2026-12-31 - Harish R

Branch feature/ep11-seeder-and-release-verification from 3398e7a under DEC-286. Planning e6f7393, photographs 77e7ba4, loader acc4d3d and Compose e63d869. No changes to Flyway, the master, REST contracts or the Angular client.

- Root docker compose up --build -d applied V1 through V27 and populated the separate demo on 8445. PostgreSQL showed 15 hotels including 12 sellable, 360 rooms including 288 sellable, 60 images, 2,400 bookings, 600 reviews and 248 historical refunds. Arrivals spanned 31 October 2026 to 28 February 2027 on the 31 December load. All seven states were present before the four holds expired normally.
- Rebuild logged a seed skip. The 2,400 booking references had the same aggregate fingerprint before and after. The original development project on 8443 remained separate.
- node --env-file=.env frontend/e2e/demo.mjs passed all eight logins, three-city search, listings, cover retrieval, inbox, trips, cross-Guest and cross-Partner access checks. No cancellation on this persistent demo. The later Suite and early departure examples apply only to fresh loads.
- Maven passed 12 tests in StayPricingTests, SettlementTests, DiscountTests, RazorpayTests and DepartureAmountsTests. AC-AUT-05 demo logins and local AC-OPS-03 covered. Full regression, hosted checks, real gateway checkout and release performance testing remain outside this run.
- Fresh PostgreSQL Testcontainers run at the 5e3448a source passed DemoSeedTests.demoCancellationSettlesOnceWithoutGateway. Verified early refunds, sold-out and last-room nights, cancellation twice with one processed local refund and no gateway calls. US11-03 done locally. EP-11 remains open.

### 2026-12-31 - Public API documentation links (AC-OPS-01)

Added Developer resources to frontend/src/app/app.html. All five app.spec.ts tests and the demo frontend build passed. Signed-out Chromium opened Swagger UI and OpenAPI Specification in separate tabs on 8445. No horizontal overflow at 360, 768, 810 or 1440px.

### US11-03 - local configuration - 2026-12-31 - Harish R

From 8124d70 on feature/ep11-seeder-and-release-verification, DEC-287 retains the original Nginx configuration. Verified Windows setup migration, unchanged existing settings, fresh certificate generation and rejection of a partial pair. Executed the README Bash setup twice in an isolated Linux container. OpenSSL verified localhost and checksums stayed stable. No separate native Linux Compose run.

On Windows, Compose validation, frontend rebuild, nginx -t, four deploy.ps1 smoke paths on HTTPS 8445 and all eight demo.mjs logins passed. All five services healthy. Existing volumes preserved and demo seed skipped. Public HTTPS returned 200 for /, /api/v1/cities and /v3/api-docs. Origin certificate validation by the connector remains unverified. Full release testing remains pending.

### US01-02 - Manual pipeline - In progress

Harish R · 2026-12-31 · feature/us01-02-jenkins-pipeline from e84ae5f · implementation 9f90c13. See [the operator guide](../../infrastructure/jenkins.md), DEC-288 and DEC-289.

PowerShell parser accepted infrastructure/*.ps1 and scripts/Measure-BackendCoverage.ps1. Synthetic JUnit redaction, runner failure, Java preflight, limit and 90/91 percent coverage boundary checks passed. Local script execution policy blocked direct invocation, so the coverage fixture used the same source in memory. Groovy 4.0.29 ran infrastructure/plan-test.groovy for six modes, invalid plans and failure limits with simulated Jenkins steps. Docker Compose config rendered the test and hosted variants with placeholders. No containers started.

Pending TC-US01-01, TC-US01-02, AC-OPS-02 and AC-NFR-03. No Jenkins execution, application suites, live scans, Docker Hub publication, data changes or rollout. Load checks remain pending under US11-01.
