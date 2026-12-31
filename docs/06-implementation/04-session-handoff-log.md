# Session Handoff Log

Short chronological log so each new Codex conversation knows where the previous one stopped and what to do next.

---

## Entry Template

```markdown
### `SES-NNN` — YYYY-MM-DD — <Short Focus>
- **Completed:** Bullet list with file paths / IDs
- **Decisions / Changes:** Reference `DEC-NNN` / `ERR-NNN` if any
- **Open / Blockers:** Anything unresolved
- **Next Recommended Step:** Exact task for the next session
```

---

## Sessions

### SES-001 - 2026-12-29 - Round 1 product scope

- Updated AGENTS.md, docs/README.md, docs/01-product/ and docs/06-implementation/. See the working agreement for discussion and commit rules.
- DEC-021 supersedes DEC-004. Each hotel has one owner. DEC-022 and DEC-023 cover web portals and delivery. Keep DEC-002 and DEC-003.
- Documentation only. Ownership references reviewed against master sections 01, 03 and 04. No application tests run.
- Next discuss Round 2 actors and onboarding before editing. See 01-implementation-status.md for pending rule reviews. Resume in this planning conversation after compaction.

### SES-002 - 2026-12-29 - Round 2 actors and onboarding

- Updated PRD-001 and PRD-003 in docs/01-product/ and started PRD-004. DEC-024 through DEC-032 extend existing onboarding and Admin permissions.
- Q5 and Q10 together allow discarding unsubmitted input without a persisted DRAFT. Q6 restricts approved hotel edits. Rejected applications retain DEC-006 resubmission.
- Documentation only. Check links, staged diff and master integrity before commit. No application tests.
- Next discuss Round 3 identity and authorization, including account approval, deactivation and correction of locked fields. See 01-implementation-status.md.

### SES-003 - 2026-12-29 - Round 3 authentication

- Added docs/02-requirements/03-auth-and-rbac-matrix.md (REQ-003). Updated PRD-001, PRD-003, PRD-004 and DEC-033 through DEC-043.
- Unverified accounts use email OTP only. Account approval remains separate. Restricted approved hotel fields stay immutable for Admins too.
- Documentation only. No application tests. Verify local links, decision IDs, whitespace and master integrity before committing.
- Next resolve REQ-003 open questions, then discuss Round 4 catalog and inventory. Do not silently choose OTP limits or change hotel states.

### SES-004 - 2026-12-29 - Round 3.1 verification and account lifecycle

- Updated docs/02-requirements/03-auth-and-rbac-matrix.md and docs/01-product/04-business-requirements.md. DEC-044 through DEC-050 cover all seven answers. DEC-048 supersedes DEC-040.
- Verify public registrations via OTP before activation. Invite additional Admins by email. All verified roles may use either login method. Demo accounts are preverified.
- Documentation only. Local links and decision references checked. No application tests.
- Next discuss Round 4 catalog and inventory before editing. See 01-implementation-status.md for remaining rule reviews.

### SES-005 - 2026-12-29 - Round 4 catalog and inventory

- Added docs/02-requirements/02-business-rules.md (REQ-002). Updated PRD-001, PRD-002, PRD-004 and DEC-051 through DEC-066. Use Harish R for future author entries per the working agreement and template.
- Count active physical rooms. Keep holds separate. Check simultaneous whole-stay feasibility before reserving and again on schedule or assignment changes. Assign numbers at check-in.
- Basic uploads are in scope. Choose local MinIO or a free cloud option during architecture planning. FUT-09 covers resizing and CDN delivery.
- Planning only. Local links, all 16 decision references, example counts and both continuity scenarios passed documentation checks. No application tests.
- Next discuss Round 5 search and discovery, especially per-room guest limits versus DEC-013. See 01-implementation-status.md for pending items.

### SES-006 - 2026-12-29 - Round 5 search and discovery

- Added docs/02-requirements/01-srs.md, 05-use-cases-and-user-journeys.md and 06-acceptance-criteria.md. Updated REQ-002, PRD-004 and DEC-067 through DEC-087.
- DEC-069 supersedes DEC-013. Check each room independently, with at least one adult per booking. Cards show the lowest eligible combination including GST before coupons. Guests choose manually. Reconfirm price changes in either direction.
- Documentation checks cover links, IDs and sample calculations. No application tests.
- Next discuss Round 6 booking creation, boundaries under DEC-014, overlap and hold behavior before editing.

### SES-007 - 2026-12-29 - Round 6 booking and concurrency

- Updated PRD-001, PRD-003, PRD-004, REQ-001, REQ-002, REQ-005 and REQ-006. Added docs/03-architecture/05-state-machines-and-concurrency.md. See DEC-088 through DEC-097.
- Always enforce total, adult and child limits per room. Category limits default to total on setup. Retain the day 180 checkout limit. Same-day creation is interpreted as before 22:00 hotel local time.
- Use pessimistic locks, Guest-scoped creation keys and private provisional allocations. At the ten-minute deadline payment is too late even between sweeps.
- Documentation checks cover occupancy examples, bounds, state and decision coverage, local links and Git diff. No application or database race tests run.
- Next discuss Round 7 nightly pricing, GST, coupon usage and rounding before editing. See 01-implementation-status.md for remaining issues.

### SES-008 - 2026-12-29 - Round 7 pricing and coupons

- Updated PRD-001, PRD-003, PRD-004, REQ-001, REQ-002, REQ-005, REQ-006 and ARC-005. See DEC-098 through DEC-108 and the worked weekend example in docs/02-requirements/02-business-rules.md.
- Charge GST per discounted room-night. Reserve usage on pending payment and consume on confirmation. For zero due, record pending and successful confirmation atomically without gateway interaction.
- Documentation checks cover pricing arithmetic, local references, decisions and staged changes. No application or database race tests run.
- Next discuss Round 8 payments, the exact 24-hour boundary, refunds and date changes. See 01-implementation-status.md for the proposed paise tie-break and remaining issues.

### SES-009 - 2026-12-29 - Round 8 payments, cancellations and date changes

- Updated PRD-001, PRD-003, PRD-004, REQ-001, REQ-002, REQ-005, REQ-006 and ARC-005. DEC-109 supersedes DEC-017. DEC-122 confirms largest remainder allocation with date and room tie-breaks.
- Retain the first night at exactly 24 hours. See the worked refund example in docs/02-requirements/02-business-rules.md. One successful same-duration move only. Preserve the original stay during additional payment.
- Documentation checks cover references, decision IDs, time boundaries, refund arithmetic and overlapping dates. No gateway integration or database tests run.
- Next discuss Round 9 front desk and no-shows. Include the unpaid desk price adjustment question from 01-implementation-status.md. Keep the master unchanged.

### SES-010 - 2026-12-29 - Round 9 front desk and no-shows

- Updated PRD-001, PRD-003, PRD-004, REQ-001, REQ-002, REQ-005, REQ-006 and ARC-005. DEC-123, DEC-130 and DEC-131 supersede DEC-019. DEC-129 resolves unpaid desk repricing.
- Check in all rooms from 12:00 until 23:59 exclusive after full settlement. At 23:59 retain the first night for no-shows. Early checkout through 11:00 releases that night's inventory, later departures release subsequent nights only. Never auto-check out.
- Planning checks cover references, decision IDs, example times and financial calculations. No application, scheduler or database tests run.
- Next discuss Round 10 reviews, reports and settlement. Distinguish consumed inventory, actual occupancy and retained charges. See docs/02-requirements/02-business-rules.md and 01-implementation-status.md.

### SES-011 - 2026-12-29 - Round 10 reviews and reporting

- Updated PRD-001, PRD-003, PRD-004, REQ-001, REQ-002, REQ-005, REQ-006 and ARC-005. DEC-135 through DEC-147 cover reviews, metrics, rate snapshots and payouts.
- Reviews publish once per checked-out booking. Separate occupied revenue from retained charges, and revenue from cash collection. See docs/02-requirements/02-business-rules.md for formulas and the no-show example.
- Documentation checks cover links, decision and acceptance coverage, sample rates and settlement arithmetic. No application or database tests run.
- Next discuss Round 11 notifications and automation. Reconcile DEC-018 job triggers and DEC-020 Admin permissions before implementation.

### SES-012 - 2026-12-29 - Round 11 notifications and automation

- Updated PRD-001, PRD-003, PRD-004, REQ-001, REQ-002, REQ-003, REQ-005, REQ-006 and ARC-005. See DEC-148 through DEC-157. DEC-154 and DEC-155 supersede DEC-018 without granting direct booking powers.
- See docs/02-requirements/02-business-rules.md for the recipient matrix, retry timing and seven scheduled jobs. Production disables manual triggers.
- Documentation checks cover recipients, schedules, retries, references and decision IDs. No application, SMTP or worker integration tests run.
- Next discuss Round 12 application non-functional requirements. Follow the updated working agreement and leave assessment and recording to Harish R.

### SES-013 - 2026-12-29 - Round 12 non-functional requirements

- Added docs/02-requirements/04-non-functional-requirements.md. Updated PRD-004, REQ-001, REQ-002, REQ-003 and REQ-006. See DEC-158 through DEC-169.
- Target 100 concurrent active users. Prioritize application features. Keep persistence and versioned migrations from the start. Defer backup and recovery work until features are complete, with restore verification before release.
- Documentation checks cover local references, requirement IDs, decision coverage and target values. These targets have not been measured against a running application.
- Next discuss Round 13 technology and architecture. Preserve the Spring Boot and session decisions. See 01-implementation-status.md for pending choices.

### SES-014 - 2026-12-29 - Round 13 application architecture

- Added docs/03-architecture/ ARC-001 to ARC-004, ARC-006 to ARC-008 and ARC-010. Updated ARC-005 and DEC-170 through DEC-185. See ARC-006 for Compose and Jenkins details.
- Angular and Spring Boot run in separate containers. Use the existing host tunnel for one public origin under harishr.tech. Jenkins is the sole CI service with manual deployment. Generate and commit Angular API clients. Create runnable files with the app scaffold. Follow the NexusBank Jenkinsfile.dev pattern with two images, parallel tests, Trivy, manual approval, smoke checks and compatible rollback.
- Verified Docker Engine 29.10.1 (Linux), Compose v5.8.1 and running Jenkins and Cloudflared Windows services. No application build, pipeline, live routing, DNS changes or external deployment. Check Jenkins agent access separately.
- Next discuss Round 14 UI, modules and API contracts before editing. Preserve the app-only planning scope. See 01-implementation-status.md for open technical choices.

### SES-015 - 2026-12-29 - Round 14 design, modules and APIs

- Added docs/03-architecture/09-ui-ux-and-design-system.md, the supplied docs/templates/stayinn-logo-001.png and docs/04-modules-and-api/01 through 03. See DEC-186 through DEC-202. Updated the index, REQ-003, ARC-003, ARC-004 and ARC-010.
- Use navy #09224E and blue #036EE4, a light theme, three Guest checkout steps and Admin-only Chart.js reports. API-001 lists 94 planned operations including documentation routes. API-002 defines typed results, Problem Details and draft request conventions.
- Documentation checks cover internal links, palette contrast, decision and operation IDs, unique method/path pairs and JSON examples. No running application, generated client or rendered accessibility tests yet.
- Next discuss Round 15 delivery, QA, seed data, risks and planning review. Keep the master unchanged. Confirm delivery assumptions before editing. Scaffold only after planning approval.

### SES-016 - 2026-12-29 - Round 15 delivery and application planning review

- Added PRD-005, PRD-006, REQ-007, DEL-001 to DEL-006 and 11 epic files under docs/05-delivery/epics. Updated REQ-001, REQ-006, ARC-006, the index, working agreement and trackers. See DEC-203 through DEC-218.
- One implementation conversation per story, complete outcomes and coherent stage commits. Manual Jenkins start from any branch approves only the pinned revision and target after successful checks. Local Compose runs independently. Defer final seed choices and loading until after features. The three cities are Chennai, Coimbatore and Bengaluru.
- Documentation checks cover links, 30 stories, 58 business rules, 69 functional requirements, 16 non-functional requirements, 94 operations and 94 acceptance criteria. No application code, tests, hosting, seed load or infrastructure execution yet. RSK-01 remains open for the 31 December evening target.
- Next discuss US01-01 in docs/05-delivery/epics/01-foundation-and-local-runtime.md and the integration base for feature/us01-01-project-scaffold. Read PRD-005, ARC-006 and TC-US01-01. Preserve this planning history when starting from development. No branch change or merge performed during planning.

### SES-017 - 2026-12-29 - Repository README

- Added [README.md](../../README.md) after the Round 15 commit 3d72944. It summarizes the planned product, architecture, local Compose workflow, configuration, QA and outstanding delivery work.
- Verified local links, logo path and consistency with ARC-006. The scaffold, runtime and tests are pending. Next discuss US01-01 and update the root README with verified commands as the implementation progresses.

### SES-018 - 2026-12-29 - Planning approval and epic branches

- DEC-219 approves the 43 planning documents under docs/01-product through docs/05-delivery as v1.0. The master remains unchanged. Implementation checks OQ-01 to OQ-06 remain open.
- DEC-220 supersedes the story branch instructions in DEC-204, DEC-205 and SES-016. Harish R creates and merges one branch per epic. Use one conversation per story and commit each story separately. Keep the same branch until every story in that epic is verified and committed.
- Reviewed document revisions, links, master coverage, API and acceptance mappings, 11 epic branches and 30 stories. No application build, deployment or merge performed.
- Next verify the planning merge is present on the EP-01 branch created by Harish R. Discuss [US01-01](../05-delivery/epics/01-foundation-and-local-runtime.md#us01-01-project-scaffold) before editing. US01-02 follows on that same branch.

### SES-019 - 2026-12-29 - US01-01 Project scaffold · Harish R

- Completed US01-01 on feature/ep01-foundation-and-local-runtime, 38efbab through 89e5905. See backend/, frontend/, infrastructure/, scripts/, README.md and the verification record in 01-implementation-status.md. DEC-221 to DEC-223 and ERR-001 to ERR-005 document decisions and fixes.
- TC-US01-01 passed for the local stack. Maven 5/5, Vitest 2/2, Playwright 4/4, contract drift, HTTPS, private bucket, restart and persistence checks passed. The master remains unchanged. No business routes or deployment yet.
- Next discuss US01-02 and OQ-02 on this branch. Complete the manual Jenkins contract and test it on an isolated target before merging. Retain the local volumes and external configuration. Review public GET authorization before enabling business endpoints. RSK-01 remains high.

### SES-020 - 2026-12-29 - Revised delivery order · Harish R

- DEC-224 supersedes the next step in SES-019. US01-01 is verified through 7f64f8e. EP-01 remains open. Harish R will merge `feature/ep01-foundation-and-local-runtime` into `development` and create `feature/ep02-identity-and-sessions` from the result.
- Next verify the branch and discuss US02-01 Guest registration, TC-US02-01, AC-AUT-01 and AC-NFR-03 before editing. Use local Compose and Mailpit.
- Resume US01-02 from updated development after EP-10. OQ-02, TC-US01-02 and RSK-07 remain open. Complete and merge verified deployment before US11-01.
- Documentation only. Reviewed README.md, DEL-001, DEL-003, DEL-005, DEL-006, EP-01, EP-02, EP-11 and docs/06-implementation/. Verified all 30 story dependencies and traceability rows, local links and master integrity. No application tests, merge or deployment in this round.

### SES-021 - 2026-12-29 - US02-01 Guest registration · Harish R

- Implemented Guest registration through profile and logout on `feature/ep02-identity-and-session` from b7ea5fc. See backend/src/, frontend/src/app/, frontend/e2e/registration.spec.ts, scripts/, infrastructure/, README.md and the US02-01 record through 8e19954. DEC-225 and ERR-006 to ERR-008 cover choices and fixes.
- TC-US02-01, AC-AUT-01 and local AC-NFR-03 passed. Maven 12/12, Vitest 4/4, Playwright 5/5, API drift, Compose and HTTPS smoke passed. Keep local.env and volumes. The external OTP key is required. Only sunlit-boutique.png was used. Harish R supplies any additional images.
- Next discuss US02-02 Secure sign in on this same branch. Reuse the Guest session, CSRF and challenge controls. Check timeout boundaries, throttling and audit for both login methods. RSK-01 remains high. Leave merges to Harish R.

### SES-022 - 2026-12-29 - US02-02 Secure sign in · Harish R

- Completed T01–T12 through df5ba43 on `feature/ep02-identity-and-session`. See backend/src/, frontend/src/app/, frontend/e2e/registration.spec.ts, infrastructure/compose.yml and scripts/Measure-BackendCoverage.ps1. DEC-226 and DEC-227 cover the shared login and verification state. See ERR-009 and ERR-010.
- TC-US02-02, AC-AUT-02 and locally applicable AC-NFR-03 and AC-NFR-07 checks passed. Maven 22/22, Angular 14/14 and Chromium 5/5. Coverage, API drift, retention and HTTPS evidence are in 01-implementation-status.md. Only the supplied bright-hotel.png was added. Leave coastal-resort.png available.
- Discuss US02-03 Account recovery on this same branch before editing. Preserve password and OTP sign-in, enforce all-session revocation on credential changes, and keep reset links independent of email verification. Harish R manages merges. RSK-01 remains high.

### SES-023 - 2026-12-29 - US02-03 Account recovery · Harish R

- T01–T12 through e6ef2d5 on `feature/ep02-identity-and-session`. See backend/src/, frontend/src/app/, frontend/e2e/registration.spec.ts and README.md. DEC-228 and DEC-229 record profile restrictions, credential revocation and reset delivery. See ERR-011 and 01-implementation-status.md for verification.
- AC-AUT-03 and TC-US02-03 passed locally. Maven 31/31, Angular 20/20, Chromium 5/5, API drift and HTTPS smoke passed. Keep local.env and volumes. Reopen the original Mailpit link after refreshing the reset page. Used the supplied coastal-resort.png. Harish R supplies any further images.
- Discuss US02-04 Account administration on this branch before editing. Review admin invitations, deactivation, isolated test fixtures and dependencies on future booking checks. Harish R manages merges. RSK-01 remains high with 26 stories unverified.

### SES-024 - 2026-12-29 - US02-03 review · Harish R

- Resolved ERR-012 and ERR-013 under DEC-230. T14–T16 through 8b05333 on `feature/ep02-identity-and-session`. See AuthHistory.java, V5__audit_actor.sql, recovery.ts and README.md. Existing audit rows retain their original data. Mail acceptance is generic and delivery is asynchronous.
- AC-AUT-03 and TC-US02-03 passed. Maven 38/38, Angular 21/21, Chromium 5/5 including a local backend restart. See 01-implementation-status.md for coverage and scope. Keep local.env and volumes. Authentication and own-profile APIs remain shared across roles.
- Discuss US02-04 Account administration before editing. See SES-023 for scope and dependencies. RSK-01 remains high. Harish R handles merges.

### SES-025 - 2026-12-29 - US02-04 and EP-02 handoff · Harish R

- All four EP-02 stories passed their current local checks on `feature/ep02-identity-and-session`. Final tested application and tests at 9c11cf5. US02-04-T12 is the documentation handoff. No merge or push by Codex. Maven 46/46, Angular 26/26, Chromium 6/6. See 01-implementation-status.md for the combined evidence and remaining AC-AUT-04 scenarios in US03-04 and US06-02.
- See backend/src/main/java/com/stayinn/auth/AccountService.java, InvitationService.java, V6__account_administration.sql, frontend/src/app/features/auth/ and frontend/e2e/administration.spec.ts. DEC-231 through DEC-233, ERR-014 and ERR-015. Keep local.env, existing volumes and Mailpit private. README.md documents the development Admin. No new image required.
- Harish R handles the merge into development and creates the next branch. Suggested name `feature/ep03-partner-and-hotel-onboarding`. Discuss US03-01 Partner approval before editing. Retain separate approval and activation states. RSK-01 remains high with 25 unverified stories.

### SES-026 - 2026-12-30 - US03-01 Partner approval · Harish R

- On feature/ep03-partner-and-hotel-onboarding from 534b485, T01–T12 through 0e17120. See backend/src/main/java/com/stayinn/partner/ and notification/, Flyway V7/V8, frontend/src/app/features/partner/, frontend/e2e/partner.spec.ts and README.md. DEC-234 to DEC-236 and ERR-016/017.
- AC-PRT-01 and TC-US03-01 passed locally. Maven 52/52, Angular 31/31 and Chromium 7/7 plus restart, contract drift, build, coverage and smoke checks. See 01-implementation-status.md for evidence, API-HTL-01 follow-up and inbox scope. Keep external settings and Mailpit private.
- Discuss US03-02 City and amenity catalogs on this branch before editing. EP-03 remains open. Harish R manages merges. RSK-01 remains high with 24 unverified stories.

### SES-027 - 2026-12-30 - US03-02 City and amenity catalogs · Harish R

- On feature/ep03-partner-and-hotel-onboarding from d1dea0c through T10 b7eedf3. See backend/src/main/java/com/stayinn/hotel/, V9__catalogs.sql, frontend/src/app/features/catalog/, frontend/e2e/catalog.spec.ts and README.md. DEC-237 to DEC-239, ERR-018.
- TC-US03-02 passed locally. Maven 58/58, Angular 35/35, Chromium catalog restart 1/1 and regressions 7/7 separately. See 01-implementation-status.md for coverage, contracts and AC-CAT-01 hotel dependencies. Normal Compose remains running. Isolated catalog stack stopped with volumes retained.
- Discuss US03-03 Hotel submission and review on this branch. Integrate live catalog restrictions and API-HTL-01 authorization. Request required image files with exact specifications from Harish R. Do not generate images. EP-03 remains open. RSK-01 remains high with 23 unverified stories.

### SES-028 - 2026-12-30 - US03-03 Hotel submission and review · Harish R

- On feature/ep03-partner-and-hotel-onboarding from 9d79ded through T16 3b65b56. See V10__hotel_submission.sql, backend/src/main/java/com/stayinn/hotel/ and inventory/, frontend/src/app/features/hotel/, frontend/e2e/hotel.spec.ts and README.md. DEC-240 to DEC-242, ERR-019 to ERR-020.
- TC-US03-03 passed locally. Maven 68/68, Angular 41/41, Chromium 9/9 across separate runs. Local Compose running. Isolated catalog stack stopped with volumes retained. See 01-implementation-status.md for AC-NFR-05 fixture limits and AC-BKG-01 follow-ups. Use repository originals only. Do not generate images.
- Discuss US03-04 Hotel controls before edits. Include approved-field restrictions, suspension, owner deactivation and account restoration under AC-HTL-02 and AC-AUT-04. EP-03 stays open. Harish R manages merges. RSK-01 remains high with 22 unverified stories.

### SES-029 - 2026-12-30 - US03-04 Hotel controls and EP-03 verification · Harish R

- feature/ep03-partner-and-hotel-onboarding from 9c9dc8d through T14 5a1447b. T15 is the documentation handoff. US03-01 through US03-04 verified locally. Maven 72/72, Angular 46/46, Chromium 9/9, build, API drift and smoke passed. Development stack running. Isolated stack stopped with volumes preserved.
- See 01-implementation-status.md for exact evidence and dependent checks. DEC-243 allows active owners to change hotel photos after approval and during suspension. See HotelControls.java and frontend/src/app/features/hotel/editor.ts. Keep room images separate and preserve the 1–10 hotel photo limit. No generated images.
- Harish R handles the EP-03 merge and creates feature/ep04-inventory-and-rates from updated development. Discuss US04-01 Room management before changes. Maintain consistency between room tables and hotel profile snapshots. RSK-01 remains high with 21 unverified stories.

### SES-030 - 2026-12-30 - US04-01 Room management · Harish R

- Completed on feature/ep04-inventory-and-rates from 1835003. T01–T15 through 7ee49ca. T16 records the handoff. DEC-247/248 and ERR-021. See V12__room_management.sql, inventory/, hotel/InventoryManagement.java, frontend/src/app/features/inventory/ and frontend/e2e/hotel.spec.ts.
- Maven 79/79, Angular 51/51, seven regular Chromium tests and both isolated journeys passed across runs. Build, generated client drift, local Compose, HTTPS smoke and restart checks passed. See 01-implementation-status.md for coverage and dependent checks. Preserve local volumes. No generated images. User PNG originals remain untracked under frontend/public/test. Carry real WebP and 4096/4097 fixtures into AC-NFR-05 release verification.
- Discuss US04-02 Availability and maintenance before editing on this same branch. Reuse RoomSchedule, NightlyStock and the owner-first locking order. Add dated block/release behavior, owner conflict details, the 30-day calendar and idempotent daily horizon preparation. Connect live stays in US06-02. EP-04 remains open. RSK-01 remains high with 20 unverified stories.

### SES-031 - 2026-12-30 - US04-02 Availability and maintenance · Harish R

- Completed on feature/ep04-inventory-and-rates from 88a6cac through T16 0017e12. T17 records verification. DEC-249 and DEC-250. See V13__maintenance_history.sql, backend inventory/Availability.java, Maintenance.java and InventoryPreparation.java, frontend/src/app/features/inventory/ and frontend/e2e/hotel.spec.ts.
- Maven 86/86, Angular 56/56, Chromium 7 regular and 2 isolated tests passed. API drift, production build, local Compose and four smoke checks passed. Restart verified while blocked. See 01-implementation-status.md for coverage, AC-INV-02 and remaining AC-JOB-02 checks. Preserve volumes and the untracked user images in frontend/public/test.
- Discuss US04-03 Nightly overrides before editing on this same branch. Use the selected calendar date, exact decimal rates, replacement confirmation and immutable history. CalendarNight.price currently returns base price. US06-02 must populate room_commitment.booking_reference and integrate hold expiry with the booking lifecycle. EP-04 stays open. RSK-01 remains high with 19 stories unverified.

### SES-032 - 2026-12-30 - US04-03 Nightly overrides and EP-04 · Harish R

- Verified feature/ep04-inventory-and-rates from ca8e082 through T15 1069016. T16 records the handoff. DEC-251, DEC-252 and ERR-022. See V14__nightly_rates.sql, pricing/NightlyRates.java, inventory/Availability.java, frontend/src/app/features/inventory/rates.ts and frontend/e2e/hotel.spec.ts.
- Maven 90/90, Angular 64/64, Chromium 7 regular and 2 isolated passed, including all three EP-04 journeys and two isolated backend restarts. API drift, build, Compose and four HTTPS checks passed. See 01-implementation-status.md for coverage and dependencies. Preserve volumes and untracked user images in frontend/public/test.
- Harish R merges EP-04 into development and creates feature/ep05-discovery-and-pricing. Discuss US05-01 Live hotel search first. Reuse RoomSchedule for whole-stay feasibility and NightlyRates.startingPrice before adjustments. Verify guest quotes in US05-02 and live booking snapshots, booking references and expiry in US06-02. RSK-01 remains high with 18 unverified stories.

### SES-033 - 2026-12-30 - US05-01 Live hotel search · Harish R

- On feature/ep05-discovery-and-pricing from bc974f5 through T16 8ae3047. T17 records verification. See DEC-253 to 255, ERR-023, backend search/, inventory/StayCapacity.java, pricing/StayPricing.java, frontend/src/app/features/search/ and frontend/e2e/hotel.spec.ts.
- TC-US05-01 passed. Maven 98/98, Angular 70/70, Chromium eight regular and two isolated tests, contract drift, build, Compose and HTTPS smoke checks passed. See 01-implementation-status.md for coverage and the NFR-PER-01 burst latency gap. Preserve untracked frontend/public/test images and volumes. Real image boundary checks remain deferred to release.
- Discuss US05-02 on this branch before editing. Reuse the pricing and inventory policies, keep recommendations separate from manual selections, enable details and test URL restoration, quotes and login without holds. EP-05 remains open. RSK-01 stays high with 17 unverified stories.

### SES-034 - 2026-12-30 - US05-02 Hotel details and quote and EP-05 · Harish R

- Verified both stories on feature/ep05-discovery-and-pricing through 47dae85 (US05-02 T17). T18 records the handoff. DEC-256/257 and ERR-024 to 026. See backend search/StayOptions.java, pricing/StayPricing.java, frontend/src/app/features/stay/ and frontend/e2e/hotel.spec.ts.
- TC-US05-01 and TC-US05-02 passed together. Maven 100/100, Angular 79/79, Chromium eight regular and three isolated, API drift, build, Compose and four HTTPS checks passed. PostgreSQL showed no holds or commitments after both Guest returns. Keep untracked frontend/public/test images and volumes. Preserve the performance and image checks in 01-implementation-status.md.
- Harish R merges EP-05 into development and creates feature/ep06-bookings-and-coupons. Discuss US06-01 Coupon administration before editing. US06-02 owns final quote acceptance and locking. US09-01 owns publication and rating integration. RSK-01 remains high with 16 unverified stories.

### SES-035 - 2026-12-30 - US06-01 Coupon administration · Harish R

- Continued on feature/ep06-bookings-and-coupons from 0180411. T01 through T15 implement coupon administration and Guest previews through cb11ff5. T16 d378de2 adds frontend/e2e/coupons.spec.ts. See DEC-258 to 260, ERR-027 and 01-implementation-status.md.
- Maven 107/107, Angular 85/85, API generation and drift, build, local Compose, four HTTPS smoke checks and eight regular Chromium tests passed. The live OpenAPI contract lists API-CPN-01 to 06. Anonymous coupon listing returned 401.
- US06-01 complete. After the initial approval block, Harish R authorized the dedicated browser test. TC-US06-01 passed 1/1 at ff05dec using existing isolated Bay City data. Stopped the isolated stack, preserved all volumes and frontend/public/test/ and verified all five regular services healthy. Real-image boundaries and search burst checks remain deferred to release testing.
- Discuss US06-02 on the same branch before editing. Bind coupon uses to bookings, enforce limits under lock and verify accepted prices, release and consumption with live bookings. EP-06 remains open. RSK-01 remains high with 15 stories unverified.

### SES-036 - 2026-12-30 - US06-02 Book and manage a stay and EP-06 · Harish R

- EP-06 verified on feature/ep06-bookings-and-coupons. US06-01 at 7e51e1e and US06-02 through de6ae55 (T26) passed together. T27 1ed482f records the checks. T28 is the handoff. See DEC-261 to 263, ERR-028/029, backend booking/, frontend/src/app/features/booking/ and frontend/e2e/coupons.spec.ts.
- Maven 120/120, Angular 92/92, regular Chromium 8/8, isolated TC-US06-01 and TC-US06-02 2/2, generated client drift, production build, Compose and four HTTPS checks passed. The isolated restart preserved all settlement and inventory results. See 01-implementation-status.md for coverage and dependent checks. Leave frontend/public/test/ untracked and preserve the volumes. Real-image boundaries and search burst verification remain release checks.
- Harish R merges EP-06 into development and creates feature/ep07-payments-and-trip-changes. Discuss US07-01 Online payment and expiry first. Extend V16 payment records and the method constraint for online payments, coordinate booking expiry with RoomSchedule.expire and coupon reservations, and integrate actual prepaid refunds and no-show settlement. Check-in races and desk collection follow in EP-08. RSK-01 remains high with 14 unverified stories.

### SES-037 - 2026-12-30 - US06-02 corrective round · Harish R

- After PR #17 (61f8736), fix/ep06-bookings-and-coupons adds locked capacities for new room snapshots and six integration tests through 5ea26df. T33 e4f0cbf records verification. T34 is this handoff. See DEC-264 and ERR-030/031.
- Maven 126/126, Angular 92/92, Playwright 8 regular and 5 isolated across runs, API consistency, build and HTTPS smoke passed. Local Compose is healthy. Stopped the isolated stack with volumes preserved. Leave frontend/public/test/ untracked. Real-image boundaries and search burst remain release checks.
- Harish R merges the correction into development before branching for EP-07. Discuss US07-01 first and continue from SES-036. RSK-01 remains high with 14 unverified stories.

### SES-038 - 2026-12-30 - US07-01 restart checkpoint · Harish R

- In progress on feature/ep07-payments-and-trip-changes from 64d300f. T01 to T22 through 56f4df3 committed. T23/T24 checkpoint only. See DEC-265/266, ERR-032/033, V17, backend booking/, frontend/src/app/features/booking/ and frontend/e2e/coupons.spec.ts. Keep the local credential guide ignored and frontend/public/test/ untracked.
- Maven 135/135, Angular 97/97, production build, client generation and isolated Chromium 3/3 without provider passed. See 01-implementation-status.md for coverage and incomplete checks. Test keys are in the external local.env. Never print them. No real payment.
- Harish R will restart the system. Resume this story after reboot. Check Docker, restore both stacks per README preserving volumes, rerun regular Chromium with restart, isolated TC-US07-01 with provider mode, API drift and HTTPS. Investigate the container HTTP 502 if it persists. Verify test-mode capture, reconciliation and refund before marking complete. Stop isolated services and leave regular Compose healthy. Finish T23/T24 with evidence. Image boundaries and search burst remain release checks.

### SES-039 - 2026-12-30 - US07-01 complete · Harish R

- Resume after SES-038 on feature/ep07-payments-and-trip-changes. T25 db8b45d corrects rejected-refund recovery under ERR-034. T26 6e1cc84 adds provider browser coverage and README instructions. See DEC-265/266, backend booking/, HotelTests, frontend/e2e/coupons.spec.ts and the US07-01 verification record. T27 records completion.
- Maven 136/136 plus two focused reruns, Angular 97/97, API consistency, production build, regular Chromium 8 enabled, isolated 4/4, separate interrupted-payment recovery, HTTPS and restart persistence passed. Razorpay Test Mode only. The isolated stack is stopped with a confirmed test stay retained 45 days out from this run. Leave volumes, ignored credentials and untracked frontend/public/test/ intact.
- Discuss US07-02 Refund settlement next on the same branch. Cover multiple portions, fresh consent, failure and duplicate outcomes. US07-03 owns replacement holds. No merge yet. Image boundaries and search burst remain release checks.

### SES-040 - 2026-12-30 - US07-02 complete · Harish R

- Continue on feature/ep07-payments-and-trip-changes. DEC-267, V18 and PaidBalance allocate refunds latest payment first. API-CAN-01/02 require consent for the current allocation. API-PAY-03 lists independent refunds. See ERR-035 and T17 a9fdb24 in 01-implementation-status.md for TC-US07-02 results.
- Razorpay Test Mode verified single-payment cancellation through processing and restart. HotelTests#settlement* covers multi-payment fixtures. Regular Compose healthy on 8443. Isolated stack stopped with data preserved.
- Discuss US07-03 Move dates before editing. Include replacement holds, top-up expiry and cheaper moves using the existing refund commitments. Keep EP-03/04 real-image boundaries and EP-05 burst verification for release testing.

### SES-041 - 2026-12-30 - US07-03 and EP-07 complete · Harish R

- On feature/ep07-payments-and-trip-changes, US07-03-T28 closes EP-07. Last application and test revision 0a328d6. See T26 5a5f857 for Test Mode settlement and T27 d1a67f2 for combined regression. DEC-268 covers the date picker, pending top-up and cancellation. See ERR-036 through ERR-039.
- V19, API-CHG-01/02, API-PAY-01/02/03 and API-BKG-03 preserve the original booking through payment. The two processed Test Mode refunds survived restart. Regular Compose healthy on 8443. Isolated services stopped with data intact.
- Harish R handles the merge into development and creates the EP-08 branch. Discuss US08-01 Arrivals and room assignment next. Use the current booked_stay snapshot and revised desk due for AC-DSK-04. Keep EP-03/04 real-image boundaries and EP-05 burst checks deferred to release testing.

### SES-042 - 2026-12-30 - US08-01 complete · Harish R

- Continue on feature/ep08-front-desk-and-no-shows from 99a093c. DEC-269/270, ERR-040/041 and V20 cover API-DSK-01 through 04. Last test revision 9e4acf9. See Arrivals, ArrivalRooms, DeskQueries, frontend/src/app/features/partner/desk.ts and the US08-01 verification record.
- Backend 163/163, Angular 106/106, client drift, production build, Compose, isolated two-room arrival with restart and regular Chromium passed. Keep VITEST_MAX_WORKERS=1 and run heavy checks separately. Preserve the isolated stay, volumes and untracked test images.
- Discuss US08-02 Departures before edits. End occupancy at actual checkout, use the hotel-local 11:00 boundary and handle manual desk receipts separately from provider refunds. Leave no-show races to US08-03. No merge yet. Keep the EP-03/04 image and EP-05 burst checks for release and US01-02 after EP-10.

### SES-043 - 2026-12-30 - US08-02 complete · Harish R

- Continue on feature/ep08-front-desk-and-no-shows. US08-01 local history ends at dc06801 after renumbering. US08-02 test revision c4e8c70. DEC-271 and V21 cover API-DSK-05/06. See booking/Departures, DepartureSettlement, inventory/RoomSchedule and frontend/src/app/features/partner/departure.ts.
- Backend 169/169, Angular 110/110, API consistency, production build, isolated TC-US08-02 with restart and all 8 enabled regular Chromium cases passed. See 01-implementation-status.md for metrics and fixture scope. Keep heavy checks sequential with VITEST_MAX_WORKERS=1. Local Compose running, isolated services stopped. Preserve untracked images and volumes.
- Discuss US08-03 Missed arrivals before edits. Reuse NoShows, Cancellation.noShow and desk debt collection. Race check-in at 23:59, rerun overdue sweeps across midnight and verify one settlement, notification and SYSTEM audit. Do the combined EP-08 checks before handoff to Harish R for merge. Keep EP-03/04 image boundaries and EP-05 search burst for release and US01-02 after EP-10.

### SES-044 - 2026-12-30 - US08-03 and EP-08 complete · Harish R

- On feature/ep08-front-desk-and-no-shows from 6220f45, US08-03-T07 closes EP-08. Last test revision ac73f86. See a57afab for combined results, DEC-272, booking/NoShows, frontdesk/DeskQueries, partner/desk.html, booking/detail.ts and e2e/hotel.spec.ts. API-DSK-01/03 and API-BKG-03 cover no-show history and retained debt. V21 remains current.
- Backend 173/173 plus focused 8/8, Angular 113/113, contract, build, both isolated desk journeys and 8 enabled regular Chromium cases passed. Local Compose running. Isolated services stopped. Preserve test images and volumes. Use VITEST_MAX_WORKERS=1 and run heavy checks sequentially.
- Harish R handles the EP-08 merge into development and creates feature/ep09-reviews-and-reports. Discuss US09-01 Verified reviews before editing. Keep image boundaries and search burst deferred until release testing and US01-02 after EP-10.

### SES-045 - 2026-12-30 - EP-01 through EP-08 corrective round · Harish R

- On feature/ep08-front-desk-and-no-shows after 5ed945d, 9676e9a (EP08-T01) covers simultaneous moves and exact expiry in RoomSchedule, DateMoves, StayCapacity and SearchInventory. EP08-T02 covers Payments.sweep, V22, AC-DSK-04 and tracking. See DEC-273 and ERR-042 through ERR-044.
- Backend 180/180, API compatibility, four HTTPS checks and eight regular Chromium cases passed. See 01-implementation-status.md for scope. Local Compose backend rebuilt and healthy. Preserve untracked frontend/public/test/ and existing volumes.
- Harish R handles merge and the EP-09 branch. Discuss US09-01 before editing. Keep US01-02 after EP-10 and EP-03/04 image boundaries and EP-05 search burst for release testing.

### SES-046 - 2026-12-30 - US09-01 Verified reviews complete · Harish R

- On feature/ep09-reviews-and-reports from 307f504 including SES-045, US09-01-T01 through T06 implement DEC-135 to 139. Last application revision d2bec11. See V23, review/Reviews, booking/Trips, search/PublicHotel, search/HotelSearch, booking/detail.ts and e2e/reviews.spec.ts. The hotel_rating view derives the count and mean without mutable counters.
- Backend 184/184, Angular 116/116, generated API check, production build, four HTTPS checks, eight regular Chromium cases and isolated TC-US09-01 with restart passed. See 01-implementation-status.md for commands, coverage and copied fixture limitations. Local services healthy, isolated stack stopped. Preserve volumes and untracked frontend/public/test/. Continue heavy checks sequentially with VITEST_MAX_WORKERS=1.
- Next discuss US09-02 Hotel commission on this branch. Reuse BookingLocks.hotel and the stored commission_rate through moves and settlement. Verify audit and affected Partner delivery. No merge until US09-03 and combined checks. Keep EP-03/04 image boundaries and EP-05 search burst for release testing and US01-02 after EP-10.

### SES-047 - 2026-12-30 - US09-02 Hotel commission complete · Harish R

- On feature/ep09-reviews-and-reports from ec52f73, US09-02-T01 through T05 cover DEC-108 and DEC-143 to 145. Last application revision 0d0ecae. See V24, commission/Commissions, CommissionController, features/hotel/commission.ts, HotelTests and the TC-US09-02 variant in e2e/hotel.spec.ts. API-COM-01/02 use a separate commission revision. Existing booked_stay.commission_rate survives date changes.
- Backend 189/189, Angular 120/120, generated API check, production build, four HTTPS checks, eight regular Chromium cases and isolated commission journey passed. See 01-implementation-status.md for settlement and Partner delivery evidence. Local Compose healthy, isolated stack stopped. Preserve volumes and untracked frontend/public/test/. Keep heavy checks sequential with VITEST_MAX_WORKERS=1.
- Discuss US09-03 Platform reports next on the same branch. Reconcile occupied nights, revised confirmed arrivals and retained charges under BR-RPT-01 to 03. AC-RPT-05 settlement inputs are verified. Use controlled report fixtures independent of the copied SES-046 trip. Run combined EP-09 checks before handoff to Harish R for merge. Keep EP-03/04 image boundaries and EP-05 search burst for release testing and US01-02 after EP-10.

### SES-048 - 2026-12-31 - US09-03 Platform reports and EP-09 complete · Harish R

- On feature/ep09-reviews-and-reports from 75f7fa2, US09-03-T01 through T07 implement BR-RPT-01 to 03 and AC-RPT-01 to 05. See V25, reporting/Operations.java, CityAccounts.java, API-RPT-01 to 04 and features/reports. Last tested application revision 7982f7b. T07 closes the epic with documentation.
- Backend 193/193, Angular 124/124, generated client check, production build, four HTTPS checks, eight regular Chromium cases and both isolated journeys passed. See 01-implementation-status.md for reconciliation and ERR-045/046 for coverage and Windows test selection. Local Compose healthy. Preserve the stopped catalog volumes and untracked frontend/public/test/.
- Harish R merges EP-09 into development and creates feature/ep10-inbox-and-scheduled-work from updated development. Verify the branch before US10-01 Notification center. Keep EP-03/04 real-image boundaries and EP-05 search burst for release testing. Resume US01-02 after EP-10.

### SES-049 - 2026-12-31 - US10-01 Notification center complete · Harish R

- On feature/ep10-inbox-and-scheduled-work from bb6950f, T01 through T05 end at 09f3257. T06 records verification. See backend notification/Inbox, NotificationController, DeliveryWorker, booking/BookingHistory, frontend features/notifications, DEC-274 and ERR-047. V8 already stores read timestamps.
- AC-NTF-01 to 04 and TC-US10-01 passed locally. Backend 196/196, Angular 128/128, API drift, production build, four HTTPS routes, eight regular Chromium cases and two isolated journeys passed. See 01-implementation-status.md. Preserve local settings, volumes and untracked frontend/public/test/. No generated images.
- Continue the approved six US10-02 stages on this branch in the next story conversation. Record job history, coordinate all seven schedules, add private Admin API-JOB-01 and UI, verify recovery and environment isolation, then close EP-10 after combined checks. Restore DateMoves to 30 seconds and separate prompt first refund submission from five-minute reconciliation. Preserve DEC-250 and DEC-273. Harish R handles the merge. Keep real-image boundaries and search burst for release testing and US01-02 after EP-10.

### SES-050 - 2026-12-31 - US10-02 Scheduled work controls and EP-10 complete · Harish R

- On feature/ep10-inbox-and-scheduled-work from bb6950f, both stories have six commits each. Last tested application and test revision 0c75970. T06 records the combined checks. See V26, backend jobs/, API-JOB-01, frontend features/jobs, DEC-275 and ERR-048/049.
- TC-US10-02 and combined EP-10 passed locally. Backend 203/203, Angular 132/132, client drift, production build, four HTTPS checks, eight regular Chromium cases and two isolated journeys passed. See 01-implementation-status.md for coverage and runtime evidence. Local services healthy. Preserve stopped catalog volumes, external settings and untracked frontend/public/test/.
- Harish R merges EP-10 into development and creates a fresh branch from updated development for US01-02 under DEC-224. Verify the branch and discuss deployment before edits. Repeat TC-US01-01 alongside TC-US01-02. Keep manual job controls off the public deployment and check hosted SMTP. EP-03/04 real-image boundaries and EP-05 burst checks remain for release testing. Complete and merge US01-02 before EP-11.

### SES-051 - 2026-12-31 - UI enhancement first pass · Harish R

- Created enhance locally at development 83441df after both EP-10 merges. DEC-276 covers sequencing. b0388f0 sets the baseline, 705e11f covers discovery, 93d7f57 covers booking and accounts, 58d077c covers operations. This round records UI-10 regression coverage and ERR-050.
- Angular 135/135, local Compose production frontend, four HTTPS smoke checks, 15 regular and six isolated Chromium cases passed. See 01-implementation-status.md. No new backend features, generated images or release verification. Preserve the untracked stayinn-image-list.md and frontend/public/test/. Local catalog was empty so city shortcuts only appeared with catalog data. Use existing editorial images until the requested photography arrives.
- Harish R reviews the guest flow and both workspaces on enhance before merge. No push or merge performed. Keep US01-02 after UI work under DEC-224 and before EP-11. EP-03/04 real-image boundaries and EP-05 burst verification stay deferred to release testing.

### SES-052 - 2026-12-31 - UI content and photography - Harish R

- On enhance from c971129, 4f496b6 adds destination photos, live stay examples, About and FAQs. 4365639 updates search, rooms, accounts, trips, inbox and operational guidance. See DEC-277 and ERR-051.
- Angular passed 136/136 with 94.62% line coverage. Production frontend, four HTTPS routes, 17 regular and six isolated Chromium checks passed. Three gated payment journeys were skipped. Local services healthy, isolated catalog stopped with volumes retained.
- Harish R reviews the second pass before merge. Keep the local image checklist, collages and room fixtures untracked. Replace the four temporary JPEGs with approved final photos before publication. US01-02 stays after UI work and before EP-11. Keep EP-03/04 image boundaries and EP-05 burst checks for release testing.

### SES-053 - 2026-12-31 - Partner room inventory and occupancy · Harish R

- Continue UI enhancement on enhance. Wizard step 3 supports consecutive or custom room batches. Add rooms updates the physical count. Edited category limits and corrected listing limits survive occupancy changes. See DEC-278, ERR-052 and frontend/e2e/room-wizard.spec.ts.
- Angular 141 passed, two isolated hotel journeys and the focused wizard browser check passed. See 01-implementation-status.md for verification scope. Isolated catalog stopped with volumes preserved. No API changes. Keep US01-02 after UI review and preserve release-only image and search burst checks. No push or merge.

### SES-054 - 2026-12-31 - Shared Partner workspace · Harish R

- On enhance from 38167f9. bb30124 covers compact room entry, bbeb1c1 covers scoped notifications. The workspace connects account and individual hotel dashboards with the existing operational tools. See DEC-279, DEC-280 and ERR-053.
- c642c99 connects the workspace. 049d208, 72207bf and 7ee5faf address optional occupancy, dashboard test coverage and inbox timing. 1a98deb and 6bf2105 update the real hotel journey. See ERR-054 through ERR-057.
- Verification complete through 6bf2105. Maven 204, Angular 149, regular Chromium 19 and isolated Chromium six passed across runs. Three opt-in payment journeys skipped. See 01-implementation-status.md. Local services healthy, isolated stack stopped with volumes preserved.
- Harish R reviews the shared workspace on enhance before merging. No push or merge. Preserve the local image checklist and fixtures. No staff roles or deployment changes. US01-02 stays after UI review. Keep EP-03/04 image boundaries and EP-05 burst checks for release testing.

### SES-055 - 2026-12-31 - Guest experience · Harish R

- Continue ui/enhance-guest-dashboard from d46ab90. GU-01 through GU-14 implement DEC-281. See frontend/src/app/features/guest-display.ts, booking, search, stay and frontend/e2e/guest-experience.spec.ts. The Trip response adds an optional published cover. Generated client updated in 353d1e0. See ERR-058 through ERR-061 and the status tracker for verification details.
- Preserve the deferred release checks, US01-02 after UI review and existing local image fixtures. No push or merge.

- Verification through 3862823 passed 204 backend and 152 Angular tests, 20 regular and six isolated browser cases across runs, four HTTPS checks and the production build. The isolated stack is stopped with volumes retained. Local frontend healthy. Three opt-in payment journeys remain unexecuted. Harish R reviews the guest branch before merging.

### SES-056 - 2026-12-31 - Guest landing and profile dialogs · Harish R

- On ui/enhance-guest-dashboard, 9656c3b updates guest sessions and navigation, d462619 adds shared profile dialogs and separates deactivation, 09bc6ee checks restored guests. See frontend/src/app/features/auth, DEC-282, ERR-062 and the status tracker for the focused verification.
- Review Explore stays and Profile on local HTTPS. Keep DEC-232 permissions. Leave the merge to Harish R. Existing release checks and US01-02 remain deferred.

### SES-057 - 2026-12-31 - Shared Admin and Partner workspaces · Harish R

- Branch ui/enhance-admin-partner-workspaces from ba4b26d through bafef29. See DEC-283 to DEC-285, ERR-063/064, README.md, API-001 and REQ-007. Updated frontend/src/app, backend/src/main and V27__room_occupants.sql. Keep the migration with the new frontend.
- Verification in 01-implementation-status.md covers backend results across runs, 158 Angular tests, 20 regular browser cases and isolated catalog, two-room desk and hotel inventory journeys. The final inventory rerun passed. Keep the regular site running on 8443. Review and merge remain with Harish R. US01-02 and the release-only real-image boundaries and search burst checks remain deferred.

### SES-058 - 2026-12-31 - Partner workspace layout · Harish R

- Continued ui/enhance-admin-partner-workspaces from 0b7557d. Simplified My hotels and Hotel details, aligned Front desk and inventory controls and updated the sidebar paths in frontend/e2e/hotel.spec.ts. The owner confirmed the links work. No routing changes were needed.
- See 01-implementation-status.md for the build, two focused browser tests and link checks. Review on local HTTPS port 8443. Harish R handles the merge. US01-02 remains deferred. Keep EP-03/04 real-image boundaries and EP-05 search bursts for release testing.

### SES-059 - 2026-12-31 - Harish R

- Implemented US11-03 on feature/ep11-seeder-and-release-verification from 3398e7a. DEC-286 allows local automatic seeding ahead of US01-02. See compose.yaml, infrastructure/demo.yml, scripts/seeder/README.md and backend/src/main/resources/demo.
- The demo on https://localhost:8445 uses separate volumes and ignored settings. The existing stack on 8443 was preserved. Rebuild skipped existing business data. See the status log for test scope and ERR-065 for startup fixes.
- Next discuss pending US01-02 and OQ-02. Leave Jenkins, deployment, release loading, EP-03/04 image boundaries and EP-05 search burst checks deferred. Harish R handles branch integration.

### SES-060 - 2026-12-31 - Public footer - Harish R

- On feature/ep11-seeder-and-release-verification after 8124d70, linked /swagger-ui.html and /v3/api-docs in the public footer. See AC-OPS-01 checks in 01-implementation-status.md. Only the demo frontend was rebuilt on 8445.
- US01-02 and OQ-02 remain next per SES-059.

### SES-060 - 2026-12-31 - Harish R

DEC-287 keeps HTTPS. README.md covers Windows and Linux seeded setup. Root .env replaces the external pointer and infrastructure/certs contains ignored TLS material. See scripts/New-LocalSettings.ps1, compose.yaml, infrastructure/compose.yml and infrastructure/demo.yml. TC-US11-03 checks are in implementation status. No Nginx, database or Cloudflare dashboard changes in the final configuration. Harish R handles integration. US01-02, hosting controls and US11-01/02 remain pending, including EP-03/04 image boundaries and EP-05 search burst verification.

### SES-061 - 2026-12-31 - Harish R

Created feature/us01-02-jenkins-pipeline from e84ae5f at Harish R's request. US01-02-T01 implementation 9f90c13. DEC-288 and DEC-289 cover manual branch selection, CUSTOM checks, two private targets and seed/reset. See infrastructure/Jenkinsfile.dev, ci.groovy, pipeline.ps1, images.ps1, browser.ps1, target.ps1, deploy.ps1 and [the operator guide](../../infrastructure/jenkins.md).

Standalone Groovy plans, PowerShell syntax and synthetic helpers, and both Compose renders passed. No application or live Jenkins run. Harish R will configure the job and run TC-US01-01 and TC-US01-02. Record OQ-02, AC-OPS-02 and AC-NFR-03 evidence before completion. No publication, DNS change or merge. Load checks pending for US11-01.
