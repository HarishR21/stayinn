# StayInn local demo

US11-03 · Harish R · 2026-12-31

The root Compose entry point uses project stayinn-demo, PostgreSQL and MinIO volumes separate from stayinn-local, and localhost ports 8445 and 8027. Keep the project name and volumes paired. Never expose this stack or its shared credentials publicly. Use the [root setup instructions](../../README.md#seeded-local-demo).

## First start

Only the development backend with STAYINN_DEMO_ENABLED=true runs DemoSeeder. The operator supplies a password in an ignored environment file. Each account receives its own Argon2 hash. No login codes or sessions are imported. The normal development Admin fixture is disabled on this stack.

The runner takes a transaction-scoped advisory lock and skips an existing account, registration, city, amenity or coupon dataset. Database writes commit together after verification. Failed transactions attempt to remove staged demo objects. A hard stop can leave unreferenced objects in the demo prefix. A fresh attempt reuses the same keys. Check storage health and fix the reported error before rerunning Compose. Preserve both volumes. Startup does not replace missing objects on a populated database.

## Data

- Chennai, Coimbatore and Bengaluru each have four searchable hotels. Three extra hotels demonstrate pending, rejected and suspended listings. Each property has 12 Standard, eight Deluxe and four Suite rooms.
- The original 13 hotel and ten room photographs are under Hotels and Rooms. Import resizes JPEGs in memory. The first Standard room uses the supplied frontend/public/test/room-valid.png. Other boundary fixtures stay outside this demo.
- Dates are relative to the initial load in Asia/Kolkata. Historical quotes retain per-room nightly amounts, coupon allocations, taxes and commission rates. Current deadlines continue to run after startup. Expired holds and processed no-shows stay in history.
- The single dataset defaults to 150 Guests and 2,400 bookings. Override STAYINN_DEMO_GUESTS or STAYINN_DEMO_BOOKINGS in the backend environment of infrastructure/demo.yml before initial loading. Capacity and verification checks can reject unsatisfiable combinations. Existing data is never regenerated on restart.
- Historical payments have a demo_pay_ identifier and no Razorpay order. Refunds of those receipts settle locally with a demo_rfnd_ identifier. They never appear on the Razorpay dashboard. New online payments require external Razorpay Test Mode credentials and use the existing payment integration. Pay at hotel remains available for eligible stays. Historical notifications go to inboxes only.

## Checks

Run the backend Maven test DemoSeedTests with Docker available. It exercises the database scripts, cancellation replay and a mocked gateway. With frontend dependencies and Playwright Chromium installed, run the following from the repository root against the default demo.

```powershell
node --env-file=.env frontend/e2e/demo.mjs
```

The optional --cancel argument changes a Guest booking. Use it only on a disposable copy. Compare booking counts and references before and after restarting the backend. Check the log for the skip message. Counts by state can change when real deadlines pass.
On fresh loads, one Suite category is sold out nine days after the seed date and has one room left the following night. Early departures include examples with and without refunds. These examples are verified by DemoSeedTests. Normal bookings can change availability.
