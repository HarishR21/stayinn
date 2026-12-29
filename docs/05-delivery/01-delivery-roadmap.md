# Delivery roadmap

| Field | Value |
|---|---|
| Doc ID | DEL-001 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Backlog](05-product-backlog.md), [risks](03-risk-register.md), [working agreement](../06-implementation/00-project-working-agreement.md) |

## Delivery target

Deliver a working hosted application by the evening of 31 December 2026, India time. This is a high-risk target. No implementation throughput has been measured. Thirty stories in three calendar days leave little integration time. These checkpoints describe desired outcomes. Review feasibility after every story and report any projected miss immediately with remaining work and a recovery estimate.

| Date | Sequence | Checkpoint to demonstrate on the running app |
|---|---|---|
| 29 Dec | US01-01 and EP-02 through EP-04. Local Compose, accounts, approvals, listings and inventory. | Start locally without Jenkins. Register and sign in. Approve a Partner and a complete hotel. Add a room, change a rate and block a night. Restart with state intact. |
| 30 Dec | EP-05 to EP-07. Live discovery, coupon, booking, settlement and changes. | Find that property, book with a coupon, view the trip and cancel with an exact preview. Demonstrate a paid move, failed payment and expiry. Prove the last-room and last-coupon races. |
| 31 Dec, first part | EP-08 to EP-10. Desk, no-shows, reviews, reporting and notification verification. | Check in all rooms, check out early, review the stay and reconcile the dashboard. Process a missed arrival once. Verify recipient isolation and worker recovery. |
| 31 Dec, after EP-10 | US01-02. Resume EP-01 before release rehearsal. | Prove manual Jenkins deployment of the selected revision, failed-check blocking and compatible rollback. |
| 31 Dec, before evening delivery | EP-11. Full verification, restore rehearsal, final dataset and public delivery. | Verify the [release checklist](04-deliverables-and-seed-data.md) on the chosen revision. Confirm the public app, documentation and all roles work. |

## How to keep each increment usable

1. Begin with the last working revision. Use one implementation conversation per story and discuss the outcome, acceptance checks and dependencies before editing. The [backlog](05-product-backlog.md) defines order.
2. Complete the database, API, UI and tests needed for that outcome together. Integrate its scheduled effects, failure handling and notifications when the action first becomes available. Provide real empty states. Keep unavailable controls out of navigation.
3. Run the local Compose stack and relevant tests. Verify the new outcome plus previously working paths. Record evidence and commit by coherent stage. Keep each story on the current epic branch. Harish R merges the epic into `development` once all its stories are complete, verified and committed. DEC-224 permits the US01-01 scaffold to merge early.
4. Reassess delivery time. If behind, remove optional polish, reuse accessible shared controls and concentrate on one unfinished journey at a time. Preserve all master requirements. Surface deadline risk immediately.

## Dependencies to check early

Verify local Docker, HTTPS, tool versions and storage during the scaffold. Confirm Windows agent and registry access in US01-02. Allow time to resolve pipeline failures before EP-11. Verify test payment and email connectivity before relying on them. Check tunnel routing readiness ahead of release. Build repeatable fixtures for verification throughout. Defer the final dataset and recovery exercise until after feature implementation.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 day-by-day checkpoints and complete feature delivery. |
| 1.0 | 2026-12-29 | Harish R | Approve the roadmap and schedule integration after each complete epic. |
| 1.1 | 2026-12-29 | Harish R | Move Jenkins verification between EP-10 and EP-11 under DEC-224. |
