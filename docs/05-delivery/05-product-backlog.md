# Product backlog

| Field | Value |
|---|---|
| Doc ID | DEL-005 |
| Status | Approved |
| Version | 1.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Roadmap](01-delivery-roadmap.md), [traceability](../02-requirements/07-requirements-traceability-matrix.md), [definition of done](06-definition-of-done.md) |

## How to use this backlog

Harish R creates one branch per epic from `development`. Each epic lists a suggested branch name. Work on that branch across all its stories. Use one conversation per story and finish its verification and commits before starting the next story. Harish R merges the epic into `development` only after all its stories are complete and committed.

Under DEC-224, Harish R may merge the verified US01-01 scaffold into `development` while EP-01 remains open. After EP-10, Harish R creates a fresh branch from updated `development` for US01-02. Verify and merge that story before EP-11. All other epics retain the normal merge rule.

Work down the list in dependency order. Each linked epic contains tasks, acceptance IDs and test cases. Start from a running revision, add one complete capability and keep the previous capabilities working. A technical story has an executable operator outcome. All stories are planned until verified in [implementation status](../06-implementation/01-implementation-status.md).

Each story includes its own schema changes, server rules and access checks, generated client changes, usable UI, failure handling, audit, applicable events and jobs, tests and documentation. Only include layers the outcome needs. Hide future actions until they work. Run affected journeys again as later dependencies arrive. Keep temporary test fixtures isolated from final seed data.

| Epic | Stories in delivery order |
|---|---|
| [EP-01 Foundation and local runtime](epics/01-foundation-and-local-runtime.md) | [US01-01 Project scaffold](epics/01-foundation-and-local-runtime.md#us01-01-project-scaffold) |
| [EP-02 Identity and sessions](epics/02-identity-and-sessions.md) | [US02-01 Guest registration](epics/02-identity-and-sessions.md#us02-01-guest-registration) · [US02-02 Secure sign in](epics/02-identity-and-sessions.md#us02-02-secure-sign-in) · [US02-03 Account recovery](epics/02-identity-and-sessions.md#us02-03-account-recovery) · [US02-04 Account administration](epics/02-identity-and-sessions.md#us02-04-account-administration) |
| [EP-03 Partner and hotel onboarding](epics/03-partner-and-hotel-onboarding.md) | [US03-01 Partner approval](epics/03-partner-and-hotel-onboarding.md#us03-01-partner-approval) · [US03-02 City and amenity catalogs](epics/03-partner-and-hotel-onboarding.md#us03-02-city-and-amenity-catalogs) · [US03-03 Hotel submission and review](epics/03-partner-and-hotel-onboarding.md#us03-03-hotel-submission-and-review) · [US03-04 Hotel controls](epics/03-partner-and-hotel-onboarding.md#us03-04-hotel-controls) |
| [EP-04 Inventory and rates](epics/04-inventory-and-rates.md) | [US04-01 Room management](epics/04-inventory-and-rates.md#us04-01-room-management) · [US04-02 Availability and maintenance](epics/04-inventory-and-rates.md#us04-02-availability-and-maintenance) · [US04-03 Nightly overrides](epics/04-inventory-and-rates.md#us04-03-nightly-overrides) |
| [EP-05 Discovery and pricing](epics/05-discovery-and-pricing.md) | [US05-01 Live hotel search](epics/05-discovery-and-pricing.md#us05-01-live-hotel-search) · [US05-02 Hotel details and quote](epics/05-discovery-and-pricing.md#us05-02-hotel-details-and-quote) |
| [EP-06 Bookings and coupons](epics/06-bookings-and-coupons.md) | [US06-01 Coupon administration](epics/06-bookings-and-coupons.md#us06-01-coupon-administration) · [US06-02 Book and manage a stay](epics/06-bookings-and-coupons.md#us06-02-book-and-manage-a-stay) |
| [EP-07 Payments and trip changes](epics/07-payments-and-trip-changes.md) | [US07-01 Online payment and expiry](epics/07-payments-and-trip-changes.md#us07-01-online-payment-and-expiry) · [US07-02 Refund settlement](epics/07-payments-and-trip-changes.md#us07-02-refund-settlement) · [US07-03 Move dates](epics/07-payments-and-trip-changes.md#us07-03-move-dates) |
| [EP-08 Front desk and no-shows](epics/08-front-desk-and-no-shows.md) | [US08-01 Arrivals and room assignment](epics/08-front-desk-and-no-shows.md#us08-01-arrivals-and-room-assignment) · [US08-02 Departures](epics/08-front-desk-and-no-shows.md#us08-02-departures) · [US08-03 Missed arrivals](epics/08-front-desk-and-no-shows.md#us08-03-missed-arrivals) |
| [EP-09 Reviews and reports](epics/09-reviews-and-reports.md) | [US09-01 Verified reviews](epics/09-reviews-and-reports.md#us09-01-verified-reviews) · [US09-02 Hotel commission](epics/09-reviews-and-reports.md#us09-02-hotel-commission) · [US09-03 Platform reports](epics/09-reviews-and-reports.md#us09-03-platform-reports) |
| [EP-10 Inbox and scheduled work](epics/10-inbox-and-scheduled-work.md) | [US10-01 Notification center](epics/10-inbox-and-scheduled-work.md#us10-01-notification-center) · [US10-02 Scheduled work controls](epics/10-inbox-and-scheduled-work.md#us10-02-scheduled-work-controls) |
| [EP-01 resumed](epics/01-foundation-and-local-runtime.md) | [US01-02 Verified deployment](epics/01-foundation-and-local-runtime.md#us01-02-verified-deployment) |
| [EP-11 Release verification and delivery](epics/11-release-verification-and-delivery.md) | [US11-03 Automated demo seeding](epics/11-release-verification-and-delivery.md#us11-03-automated-demo-seeding) / [US11-01 Release rehearsal](epics/11-release-verification-and-delivery.md#us11-01-release-rehearsal) · [US11-02 Seed and publish](epics/11-release-verification-and-delivery.md#us11-02-seed-and-publish) |

## Continuity checks

- The scaffold must boot in Docker from a fresh checkout. Provide the pipeline files with the scaffold and prove the full manual pipeline in US01-02. Until hotel search exists, smoke test an enabled proxied operation and the documentation.
- Registration includes logout. Early role dashboards provide real profile, status or list views. Use isolated fixtures to test an Admin or a future booking constraint, then rerun against the integrated workflow. Never ship a bypass.
- A quote reserves nothing. Enable booking when creation, trip retrieval and cancellation work together. Offer online checkout only alongside payment failure, expiry, reconciliation and refunds. Verify standard paid cancellation in US07-01 before extending settlement handling in US07-02.
- Create the outbox, delivery worker and required messages with the first relevant event. Add subsequent producers with their stories. Include expiry and no-show rules with affected operations. EP-10 verifies the full matrix and completes inbox controls.
- The previous working revision remains the recovery option if a story is incomplete. Keep failed work on the epic branch and record the exact blocker. The release still requires every mandatory outcome.

## US11-03 Automated demo seeding

DEC-286 supersedes DEC-224 only for local US11-03 on feature/ep11-seeder-and-release-verification. US01-02 remains mandatory before US11-01 and US11-02. Harish R manages integration. Only the root demo Compose stack seeds automatically on a fresh database. Hosted loading remains separate.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 ordered index for 30 stories across 11 epics. |
| 1.0 | 2026-12-29 | Harish R | Approve the backlog and record epic branch ownership and merge timing. |
| 1.1 | 2026-12-29 | Harish R | Schedule US01-02 after EP-10 and before release rehearsal under DEC-224. |
| 1.2 | 2026-12-31 | Harish R | Apply DEC-286 to local demo seeding. |
