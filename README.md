<p align="center">
  <img src="docs/templates/stayinn-logo-001.png" width="420" alt="StayInn — Find your place. Feel at home.">
</p>

# StayInn

StayInn is a hotel booking platform for India. Guests compare stays and book rooms, hotel partners manage inventory and the front desk, and platform admins approve listings and monitor revenue.

The [seeded local demo](#seeded-local-demo) includes accounts for all three roles. You can also register, verify your email and sign in with a password or email code. Online checkout uses Razorpay Test Mode and requires test credentials. See [Delivery and known gaps](#delivery-and-known-gaps) for deployment status.

[Documentation index](docs/README.md) · [Product backlog](docs/05-delivery/05-product-backlog.md) · [Implementation status](docs/06-implementation/01-implementation-status.md)

## Application features

| Role | What the application supports |
|---|---|
| Guest | Search by city, dates and guests per room. Compare GST-inclusive totals, apply a coupon, book, pay in test mode or at the hotel when eligible, manage trips and review completed stays. |
| Hotel Partner | Submit properties, manage room types and physical rooms, set nightly rates, block maintenance dates, view 30 days of availability and handle arrivals and departures. |
| Platform Admin | Approve Partners and hotels, manage cities, amenities, coupons and commission, and report on occupancy, ADR, RevPAR, cancellations, no-shows and city revenue. |

The central booking rule is that **every requested room must be available for the entire stay**. Two Guests competing for the last room must produce exactly one successful booking. The other Guest receives a clear sold-out response. The [transaction design](docs/03-architecture/05-state-machines-and-concurrency.md) explains how inventory, coupon use and booking history stay consistent.

## Architecture

The local system uses two application containers behind one browser origin. The frontend serves Angular and proxies API requests to a single Spring Boot backend. PostgreSQL stores business records and sessions. Keeping the booking modules together allows inventory, coupon and audit updates to commit in one database transaction.

| Layer | Technology |
|---|---|
| Web | Angular 22, TypeScript, Angular Material, Tailwind CSS and generated API clients |
| Backend | Java 25, Spring Boot 4, Spring Security, Spring Scheduler and Maven Wrapper |
| Data | PostgreSQL 17, Flyway, Spring Data JPA and JDBC |
| Integrations | Razorpay Test Mode, Mailpit for local email and private S3-compatible image storage |
| Delivery | Docker Compose, Jenkins and Cloudflare Tunnel for public HTTPS |

See the [system diagram](docs/03-architecture/02-system-architecture.md), [technology baseline](docs/03-architecture/01-technology-baseline.md) and [data model](docs/03-architecture/04-data-model-and-er-diagram.md).

## Seeded local demo

Run all commands from the checkout root, beside `compose.yaml`. Use Docker with Linux
containers and a recent Docker Compose plugin supporting `include` and `!override`.
Check `docker version` and `docker compose version` first. Keep ports 8445 and 8027 free.
Docker builds both applications. The host needs neither Java nor Node.js.

### Windows setup (PowerShell)

Start Docker Desktop in Linux container mode and install Git for Windows with OpenSSL.
Run this once to create the root `.env` and the required localhost certificate and private key.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/New-LocalSettings.ps1
```

Add `-TrustCertificate` if you want Windows to trust this certificate for the current user.
Review the certificate before accepting the prompt. Setup preserves existing credentials and
imports values once if the old root file points to an external settings file.

### Linux setup (Bash)

Start Docker Engine and install the Compose plugin and OpenSSL. For a fresh checkout,
run the following block. It preserves existing files and stops if either half of the TLS pair is missing.

```bash
(
  set -eu
  umask 077
  command -v openssl >/dev/null
  if [ ! -e .env ]; then
    while IFS= read -r line || [ -n "$line" ]; do
      case "$line" in
        DB_PASSWORD=|MINIO_ROOT_PASSWORD=|OTP_SECRET=|STAYINN_DEMO_PASSWORD=)
          secret=$(openssl rand -hex 32)
          line="$line${secret}Aa1!" ;;
      esac
      printf '%s\n' "$line"
    done < .env.example > .env
  fi
  mkdir -p infrastructure/certs
  cert=infrastructure/certs/localhost.crt
  key=infrastructure/certs/localhost.key
  if [ ! -e "$cert" ] && [ ! -e "$key" ]; then
    openssl req -x509 -newkey rsa:3072 -nodes -days 180 \
      -keyout "$key" -out "$cert" -subj '/CN=localhost/O=StayInn Development' \
      -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' \
      -addext 'basicConstraints=critical,CA:FALSE' -addext 'extendedKeyUsage=serverAuth'
  fi
  [ -s "$cert" ] && [ -s "$key" ] || { echo 'Incomplete TLS pair' >&2; exit 1; }
)
```

### Start the seeded demo (both systems)

Keep `.env`, `infrastructure/certs/localhost.crt` and `infrastructure/certs/localhost.key`
private and untracked. Check the settings against [.env.example](.env.example). Use the generated
`STAYINN_DEMO_PASSWORD` or set your own password of at least 12 characters before the first start.
Razorpay Test Mode keys are optional for startup. Without them, use Pay at hotel for eligible stays.

```sh
docker compose config --quiet
docker compose up --build -d
docker compose ps
```

Allow several minutes for the first build, database migrations, image uploads and data checks.
Follow progress with `docker compose logs -f backend`. Press Ctrl+C to stop following the log.
Look for `Demo checks passed` and five healthy services. A fresh database gets three cities,
12 searchable hotels, three moderation cases, 150 Guests, 2,400 bookings and 600 reviews.
No separate seed command is required.

Open [StayInn](https://localhost:8445), [Swagger UI](https://localhost:8445/swagger-ui/index.html)
or [Mailpit](http://localhost:8027). If your browser warns about the self-signed certificate,
verify it against your local `localhost.crt` before trusting it. On Linux you can check the API with
`curl --cacert infrastructure/certs/localhost.crt https://localhost:8445/api/v1/cities`.

| Portal | Email | Quick check |
|---|---|---|
| Guest | `guest1@stayinn.example` through `guest150@stayinn.example` | Search Chennai and open My Trips |
| Partner | `partner1@stayinn.example` or `partner2@stayinn.example` | Open My hotels and the availability calendar |
| Admin | `admin@stayinn.example` | Open the dashboard and hotel submissions |

All accounts use the demo password from the first load. Keep this shared credential private.
Use `docker compose stop` to stop the stack and `docker compose up -d` to resume it.
Existing volumes retain bookings, images and password hashes. Changing the password in `.env`
does not reset existing accounts. Avoid `docker compose down -v` unless you intend to erase the demo.

See [demo data and verification](scripts/seeder/README.md) for payment behavior and troubleshooting.

For a private Cloudflare Tunnel demo, point the published hostname at `https://127.0.0.1:8445`.
Set Origin Server Name to localhost and configure a certificate trusted by the tunnel service. Restrict access to authorized reviewers and set `PUBLIC_ORIGIN` in the root
`.env` to the public HTTPS origin for reset and invitation links. Keep Mailpit private.
On Windows, check the local routes with `./infrastructure/deploy.ps1 -SmokeOnly -Origin https://localhost:8445`.

## Local setup

The separate HTTPS development and catalog fixtures use Git for Windows with OpenSSL. The demo and these fixtures share the required pair in the ignored `infrastructure/certs/` directory. Use `-TrustCertificate` to also import the certificate into the current Windows user's trusted roots. Review the trust prompt. Existing settings are reused.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/New-LocalSettings.ps1 -TrustCertificate
$env:STAYINN_ENV_FILE = (Resolve-Path .env).Path
$dc = @('compose','--project-name','stayinn-local','--env-file',$env:STAYINN_ENV_FILE,'-f','infrastructure/compose.yml','--profile','development')
docker @dc up -d --build --wait --wait-timeout 300
docker @dc ps
```

Open [StayInn](https://localhost:8443), [About](https://localhost:8443/about), [Swagger UI](https://localhost:8443/swagger-ui.html) or [OpenAPI](https://localhost:8443/v3/api-docs). The contract includes registration, password and OTP login, CSRF, session, profile editing, password recovery, invitations and account controls. [Mailpit](http://localhost:8025) is local only. Stop with `docker @dc stop` and repeat the startup command to resume. Keep the named volumes and original passwords.

See [the settings template](.env.example). The HTTPS fixtures use infrastructure/certs/localhost.crt and localhost.key. HTTPS_PORT and MAILPIT_PORT select loopback ports. DB_USER and DB_PASSWORD initialize PostgreSQL. Compose supplies DB_URL, the development profile, SMTP_HOST and SMTP_PORT. MINIO_ROOT_USER, MINIO_ROOT_PASSWORD and MINIO_BUCKET initialize private development storage. The pinned Bitnami legacy MinIO package is for isolated development only. Mailpit receives local verification codes. Configure hosted storage, email delivery and credentials separately for each deployment.

## Try live hotel search

Use the catalog and hotel approval instructions below to publish a hotel with an active room. On [Home](https://localhost:8443), type part of the city or state and choose a suggestion. Select dates and expand the room summary for up to four rooms. Enter guests per room, including at least one adult across the stay.

Search compares the cheapest available combination at each hotel. Totals include GST before coupons. Filter by price, rating or amenities, then share the results URL. A refresh reads current inventory and rates. On mobile, use **Filters** and **Apply filters**. Search reserves nothing.

Hotels show **New** until reviews are published. Any minimum rating excludes unrated hotels. The isolated hotel browser journey also covers live search and a Partner inventory change.

## Inspect a hotel and review a quote

Open **View details** on a result. Inspect photos, local times, cancellation terms and amenities. Expand **Nightly breakdown** to see the rate source, adjustments and GST. Select a type for every room. Editing dates or occupancy checks the whole stay again. **Back to results** restores the original search.

Continue as a Guest or use **Sign in to continue** or **Register to continue** in the stay summary. Use the same browser tab. StayInn keeps the search, selection and prior price information for up to 30 minutes for this return. It rechecks the rooms and prices before review. If rates change, review the revised amounts before accepting them.

Review creates no booking, payment or hold. The reviews list stays empty until US09-01. To verify both authentication paths, run the isolated hotel suite below against its own example property.

## Manage and preview a coupon

1. Sign in as the development Admin and open [Coupons](https://localhost:8443/admin/coupons). Choose **Create coupon**. Use a unique code such as `WEEKEND20`, select **Percentage**, enter 20 and set the maximum discount to ₹500. Select **Activate on creation** and save. Otherwise a new coupon starts inactive.
2. In a separate Guest session, select rooms at a published hotel and continue to review. Enter the code and choose **Apply coupon**. Compare the original and revised totals. Expand each nightly breakdown to see its discount share, net and GST. **Remove coupon** restores the original quote. Rechecking prices or changing rooms clears the preview.
3. Deactivate the code as Admin and apply it again as Guest. The selection stays available and the failed preview reserves nothing. Search the Admin list to verify the counters.

To run TC-US06-01 on the isolated stack below with a previously published Bay City hotel and two available Suites, set `$env:STAYINN_COUPON_TEST = '1'` and run `npx.cmd playwright test e2e/coupons.spec.ts --workers=1` from frontend with the test Admin configured. The test reuses the published hotel and checks both roles without uploading files.

Codes are case-insensitive and immutable. Times are shown in IST, with an inclusive start and exclusive end. Blank dates or limits leave that boundary open. Once a reservation or redemption has occurred, only validity, limits and activation can change. A confirmed booking consumes one use even if the Guest later cancels.

## Book and manage a stay

1. As a Guest, continue to review and select **Continue to checkout**. A positive balance supports Pay at Hotel for one to three nights. A coupon covering the entire stay permits immediate confirmation for up to 30 nights. Select **Pay online** to pay through Razorpay Test Mode. Longer stays with a balance require online payment.
2. Check your details, add optional names or requests and accept the cancellation policy and total. Choose **Confirm booking** for desk or zero-due stays. For online payment choose **Hold rooms for 10 minutes**, open **Pay** and complete the test checkout. If a response is lost, check [My Trips](https://localhost:8443/my-trips) or retry without changing the form. A price change requires a new review.
3. Unpaid online stays appear under **Pending Payment**. Open a confirmed trip under **Upcoming** and expand the accepted nightly breakdown. Choose **Cancel booking** to see the refund, retained charge and amount due. Cancellation applies to all rooms. Accept the preview and confirm within five minutes. Find the updated record under **Cancelled & Others**.

Cancellation more than 24 hours before hotel-local noon on arrival is free. Later cancellations and missed arrivals retain the first night across all rooms. Cancellation ends at check-in or 23:59 on arrival. The five-minute no-show sweep also handles overdue arrivals across midnight. Desk collection and actual check-in follow in EP-08.

For the combined EP-06 browser run, use the existing isolated hotel fixture, set both `STAYINN_COUPON_TEST` and `STAYINN_BOOKING_TEST` to `1` with the test Admin configured, then run `npx.cmd playwright test e2e/coupons.spec.ts --workers=1`. TC-US06-02 confirms, reloads and cancels a desk stay and a fully discounted four-night stay.

### Online payment and expiry

Configure `RAZORPAY_KEY_ID` and `RAZORPAY_KEY_SECRET` from the same Razorpay test account in the root .env. Restart the backend with Compose after changing settings. The backend accepts only test keys. Omitting both disables online orders. Never put the secret in Angular, logs, tracked files or browser test fixtures. Use [Razorpay Standard Checkout](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/) with automatic capture and test payment details only. No real money moves.

- Check **My Trips** after closing Checkout. Retry within the original ten minutes or cancel pending at zero charge. Server time controls eligibility. The expiry worker runs every 30 seconds.
- The backend validates the stored order, signature, currency and amount and requires a captured payment. Every five minutes it claims up to 100 due open or failed orders, oldest due first. After 24 hours in FAILED, a fresh provider response containing only matching failed payments ends automatic checks. Empty, mixed, invalid or unavailable responses keep unresolved orders eligible. Guest verification can still reconcile a later signed capture and refund it if the hold has closed.
- In **My Trips**, open a confirmed stay before its scheduled check-in and choose **Change dates**. Select the arrival and review the calculated checkout, discount, GST and settlement. You can move once, with the same hotel, rooms, occupants and number of nights. A change of price or availability requires another review.
- A Pay at Hotel change updates the desk balance. For a prepaid stay, an equal price confirms immediately and a lower price confirms before the refund is sent. For a higher price, use **Pay difference** within ten minutes and before the original check-in. Reload to resume, or choose **Abandon change** to keep the original dates. Cancelling the original booking also releases the proposed dates. Failed, abandoned and expired proposals leave your change available.
- In **My Trips**, the cancellation preview shows the total collected for the stay, money already refunded or committed, the retained charge, new refund, outstanding debt and each payment receiving funds. Review again if the amounts or payment sources change. For ₹8,000 collected first and ₹2,000 later, a ₹3,500 refund returns ₹2,000 to the latest payment and ₹1,500 to the original.
- Cancellation and settlement are independent. A failed refund remains owed and the rooms stay released. Each entry has its own reference and status. The total refund owed includes completed refunds. A zero balance or an unpaid desk booking never generates a gateway refund.
- **Refresh payments** shows the latest recorded status. Unapplied captures including those after cancellation or expiry require a full refund. Paid cancellations and missed arrivals use the accepted nightly breakdown. An initiated refund remains separate from completion. After an uncertain response or a rejected request, the worker checks Razorpay for existing refunds every five minutes. It resubmits only when that receipt is missing, its provider refund ID is unknown and any other provider refunds are recognized, using the same internal receipt and `X-Refund-Idempotency` key.
- To run TC-US07-01, use the isolated setup below with the test Admin, TLS and existing two-Suite hotel fixture. Set `STAYINN_PAYMENT_TEST=1`. Optionally set `STAYINN_RAZORPAY_TEST=1` to request a test order and check the provider frame. Run `npx.cmd playwright test e2e/coupons.spec.ts --workers=1` in frontend. The browser check cancels the hold without submitting payment.
- With the same isolated fixture and Test Mode configuration, set `STAYINN_MOVE_TEST=1` and run `npx.cmd playwright test e2e/coupons.spec.ts -g TC-US07-03 --workers=1`. The test books a weekday stay, resumes a weekend top-up, cancels and checks both refunds.
- For a separate end-to-end Test Mode capture, set `STAYINN_CAPTURE_TEST=1` and run `npx.cmd playwright test e2e/coupons.spec.ts -g capture --workers=1`. The test uses the simulated Yes Bank success page, checks confirmation, cancels and waits for a full refund. It requires that bank in the test merchant's Checkout and adequate test refund balance. See [Razorpay normal refunds](https://razorpay.com/docs/api/refunds/create-normal/).
- To check browser interruption, also set `STAYINN_RECONCILE_TEST=1` for that run. It blocks the verification request, waits for scheduled recovery and keeps a confirmed booking 45 days out in the isolated database for restart checks. Choose an unused fixture date for repeated runs. Clear both flags after testing.

## Try Guest registration

Run the settings script again on an existing scaffold checkout to add OTP_SECRET, a random 32-byte hex key outside Git. Existing passwords and certificates are retained. Rebuild the local stack as above.

1. Open [Register](https://localhost:8443/register). Use a unique test email, any ten digits for the +91 number and matching passwords of 12–128 characters with uppercase, lowercase, a digit and a special character.
2. Open [Mailpit](http://localhost:8025) and enter the latest six-digit code. A registration lasts 15 minutes. Codes expire after five minutes, after five failed attempts or when replaced. Resend after 60 seconds, up to five sends per email in 15 minutes.
3. Verify the profile, refresh and sign out. Mailpit is a local test inbox. Use fictional data only.

## Try secure sign-in

1. Open [Sign in](https://localhost:8443/login) with the verified account. Use **Password** and the credentials from registration. Check your profile, then sign out.
2. Select **Email OTP** and submit the same email address. Enter the newest sign-in code from [Mailpit](http://localhost:8025). Registration and sign-in codes are separate.
3. An idle Guest session ends after 30 minutes. A warning appears two minutes before expiry. Continuing can renew the idle period up to the 24-hour deadline. Sign-out ends the current session only.

Five failures in a rolling 15-minute window temporarily limit authentication by email and IP across methods. Login codes are single use, last five minutes and allow five attempts. Wait 60 seconds between sends. Only five login sends per address are allowed in 15 minutes. The local backend writes daily rolling diagnostic files under /app/logs in the diagnostics volume. The 30-day file policy is independent of business audit history.

## Edit your profile or recover access

- Open [Your profile](https://localhost:8443/profile) after signing in. Edit your name or ten-digit mobile number. Email and role stay fixed.
- In Security, choose **Change password** and enter your current password and a different new password twice. Successful changes sign you out on every device.
- From [Forgot password](https://localhost:8443/forgot-password), request a link for a test account. The same response appears for unknown addresses and does not confirm delivery. If no message arrives, check your address and spam folder and retry after 60 seconds. Open the newest reset message in [Mailpit](http://localhost:8025). Keep the reset page open until you submit. Reloading it clears the token, so reopen the original email link if needed.
- A reset link works once and expires at 15 minutes. Wait at least 60 seconds between sends. Up to five requests per address are allowed in 15 minutes, subject to IP limits. A successful reset or password change invalidates other reset links and outstanding sign-in codes. Resetting does not verify an email. If this browser is signed in to a different account, that session stays open. Follow **Go to current profile** and sign out before switching accounts.
- Local Compose supplies PUBLIC_ORIGIN using the configured HTTPS port. Set it to the public HTTPS origin for deployment. Keep reset links private.

## Try account administration

On an isolated local development stack, use the settings and Compose arguments above. The following command adds a generated TEST_ADMIN_PASSWORD to the root .env file if missing. Keep it private. Startup creates `admin@example.test` only if the address is unused. Restarting preserves existing credentials. These test accounts persist in the development database.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/New-LocalSettings.ps1 -TestAdmin
docker @dc up -d --build --wait --wait-timeout 300
```

1. [Sign in](https://localhost:8443/login) with the development Admin email and TEST_ADMIN_PASSWORD. Open [Accounts](https://localhost:8443/admin/accounts) and choose **Invite Admin**. Enter a name and an unused test email. Repeating the action replaces the link. Wait at least 60 seconds between sends, with at most five per address in 15 minutes.
2. Sign out or use a private window. Open the latest [Mailpit](http://localhost:8025) link within 24 hours. Enter ten mobile digits and a confirmed password. The link works once. If you refresh before submitting, reopen the original email. Sign in separately after activation.
3. Filter the directory by name, email, role or status. Deactivation requires a reason. Only an Admin can reactivate an account. Admins cannot be targets. Pending and rejected Partner applications stay in their approval flow.
4. In an active Guest or Partner profile, confirm **Deactivate account** with the current password. A live reservation for the Guest or one of the Partner's hotels blocks deactivation. On success all sessions end, approved hotels are suspended and history is preserved. Use disposable accounts.

## Try Partner approval

1. Open [Partner registration](https://localhost:8443/register/partner), enter a business name and complete email verification through Mailpit. The applicant can check status and sign out.
2. In another browser profile, use the development Admin above. Open [Applications](https://localhost:8443/admin/partner-applications), search by email and reject with a reason of 5–500 characters. In the applicant window select **Refresh status**. Correct the business name, full name or mobile and resubmit.
3. Refresh the Admin queue with **Apply filters**, inspect **Application history** and approve the new submission. Approval ends restricted sessions. Sign in again as the Partner to see [My hotels](https://localhost:8443/partner/hotels).
4. Check Mailpit for submission, resubmission and decision emails. After approval, sign in again to see the retained messages under the notification bell.

## Notification center

Sign in with an active Guest, Partner or Admin account. Open the bell for three recent messages or choose **View all notifications** to visit `/notifications`. The page shows ten entries at a time. Mark one or all as read, then reload to check that the messages remain. A details link appears only where the role has a destination. Pending and rejected Partners keep application-only access.

The worker checks for deliveries every ten seconds. The bell polls every 30 seconds without extending the idle timeout. Email and inbox deliveries retry independently after 1, 5 and 15 minutes from each failure. A fourth failure ends automatic attempts. A crash after SMTP acceptance but before recording success can cause a repeat email. OTPs, invitations and password resets stay out of the business inbox.

For TC-US10-01 run the regular browser suite with the development Admin and Mailpit. The registration and Partner journeys check inbox isolation and read persistence. The isolated TC-US09-02 journey below also follows Guest and Partner links to the booking and hotel.

## Try city and amenity catalogs

Sign in as the development Admin and open [Catalogs](https://localhost:8443/admin/catalogs). The catalogs start empty. Add a city, select its state or union territory, then search by city or state. Confirm deactivation and check [public destinations](https://localhost:8443/api/v1/cities). Reactivate the same record from the inactive filter.

Under **Amenities**, add a name and select where it applies. The scope filter matches exactly. [Public hotel amenities](https://localhost:8443/api/v1/amenities?appliesTo=HOTEL) include shared entries. If another Admin changed an entry, refresh and review before saving again.

## Verification

For local source tests use Java 25, Node 24, npm 11 and Docker. Maven runs PostgreSQL Testcontainers and exports backend/target/openapi.json. Regenerate with `npm run api:generate` from frontend after intentional API changes. Review generated changes and remove obsolete generated files before committing. The comparison checks missing, changed and extra files.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File infrastructure/verify-backend.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/Measure-BackendCoverage.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File infrastructure/deploy.ps1 -SmokeOnly
Set-Location frontend
npm.cmd ci
npm.cmd run api:check
npm.cmd run build
npm.cmd test -- --watch=false --coverage
npx.cmd playwright install chromium
$env:NODE_EXTRA_CA_CERTS = (Resolve-Path ../infrastructure/certs/localhost.crt).Path
# Optional local persistence check. This briefly restarts stayinn-local-backend-1.
# $env:STAYINN_RESTART_CHECK = '1'
# Include TC-US02-04 and TC-US03-01 when the isolated development Admin is configured.
$env:TEST_ADMIN_PASSWORD = (Get-Content -LiteralPath $env:STAYINN_ENV_FILE |
    Where-Object { $_.StartsWith('TEST_ADMIN_PASSWORD=') }) -replace '^TEST_ADMIN_PASSWORD=',''
try {
    npx.cmd playwright test e2e --workers=1
} finally {
    Remove-Item Env:TEST_ADMIN_PASSWORD -ErrorAction SilentlyContinue
}
Set-Location ..
```

## Submit and review a hotel

1. Create an active city as Admin. Sign in as an approved Partner and open **My hotels** → **Add hotel**. Enter the property and contact details. Select applicable amenities and upload 1–10 hotel photos. The first is the cover.
2. Enter a room type, nightly INR price and occupancy. Adjust adult and child limits, then add room numbers such as `001..003, G01, A-101`. Each type needs at least one room and accepts up to five photos. Review and submit. Leaving the wizard discards unsent changes.
3. Open [Hotel submissions](https://localhost:8443/admin/hotel-submissions) as Admin. Review the property, rooms and photos. Reject with a reason, correct the rejected listing as its owner and resubmit. Approve the new revision as Admin. Images become public on approval while the owner is active.
4. Upload JPEG, PNG or WebP files up to 5 MiB and 4096 pixels per axis. The development profile uses the private MinIO bucket. Automated checks reuse `frontend/public/resort.jpg`, `frontend/public/bright-hotel.png` and `frontend/public/sunlit-boutique.png` in isolated fixtures.

## Manage a hotel

- From **My hotels**, choose **View details**. Use **Switch hotel** to search other owned properties. The URL identifies the selected hotel.
- Select **Edit hotel** on an approved or suspended listing. Update the description or amenities, remove photos, upload replacements or select a cover. Keep 1–10 hotel photos. **Save changes** applies the gallery together. Leaving with unsaved changes prompts for confirmation.
- As Admin, select **Approved** in **Hotel submissions**, open a property and choose **Suspend hotel**. Provide a reason. Its photos become private. To restore visibility, filter by **Suspended** and choose **Reactivate hotel**. The city and owner must be active.
- Deactivating the Partner account suspends all approved hotels. Restoring the account leaves them suspended until the Admin reactivates each one separately.

## Check in an arrival

Open **My hotels → View details → Front desk** as the active Partner for an approved or suspended property. Search by booking reference or primary Guest name. Refresh to pick up the latest hotel-local time. A confirmed arrival can check in from noon until just before 23:59. To try this locally, book a Pay at Hotel stay for today as a Guest before the 22:00 same-day booking cutoff.

Choose **Check in**, review every suggested number and change any earlier choice before reviewing the remaining rooms. Enter optional guest names, one per line for each room, up to the booked headcount. **Front desk → Room occupancy** shows physical rooms, including current occupants, checkout deadlines and maintenance. A booking contact does not identify individual occupants. Vacant rooms may still be reserved. Use the booking link to check out all rooms on that booking together. For an outstanding balance, acknowledge the exact amount actually received by Cash, UPI or Card. A reference is optional. Never enter card details. Confirm once. A successful check-in appears in **Current stays** and the Guest’s active trips. After an uncertain submission, refresh and check both **Current stays** and **Pending payments** before collecting again. Retained debts have a separate **Record payment** action.

For TC-US08-01, use the isolated stack below during 12:00–21:59 Asia/Kolkata with time to complete booking. Set `STAYINN_HOTEL_TEST=1`, `STAYINN_DESK_TEST=1` and optionally `STAYINN_DESK_RESTART=1` with the development test Admin and TLS settings. Run `npx.cmd playwright test e2e/hotel.spec.ts -g TC-US03-03 --workers=1` in frontend. This variant uses the publishing fixture, then checks in two rooms and verifies both roles. It leaves an occupied test stay in the isolated volume.

## Operational workspaces

Active partners and administrators can collapse the desktop sidebar with its top icon. The preference stays in this browser. Use **Menu** on mobile and the account dropdown for profile and sign-out.

In a hotel, **Availability & rates** has three tabs. Check stock on **Availability**, edit nightly prices on **Pricing**, and select **Maintenance** to schedule work or manage existing blocks.

Admin sign-in opens **Dashboard**. Review new listings under **Hotel submissions** and manage existing listings under **Hotels**. The **Accounts** directory lists administrators as read-only. Manual job triggers remain restricted to eligible environments.

## Check out a stay

Open **Front desk → Current stays**, **Departures** or **Overdue**. Choose **Check out** and review the room numbers and unused nights. Through 11:00:00 hotel time, today's night is unused if still booked. After that time it is retained. Late stays incur no fee and remain occupied until checkout.

Choose a full refund or no refund when eligible. Both release the same unused nights for every room. The original online payment receives a refund request. For Pay at Hotel, return the exact amount at the desk and acknowledge the method. If the five-minute preview expires, the cutoff changes the amount or the response is uncertain, verify any money already returned before confirming again. Guests can see checkout and refund amounts in **My Trips**.

For TC-US08-02, use the TC-US08-01 setup above with `STAYINN_DEPARTURE_TEST=1` and `STAYINN_DESK_RESTART=1`. This variant books three nights, checks out two rooms on arrival day and verifies both roles after restart.

## Reconcile a missed arrival

At 23:59 on the hotel's arrival date, check-in and cancellation close. The automatic five-minute sweep also catches earlier missed arrivals after downtime. While settlement is pending the desk hides the full balance. Refresh **Front desk → No-shows** to find a booking by reference or primary Guest name. Only the system can classify a no-show.

The hotel retains the first night for every room, including allocated discounts and GST. For Pay at Hotel, use **Record payment** once the full outstanding charge is received. Settled stays remain searchable. Online balances show the refund owed and completed for the missed arrival. In **My Trips**, Guests can see the retained charge, amount due and any refund history.

For TC-US08-03 use the isolated TC-US08-01 setup with `STAYINN_NO_SHOW_TEST=1` instead of the departure flag. The test uses Docker to set only the new test account's confirmed desk booking deadline in `stayinn-catalog-db-1` to one minute ago. It waits up to 330 seconds for the scheduled sweep, checks both portals and records a test receipt. Leave this flag unset for regular runs.

For TC-US09-01 start the isolated catalog below with a completed two-room stay from TC-US08-02. Set `STAYINN_REVIEW_TEST=1` and optionally `STAYINN_REVIEW_RESTART=1`. Run `npx.cmd playwright test e2e/reviews.spec.ts --workers=1` from frontend. The test registers a Guest, copies the booking and completed stay into the isolated database for that Guest, then publishes through My Trips and checks public reviews. This test fixture has no inventory or payment history. Exclude it from report reconciliation.

To change commission, sign in as an Admin and open **Hotel submissions → View details** for the hotel. The default is 15%. Enter 0 to 100 with up to two decimal places and select **Save commission**. Expand **Commission history** to see previous rates, the Admin and UTC times. A change notifies the Partner and applies only to new bookings. Existing bookings keep their rate when dates change.

For TC-US09-02 use the isolated setup below with the development Admin, `STAYINN_HOTEL_TEST=1` and `STAYINN_COMMISSION_TEST=1`. Run `npx.cmd playwright test e2e/hotel.spec.ts -g TC-US03-03 --workers=1` from frontend. This variant creates a Partner and hotel, books a future stay, updates commission, moves that stay and books the original dates again. It reads the isolated PostgreSQL settlement and inbox records and checks the Partner email in Mailpit.

### Platform reports

Sign in as an Admin and open **Reports**. The initial range covers 30 dates ending today in India. Select the first and last date, optionally choose a city and hotel, then apply the filters. The corresponding API range excludes the day after the last selection. Each hotel uses its local dates. Toggle chart series with the legend buttons and use the scrollable tables for exact amounts. N/A indicates a zero denominator.

Occupancy uses historical active room counts less maintenance blocks. A sale alone does not establish occupancy. Rates use the final arrival date of bookings that reached confirmation. The city table includes pre-tax charges when incurred, even for unpaid desk debts. Refunds are grouped by the date owed. Collection updates the outstanding balance without recognizing revenue a second time.

For TC-US09-03 add `STAYINN_REPORT_TEST=1` to the isolated TC-US09-02 run. Both stays belong to a new hotel, independent of TC-US09-01's copied checkout. The test filters the dashboard, checks its charts and tables at three widths and exercises Guest and Partner denial.

## Scheduled work

In the local development stack, sign in as an active Admin and open **Scheduled jobs**. Choose **Run sweep** for one job. The same worker and eligibility checks apply on startup, on schedule and on request. The page shows the latest requested result, run ID, elapsed time and counts. Use the private database for history. An Admin request records the caller separately from SYSTEM booking transitions.

The backend requires a single active profile of `development` or `demo` and `STAYINN_JOBS_MANUAL=true` for manual runs. The local Compose file sets both. Keep the development stack private. Production omits API-JOB-01 and its OpenAPI operation even with the flag set. The generated Angular client uses the demo export so it can type the private operation.

Both hold sweeps run every 30 seconds. No-shows and payment/refund reconciliation run every five minutes. New refund requests can be submitted every five seconds. Delivery runs every ten seconds. Cleanup runs hourly. Inventory checks for local date changes each minute and advances each hotel daily. Startup also repairs missing inventory. Worker locks and due times govern recovery independently of the run log.

Operators can check the internal Actuator metric `stayinn.job.duration` on port 8081 and inspect the following query in the private PostgreSQL database. Startup and hourly cleanup flag unfinished runs at least an hour old as INTERRUPTED. A late completion updates that status.

```sql
select id, job_name, origin, requested_by, started_at, finished_at, duration_ms,
       outcome, processed, skipped, failed
from scheduled_job_run order by started_at desc limit 50;
```

## Isolated browser checks

Run TC-US03-02 and TC-US03-03 separately after the regular suite, from the project root with the same TLS and root settings. This second stack keeps catalog fixtures in separate named volumes. The optional restart check affects only the catalog backend.

```powershell
$env:HTTPS_PORT = '8444'
$env:MAILPIT_PORT = '8026'
$catalog = @('compose','--project-name','stayinn-catalog','--env-file',$env:STAYINN_ENV_FILE,'-f','infrastructure/compose.yml','--profile','development')
docker @catalog up -d --no-build --wait --wait-timeout 300 frontend mailpit minio
Remove-Item Env:HTTPS_PORT,Env:MAILPIT_PORT
$env:STAYINN_CATALOG_TEST = '1'
$env:STAYINN_HOTEL_TEST = '1'
$env:STAYINN_CATALOG_RESTART = '1'
$env:TEST_ADMIN_PASSWORD = (Get-Content -LiteralPath $env:STAYINN_ENV_FILE |
    Where-Object { $_.StartsWith('TEST_ADMIN_PASSWORD=') }) -replace '^TEST_ADMIN_PASSWORD=',''
Push-Location frontend
try {
    npx.cmd playwright test e2e/catalog.spec.ts e2e/hotel.spec.ts --workers=1
} finally {
    Pop-Location
    Remove-Item Env:TEST_ADMIN_PASSWORD,Env:STAYINN_CATALOG_RESTART,Env:STAYINN_CATALOG_TEST,Env:STAYINN_HOTEL_TEST -ErrorAction SilentlyContinue
    docker @catalog down
}
```

This stops the verification stack and preserves its named volumes.

The smoke script checks local HTTPS only. The [manual Jenkins job](infrastructure/jenkins.md) supports six modes and private deployment. Execution and rollback remain unverified. See the [API catalog](docs/04-modules-and-api/02-api-specification.md), [error conventions](docs/04-modules-and-api/03-api-standards-and-error-handling.md) and [QA strategy](docs/05-delivery/02-testing-and-qa-strategy.md).

Landing image from [Unsplash](https://images.unsplash.com/photo-1571896349842-33c89424de2d). The supplied StayInn artwork is in docs/templates.

## Room management

1. Sign in as the active Partner who owns an approved or suspended hotel. Open **My hotels**, choose **View details** and select **Manage rooms**.
2. Under **Room types**, add a name, description and nightly rate. Review both suggested limits after entering maximum occupancy. Choose room amenities and up to five photos. A new type starts with no rooms.
3. Under **Physical rooms**, add a number such as A-101 and an optional floor. Edit the room to transfer it to another type at this hotel or change its active status. Confirm the change. Check both counts under **Room types**.
4. Inactive rooms reserve their number. Deactivating a type stops new sales while preserving individual room flags. A stale revision requires cancelling the edit and selecting **Refresh inventory**. Changes that would displace an existing stay are refused.
5. The isolated hotel browser test includes TC-US04-01. It uses public/test/room-valid.png if available and falls back to public/bright-hotel.png. Local test originals under public/test are excluded from the application build. PostgreSQL fixtures exercise inventory changes that could affect existing bookings.

## Availability and maintenance

1. From an approved or suspended hotel you own, choose **Availability** on its details or room management page. Scroll the 30-night calendar and select a date. The details show active rooms, blocked, sellable, held, sold and free counts. Each cell shows the starting price and marks any override. Suspended properties and inactive types remain closed for new sales.
2. Select an active physical room. Enter the first night, the date the room becomes available again and a 5–500 character reason. **Block room** reserves the interval up to the selected end date, excluding that date. The full 180-night window is available even though only the first 30 nights appear in the grid.
3. Check the selected room’s history. A rejected request leaves the schedule unchanged. Review affected dates and available booking references, then choose another interval or room. Select **Release block** and confirm to free remaining nights. Completed and released records are retained.
4. The backend checks hotel-local dates every minute and prepares missing nights once per day per hotel. Startup also fills gaps. TC-US04-02 runs inside the isolated hotel browser test. Set STAYINN_MAINTENANCE_RESTART=1 for a restart while a block is active. To run just this restart, leave STAYINN_CATALOG_RESTART unset. Confirmed bookings now create provisional room allocations with booking references.

## Nightly overrides

1. Select a calendar cell. Under **Nightly rates**, keep the one-night selection or edit the dates within the next 180 nights starting today in the hotel time zone. The end date is excluded. For Friday and Saturday, choose Friday through Sunday.
2. Enter a positive INR amount with up to two decimal places. Choose **Preview rate** to compare each night, then **Save rate** or **Confirm replacement**. Cancel the preview to edit it. If another change invalidates the preview, review the latest rates again.
3. To restore the current base price, choose **Preview removal** and **Confirm removal**. Changes apply to future sales only. A sold-out night stays sold out and existing holds and bookings keep their prices.
4. TC-US04-03 runs in the isolated hotel browser test. Set STAYINN_RATE_RESTART=1 to restart the isolated backend after replacement and verify persistence before removal.

## Delivery and known gaps

One implementation conversation covers one [user story](docs/05-delivery/05-product-backlog.md). Each completed story must leave a runnable application and preserve earlier workflows. See the [definition of done](docs/05-delivery/06-definition-of-done.md) and [traceability matrix](docs/02-requirements/07-requirements-traceability-matrix.md).

Harish R creates one branch per epic from `development` and merges completed User stories. Under [DEC-286](docs/06-implementation/00-project-working-agreement.md#us11-03-automated-demo-seeding), local demo seeding (US11-03) can run independently of Jenkins. Verified deployment (US01-02) remains a prerequisite for release rehearsal and hosted publication (US11-01 and US11-02).

| State | Scope |
|---|---|
| Documented | Product scope, business rules, access matrix, architecture, API catalog, 11 epics and 30 stories |
| Local | Guest registration, sign-in by email code or password, profile editing, password changes, recovery, account administration, logout, Angular shell, Spring Boot, OpenAPI, PostgreSQL sessions, private supporting services and Compose |
| Local | Partner registration, review, correction, approval, notification delivery and hotel portfolio |
| Local | Admin city and amenity catalogs, public active city and scoped amenity lookup |
| Local | Complete hotel submission, private image previews, room stock, correction and Admin review |
| Local | Hotel switching, owner gallery updates, suspension and independent reactivation |
| Local | Room types, occupancy limits, room galleries, individual numbers, transfers and active counts |
| Local | Partner availability calendar, nightly overrides, maintenance scheduling, release history and daily inventory preparation |
| Local | Guest discovery and quotes, bookings, payments, changes and cancellation, front desk, reviews, commission, reports and notification center |
| Local | Seven scheduled sweeps, startup recovery, job history and private Admin controls |
| Verified locally | Automated demo seeding, demo sign-in, Swagger UI and OpenAPI documentation |
| Public checks | The homepage, cities API and OpenAPI document returned HTTP 200 during the 31 December 2026 HTTPS checks |
| Pending verification | Jenkins deployment, full release rehearsal, tunnel origin certificate validation, hosted storage and hosted seed data |

On a fresh database, the [demo seeder](scripts/seeder/README.md) creates 12 searchable hotels across Chennai, Coimbatore and Bengaluru, with three room types per hotel. It also creates 1 Admin, 2 Partners, 150 Guests, 3 coupons and 2,400 bookings spanning two months before and after the first load. See the [implementation status](docs/06-implementation/01-implementation-status.md) for verification results.

## Project references

- [Master requirements](docs/requirements/hotel-booking-platform.md) govern the project and must remain unchanged.
- [Business rules and worked pricing example](docs/02-requirements/02-business-rules.md) define calculation and lifecycle behavior.
- [Assumptions and open questions](docs/01-product/05-assumptions-and-open-questions.md) track decisions pending implementation.
- [Implementation session guide](docs/06-implementation/README.md) explains how to resume from the latest verified work.

**Author** — Harish R
