# StayInn manual Jenkins job

US01-02 · Harish R · 2026-12-31 · Implementation awaiting operator verification

## Configure once

1. Use a single Pipeline from SCM job for https://github.com/HarishR21/stayinn.git with script path `infrastructure/Jenkinsfile.dev`. Select a reviewed control revision containing these files in job configuration. Keep this selection independent of the BRANCH parameter. Turn off all job triggers, remote triggers and SCM polling. Restrict build and replay permission to trusted operators. A first manual build may be needed to register parameters. The default mode is VERIFY.
2. Use the Windows agent labelled `windows` with Git, Windows PowerShell, Java 25, Node 24 with npm, Trivy CLI, Docker Desktop Linux containers and Compose with !override support. Jenkins needs Git, Git Parameter, Pipeline including Declarative and PowerShell steps, JUnit, Lockable Resources, Credentials Binding and Mailer. Only enable SEND_NOTIFICATION after configuring mail and STAYINN_NOTIFY. Configure the existing username/password credential `dockerhub-credentials` with Docker Hub write access. Public Git and registry reads need no credential.
3. The agent account needs Docker and Testcontainers access. Run only reviewed application code. The separate control checkout prevents accidental helper substitution but code with access to the Windows agent and Docker daemon can affect that machine. Use one dedicated executor and avoid untrusted pull requests.
4. Set STAYINN_HOME outside the workspace (default `C:\ProgramData\StayInn\jenkins`). Restrict access to the agent and operator. Place the existing `localhost.crt` and `localhost.key` in its `certs` directory. Trust the certificate for the Jenkins service account and browser. Do not put secrets in build parameters. Keep the demo PostgreSQL container running for target operations. Override STAYINN_PG_CONTAINER if its name differs from `stayinn-demo-db-1`. The container must permit local psql administration as POSTGRES_USER.
5. The first target operation creates a private per-target .env under STAYINN_HOME in `isolated` or `hosted`. Keep it with history.json and the assets directory. It contains STAYINN_DEMO_PASSWORD. Set optional Razorpay Test Mode keys there before deploying if needed. Avoid matching global environment variables since Compose shell values override the file. Mailpit captures mail. Leave all endpoints private.

| Stack | HTTPS on localhost | Mailpit HTTP | Persistence |
|---|---:|---:|---|
| ISOLATED | 8446 | 8028 | Separate database and object volume |
| HOSTED | 8447 | 8029 | Separate database and object volume |
| Browser CI | 8448 | 8030 | Disposable PostgreSQL and MinIO |

Neither Jenkins target changes the demo ports or routes. The demo database server is shared. Removing its PostgreSQL volume will also remove the Jenkins databases. Back up the server independently.

## Build with Parameters

Select any remote branch. Blank REVISION resolves the tip at first fetch, including commits made while queued. Supply a full reachable SHA to select a specific revision before queuing. Later branch changes cannot change the checkout. Existing image and rollback operations select by image identity and history.

| Mode | Last action |
|---|---|
| VERIFY | Parallel Maven and Angular tests, coverage, contract comparison, dependency and secret scans |
| BUILD | VERIFY plus two image builds, image scans and regular Chromium journeys |
| PUBLISH | BUILD plus both Docker Hub repositories with short SHA and build-N tags |
| DEPLOY | PUBLISH plus backup, deployment by digest, optional data operation, smoke and stable tags |
| ROLLBACK | Restore the previous history entry or one selected by short SHA, full SHA or build-N using EXISTING_IMAGE_TAG |
| CUSTOM | Execute selected stages on either private target. Skipped checks and tolerances disqualify the run from release evidence. |

Use Jenkins build history for parameters. Download evidence for the selection, revisions, JUnit, sanitized scan findings, image identities and deployment record as applicable. Standard runs require zero test failures, 90% backend business, 80% backend overall and 75% frontend business line coverage, and zero HIGH or CRITICAL findings. Stage switches and limits below FAIL_FAST and the CUSTOM section apply to CUSTOM only. Cache, base-image pull, seed settings, timeouts and optional completion mail apply across relevant modes.

### CUSTOM examples

Start with all RUN_* test and scan switches, both BUILD_*_IMAGE switches, PUSH_IMAGES, DEPLOY_APPLICATION and RUN_SMOKE_TESTS cleared. Keep RUN_MIGRATIONS enabled unless deliberately reusing an existing schema. Turn on just the desired actions.

- Backend unit tests only — enable RUN_BACKEND_TESTS and disable CHECK_COVERAGE for a partial suite. Integration selects Spring Boot and Testcontainers classes. Contract alone runs the export test when needed.
- Tolerate two backend failures — set both MAX_BACKEND_FAILURES and MAX_TOTAL_FAILURES to 2. Within limits the result is unstable. Exceeding either limit stops execution unless CONTINUE_ON_TEST_FAILURE is selected, which keeps a failed result. FAIL_FAST stops on observed test failures. Build and tool errors remain fatal.
- Scan a published pair — set USE_EXISTING_IMAGES, EXISTING_IMAGE_TAG and RUN_IMAGE_SCAN. Existing images supersede build switches. Source checks and browser specs require a matching source revision. PUSH_IMAGES is incompatible with reuse.
- Deploy without tests or publication — build both images and enable DEPLOY_APPLICATION, or select an existing pair. Enable RUN_SMOKE_TESTS and AUTO_ROLLBACK for recovery. Local-only images must remain on the daemon for future rollback. CUSTOM never updates stable.
- Smoke only — enable RUN_SMOKE_TESTS against a recorded deployment. For a seed operation without a new build select a SEED_MODE on that target. Loading a dataset recreates services as needed.

## Data and recovery

NONE preserves current data. IF_EMPTY uses DemoSeeder and skips a populated catalog. VERIFY_ONLY checks existing counts. RESET_AND_SEED takes a dump when there is a previous deployment and switches to a new database and MinIO volume. It is available on both private targets. STANDARD uses 150 guests and 2,400 bookings, MINIMAL uses 10 and 120, CUSTOM accepts 10–1,000 and 120–5,000. Capacity checks may reject some combinations. With VERIFY_SEED_DATA on, a skipped load still needs a complete demo dataset.

Preserve history, archives, old databases and object volumes. Reset and backup consume disk until manually retired. A rollback switches to the selected database and volume without restoring a dump. Within the same database it preserves later application writes. Recovery refuses changed Flyway history, missing images and unknown pairs. A failed first deployment, interrupted rollout or incompatible migration can require manual reconciliation. Inspect Compose status, image IDs, migration history and saved backups before retrying. Never delete the shared PostgreSQL volume to recover a target.

## Pending operator evidence

Run TC-US01-01 and TC-US01-02 on a feature branch and development. Record the operator, target, SHA, digests, failure and rollback evidence. Confirm a Git push starts nothing, a moving branch cannot replace a pinned SHA, a failed standard scan stops publication, and smoke failure recovers a compatible pair. Check seed restart, reset preservation, threshold boundaries and missing reports. AC-NFR-03 and public release controls remain open. k6 load and burst measurement are pending for US11-01 outside Jenkins.
