# Non-functional requirements

| Field | Value |
|---|---|
| Doc ID | REQ-004 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-30 |
| Source Reference | [Master sections 02 and 04](../requirements/hotel-booking-platform.md) |
| Related Docs | [DEC-158 through DEC-169](../06-implementation/02-decisions-and-flows-log.md), [access controls](03-auth-and-rbac-matrix.md), [acceptance criteria](06-acceptance-criteria.md) |

## Scope and priority

These requirements cover all three web portals, the API and scheduled work. Performance, availability and coverage figures are targets awaiting measurement. Build application features first, with the master correctness, security, persistence and test requirements in place throughout. Schedule backup and recovery implementation after feature completion.

## Performance and concurrency

**NFR-PER-01 (DEC-158, DEC-159).** Measure the 95th percentile for each operation under a workload of 100 concurrent active users. Measure external payment and email provider time separately. Report the workload mix, data volume, environment, sample counts and errors alongside the results.

| Operation | Maximum p95 |
|---|---:|
| Login | 1,000 ms |
| Hotel search | 2,000 ms |
| Hotel details and pricing | 1,000 ms |
| Booking creation | 2,000 ms |
| Cancellation and refund preview, each | 1,000 ms |
| Partner availability calendar | 1,000 ms |
| Admin reports | 3,000 ms |
| Other API operations | 500 ms |

**NFR-CON-01.** Enforce inventory and coupon limits at the database or locking level at any load. A race for the last room must produce one successful booking and a sold-out result for the other eligible Guest. Protect total and per-Guest coupon limits and prevent partial writes across dates, room types and retries. See [transaction design](../03-architecture/05-state-machines-and-concurrency.md).

## Web experience

- **NFR-UI-01 (DEC-160).** Support mobile, tablet and desktop layouts for Guest, Partner and Admin workflows. Test the two most recent major releases of Chrome, Edge, Firefox and Safari at verification time. Record the versions tested.
- **NFR-ACC-01 (DEC-161).** Target WCAG 2.2 AA. Include keyboard navigation, visible focus, accessible names and form errors, contrast, screen reader support and usable controls at narrow widths. Include the date picker, room selector, payment and cancellation dialogs, availability calendar and report tables in manual checks.

## Security, data and uploads

- **NFR-SEC-01 (DEC-162).** Require HTTPS in hosted environments, Secure and HttpOnly session cookies, CSRF protection, restricted CORS, security headers and authentication throttling. Enforce [role, ownership and account state checks](03-auth-and-rbac-matrix.md) on the server alongside protected UI routes. Store adaptive password hashes only.
- **NFR-SEC-02 (DEC-162).** Validate input and uploads on the server, encode output for its rendering context and scan dependencies for vulnerabilities. Supply secrets through environment variables. Keep secrets out of version control, logs, error responses and metrics.
- **NFR-DAT-01 (master section 04).** Use a persistent database and version-controlled migrations from the first schema change. Verify that an upgrade preserves records and historical snapshots.
- **NFR-DAT-02 (master section 04).** Use exact decimal money throughout. Apply [pricing and allocation rules](02-business-rules.md#pricing-gst-and-commission) without floating-point conversion. Store timestamps in UTC and compute operational cutoffs using the hotel's time zone.
- **NFR-UPL-01 (DEC-165).** Accept JPEG, PNG and WebP only. Validate actual file content, format, size and dimensions before storing. Maximum 5 MB per image and 4096 pixels on each axis. Generate unique storage filenames. Enforce 1 to 10 images per submitted hotel and 0 to 5 per room type, including previously stored images. Apply the same limits to owner gallery edits under DEC-243. Removed references stop serving on commit.

## Operations and error handling

- **NFR-OBS-01 (DEC-163).** Centralize exception handling. Correlate structured request logs with API error IDs. Provide health checks, application metrics and scheduler run history including timing and outcome. Keep business audit records separate from diagnostic logs. Apply FR-AUT-09 exclusions to all logs.
- **NFR-RET-01 (DEC-166).** Retain booking, payment, refund and business audit histories, reviews and in-app notifications indefinitely in v1. Rotate application logs after 30 days. Enforce authentication expiry immediately and use the hourly cleanup in BR-JOB-01 for expired OTPs and tokens. Review retention before production use with real customer data.
- **NFR-AVL-01 (DEC-167).** Target 99.5% monthly application availability, subject to hosting capabilities. Track available time divided by monitored time for the month and report monitoring gaps. Handle external outages without losing committed bookings or financial records. Isolate notification retries, preserve real payment outcomes and reconcile uncertain transactions before repeating financial effects.
- **NFR-API-01 (DEC-169).** Use one API error format with an appropriate HTTP status, stable machine-readable code, safe user-facing message, field validation errors where applicable, UTC timestamp and correlation ID. Never expose stack traces, implementation details or sensitive values. Preserve generic authentication failures and actionable sold-out errors.

## Automated testing

**NFR-TST-01 (DEC-168).** Report line coverage separately for backend business logic (at least 90%), backend overall (at least 80%) and frontend business logic (at least 75%). Define source sets with the module plan. Track missed mandatory behaviors independently of coverage percentages.

**NFR-TST-02 (DEC-168).** Map each mandatory rule to positive, negative and boundary scenarios. Automate pricing, refund and coupon checks. Exercise last-room and coupon races with independent transactions against a real database. Include authentication, authorization and ownership integration tests and end-to-end journeys across all three roles.

## After feature completion

**NFR-REC-01 (DEC-164).** Defer backup and recovery work until the application features are complete. Subject to hosting compatibility, target daily database backups retained for seven days, a recovery point objective of 24 hours and a recovery time objective of four hours. Verify a restore before release. This sequencing does not defer database persistence or migrations.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 12 engineering targets and implementation priorities. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-30 | Harish R | Clarify retained image rules on gallery edits. |
