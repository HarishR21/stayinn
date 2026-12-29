# Frontend architecture

| Field | Value |
|---|---|
| Doc ID | ARC-003 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Access rules](../02-requirements/03-auth-and-rbac-matrix.md), [integrations](10-integration-architecture.md) |

## Angular application

Build one responsive Angular 22 application with standalone components, TypeScript and lazy routes. The frontend container serves the compiled application. The backend owns business decisions.

| Area under frontend/src/app | Responsibility |
|---|---|
| core/auth, guards, interceptors, services, config | Current session, role and state checks, CSRF, correlation and common request behavior |
| shared/components, directives, pipes, utilities | Reusable accessible controls, money and date presentation, loading and error states |
| layouts/guest-layout, partner-layout, admin-layout | Portal navigation and notification center |
| features/auth, guest, partner, admin | Lazy routes, feature services, forms, screens and local state |
| api | Generated Angular services and TypeScript models. Regenerate from the backend contract. |

## Portal behavior

- Visitors can search, inspect results, read reviews and select rooms. Keep public search criteria in URL parameters. Preserve choices during login and verify them on return.
- Guests manage their own bookings, charges, refunds and reviews. Display server prices, changed-quote prompts and hold deadlines. A countdown is informational. Refresh state on expiry.
- Partners see onboarding status or a hotel selector and operations scoped to one owned property. Clear dependent state when switching hotels. The calendar, maintenance form and assignment dialog use server availability.
- Admins manage approvals, catalog data, coupons, rates and reports. Never expose front-desk controls. Protect direct navigation and apply the full API access matrix server-side.

## Data flow

A screen calls a feature service, which calls a generated API service. For example, hotel results need a typed price and availability response. The generator supplies the request and response shapes. The feature service decides when to search and the component decides how to display the response. Do not edit generated code by hand.

Use Signals for local state, computed signals for derived display state and RxJS for request cancellation, debouncing and inbox polling. Cancel stale search responses. Keep the same idempotency key on retries of an unchanged booking request. Do not automatically replay mutations after authentication. Clear private state on logout or account change.

Use Angular Material controls, Tailwind utilities and shared custom components. Follow NFR-UI-01 and NFR-ACC-01. Keep secrets and session credentials out of browser storage. Render decimal money from exact API values without binary floating-point price calculations. Follow the [design system](09-ui-ux-and-design-system.md) for logo colors, typography, portal layouts and accessible Chart.js reports.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 portal boundaries, state and typed client workflow. |
| 0.2 | 2026-12-29 | Harish R | Round 14 Link the design and reporting conventions. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
