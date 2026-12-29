# Risk register

| Field | Value |
|---|---|
| Doc ID | DEL-003 |
| Status | Approved |
| Version | 1.1 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Decision register](../06-implementation/02-decisions-and-flows-log.md), [Roadmap](01-delivery-roadmap.md), [quality plan](02-testing-and-qa-strategy.md) |

## Active planning risks

Harish R owns delivery decisions. The implementer records current evidence and raises a risk when its warning appears. Review open risks after each story. Ratings below are planning judgments.

| ID | Risk and impact | Warning | Prevention and response |
|---|---|---|---|
| RSK-01 | Critical. Three days for 30 stories may exceed capacity. | A checkpoint slips or remaining time falls below the estimate. | Reforecast from completed stories. Finish the current journey, defer polish and report the gap immediately. |
| RSK-02 | Critical. Oversell or impossible room assignment. | Nightly totals pass but allocations conflict. | Validate simultaneous continuous allocations under locks. Block release on a failed room or maintenance race. |
| RSK-03 | Critical. Excess coupon use or duplicate settlement. | Replay changes counters or payment balances. | Serialize limits, deduplicate operations and reconcile uncertain receipts before retry. Verify actual committed effects. |
| RSK-04 | High. Incorrect money or hotel-local cutoffs. | Example totals differ or a delayed worker changes eligibility. | Use exact decimal snapshots and injected clocks. Recheck time under locks. Stop promotion on mismatches. |
| RSK-05 | High. Wrong-role disclosure or unsafe deployment. | Cross-owner access succeeds, logs expose secrets or the selected SHA changes. | Reject unauthorized operations and revision drift. Isolate pipeline credentials and revoke exposed credentials as needed. |
| RSK-06 | High. Provider or local hosting outage. | Test checkout, SMTP, object storage, power, tunnel or DNS checks fail. | Probe early, persist retry work, restore connectivity and rerun public smoke checks. Never declare local-only delivery complete. |
| RSK-07 | High. Jenkins cannot run Docker or scans. | Agent fails Testcontainers, client generation or scanner checks. | Keep Compose available throughout feature work. Check the agent and scans at the start of US01-02 after EP-10. Report delays immediately as less time remains to resolve failures before EP-11. |
| RSK-08 | High. Data migration or seed repeat damages state. | Upgrade or restart changes historical totals or duplicates rows. | Test populated upgrades, use stable seed keys and restore to an isolated target. Keep volumes intact. |
| RSK-09 | High. Incomplete flows appear usable. | A button opens an unavailable step or fails after a reload. | Keep future actions hidden. Demonstrate the integrated outcome and previous flows before merging. |
| RSK-10 | High. Local storage build or hosted provider is unavailable. | No verified pinned build or hosted upload test. | Validate local MinIO and a maintained S3-compatible hosted provider early. Discuss any change before adopting it. |

## Scope order under pressure

Keep the four bonus features deferred. Remove decorative refinements first, then simplify optional layout variants using existing controls. Preserve accessibility, correctness, required charts, tests, hosted documentation and complete flows. Stop starting new work while a started capability is broken. Retain the latest verified build and report outstanding mandatory work explicitly. The smaller-scope guidance does not authorize changing the master.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 15 risk triggers, responses and scope protection. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
| 1.1 | 2026-12-29 | Harish R | Track the shorter recovery window for Jenkins setup under DEC-224. |
