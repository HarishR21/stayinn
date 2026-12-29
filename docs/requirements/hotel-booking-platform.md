# **Hotel Booking Platform** 

## **01 · CONTEXT** 

### **The product** 

An OYO-style marketplace where partner hotels list rooms and guests book stays. Hotel partners manage room inventory and prices, and the platform earns a commission on each booking. Every room type has a limited number of rooms per night, so the system must never sell more rooms than exist. 

#### **Users and roles** 

|**ROLE**|**WHAT THEY DO**|
|---|---|
|**Guest**|Searches hotels, books rooms, pays (mock), cancels, reviews after the stay|
|**Hotel Partner**|Manages their hotel, room types, inventory and prices; handles check-in and check-out at the front<br>desk|
|**Platform Admin**|Approves hotels, manages coupons and commission, sees platform-wide reports|

#### **Inventory hierarchy** 

**City → Hotel → Room Type → Room.** 
A **Room Type** (for example Standard, Deluxe, Suite) has a base price per night, maximum adults and children, amenities and a room count. 
A **Room** is a physical room number, assigned to the guest at check-in. Standard check-in is 12:00 and check-out is 11:00, in the hotel's local time. 

## **02 · THE CORE** 

### **Business rules** 

All rules must be enforced on the server, not only in the UI. Where a rule leaves something open, make an assumption and write it in your plan. 

#### **A. Availability and booking** 

   1. A booking covers one hotel, one or more room types, up to 4 rooms, and 1 to 30 nights. Bookings open up to 180 days ahead and never for past dates. 

   2. For every room type and every night, rooms sold cannot exceed the room count minus rooms blocked for maintenance. A booking is accepted only if **every night** has enough rooms. 

   3. If two guests try to book the last room at the same moment, exactly one succeeds; the other gets a clear "sold out" error. 

#### **B. Payment hold** 

   1. Creating a booking puts it in **PENDING_PAYMENT** and holds the inventory for 10 minutes. 

   2. A mock payment step (success / failure, or a fake gateway endpoint) moves it to **CONFIRMED** , or leaves it pending. 

   3. If payment is not completed within 10 minutes, a scheduler marks it **EXPIRED** and releases the rooms. 

   4. "Pay at hotel" is allowed only for stays of 3 nights or fewer, and confirms straight away. 

   5. Guests per room cannot exceed the room type's adult and child limits. 

   6. A guest cannot hold two overlapping bookings at the same hotel. 


#### **C. Pricing** 

   1. The nightly price starts at the room type's base price. The partner can override the price for specific dates. 

   2. Weekend nights (Friday and Saturday) cost 20% more. 

   3. If a room type is more than 80% sold for a night, that night costs 15% more. 

   4. For a stay starting within 2 days, nights under 50% sold get 10% off. 
   
   5. Rules stack in the order above, calculated per night. The final price is locked when the booking is created. 

   6. Taxes: 12% GST on nights under ₹7,500 and 18% from ₹7,500 upwards, applied per night. 

#### **D. Coupons** 

   1. A coupon is a percentage with a maximum discount, or a flat amount. It can carry a minimum booking value, minimum nights, a validity window, a total usage limit and a peruser limit. 

   2. Only one coupon applies per booking, and it applies before tax. 

   3. Usage limits must hold even when many guests apply the same coupon at the same time. 

#### **E. Cancellation and refunds** 

   1. Cancelling more than 24 hours before check-in gives a full refund. 

   2. Cancelling within 24 hours of check-in charges the first night; the rest is refunded. 

   3. Show the exact refund amount before the guest confirms a cancellation. 

   4. A guest can change dates once if the new dates have availability. The booking is re-priced at current prices, and the guest pays or is refunded the difference. 

#### **F. Check-in, check-out and no-shows** 

   1. The partner checks the guest in at the front desk and assigns a specific available room number. 

   2. If a guest has not checked in by 23:59 on the check-in date, the booking becomes **NO_SHOW** . The first night is charged and the remaining nights are released. 

   3. Early check-out releases the remaining nights; refunding them is the partner's choice. 

   4. Rooms blocked for maintenance cannot be assigned. Blocking a room that is already sold must be refused, or must show which bookings are affected. 

#### **G. Reviews and commission** 

   1. A guest can review only after check-out, once per booking. The review updates the hotel's average rating. 

   2. The platform takes a commission (default 15%, set per hotel) on the room amount before tax. The partner's payout is the room amount minus commission. 

#### **H. Booking states** 

   1. **PENDING_PAYMENT → CONFIRMED → CHECKED_IN → CHECKED_OUT 
   or ends as 
   2. **EXPIRED** / **CANCELLED** / **NO_SHOW** 

Every state change is stored with the time and who or what caused it (guest, partner, admin or scheduler). 


## **03 · SCOPE** 

### **Features to build** 

#### **Must have** 

|**AREA**|**FEATURE**|
|---|---|
|**Auth**|Sign-up and secure login; roles Guest, Hotel Partner and Admin; protected routes in UI and API|
|**Guest**|Search by city, check-in and check-out dates, rooms and guests; filter by price, rating and amenities; sort by<br>price or rating|
|**Guest**|Hotel page: room types with the live price for the chosen dates and a per-night price breakdown|
|**Guest**|Book, apply a coupon, pay (mock), cancel with a refund preview, change dates once; "My trips" with upcoming<br>and past stays|
|**Guest**|Review after check-out|
|**Partner**|Manage their hotel, room types, rooms and date-wise price overrides; block rooms for maintenance|
|**Partner**|Availability calendar: rooms sold and free per room type per night for the next 30 days|
|**Partner**|Front desk: today's arrivals and departures, check-in with room assignment, check-out|
|**Admin**|Approve or reject new hotels; manage coupons and per-hotel commission|
|**Reports**|Occupancy % per hotel per day, ADR (average daily rate), RevPAR, cancellation and no-show rates, revenue<br>and commission per city|
|**System**|Schedulers for payment-hold expiry and no-shows; notifications for booking, cancellation, expiry and no-show<br>(email or in-app list)|



#### **Good to have (bonus)** 

1. Map view of hotels in search results. 

2. Waitlist: when a sold-out room type frees up, notify the first guest waiting. 

3. Partner payout statement per month, exportable to CSV. 

4. Caching of search results, invalidated when a booking changes availability. 


## **04 · STANDARDS** 

### **Technical requirements** 

You choose the technology — language, framework, database, frontend and hosting. Explain your choices in your Stage 2 plan. 

|**AREA**|**REQUIREMENT**|
|---|---|
|**Application**|A web application with a user interface for all three roles, and an API behind it|
|**API docs**|Documentation of every API endpoint, accessible on the hosted app|
|**Security**|Secure login, role-based access enforced on the server, passwords never stored in plain text|
|**Database**|A persistent database with versioned schema changes|
|**Concurrency**|Overselling rooms and over-using coupons must be prevented at the database or locking level, not only<br>by an "if available" check|
|**Money**|Exact decimal arithmetic for all amounts; no floating-point money|
|**Time**|Store times in UTC; work in the hotel's time zone for check-in, check-out and no-show cut-offs|
|**Tests**|Automated tests for pricing, refunds and coupon rules, and at least one test proving two guests cannot<br>both book the last room|
|**Hosting**|Publicly accessible URL|
|**Seed data**|3 cities, at least 10 hotels with 3 room types each, 1 admin, 2 partner and 5 guest demo accounts, 3<br>coupons, and 2 months of past and future bookings|
|**Config**|No secrets in the repository; use environment variables|
|**Version control**|Commit regularly through the build. A single "final commit" is a negative sign|



## **05 · CHECKLIST** 

### **Deliverables** 

#### **1. Understanding and timeline (email)** 

- A short summary, in your own words, of what the product must do (5 to 10 lines) 

- Questions on anything unclear, and the assumptions you will make if we do not answer 


#### **2. Plan (PDF or Google Doc)** 

- Technology choices (language, framework, database, frontend, hosting) and why you picked each; architecture diagram showing how the parts, schedulers and mock payment fit together 

- Data model / ER diagram, including how you store availability per room type per night 

- Booking state diagram with every transition and its trigger 

API list: method, path, purpose, role allowed How you will prevent overselling and coupon over-use, and why 

- A worked pricing example: a 3-night stay over a weekend with a coupon, showing each night, tax and the total 

- Day-by-day milestone plan up to your delivery date 

- Risks, and what you will cut first if time runs short 

#### **3. Hosted application** 

- Public URL for the app and for the API documentation 

- Demo credentials for one admin, one partner and two guests 

- A 5–10 minute screen-recorded demo: search and book with a coupon; two guests racing for the last room; a payment hold expiring; a cancellation with refund preview; a no-show; partner check-in with room assignment; reports 

#### **4. Source code** 

- GitHub repository (private is fine; we will share reviewer usernames) 

README: setup steps, environment variables, how to run tests, architecture summary, assumptions, known issues 

   - Commit history showing the work as it was built 

- A list of what is done, partly done, and not done 



## **06 · ASSESSMENT** 


|**AREA**|**WEIGHT**|**WHAT WE LOOK FOR**|
|---|---|---|
|**Understanding and planning**|15%|Sharp questions, sensible assumptions, a realistic plan|
|**Commitment**|10%|Delivered on the committed date, or told us early with a reason|
|**Business logic correctness**|30%|Every business rule works on the server, including edge cases|
|**Code quality**|20%|Clear layering, naming, validation, error handling, tests, commit history|
|**Working hosted product**|10%|Live, stable, seeded, usable without explanation|
|**Explanation in interview**|15%|You can explain every part, justify trade-offs and change the code live|



A smaller scope that fully works scores higher than a large scope that is half working. 
