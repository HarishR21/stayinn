# Testing and QA strategy

| Field | Value |
|---|---|
| Doc ID | DEL-002 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Traceability](../02-requirements/07-requirements-traceability-matrix.md), [acceptance criteria](../02-requirements/06-acceptance-criteria.md), [targets](../02-requirements/04-non-functional-requirements.md) |

## Execution plan

Each TC-US case in the [epics](05-product-backlog.md) expands into the linked acceptance scenarios. For each affected rule exercise a valid outcome, an invalid attempt with no unintended effects and the boundary values. Identify each automated test or manual check by its case and AC IDs. Keep overlapping criteria active as regression checks when dependent stories arrive.

| When | Coverage | Evidence |
|---|---|---|
| Every story | JUnit Jupiter and Mockito for policies, Vitest for UI behavior and validation, MockMvc for requests and denials. Run affected persistence and integration tests, regenerate the client for contract changes and walk the completed flow in Compose. | Test names, actual outcome, affected rules, revision and local run details |
| Database or workflow change | PostgreSQL Testcontainers with Flyway on empty and populated schemas. Verify constraints, transaction rollback, restart, time zones and idempotent replays. | Committed rows, counts, totals, audit and outbox effects |
| Standard DEPLOY on any branch (CUSTOM excluded per DEC-288) | Run all [pipeline stages](../03-architecture/06-deployment-and-operations.md#pipeline-stages) including scans, client drift, coverage, isolated browser checks and deployment smoke checks if gates pass. | SHA, reports, image digests, target, deployment and smoke outcome |
| Before release | Full Playwright journeys for every role, cross-browser and accessibility checks, isolated k6 load (pending US11-01 outside Jenkins), dependency outages and recovery. Verify final seed data and externally accessible routes. | Browser and tool versions, results, measured budgets, open defects and release decision |

## Mandatory automated examples

- **TC-US05-01 and TC-US06-01.** Check Friday and Saturday, 80% versus above, 50% versus below and arrival on day two versus three. Apply a valid override, sequential adjustments, capped discount and exact allocation. Verify both GST bands, rounding and the three-night INR 22,688.28 total in REQ-002.
- **TC-US06-02.** Use two independent sessions, connections and transactions. Prepare one continuously available room for three nights. Synchronize two Guests just before creation and release them together. Require one success and one SOLD_OUT. Inspect every night, reference, coupon, initial history and allocation. With the last night unavailable expect neither request to commit. Repeat against maintenance.
- **TC-US06-02 coupon variants.** Keep sufficient rooms and one remaining coupon use. Race different Guests for the global limit. Repeat with one Guest, different keys and non-overlapping dates for the per-user limit. Expect one success and no leaked hold. Replay the winner and verify the same reference and one effect. Confirm or expire a reservation exactly once.
- **TC-US07-01 to TC-US07-03.** Inject a clock in tests. Compare payment one second before and exactly at ten minutes. Verify the full refund over 24 hours and INR 13,406.40 at exactly 24 hours in the worked example. Cross the cutoff after preview. Test failed, duplicate and late payments, unfunded desk balances and replacement hold expiry.
- **TC-US08-01 to TC-US08-03.** Exercise all rooms together, unsafe alternatives, maintenance and already occupied rooms. Verify 12:00, 23:59 and both sides of 11:00 in hotel time. Race no-show against check-in and rerun after midnight. Compare both refund decisions against identical inventory release.
- **TC-US09-01 through TC-US10-02.** Race duplicate reviews, reconcile reporting denominators and rate snapshots, simulate SMTP failure and repeat a worker claim. Check recipient and environment isolation.

## Release checks

Use the [module source sets](../04-modules-and-api/01-module-breakdown.md#coverage-source-sets). Require at least 90% backend business logic, 80% overall backend and 75% frontend business logic line coverage. Report an empty source set as unmeasured. Every mandatory behavior still needs a passing check.

Run Guest search to checkout and review, Partner approval to desk departure, and Admin approval to report reconciliation. Test wrong-owner requests, failed CSRF, session timeout, provider interruption and unsupported uploads. Use temporary controlled data, Mailpit and provider test doubles in CI. Verify real integrations in test mode before release.

Apply the two most recent major versions of Chrome, Edge, Firefox and Safari on mobile, tablet and desktop layouts. Include manual keyboard, screen reader, focus, zoom and contrast checks. Record unavailable environments as gaps. Run k6 with 100 concurrent active users, record the mix, volume, duration, p95 by operation and errors against NFR-PER-01. Check stock and counters after load. Keep load and destructive restore tests off the public environment.

Record pass, failure, blocked or unrun status per check with evidence. A failure requires a fix, retest and relevant regression checks. A monthly availability target needs ongoing monitoring after release.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 verification cadence, compulsory race tests and release checks. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-31 | Harish R | Separate standard DEPLOY from CUSTOM and defer load execution. |
