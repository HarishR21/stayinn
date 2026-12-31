# Error and Resolution Log

Records errors, bugs, build/migration failures, concurrency surprises, and deployment issues encountered during implementation—so future Codex sessions do not repeat the same mistakes.

---

## Entry Template

```markdown
### `ERR-NNN` — <Short Title>
- **Date:** YYYY-MM-DD
- **Area / Module:** e.g. `BE-07 Bookings`, `INF-02 Deploy`
- **Symptom / Error:** Exact error message or failing behavior
- **Root Cause:** Why it happened
- **Fix Applied:** Files/commits/config changed
- **Verification:** Test or command proving it's resolved
- **Preventive Rule:** What future sessions must do to avoid repeating this
```

---

## Recorded Errors

### ERR-001 — PostgreSQL rejected Asia/Calcutta

2026-12-29 · Flyway could not open the initial JDBC connection when the Windows JVM supplied the legacy zone. Set UTC at JVM startup in backend/pom.xml and backend/Dockerfile. Hibernate time settings alone apply too late. BackendApplicationTests passed on PostgreSQL 17.

### ERR-002 — Spring configuration collision

2026-12-29 · Contract and its factory method both registered as contract, causing BeanDefinitionOverrideException. Use stayInnApi in config/Contract.java. Keep bean overriding disabled. BackendApplicationTests.exportContract passed.

### ERR-003 — Development image availability and readiness

2026-12-29 · Docker Hub denied the upstream MinIO pulls, Quay returned 401 and the old downloads returned 410. The digest-pinned Bitnami legacy MinIO build in infrastructure/compose.yml initialized a private bucket. Keep it isolated from public traffic. Temurin JRE lacks curl, so the backend probe uses Bash and checks the readiness HTTP status. All five services became healthy.

### ERR-004 — UI and contract build checks

2026-12-29 · Fontsource 6 did not export latin.css. Import index.css in frontend/src/styles.css. Generated comment whitespace failed git diff --check. Normalize trailing whitespace in scripts/client.mjs on both output and comparison runs. Angular build, Vitest and api:check passed.

### ERR-005 — Browser navigation and certificate checks

2026-12-29 · Clicking About after keyboard focus on the skip link lost the click when the header moved. Position the skip link outside normal flow and wait for the route before refresh. Playwright request calls also needed NODE_EXTRA_CA_CERTS for the local leaf. Use curl.exe with loopback proxy bypass for smoke requests after Invoke-WebRequest timed out. All four browser checks and HTTPS smoke routes passed without disabling client TLS verification.

### ERR-006 — Registration test setup and generated contracts

2026-12-29 · GuestRegistrationTests initially failed during Spring startup. The mail health contributor required JavaMailSenderImpl. Mock the concrete sender in this test to retain health configuration. Springdoc also treated CsrfToken as a query parameter. Hide the framework parameter in AuthController and check the generated csrf() signature. Normalize generated TypeScript final newlines in scripts/client.mjs so git diff --check and drift checks agree.

### ERR-007 — Verification form reloaded

2026-12-29 · The standalone OTP control did not attach an Angular form directive. The browser reloaded /register before any verification POST. Handle submit explicitly and prevent default in frontend/src/app/features/auth/register.ts. Cover verification through profile and logout in frontend/e2e/registration.spec.ts.

### ERR-008 — Unknown request fields returned 500

2026-12-29 · Rejecting the unlisted role field raised HttpMessageNotReadableException. The shared fallback treated malformed body and path inputs as server failures. Map these exceptions to safe HTTP 400 responses in shared/ApiErrors.java. Exercise a valid registration payload with a forbidden role in GuestRegistrationTests.rejectRoleAndUntrustedOrigin.

### ERR-009 — Ambiguous password selector

2026-12-29 · Both the Password tab panel and its input have the accessible name Password. Playwright rejected a broad getByLabel locator before entering credentials. Target input#password in frontend/e2e/registration.spec.ts while retaining the tab labels. TC-US02-01 and TC-US02-02 passed in Chromium.

### ERR-010 — Business coverage filter selected only session expiry

2026-12-29 · PowerShell combined the source predicates left to right and returned only 11 lines. Group each package and class condition in scripts/Measure-BackendCoverage.ps1. Cross-check the selected rows against JaCoCo CSV when extending the set. Verified 230/235 business lines for US02-02.

### ERR-011 — Reset test retained the current password requirement

2026-12-29 · Harish R · The Angular test changed an already mounted password form from change to reset mode. Its current password validator remained active. In frontend/src/app/features/auth/recovery.spec.ts, mount a separate reset form with its mode set before the first render, matching the reset page. Angular passed 20/20 and the Chromium reset journey passed.

### ERR-012 — Recovery feedback and audit attribution

2026-12-29 · Harish R · The UI claimed delivery on HTTP 202 even after asynchronous delivery failed. AuthHistory also treated the recipient as the actor. Use neutral retry instructions in recovery.ts, preserve the target in account_id and store actor_id separately in V5__audit_actor.sql. RecoveryTests checks anonymous, signed-in and system events, failed delivery cleanup and retry. Historical actor IDs remain unknown.

### ERR-013 — Reset returned a different signed-in account to its profile without explanation

2026-12-29 · Harish R · The login guard restored the caller’s valid session after a successful reset for another account. Refresh the session in recovery.ts before redirecting. Show completion and a profile link if the caller remains signed in. Verified by resetOnlyRevokesTargetAndAuditsSignedInCaller and recovery.spec.ts.

### ERR-014 — Account test left the verification page too early

2026-12-29 · Harish R · In frontend/e2e/administration.spec.ts the email appeared on the verification page and the profile. Wait for /profile and the persisted mobile before testing the Guest redirect from /admin/accounts.

### ERR-015 — Escape could not dismiss the account dialogs

2026-12-29 · Harish R · Angular prevents the default browser action when a template listener returns false. The previous cancel expression returned false while idle. In accounts.html and deactivate.ts allow native cancellation when idle and suppress it only during submission. TC-US02-04 checks dismissal and reopening of both dialogs.

### ERR-016 — Notification tests shared background work

2026-12-29 · Harish R · DeliveryWorker ran between tests while the mock Clock was reset. Accumulated Admin deliveries also filled a bounded dispatch batch before the current applicant. Disable automatic dispatch in backend/src/test/resources/application.properties, invoke the worker with an explicit clock and finish due work after each PartnerTests case. Keep the ten-second production schedule and test parallel claims separately.

### ERR-017 — Restart exceeded the Partner browser check

2026-12-29 · Harish R · The local backend process took 97 seconds to start during concurrent verification. The proxy still returned 502 at the 90-second test deadline. frontend/e2e/partner.spec.ts now polls for HTTP 200 for up to 180 seconds. TC-US03-01 passed with STAYINN_RESTART_CHECK=1 and in the combined Chromium run.

### ERR-018 — Browser timeouts during simultaneous local checks

2026-12-30 · Harish R · With two Compose stacks and Angular coverage running, five-second assertions expired during catalog navigation, Partner review and password change. frontend/e2e/catalog.spec.ts now allows 20 seconds for assertions. Run the catalog check separately as in README.md. It passed with a backend restart, then all seven existing Chromium checks passed unchanged after stopping the isolated stack.

### ERR-019 — Concurrent hotel decisions

2026-12-30 · Harish R · HotelTests.concurrentReviewAndCityChange exposed a deadlock between approval and rejection. Approval locked the owner before the hotel. Rejection locked the hotel first and could require an owner key-share lock through a recipient reference. HotelReview.decide now locks the owner first on both paths. Verify one successful transition, one 409 and only one new history row.

### ERR-020 — Angular timeout during parallel verification

2026-12-30 · Harish R · The empty portfolio case in frontend/src/app/features/partner/partner.spec.ts exceeded five seconds during a simultaneous Compose rebuild and Maven verification. The unchanged suite passed 41/41 in isolation. Run resource-intensive checks sequentially on this development host.

### ERR-019 and ERR-020 follow-up · 2026-12-30 · Harish R

US03-04 kept the owner-first lock order. HotelTests.concurrentReviewAndCityChange and editAndSuspensionSerializeOnOneRevision passed. Angular passed 46/46 and Chromium passed 9/9 in separate runs without timeout changes.

### ERR-021 — Room amenities remained empty after loading

2026-12-30 · Harish R · TC-US04-01 stalled at the shared amenity checkbox. The browser reported "No amenities available" after loading. In frontend/src/app/features/inventory/types.ts, mutating the array already supplied to Options did not refresh the child input. Supply a new array on each page. management.spec.ts now delays the catalog response until after the first render. Keep a per-action timeout in frontend/e2e/hotel.spec.ts so missing controls surface promptly. The delayed-response test and full Chromium journey with restarts passed after the fix.

### ERR-022 — Optional preview revisions blocked the pricing client build

2026-12-30 · Harish R · npm run api:check reported TS2769 in rates.ts. The generated RatePreview permits missing revisions while RateEdit requires both. Validate the response before enabling confirmation and keep the verified revisions together. The incomplete-preview test in rates.spec.ts verifies that no save starts without a rate version. API drift, production build and Angular tests passed after the fix.

### ERR-005 and ERR-020 follow-up · 2026-12-30 · Harish R

US05-01 repeated the local certificate and parallel startup issues. Set NODE_EXTRA_CA_CERTS to the local localhost.crt in each PowerShell session running Playwright. Registration and documentation requests then passed. app.spec.ts timed out during Compose startup. The unchanged Angular suite passed 70/70 in isolation.

### ERR-023 — Page transition raced the single-card assertion

2026-12-30 · Harish R · In frontend/e2e/search.spec.ts, AC-SRC-07 could resolve ten previous cards immediately after browser Back. Wait for the expected one card on page two before asserting its refreshed total. Keep the independent check that page one has ten results.

### ERR-024 — Stale review response class during verification

2026-12-30 · Harish R · Spring could not load DiscoveryController$ReviewPage after the nested response moved to PublicHotel during a running verification. Keep the sources and compiled output stable during Maven runs. After the pause, a fresh backend/mvnw.cmd -B -o -ntp "-Djacoco.append=false" clean verify passed all 100 tests and exported the updated API.

### ERR-025 — Details navigation matched the search card

2026-12-30 · Harish R · AC-SRC-07 could match the same hotel name on the search card before details loaded, causing Back to leave the results. frontend/e2e/search.spec.ts now waits for the hotel URL and level-one heading before Back, then verifies the search URL, page and price filter. All eight regular Chromium checks passed.

### ERR-026 — Editing occupancy raced the second room render

2026-12-30 · Harish R · TC-US05-01 filled the last adult control before Room 2 appeared, leaving Room 1 empty. Scope both controls to the Room 2 fieldset and verify the guest total before submitting. All three isolated Chromium tests passed in frontend/e2e/catalog.spec.ts and hotel.spec.ts.

### ERR-027 — Angular home render timed out during coverage

2026-12-30 · Harish R · frontend/src/app/app.spec.ts exceeded five seconds during the full suite under local memory pressure. Rerunning npm test -- --watch=false --coverage with VITEST_MAX_WORKERS=1 passed 85/85 without changing the timeout. Limit parallel workers on constrained machines.

### ERR-028 — Automatic no-show sweep fired against a mocked clock

2026-12-30 · Harish R · The first backend verification logged a null instant in NoShows.sweep during an unrelated Spring test using a mocked Clock. Disable the cron trigger in backend/src/test/resources/application.properties alongside the other scheduled jobs. HotelTests.bookingNoShowSweepAndCutoff calls the worker directly and checks repeat execution. The application schedule remains every five minutes.

### ERR-029 — Booking reference matched a closed dialog

2026-12-30 · Harish R · TC-US06-02 in frontend/e2e/coupons.spec.ts matched both the visible reference and the hotel plus reference inside the closed cancellation dialog after reload. Use an exact text match for the standalone reference. Cancelled the interrupted fixture through My Trips after checking zero due.

### ERR-030 — Missing capacity limits in booked room snapshots

2026-12-30 · Harish R · BookingInventory.sell serialized the public RoomOption, which contains prices and amenities but omits capacity limits. Capture all three limits in the same locked insert (DEC-264). HotelTests.bookingPreservesCapacityAfterTypeEdit verifies the original values after a Partner edit.

### ERR-031 — Browser test prerequisites

2026-12-30 · Harish R · Without NODE_EXTRA_CA_CERTS the Playwright API client rejected local TLS. Without TEST_ADMIN_PASSWORD the regular Admin and Partner tests skipped. Use the README settings in the test process. Start the entire isolated Compose development profile and check all five services. Targeting frontend alone left Mailpit and MinIO stopped.

### ERR-032 — Payment test fixtures and local resource limits

2026-12-30 · Harish R · The V17 constraint rejected the old zero-due trip fixture when its state alone was changed to pending. Supply an online method and deadline in the grouping test. Disable payment job schedules around mocked clocks and invoke the workers directly. Concurrent Docker image builds, Testcontainers startup and unrestricted Angular coverage caused worker and Ryuk timeouts. Limit Vitest and Angular builds to two workers and separate the heavy runs. Backend and frontend reruns passed.

### ERR-033 — Docker backend restart failure

2026-12-30 · Harish R · The regular Playwright Partner restart received a zombie PID error. Registration and Swagger subsequently failed. HTTPS on 8443 timed out while 8444 still answered. Docker VM init.log reported Java and a kernel worker blocked for over 241 seconds. Compose up and a Docker Desktop restart did not immediately restore service. Verify both HTTPS and service health and rerun the journeys after recovery. Preserve all named volumes.

### ERR-034 — Rejected refund stayed in SUBMITTING

2026-12-30 · Harish R · Razorpay Test Mode returned HTTP 400 for a captured payment. The worker previously looked up the missing refund indefinitely. RazorpayGateway now sends X-Refund-Idempotency with the refund UUID. Refunds records request rejection, checks existing refunds first and retries with the same receipt and amount only if there is no provider ID and the provider returns an empty list. An uncertain response stays eligible for reconciliation. Do not infer a specific rejection reason from the generic provider message. See HotelTests.onlineRefundRejectionAndRetry and TC-US07-01. Allow a full five-minute reconciliation interval before asserting PROCESSED.

### ERR-035 - Arrival-day test lost the Guest session

2026-12-30 · Harish R · In backend/src/test/java/com/stayinn/HotelTests.java, settlementTwoRoomsWholeStayOnly advanced the clock past session expiry. API-CAN-02 returned 401 before validating the extra roomTypeId. Sign in again after the time jump and assert 400, an unchanged confirmed stay and successful whole-stay cancellation (AC-CAN-02).

### ERR-036 - Replacement quote failed outside the discovery view

2026-12-30 · Harish R · The initial API-CHG-01 integration tests exposed a missing city alias after bypassing sellable_hotel for existing stays. SearchInventory now joins the city through the hotel and checks sellable_hotel for ordinary searches. HotelTests.moveDeskPreviewConsentAndSuspension and movePaidOverlapAndCapture verify both paths.

### ERR-037 - Added nights alone did not protect continuous placement

2026-12-30 · Harish R · A maintenance block could leave a different room available on the added night while making the full replacement impossible. RoomSchedule now checks the proposed continuous stay as well as the original plus incremental holds before accepting writes. See HotelTests.moveProtectsContinuousStayDuringMaintenance and AC-CHG-04.

### ERR-038 - Scheduled expiry during mocked-clock setup

2026-12-30 · Harish R · The scheduler ran DateMoves.sweep while a test clock returned null between fixtures. Disable stayinn.moves.cron in backend/src/test/resources/application.properties alongside the initial hold job. HotelTests.moveExpiryAndLateCapture exercises two concurrent sweeps explicitly. Production scheduling remains enabled.

### ERR-039 - Browser checks during simultaneous restarts

2026-12-30 · Harish R · The first regular Chromium run missed the five-second Partner login redirect. The retry passed Partner but registration saw a 502 past the 60-second restart window and Swagger UI did not load in time during overlapping local and isolated restarts. Run the regular restart suite on its own after stopping the isolated stack and finishing Maven. Keep the original timeouts. See SES-041.

### ERR-040 - Quotes failed for provisional demand

2026-12-30 · Harish R · StayCapacity uses unpersisted probes without IDs. Looking up null in the immutable arriving set in RoomSchedule.allocate caused a 500 on quotes. Check for a commitment ID before testing arrival membership. HotelTests.bookingDeskAndOwnership and deskAccessSearchAndReceipt passed after correction. Keep Maven runs sequential because recompilation during an earlier test startup temporarily removed SessionExpiry.class.

### ERR-041 - Maintenance and check-in deadlocked

2026-12-30 · Harish R · HotelTests.deskBlockedRoomAndMaintenanceRace exposed a PostgreSQL cycle. Maintenance held the owner account while waiting for inventory. The receipt foreign key needed that account after check-in locked inventory. Arrivals.lock now takes a shared account lock before room locks and rechecks active status.

### ERR-042 - Pending date changes competed for the same room

2026-12-30 · Harish R · RoomSchedule checked each replacement in isolation. BR-INV-03 requires feasible combinations. Check held plans on reservation, search, maintenance and assignment. HotelTests.twoPendingMovesMustFitTogether covers a shared night between two blocks.

### ERR-043 - Search hid expired holds until cleanup

2026-12-30 · Harish R · SearchInventory and StayCapacity counted unreleased holds after the BR-INV-02 deadline. Use one server instant for nightly counts and continuity. HotelTests.quoteIgnoresExpiredPaymentBeforeSweep and quoteIgnoresExpiredMoveBeforeSweep check both sides of expiry.

### ERR-044 - Repeated provider requests for historical failures

2026-12-30 · Harish R · Payments.sweep loaded every OPEN and FAILED order on every pass. V22 and DEC-273 bound each claim and retire reconfirmed failures. HotelTests.paymentPollBatchIsBoundedAndFair and paymentPollRequiresFreshFailureAndAcceptsLateEvidence exercise the queue and late capture path.

### ERR-045 - Dashboard tests ran outside the frontend coverage selection

2026-12-31 · Harish R · The Angular suite ran reports.spec.ts but the coverage include list in frontend/angular.json omitted features/reports. Added the folder and reran all 124 tests. Verify new feature folders appear in the coverage table as well as the test list. Reports reached 97.14% line coverage.

### ERR-046 - Windows command wrapper split the combined Playwright filter

2026-12-31 · Harish R · npx.cmd interpreted the alternation pipe as a command separator. From frontend with the isolated EP-09 flags enabled, `npx.cmd playwright test e2e/hotel.spec.ts e2e/reviews.spec.ts -g TC-US0[39]-0[13] --workers=1` selected both intended cases and passed 2/2.

### ERR-047 - Incomplete local Maven package

2026-12-31 · Harish R · The focused departureManualReceiptAndOwnership test passed, then Spring Boot repackage could not find the main class in the incomplete archive. The cause was not reproduced. The 19-test rerun packaged successfully. With sources stable, `backend/mvnw.cmd -B -o -ntp clean verify "-Djacoco.append=false"` passed 196/196 and generated the runnable archive. Check the final build result separately from Surefire counts.

### ERR-048 - CSRF metadata in manual sweep tests

2026-12-31 · Harish R · MockMvc csrf() adds a servlet parameter named _csrf. Rejecting every parameter returned 400 on an authorized sweep. Its asHeader() variant returned 403 under SPA CSRF handling. JobController excludes only the framework token from the parameter check and rejects query strings, other parameters and bodies. HotelTests.manualJobAuthorizationAndDeadlines passed with CSRF protection active. Verify the Angular header through TC-US10-02.

### ERR-049 - Browser assertions expired during authentication

2026-12-31 · Harish R · The five-second checks in frontend/e2e/administration.spec.ts and partner.spec.ts expired while registration, Admin activation or Partner sign-in still displayed busy controls. Start waiting for the matching HTTP response before the click, assert registration and sign-in 200, activation 204 and replay 400, then verify the UI. The regular suite passed 8/8 enabled cases with STAYINN_RESTART_CHECK=1, including the Angular CSRF request for TC-US10-02.

### ERR-050 - Catalog shortcuts and homepage test assumptions

2026-12-31 · Harish R · The public city endpoint returned 400 for size 6. Request an allowed size of 10 and display at most six shortcuts. app.spec.ts covers request size and failure, and interface.spec.ts checks selection. Additional homepage headings also exposed a strict locator race in registration.spec.ts. Target the level-one title in scaffold, registration and reviews. The regular Chromium rerun passed all 15 enabled tests.

### ERR-051 - Navigation and selectors after adding page content

2026-12-31 · Harish R · partner.spec.ts unit coverage caught the missing profile shortcut on the empty portfolio. Keep it alongside first-listing guidance. The browser Partner test matched new explanatory text instead of the disclosure, so target the history summary. Scope hotel occupancy to stay-search now that FAQs use summaries too. After sign-out the longer homepage put Sign in beyond the keyboard test’s traversal. app.ts returns focus to the logo on later home activations. registration.spec.ts verifies focus without increasing the tab limit. Angular 136/136 and Chromium 17/17 enabled passed.

### ERR-052 - Room count and occupancy in the listing wizard

2026-12-31 · Harish R · The type count was read-only and Add rooms appeared after photos. Changing total occupancy overwrote both guest limits. In features/hotel/rooms.html, room-draft.ts and wizard.ts, put numbering beside type details, preserve customized limits and show incomplete batch errors at the controls. Keep draft state outside the listing request. See room-draft.spec.ts and e2e/room-wizard.spec.ts.

### ERR-053 - Physical room entry consumed a full section

2026-12-31 · Harish R · Shorten numbering, start and floor controls and keep Add rooms in the same desktop row. Reflow within narrow containers. Preserve batch validation and individually edited guest limits. See frontend/e2e/room-wizard.spec.ts.

### ERR-054 - Optional occupancy in the generated client

2026-12-31 · Harish R · Angular strict templates rejected arithmetic on optional UnitType.occupancy. Use a numeric fallback for the stepper and a nullable HTML maximum. Keep the raw field bound so required validation still reports an empty input.

### ERR-055 - Account inbox requested during hotel route resolution

2026-12-31 · Harish R · Chromium showed a global request between session refresh and the resolved hotel on direct entry. Wait for navigation to finish before starting inbox polling. The workspace browser test uses the hotel-submissions endpoint and checks every inbox request on direct entry.

### ERR-056 - Returning Partner journey assumed a portfolio landing

2026-12-31 · Harish R · After reactivation a two-property owner signs in to the dashboard. TC-US04-01 now asserts the dashboard and follows Manage hotels before opening the property card. Existing inventory, rate and maintenance assertions remain in place.

### ERR-057 - Search check matched editorial cards during navigation

2026-12-31 · Harish R · TC-US05-01 could match three homepage articles before search completed. Identify the result by its exact hotel heading so price, image and availability checks apply to the submitted listing.

### ERR-058 - Guest display expectations after the wording update

2026-12-31 · Harish R · Four Angular assertions still expected a guest Swagger link, uppercase refund state or ungrouped search price. Check the Booking FAQs link, absence of developer navigation and exact formatted refund and hotel totals. The existing scaffold browser test still checks direct API documentation access.

### ERR-059 - Shared booking stylesheet exceeded the warning budget

2026-12-31 · Harish R · The production build warned about 4.39 kB of CSS shared between My Trips, payment details and date changes. Load the list layout only in Trips and keep the existing style budget.

### ERR-060 - Room summary and mobile header wording review

2026-12-31 · Harish R · Local Chromium review found a remaining reference to rooms being held, singular guest grammar and a new navigation display rule overriding mobile visibility. Clarify when prices can change, use a singular hint and let mobile navigation hide secondary links as intended. See stay.spec.ts.

### ERR-061 - Restored room selection used the old plural label

2026-12-31 · Harish R · The isolated TC-US05-02 assertion expected “0 adults · 1 children”. Match “1 child” in the second room and check that review made no booking submission. Keep the exact total and inventory checks.

### ERR-062 - Guest sign-in bypassed the personalized homepage

2026-12-31 · Harish R · Login and registration defaulted to Profile. The public homepage also lacks the profile guard that refreshes session state. Apply SessionInfo in frontend/src/app/core/guest-access.ts before navigation and verify the welcome text before opening Profile in frontend/e2e/registration.spec.ts (TC-US02-01 to TC-US02-03).

### ERR-063 - Account visibility and workspace controls

2026-12-31 · Harish R · AdministrationTests.filteringOwnershipAndDecisionAudit exposed expanded default search in API-USR-04. Preserve the default scope and request ALL or ADMIN explicitly. The old header toggle left a closing tag in frontend/src/app/app.html. Target the named confirmation dialogs and selected calendar night in component tests after separating detail panels and maintenance.

### ERR-064 - Maintenance displayed a different room type from the selected rooms

2026-12-31 · Harish R · TC-US04-02 found the first option selected while the correct Suite rooms were loaded. In frontend/src/app/features/inventory/availability.ts carry date and type across tabs and bind selection on the rendered options. Scope application links by their exact accessible names in frontend/e2e/hotel.spec.ts and partner.spec.ts.

### ERR-065 - Demo bootstrap and readiness

2026-12-31 - Harish R - TC-US11-03 exposed a missing room alias and swapped coupon audit columns in catalog.sql. The load rolled back to zero accounts and stays. Corrected both and verified the SQL on PostgreSQL. The initial high-resolution photo loop exceeded Compose readiness. DemoSeeder now subsamples, caches each JPEG and checks the uploaded bytes. infrastructure/demo.yml allows a longer first start. Use an explicit RowCallbackHandler for the maintenance loop to avoid a local compiler ambiguity.
The additional TC-US11-03 test caught later simulated sales using the last Suite. DemoStays excludes that slot from further generation only. The fresh PostgreSQL test passed after the correction.

### ERR-066 - Tunnel origin protocol mismatch

2026-12-31 - Harish R - TC-US11-03. During the HTTP experiment local checks succeeded but the public endpoint returned 502. Restoring the original HTTPS listener and required certificate pair restored public 200 responses. Match the demo tunnel origin to https://127.0.0.1:8445. Check connector trust separately from current-user certificate trust.

### ERR-067 - Local helper execution policy

2026-12-31 - Harish R - US01-02. Local PowerShell denied direct execution of scripts/Measure-BackendCoverage.ps1. The isolated synthetic check evaluated the reviewed script text with a disposable CSV. No machine policy changes. Confirm the Jenkins service account can run the reviewed PowerShell files before rollout. This check provides no Jenkins runtime evidence.
