# Deployment and operations

| Field | Value |
|---|---|
| Doc ID | ARC-006 |
| Status | Approved |
| Version | 1.2 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-31 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [System diagram](02-system-architecture.md), [security](08-security-architecture.md), [NFRs](../02-requirements/04-non-functional-requirements.md) |

## Local host and public access

The Windows host runs Docker Desktop with Linux containers, Jenkins and an existing cloudflared service. Build the application locally first. A published Cloudflare Tunnel route must later provide public HTTPS access to the app and API documentation. The proposed hostname and origin below are planning values. No route or DNS changes have been made.

| Entry point | Destination |
|---|---|
| https://stayinn.harishr.tech/ | Existing tunnel to http://127.0.0.1:8090 on the host |
| / and Angular routes | Frontend container serving Angular static files and SPA fallback |
| /api/v1/** | Frontend reverse proxy to backend:8080, preserving path |
| /swagger-ui.html and /swagger-ui/** | Springdoc UI and assets via the same proxy |
| /v3/api-docs and /v3/api-docs/** | Generated OpenAPI and Swagger configuration |

Use Nginx as the proposed frontend static server and proxy. For local browser testing configure a trusted HTTPS origin for secure sessions. Keep the HTTP tunnel hop on loopback. Match API and documentation routes before SPA fallback. Never serve index.html for an API error. Serve authorized images through the application. Publish no direct database, backend, Jenkins, storage console, Mailpit, Docker or Actuator route. Keep existing tunnel routes for other services intact. Check hostname ownership, conflicts, origin connectivity and the [Cloudflare published application route](https://developers.cloudflare.com/tunnel/get-started/) when deploying. Host power, network, Docker and tunnel uptime affect the 99.5% target.

## Compose contract for the scaffold

The infrastructure/compose.yml stack, Dockerfiles, proxy configuration, .env.example and infrastructure/Jenkinsfile.dev are implementation deliverables. This document defines their behavior.

| Service | Responsibility and readiness | Exposure and persistence |
|---|---|---|
| frontend | Separate Angular image. Start after backend readiness. Check both static root and proxied routes. | Bind the browser origin to loopback only, proposed 127.0.0.1:8090. |
| backend | Spring Boot image with Flyway, JDBC sessions, API, scheduled jobs and outbox. Start after PostgreSQL is ready. Report readiness after migrations. | Private network, internal health checks. |
| db | PostgreSQL 17 with pg_isready check. | Private named data volume. No public port. |
| minio | Local development object store. Check readiness and initialize a private bucket idempotently. | Development profile, private persistent data volume. |
| mailpit | Capture development emails. | Development profile, inbox access on host loopback only. |

Use [Compose health dependencies](https://docs.docker.com/compose/how-tos/startup-order/) and retry transient connection failures. Use separate local-development and public-serving configurations. The public deployment uses production access restrictions, Gmail SMTP and a configured compatible hosted object store. Verify the selected storage provider before publishing. Keep manual job triggers disabled on the public origin. Jenkins and cloudflared stay on the host.

### Local development without Jenkins

Under DEC-287 run scripts/New-LocalSettings.ps1 from the repository root to initialize .env. The demo and separate development fixtures require infrastructure/certs/localhost.crt and localhost.key. Setup creates the pair if absent. Only the optional -TrustCertificate switch imports the certificate into the current user trust store. For the root Compose demo, the tunnel service URL is https://127.0.0.1:8445. The tunnel service needs its own trusted certificate chain. Compose must build the two app images from the checkout and start all local dependencies. Run application code in the containers without a host Java or Angular process.

```powershell
docker compose --project-name stayinn-local --env-file .env -f infrastructure/compose.yml --profile development up --build --wait
docker compose --project-name stayinn-local --env-file .env -f infrastructure/compose.yml --profile development ps
docker compose --project-name stayinn-local --env-file .env -f infrastructure/compose.yml --profile development stop
```

Read the effective loopback URL from the local configuration. Use a different loopback port, Compose project, volumes and secrets from the hosted and CI stacks. Verify landing page, API documentation, session behavior when enabled and persisted data after restart. Local start requires no Jenkins run, image publication or tunnel.

### Configuration boundary

Define environment inputs for database URL and credentials, public origin, active profile, OTP hashing secret, SMTP settings, payment test credentials, object storage endpoint, bucket, region and credentials. Supply demo credentials separately from source. Keep live values outside Git, images and frontend bundles. Let the host manage the existing tunnel credential.

## Jenkins pipeline contract

Jenkins is the only CI system. Follow the NexusBank Jenkinsfile.dev structure with a Windows agent, shared Groovy helpers and PowerShell deployment. Build exactly two application images, stayinn-frontend and stayinn-backend. The Spring Boot image contains every backend module. PostgreSQL, Mailpit and MinIO are supporting services. No gateway, identity-service image, per-module publishing or reduced deployment mode is needed.

| Planned file under infrastructure/ | Responsibility |
|---|---|
| Jenkinsfile.dev | Declarative pipeline, manual branch and revision selection, parallel tests, scans, image publication, approved deployment, environment lock and post-build cleanup |
| ci.groovy | Reusable backendTests, frontendTests, checkContract, scanDependencies, buildImages, scanImages and pushImages helpers. Limit parallel Docker work to the two images. |
| verify-backend.ps1 | Run Maven Wrapper verification for one backend, including PostgreSQL Testcontainers and coverage. |
| deploy.ps1 | Validate environment and revision, select Compose files, verify existing images, deploy the approved pair, run smoke tests and attempt compatible rollback. |
| compose.yml, compose.test.yml, compose.hosted.yml | Base services, isolated CI override and public-serving override, respectively. |
| .env.example | Safe placeholders for the local root .env. Keep CI and deployment secrets external. |

### Manual trigger and revision approval

DEC-288 and DEC-289 apply to the [private Jenkins job](../../infrastructure/jenkins.md). HOSTED currently means localhost 8447. ISOLATED uses 8446. Reuse the existing PostgreSQL server with independent roles and databases, MinIO volumes and Mailpit. No public routing. CUSTOM can deploy despite omitted checks and configured tolerances. Reset switches to new storage after backup. The following full verification contract applies to standard DEPLOY.

Under DEC-214 and DEC-215 an authorized operator may manually start the full pipeline for **any branch**. Bind the target and either an explicit reachable SHA or the first fetched branch tip. Record the exact SHA before any build. This action approves deployment of that revision to that target if every required check passes. There is no second approval prompt, branch-name allowlist, automatic push build or SCM poll. A changed revision or target needs a new manual run. Never silently follow a moving branch head.

Run the pipeline definition and privileged helpers from reviewed Jenkins configuration. Check out the selected application revision separately. Keep test and build steps isolated from deployment credentials. Only controlled publication and deployment steps may bind their respective credentials. Check the selected revision and scanned artifact identities again before promotion. Any failed, aborted or unstable prerequisite blocks promotion regardless of branch.

### Pipeline stages

1. **Checkout.** Skip default checkout, clean the job workspace and check out the selected SHA explicitly and verify HEAD. Validate a Windows agent with PowerShell, Java 25, Node 24 and Docker access. Confirm the Jenkins account can start Testcontainers. Derive IMAGE_TAG from the first 12 hexadecimal Git SHA characters. Load the reviewed infrastructure/ci.groovy helper. Record the full selected SHA, operator and target.
2. **Parallel tests.** Run backend verification and Angular npm ci, type checks, Vitest and coverage in separate directories. Publish backend and frontend JUnit results, JaCoCo and frontend coverage even on test failure. Use the committed Angular client here. Export the backend contract under isolated test configuration.
3. **Contract check.** After both branches succeed, regenerate the client in a clean comparison directory. Fail on drift, including missing or additional files. Compile against the generated client.
4. **Dependency scan.** Run Trivy on dependency manifests with Maven resolution available. Exclude generated output. Keep scan cache and locks scoped to StayInn. Archive findings separately from build logs.
5. **Build images.** Build one image from frontend/ and one from backend/ with the same IMAGE_TAG. Do not embed environment files, registry credentials or production secrets.
6. **Image scan and tests.** Resolve both local image IDs and scan the exact images with Trivy. Exercise the scanned pair in an isolated Compose project with test fixtures, disposable volumes and a distinct loopback port. Run Playwright against the application and verify Swagger. Defer isolated k6 to US11-01. It is pending outside this job.
7. **Push images.** Allow the verified pair from any manually selected branch. Recheck each image ID against its scanned ID before publishing. Use Jenkins credentials with an isolated Docker login directory, bounded retries and logout in cleanup. Archive the commit, paired tags, image digests and scan outcomes. Confirm registry namespace and credential IDs during the scaffold. A failed or unstable verification cannot promote an image.
8. **Deployment and smoke test.** Recheck the approval captured at manual start against the exact revision and target. Acquire the StayInn environment lock and invoke infrastructure/deploy.ps1. Deploy the same verified pair without further input.

Use the reference's non-concurrent builds, skip-after-unstable behavior, bounded runtime, build history limits and optional result email. Confirm retention counts and scan thresholds during the scaffold. Always archive results before cleaning the job workspace and isolated test project. Never remove the running stack's volumes.

### Deployment and rollback

The PowerShell script uses an explicit Compose project name per environment, the approved revision and external configuration. Reject malformed revisions and mixed or partial running image pairs. Capture the previous matching pair and check migration compatibility. Pull the selected images and use Compose without rebuilding, with health waits and a bounded timeout.

Verify backend readiness on the private network, Angular root and deep links, a proxied public search request once available (use an enabled read operation before search), Swagger UI and OpenAPI JSON. When the tunnel is configured, also verify HTTPS app and documentation URLs externally. On failure, restore the previous compatible pair when available and repeat health checks. Keep the failed deployment marked failed. If no safe rollback exists, report the blocking migration or missing revision. Never reset the database or volumes.

After feature completion follow the [final seed plan](../05-delivery/04-deliverables-and-seed-data.md). Seed Chennai, Coimbatore and Bengaluru with at least ten hotels with three room types each, one Admin, two Partners, five Guests, three coupons and two months of past and future bookings under the master. Use time-relative scheduler fixtures only in appropriate controlled environments. Repeated starts must preserve existing records. Follow DEC-164 for deferred recovery work.

Reference: [Jenkins pipeline and credentials](https://www.jenkins.io/doc/book/pipeline/jenkinsfile/).

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 13 separate images, manual Jenkins delivery and tunnel routing. |
| 0.2 | 2026-12-29 | Harish R | Round 15 manual start on any branch approves the pinned deployment. Document independent local Compose startup and final seed timing. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-31 | Harish R | Record DEC-287 and local configuration boundaries. |
| 1.2 | 2026-12-31 | Harish R | Record private deployment, configurable experiments and pending release load tests. |
