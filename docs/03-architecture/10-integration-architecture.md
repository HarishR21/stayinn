# Integration architecture

| Field | Value |
|---|---|
| Doc ID | ARC-010 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Frontend](03-frontend-architecture.md), [deployment](06-deployment-and-operations.md), [business rules](../02-requirements/02-business-rules.md) |

## Backend contract to Angular

Spring MVC request and response DTOs define the API. Springdoc produces a machine-readable OpenAPI description at /v3/api-docs and a human-readable Swagger UI. Document every endpoint with stable operation IDs, role and ownership rules, validation, responses and errors. Serve business operations under /api/v1. Use the [operation catalog](../04-modules-and-api/02-api-specification.md) and [contract conventions](../04-modules-and-api/03-api-standards-and-error-handling.md) to document and test the generated client.

For example, the backend can describe a hotel price field named totalPrice. Generation creates an Angular method and a TypeScript response model containing that field. A component reads the model to show the price. A developer still designs the page and writes the business logic. Regenerating after a rename allows the Angular build to identify stale field references.

1. Export the specification from a backend running with isolated configuration. Use deterministic output without environment-specific hosts or secrets.
2. Provide a frontend npm run api:generate command at scaffold time. Generate from the exported contract into frontend/src/app/api using a pinned TypeScript Angular generator. Keep generated code in Git and never edit it manually.
3. Angular developers can start the frontend without regenerating the client. Live data still requires a running API. Use relative same-origin URLs, central CSRF handling and the shared error contract.
4. Jenkins regenerates in a clean workspace, checks for drift and compiles the application. Use exact decimal representations for money across the boundary. Publish API descriptions for enabled endpoints in the appropriate environment.

## Provider boundaries

| Interface | Implementation and constraints | Failure handling |
|---|---|---|
| Payments | Backend creates Razorpay test orders and verifies results. Angular launches Checkout.js with public configuration only. Link payments and refunds to stable internal identifiers. | Apply the original deadline under lock. Reconcile late successes, duplicates and refund failures under ARC-005. Never trigger a payment for zero due. |
| Images | Storage interface with local MinIO and a compatible hosted S3 service. Store object keys and metadata in PostgreSQL. Validate files and ownership before publication. | Preserve accepted images on failure. Never publish a broken reference or expose a storage credential to Angular. |
| Email | Spring Mail to local Mailpit or hosted Gmail SMTP. Business events use the persistent outbox and independent in-app delivery. | Apply BR-NTF-02 retries. OTP, invitation and password reset messages follow REQ-003 separately. |
| Scheduling | Spring Scheduler calls domain services. PostgreSQL protects state transitions, claims and idempotent retries. | Recheck real deadlines, reconcile missed work after restart and deduplicate effects. |

Use provider test doubles for deterministic unit tests, PostgreSQL integration tests for the transaction boundary and controlled test-mode checks for actual provider connections. Do not submit live payments or publish customer notifications from CI.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 API generation and external service boundaries. |
| 0.2 | 2026-12-29 | Harish R | Round 14 Connect OpenAPI generation to planned operations and errors. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
