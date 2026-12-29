# UI, UX and design system

| Field | Value |
|---|---|
| Doc ID | ARC-009 |
| Status | Approved |
| Version | 1.0 |
| Owner | StayInn Project Owner |
| Last Updated | 2026-12-29 |
| Source Reference | [Master sections 01 to 05](../requirements/hotel-booking-platform.md) |
| Related Docs | [Architecture decisions](../06-implementation/02-decisions-and-flows-log.md), [Frontend](03-frontend-architecture.md), [journeys](../02-requirements/05-use-cases-and-user-journeys.md), [quality targets](../02-requirements/04-non-functional-requirements.md) |

## Brand and visual hierarchy

Use a light travel marketplace layout with large property photography, open space and a prominent search form. Keep the price, dates and main action easy to scan. Use compact tables and clear headings for operational work. DEC-186 through DEC-193 cover this design.

![StayInn. Find your place. Feel at home.](../templates/stayinn-logo-001.png)

Use the [original logo](../templates/stayinn-logo-001.png) on white. Preserve its proportions, navy wordmark, blue accent and tagline. Allow for the transparent margins when sizing the header. Give a linked logo the accessible name "StayInn home". Avoid overlaying the logo or critical text on variable photography.

### Color tokens

The artwork contains gradients. The first two values are representative opaque pixels sampled from it. The remaining tokens are supporting design values. Define the palette once as semantic CSS custom properties shared by Angular Material, Tailwind, custom controls and chart legends. Implement the light theme now. Keep theme values out of feature components.

| Token | Hex | Use | Contrast against white |
|---|---|---|---|
| brand-navy | `#09224E` | Headings, primary text, navigation | 15.55:1 |
| brand-blue | `#036EE4` | Primary button with white text, active control on white | 4.82:1 |
| action-strong | `#005BC4` | Underlined links, hover, focus ring on light surfaces | 6.38:1 |
| action-pressed | `#004DA6` | Pressed primary button with white text | 8.04:1 |
| text-secondary | `#445873` | Supporting details, hints and captions | 7.27:1 |
| control-border | `#71819A` | Input boundaries and essential dividers | 3.96:1 |
| success | `#12704A` | Confirmed and available | 6.10:1 |
| warning | `#854600` | Pending, deadlines and overdue stays | 7.31:1 |
| danger | `#B42318` | Errors and destructive actions | 6.57:1 |
| surface | `#FFFFFF` | Cards, inputs, dialogs and header | Background |
| canvas | `#F5F8FC` | Page behind cards | Background |
| selected | `#EAF3FF` | Selected options and highlighted rows | Background |

Use action-strong for normal text on selected (5.70:1). Brand-blue on selected reaches only 4.31:1. Pair status colors with text and icons. Keep normal text at 4.5:1 or higher and large text and essential control boundaries at 3:1 or higher. Use an offset focus ring with a contrasting gap on colored controls.

### Typography and spacing

Use Plus Jakarta Sans for headings and Inter for body copy, controls and tables, with system sans-serif fallbacks. Suggested starting scale in rem units at a 16px root is 2.5 for the landing title, 1.5 for sections, 1 for body and 0.875 for secondary text. Reduce the title on mobile. Use tabular numerals for money, dates and counts. Align numeric columns to the right. Use a 4px spacing scale, generous gaps between groups and restrained borders around cards.

## Portal layouts

| Area | Desktop | Small screens |
|---|---|---|
| Guest discovery | Horizontal navigation, photo-led landing page and city, date and occupancy search. Results have a left filter column and horizontal cards with photo, details and price. | Stack fields and cards. Open filters in a drawer with Apply, Clear and a visible applied count. Keep sort and result count available. |
| Hotel | Gallery, policies, local times, reviews, amenities and room choices beside a persistent stay summary. | Stack content with a compact total and Continue action. Expand the full breakdown without losing selections. |
| Partner | Collapsible sidebar, owned hotel switcher, daily desk queues and a 30-day calendar by room type. | Use drawer navigation, a visible hotel name and a scrollable calendar with persistent labels and a day detail view. |
| Admin | Collapsible sidebar, review queues, management tables, dashboard filters, cards and charts. | Stack cards and filters. Provide labeled details and row actions reachable without hover. |

For Guests, show the cheapest eligible combination including GST before coupons. Mark it as a recommendation. Display room and night counts, review count or New, amenities and location. Preserve search state in the URL. Give empty results a way to change dates or clear filters.

### Guest checkout

1. **Select rooms.** Require a type for each room. Recheck total, adult and child limits and simultaneous availability. Expand room-night prices. Preserve selections across sign-in and return to review. Browsing creates no hold.
2. **Guest details and review.** Confirm the primary Guest, per-room counts, optional details, one coupon and payment method. Show discounts, GST and exact total. Require renewed consent for changed prices. On sold out, return to available choices.
3. **Payment and confirmation.** Show the original server deadline for online payment. Permit retry only while pending. Skip online checkout for an eligible Pay at Hotel or zero balance. Show the booking reference and authoritative state. Offer My Trips even after failure or expiry.

Use all five [My Trips groups](../02-requirements/01-srs.md#booking-and-my-trips). Show exact refund, retained charge and balance before cancellation. A date change fixes the duration and explains the difference due or refundable. Show the original confirmed stay while a top-up is pending. Offer one review after checkout.

### Operations and shared states

- Separate Partner account status from each hotel approval. Show rejection reasons with correction and resubmission. Lock restricted hotel fields after approval. Clear scoped data on hotel switch.
- Show total, blocked, held, sold, free, rate and sold-out indication for each calendar cell. Explain maintenance conflicts with affected dates and booking references. Show desk balance and all proposed room numbers before assignment. Preview unused nights and full or zero refund before early checkout.
- Restrict interactive Chart.js reports to Admins. Use a daily hotel occupancy trend, ADR and RevPAR series, arrival-based cancellation and no-show rates, and city revenue and commission comparisons. Synchronize date, city and hotel filters across cards, charts and detailed tables. Use exact API amounts in labels and tables. Keep Partner dashboards limited to calendar and desk data.
- Provide a bell, unread count, paged inbox and authorized deep links. Distinguish loading, empty, unavailable, denied and retryable states. Preserve valid inputs on validation errors. Prevent repeat submission while waiting and reconcile uncertain results before retry.

## Verification

Apply NFR-UI-01 and NFR-ACC-01 across all three portals. Check keyboard navigation, screen reader announcements, focus return after dialogs, labeled field errors, zoom, reflow, text contrast and non-color cues. Keep sticky controls clear of focused content. Offer equivalent tables for every chart, including counts and unavailable values. Announce meaningful hold changes without reading every second aloud. Verify the actual rendered UI during implementation.

## Revision history

| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-12-29 | Harish R | Round 14 logo palette, typography, accessible portal layouts and three-step checkout. |
| 1.0 | 2026-12-29 | Harish R | Approve the implementation baseline under DEC-219. |
