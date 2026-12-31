# Foundation and local runtime

| Field | Value |
|---|---|
| Doc ID | EP-01 |
| Status | Approved |
| Version | 1.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../../06-implementation/02-decisions-and-flows-log.md), [Backlog](../05-product-backlog.md), [acceptance criteria](../../02-requirements/06-acceptance-criteria.md), [traceability](../../02-requirements/07-requirements-traceability-matrix.md) |

**Suggested epic branch** `feature/ep01-foundation-and-local-runtime`

Under DEC-224, Harish R may merge the verified US01-01 scaffold into `development` while EP-01 remains open. After EP-10, Harish R creates a fresh branch from updated `development` for US01-02. Verify and merge that story before EP-11. All other epics retain the normal merge rule.

## Delivery outcome

Start the application locally and deploy a selected revision through Jenkins.

Apply the [definition of done](../06-definition-of-done.md) to each story separately. The test cases are planned. Record actual runs in [implementation status](../../06-implementation/01-implementation-status.md).

## US01-01 Project scaffold

As a Developer, I can start StayInn from a clean checkout using Docker Compose.

- **Start after** Harish R merges the approved plan and creates the EP-01 branch.
- **Technical tasks** — Build both images, private supporting services, Flyway and the shared accessible Angular layout with the supplied logo. Expose the landing page and proxied API documentation. Wire client generation, session and error infrastructure.
- **Contracts** — API-DOC-01, API-DOC-02.
- **Acceptance criteria** — AC-NFR-04, AC-NFR-06, AC-OPS-01.
- **TC-US01-01** — Start twice with external settings. Load the landing page, a deep link and OpenAPI through the same origin. Preserve migrated data and return JSON for an unknown API request.

## US01-02 Verified deployment

As an Operator, I can build and deploy the selected revision once through Jenkins.

- **Start after** US10-02 is verified and merged into `development`. Resume from the integrated feature set and rerun TC-US01-01 alongside TC-US01-02.
- **Technical tasks** — Implement the pipeline and deployment scripts in ARC-006. Pin the selected commit, scan the paired images and smoke test a separate Compose target. Archive evidence and test compatible rollback.
- **Contracts** — API-DOC-01, API-DOC-02.
- **Acceptance criteria** — AC-OPS-02, AC-NFR-03.
- **TC-US01-02** — Run a feature branch and an integration branch against an isolated target. Move the branch after start and verify the original SHA runs. Fail a check and confirm no deployment. Verify a push starts nothing. Check standard DEPLOY separately from CUSTOM tolerance and stage selection. Exercise reset and rollback on separate local databases. See [operator steps](../../../infrastructure/jenkins.md).

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 story objectives, tasks, acceptance and verification. |
| 1.0 | 2026-12-29 | Harish R | Approve the epic and use a shared branch for all its stories under DEC-220. |
| 1.1 | 2026-12-29 | Harish R | Keep EP-01 open after US01-01 and resume deployment after EP-10. |
| 1.2 | 2026-12-31 | Harish R | Extend TC-US01-02 for local CUSTOM and reset controls. |
