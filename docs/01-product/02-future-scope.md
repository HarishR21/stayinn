# Future Scope & Post-MVP Roadmap

| Field | Value |
|---|---|
| **Doc ID** | `PRD-002` |
| **Title** | Future Scope & Post-MVP Roadmap |
| **Status** | `Approved` (Priority 1 locked per Round 1) |
| **Version** | `1.0` |
| **Owner** | StayInn Project Owner |
| **Last Updated** | `2026-12-29` |
| **Source Reference** | [requirements/hotel-booking-platform.md](../requirements/hotel-booking-platform.md) |
| **Related Docs** | [01-product-vision-and-scope.md](./01-product-vision-and-scope.md) |

---

## 1. Purpose

Defines capabilities deliberately deferred from the **v1.0 MVP** (due 31 Dec 2026) so the core marketplace remains reliable and shippable on time. **Priority 1** items correspond to the bonus features in the source brief and will only be attempted *after* every MVP deliverable is complete and verified.

---

## 2. Priority 1 — Bonus Features (Attempt Only After MVP Freeze)

| ID | Feature | Summary | Dependencies / Design Notes |
|---|---|---|---|
| `FUT-01` | **Search Results Map View** | Interactive map showing hotels in search results with price pins and clustering | Requires `latitude` / `longitude` columns on `hotels` table (optional nullable fields can be included early if cheap) |
| `FUT-02` | **Sold-Out Waitlist** | When a sold-out room type frees up (cancellation, expiry, early check-out, no-show), notify the first guest in FIFO order | Dedicated `waitlist_entries` table, hook into inventory release events, email/in-app notification |
| `FUT-03` | **Monthly Partner Payout Statement (CSV)** | Monthly statement summarizing gross room revenue, commission deducted, refunds, adjustments, and net payout, exportable to CSV | Leverages commission & booking settlement records; verify CSV escaping and timezone month boundaries |
| `FUT-04` | **Search Caching with Invalidation** | Cache search result responses and invalidate whenever a booking, cancellation, expiry, no-show, maintenance block, or price override alters availability/pricing | Spring Cache (in-memory Caffeine or Redis); strict invalidation keyed by city/hotel to avoid stale availability |

---

## 3. Priority 2 — Near-Term Marketplace Enhancements

| ID | Feature | Summary |
|---|---|---|
| FUT-05 | Shared hotel management | Explore staff roles and delegated access. Multi-hotel ownership is included in v1.0 (DEC-021). |
| `FUT-06` | **(NA For now) Live Razorpay Production Payments & Refunds** | Live payment gateway keys, webhook signature verification, automated refund API calls, and reconciliation jobs |
| `FUT-07` | **(NA For now) GST-Compliant Tax Invoices** | Sequential invoice numbering, HSN/SAC codes, partner GSTIN, downloadable PDF invoices |
| `FUT-08` | **SMS / WhatsApp Notifications & OTP** | Real phone verification and booking/check-in alerts via SMS/WhatsApp providers |
| `FUT-09` | **Image delivery optimization** | Automated resizing and CDN delivery. Basic object storage and uploads are included in v1 (DEC-054). |

---

## 4. Priority 3 — Long-Term Platform Expansion

| ID | Feature | Summary |
|---|---|---|
| `FUT-10` | **(NA For now) Channel Manager / OTA Sync** | Two-way inventory & rate sync with external OTAs (Booking.com, Agoda, MakeMyTrip) |
| `FUT-11` | **Loyalty Program & Wallets** | Points accrual, StayInn wallet credits, referral bonuses |
| `FUT-12` | **(NA For now) Corporate B2B Portal** | Company accounts, GST billing profiles, negotiated corporate rates, travel approvals |
| `FUT-13` | **Multi-Currency & Multi-Country** | Per-country currency, rounding rules, and tax rule engines |
| `FUT-14` | **Multi-Language / i18n** | Localized UI and notification templates |
| `FUT-15` | **Native Mobile Apps** | iOS and Android apps consuming the same REST API |

---

## Revision History

| Version | Date | Author | Summary of Change |
|---|---|---|---|
| `0.1` | `2026-12-29` | Harish R | Initial prioritized future scope|
| 0.2 | 2026-12-29 | Harish R | Align scope and responsibilities with DEC-021 |
| 0.3 | 2026-12-29 | Harish R | Move basic image uploads into initial scope under DEC-054. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
