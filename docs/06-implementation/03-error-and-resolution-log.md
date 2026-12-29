# Error and Resolution Log

Records errors, bugs, build/migration failures, concurrency surprises, and deployment issues encountered during implementation—so future Codex sessions do not repeat the same mistakes.

---

## Entry Template

```markdown
### `ERR-NNN` — <Short Title>
- **Date:** YYYY-MM-DD
- **Area / Module:** e.g. `BE-07 Bookings`, `INF-02 Deploy`
- **Symptom / Error:** Exact error message or failing behavior
- **Root Cause:** Why it happened
- **Fix Applied:** Files/commits/config changed
- **Verification:** Test or command proving it's resolved
- **Preventive Rule:** What future sessions must do to avoid repeating this
```

---

## Recorded Errors

### ERR-001 — PostgreSQL rejected Asia/Calcutta

2026-12-29 · Flyway could not open the initial JDBC connection when the Windows JVM supplied the legacy zone. Set UTC at JVM startup in backend/pom.xml and backend/Dockerfile. Hibernate time settings alone apply too late. BackendApplicationTests passed on PostgreSQL 17.

### ERR-002 — Spring configuration collision

2026-12-29 · Contract and its factory method both registered as contract, causing BeanDefinitionOverrideException. Use stayInnApi in config/Contract.java. Keep bean overriding disabled. BackendApplicationTests.exportContract passed.

### ERR-003 — Development image availability and readiness

2026-12-29 · Docker Hub denied the upstream MinIO pulls, Quay returned 401 and the old downloads returned 410. The digest-pinned Bitnami legacy MinIO build in infrastructure/compose.yml initialized a private bucket. Keep it isolated from public traffic. Temurin JRE lacks curl, so the backend probe uses Bash and checks the readiness HTTP status. All five services became healthy.

### ERR-004 — UI and contract build checks

2026-12-29 · Fontsource 6 did not export latin.css. Import index.css in frontend/src/styles.css. Generated comment whitespace failed git diff --check. Normalize trailing whitespace in scripts/client.mjs on both output and comparison runs. Angular build, Vitest and api:check passed.

### ERR-005 — Browser navigation and certificate checks

2026-12-29 · Clicking About after keyboard focus on the skip link lost the click when the header moved. Position the skip link outside normal flow and wait for the route before refresh. Playwright request calls also needed NODE_EXTRA_CA_CERTS for the local leaf. Use curl.exe with loopback proxy bypass for smoke requests after Invoke-WebRequest timed out. All four browser checks and HTTPS smoke routes passed without disabling client TLS verification.
