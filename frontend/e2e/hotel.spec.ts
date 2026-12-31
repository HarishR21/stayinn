import { expect as baseExpect, Page, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { existsSync } from 'node:fs';

const expect=baseExpect.configure({timeout:20000});
test.use({baseURL:'https://localhost:8444',actionTimeout:20000});

test('TC-US03-03 Submit, reject, correct and publish a hotel',async ({page,browser,playwright})=>{
  test.skip(!process.env.TEST_ADMIN_PASSWORD || process.env.STAYINN_HOTEL_TEST!=='1','Use the isolated stayinn-catalog stack with MinIO.');
  test.setTimeout(600000);
  const admin=await browser.newPage({baseURL:'https://localhost:8444'});
  const email=randomUUID()+'@example.test';
  const password=randomUUID()+'Aa1!';
  const button=(p:Page,name:string)=>p.getByRole('button',{name,exact:true});
  const signIn=async(p:Page,address:string,secret:string)=>{
    await p.goto('/login');
    await p.getByLabel('Email address').fill(address);
    await p.locator('#password').fill(secret);
    await button(p,'Sign in').click();
  };
  const mail=async(subject:string)=>{
    let id='';
    await expect.poll(async()=>{
      const res=await page.request.get('http://localhost:8026/api/v1/search',{params:{query:'to:'+email}});
      id=(await res.json()).messages.find((m:any)=>m.Subject.includes(subject))?.ID;
      return !!id;
    },{timeout:45000}).toBe(true);
    return (await (await page.request.get('http://localhost:8026/api/v1/message/'+id)).json()).Text as string;
  };
  const fits=async(p:Page)=>{
    for (const width of [360,768,1440]) {
      await p.setViewportSize({width,height:850});
      await expect.poll(()=>p.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    }
  };
  await page.goto('/register');
  await page.getByRole('link',{name:'Register as a Partner'}).click();
  await page.getByLabel('Business name').fill('Lake View');
  await page.getByLabel('Full name').fill('Partner Applicant');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Mobile number').fill('0123456789');
  await page.locator('#password').fill(password);
  await page.getByLabel('Confirm password').fill(password);
  await button(page,'Send verification code').click();
  await page.getByLabel('Verification code',{exact:true}).fill((await mail('Verify your StayInn email')).match(/\b\d{6}\b/)![0]);
  await button(page,'Verify and create account').click();
  await expect(page.getByText('Awaiting approval')).toBeVisible();
  await page.goto('/partner/hotels');
  await expect(page).toHaveURL('/partner/application');
  await expect(page.getByText('Lake View')).toBeVisible();
  await fits(page);
  await signIn(admin,'admin@example.test',process.env.TEST_ADMIN_PASSWORD!);
  await admin.getByRole('link',{name:'Partner applications',exact:true}).click();
  await admin.getByLabel('Search applications').fill(email);
  await button(admin,'Apply filters').click();
  await expect(admin.getByText(email,{exact:false}).first()).toBeVisible();
  await fits(admin);
  await button(admin,'Approve').click();
  await button(admin,'Confirm approval').click();
  await expect(admin.getByText('Partner approved.')).toBeVisible();
  await button(page,'Refresh status').click();
  await expect(page).toHaveURL(/\/login/);
  await signIn(page,email,password);
  await expect(page).toHaveURL('/partner/dashboard');
  await expect(page.getByText('No hotels yet')).toBeVisible();
  await fits(page);

  const key=randomUUID().slice(0,8);
  const name='Bay View '+key;
  const city='Bay City '+key;
  const amenity='Pool '+key;
  await admin.request.get('/api/v1/csrf');
  const csrf=(await admin.context().cookies()).find(c=>c.name==='XSRF-TOKEN')!;
  const headers={'X-XSRF-TOKEN':decodeURIComponent(csrf.value)};
  expect((await admin.request.post('/api/v1/cities',{headers,data:{name:city,state:'Goa'}})).ok()).toBeTruthy();
  expect((await admin.request.post('/api/v1/amenities',{headers,data:{name:amenity,scope:'BOTH'}})).ok()).toBeTruthy();

  const next=()=>button(page,'Continue').click();
  const fill=(label:string,value:string)=>page.getByLabel(label).fill(value);
  await page.getByRole('link',{name:'Add hotel'}).click();
  await fill('Hotel name',name);
  await fill('Hotel description','Overlooking the bay');
  await page.getByLabel('City and state').selectOption({label:city+', Goa'});
  await fill('PIN code','403001');
  await fill('Street address','Quay Road');
  await fill('Contact mobile','9876543210');
  await fill('Contact email','desk@example.test');
  await fits(page);
  await next();
  await next();
  await expect(page.getByRole('alert')).toContainText('hotel photo');
  await page.getByLabel(amenity).check();
  await page.getByLabel('Hotel photos').setInputFiles('public/resort.jpg');
  await next();
  await fill('Room type name','Suite');
  await fill('Nightly rate','4500.50');
  await fill('Room description','Sea view');
  await fill('Maximum occupancy','8');
  await expect(page.getByLabel('Maximum adults')).toHaveValue('8');
  await expect(page.getByLabel('Maximum children')).toHaveValue('8');
  await fill('Maximum children','4');
  await page.getByLabel(amenity).check();
  const deskImage='public/test/room-valid.png';
  const commission=process.env.STAYINN_COMMISSION_TEST==='1';
  await page.getByLabel('Room photos').setInputFiles((commission||process.env.STAYINN_DESK_TEST==='1') && existsSync(deskImage)
    ?deskImage:'public/bright-hotel.png');
  await fill('Maximum occupancy','9');
  await expect(page.getByLabel('Maximum children')).toHaveValue('4');
  await fill('Maximum occupancy','8');
  await fill('Starting room number','001');
  await button(page,'Increase room count').click();
  await button(page,'Increase room count').click();
  await expect(page.getByText('Preview · 001 – 003')).toBeVisible();
  await button(page,'Add rooms').click();
  await expect(page.getByText('3 rooms added',{exact:true})).toBeVisible();
  await button(page,'Custom numbers').click();
  await fill('Room numbers','G01, A-101');
  await button(page,'Add rooms').click();
  await fits(page);
  await next();
  await expect(page.getByText('Rooms (5)')).toBeVisible();
  await button(page,'Submit hotel').click();
  const status=(p:Page,hasText:string)=>expect(p.locator('span.badge').filter({hasText})).toBeVisible();
  await status(page,'Pending Approval');
  const images=page.locator('listing-summary img');
  const loaded=()=>expect.poll(()=>images.evaluateAll(nodes=>nodes.filter(n=>(n as HTMLImageElement).naturalWidth>0).length)).toBe(2);
  await loaded();
  const image=(await images.first().getAttribute('src'))!;
  const visitor=await playwright.request.newContext({baseURL:'https://localhost:8444'});
  expect((await visitor.get(image)).status()).toBe(404);
  await admin.getByRole('link',{name:'Hotel submissions'}).click();
  await admin.getByLabel('Find a hotel').fill(key);
  await button(admin,'Apply filters').click();
  await admin.locator('article').filter({hasText:name}).getByText('Review hotel').click();
  await status(admin,'Pending Approval');
  await fits(admin);
  await button(admin,'Reject hotel').click();
  await expect(button(admin,'Confirm rejection')).toBeDisabled();
  await admin.getByLabel('Reason for rejection').fill('Clarify the address');
  await button(admin,'Confirm rejection').click();
  await status(admin,'Rejected');
  await page.reload();
  await page.getByRole('link',{name:'Correct listing'}).click();
  await fill('Street address','12 Quay Road');
  await next(); await next();
  await expect(page.getByLabel('Maximum occupancy')).toHaveValue('8');
  await expect(page.getByLabel('Maximum children')).toHaveValue('4');
  await expect(page.getByText('5 rooms added',{exact:true})).toBeVisible();
  await next();
  await button(page,'Resubmit hotel').click();
  await status(page,'Pending Approval');
  await admin.reload();
  await expect(admin.getByText(/12 Quay Road/)).toBeVisible();
  await button(admin,'Approve hotel').click();
  await button(admin,'Confirm approval').click();
  await status(admin,'Approved');
  expect((await visitor.get(image)).status()).toBe(200);
  if (process.env.STAYINN_CATALOG_RESTART==='1') {
    execFileSync('docker',['restart','stayinn-catalog-backend-1'],{timeout:60000});
    await expect.poll(async ()=>(await page.request.get('/v3/api-docs')).status(),{timeout:180000}).toBe(200);
  }
  await page.reload();
  await status(page,'Approved');
  await loaded();
  await fits(page);
  if(commission||process.env.STAYINN_DESK_TEST==='1') {
    const missed=process.env.STAYINN_NO_SHOW_TEST==='1';
    await test.step(commission?'TC-US09-02 Change commission between booking and date move':
      missed?'TC-US08-03 Settle a missed arrival':'TC-US08-01 Check in two rooms together and refresh both roles',async()=>{
      const guest=await browser.newPage({baseURL:'https://localhost:8444'});
      const hotel=page.url().split('/').pop()!;
      const cities=await (await visitor.get('/api/v1/cities?search='+encodeURIComponent(city))).json();
      const local=new Intl.DateTimeFormat('sv-SE',{timeZone:'Asia/Kolkata'}).format(new Date());
      const departing=process.env.STAYINN_DEPARTURE_TEST==='1';
      const date=(days:number)=>new Date(Date.parse(local)+days*86400000).toISOString().slice(0,10);
      const params=new URLSearchParams({cityId:cities.items[0].id,checkIn:commission?date(14):local,
        checkOut:date(commission?15:departing||missed?3:1)});
      params.append('room','2,0');
      params.append('room','1,0');
      await guest.goto('/hotels/'+hotel+'?'+params);
      await button(guest,'Select Suite for room 1').click();
      await expect(button(guest,'Remove Suite for room 1')).toBeVisible();
      await button(guest,'Select Suite for room 2').click();
      await button(guest,'Register to continue').click();
      const address=randomUUID()+'@example.test';
      await guest.getByLabel('Email address').fill(address);
      await guest.locator('#password').fill(password);
      await guest.getByLabel('Full name').fill('Arrival Guest');
      await guest.getByLabel('Mobile number').fill('0123456789');
      await guest.getByLabel('Confirm password').fill(password);
      await button(guest,'Send verification code').click();
      let code='';
      await expect.poll(async()=>{
        const base='http://localhost:8026/api/v1';
        const result=await guest.request.get(base+'/search',{params:{query:'to:'+address}});
        const item=(await result.json()).messages[0];
        if(!item) return false;
        const message=await (await guest.request.get(base+'/message/'+item.ID)).json();
        code=message.Text.match(/\b[0-9]{6}\b/)?.[0]??'';
        return !!code;
      },{timeout:45000}).toBe(true);
      await guest.getByLabel('Verification code',{exact:true}).fill(code);
      await button(guest,'Verify and create account').click();
      await button(guest,'Continue to checkout').click();
      await guest.getByRole('dialog').getByLabel('I accept').check();
      await button(guest,'Confirm booking').click();
      await expect(guest.getByRole('heading',{name:'Booking confirmed'})).toBeVisible();
      if(commission){
        const api='/api/v1/hotels/'+hotel+'/commission';
        expect((await visitor.get(api)).status()).toBe(401);
        expect((await guest.request.get(api)).status()).toBe(403);
        expect((await page.request.get(api)).status()).toBe(403);
        await expect(page.locator('hotel-commission')).toHaveCount(0);
        const rate=admin.getByLabel('New commission (%)');
        await expect(rate).toHaveValue('15.00');
        await rate.fill('100.01');
        await expect(button(admin,'Save commission')).toBeDisabled();
        await rate.fill('12.75');
        await button(admin,'Save commission').click();
        await expect(admin.getByText('Commission updated for new bookings.')).toBeVisible();
        await admin.reload();
        await expect(rate).toHaveValue('12.75');
        await admin.getByText('Commission history (1)').click();
        await expect(admin.locator('hotel-commission li')).toContainText('15.00% → 12.75%');
        await fits(admin);
        expect(await mail('StayInn hotel commission changed')).toContain(name);
        await test.step('TC-US10-01 follow the Guest booking and Partner commission links',async()=>{
          const trip=guest.url();
          await guest.goto('/notifications');
          await expect(guest.locator('article')).toHaveCount(1,{timeout:45000});
          await guest.locator('article').getByRole('link').click();
          await expect(guest).toHaveURL(trip);
          await page.goto('/notifications');
          await page.locator('article').filter({hasText:'hotel commission changed'}).getByRole('link').click();
          await expect(page).toHaveURL('/partner/hotels/'+hotel);
          await expect(page.locator('hotel-commission')).toHaveCount(0);
        });

        await button(guest,'Change dates').click();
        const move=guest.getByRole('dialog',{name:'Change dates'});
        await move.getByLabel('New check-in').fill(date(21));
        await button(guest,'Review change').click();
        await move.getByLabel('I accept the new dates and price').check();
        await button(guest,'Confirm date change').click();
        await expect(guest.getByText(/Your dates have been updated/)).toBeVisible();
        await guest.goto('/hotels/'+hotel+'?'+params);
        await button(guest,'Select Suite for room 1').click();
        await expect(button(guest,'Remove Suite for room 1')).toBeVisible();
        await button(guest,'Select Suite for room 2').click();
        await button(guest,'Continue to review').click();
        await button(guest,'Continue to checkout').click();
        await guest.getByRole('dialog').getByLabel('I accept').check();
        await button(guest,'Confirm booking').click();
        await expect(guest.getByRole('heading',{name:'Booking confirmed'})).toBeVisible();

        // Verify persisted facts in the isolated fixture without exposing settlement data to a Guest.
        const facts=execFileSync('docker',['exec','-i','stayinn-catalog-db-1','sh','-c',
          'exec psql -X -U "$POSTGRES_USER" -d stayinn -Atq -v ON_ERROR_STOP=1 -v hotel="$1"','--',hotel],
          {encoding:'utf8',input:`
            select arrival,commission_rate,commission=round(retained_net*commission_rate/100,2),
              payout=retained_net-commission from booked_stay where hotel_id=:'hotel' order by arrival;
            select count(*) from notification_event e join inbox_message m on m.event_id=e.id
              join hotel h on h.owner_id=m.recipient and h.id=e.target_id
              where h.id=:'hotel' and e.event_type='COMMISSION_CHANGED';
          `});
        expect(facts.trim().split(/\r?\n/)).toEqual([date(14)+'|12.75|t|t',date(21)+'|15.00|t|t','1']);
        if(process.env.STAYINN_REPORT_TEST==='1') await test.step('TC-US09-03 Filter platform reports for both arrivals',async()=>{
          const errors:string[]=[];
          admin.on('pageerror',error=>errors.push(error.message));
          await admin.getByRole('link',{name:'Reports',exact:true}).click();
          await expect(admin.getByRole('heading',{name:'Platform reports'})).toBeVisible();
          const filters=admin.getByRole('form',{name:'Report filters'});
          await filters.getByLabel('From',{exact:true}).fill(date(14));
          await filters.getByLabel('Through',{exact:true}).fill(date(21));
          await filters.getByRole('combobox',{name:'City'}).selectOption(cities.items[0].id);
          await filters.getByRole('combobox',{name:'Hotel'}).selectOption(hotel);
          await button(admin,'Apply filters').click();
          await expect(admin.locator('.period')).toContainText(name);
          await expect(admin.locator('dl')).toContainText('0 of 40 room-nights');
          await expect(admin.locator('dl')).toContainText('0 of 2 confirmed');
          await expect(admin.locator('dl')).toContainText('N/A');
          await expect(admin.locator('table tbody').nth(0).locator('tr')).toHaveCount(8);
          await expect(admin.locator('table tbody').nth(1).locator('tr')).toHaveCount(2);
          await expect(admin.locator('table tbody').nth(2)).toContainText(city);
          await expect(admin.locator('report-chart canvas')).toHaveCount(5);
          await fits(admin);
          const series=admin.locator('report-chart').first().getByRole('button',{name,exact:true});
          await series.focus();
          await series.press('Enter');
          await expect(series).toHaveAttribute('aria-pressed','false');
          await series.press('Space');
          await expect(series).toHaveAttribute('aria-pressed','true');
          await filters.getByLabel('Through',{exact:true}).fill(date(14));
          await button(admin,'Apply filters').click();
          await expect(admin.locator('dl')).toContainText('0 of 1 confirmed');
          await expect(admin.locator('table tbody').nth(0).locator('tr')).toHaveCount(1);
          await expect(admin.locator('table tbody').nth(1)).toContainText(date(14));
          for(const client of [page,guest]){
            await client.goto('/admin/reports');
            await expect(client).toHaveURL(/\/profile$/);
            expect((await client.request.get('/api/v1/reports/summary?start='+date(14)+'&end='+date(22))).status()).toBe(403);
          }
          expect(errors).toEqual([]);
        });
        await guest.close();
        return;
      }
      await page.getByRole('navigation',{name:'Workspace'}).getByRole('link',{name:'Front desk',exact:true}).click();
      await expect(page.getByText('Arrival Guest',{exact:true})).toBeVisible();
      await fits(page);
      if(missed) {
        // Advance only the persisted deadline of this newly created isolated fixture.
        // The real scheduler owns every other effect, including classification.
        const result=execFileSync('docker',['exec','-i','stayinn-catalog-db-1','sh','-c',
          'exec psql -X -U "$POSTGRES_USER" -d stayinn -Atq -v ON_ERROR_STOP=1 -v account="$1"','--',address,
        ],{encoding:'utf8',input:
          "update booked_stay set no_show_at=now()-interval '1 minute' where email=:'account' "+
          "and state='CONFIRMED' and method='PAY_AT_HOTEL' returning booking_id;\n"}).trim();
        expect(result).toMatch(/^[0-9a-f-]{36}$/);
        await expect.poll(async()=>{
          const response=await guest.request.get('/api/v1/bookings/'+result);
          return (await response.json()).state;
        },{intervals:[2000,5000],timeout:330000}).toBe('NO_SHOW');
        await guest.reload();
        await expect(guest.getByRole('heading',{name:'Missed arrival'})).toBeVisible();
        const charge=(await guest.getByText(/Charge for this stay ₹/).innerText()).split('₹')[1];
        await page.getByRole('button',{name:/No-shows/}).click();
        await expect(page.locator('.stay')).toContainText('First night ₹'+charge.replaceAll(',',''));
        await fits(page);
        await button(page,'Record payment').click();
        await expect(button(page,'Confirm payment')).toBeDisabled();
        await page.getByLabel('I received').check();
        await button(page,'Confirm payment').click();
        await expect(page.getByText(/payment recorded\. Receipt/)).toBeVisible();
        await expect(page.locator('.stay')).toContainText('Paid at desk');
        await expect(button(page,'Record payment')).toHaveCount(0);
        await guest.reload();
        await expect(guest.getByText('First-night payment received at the hotel.')).toBeVisible();
        await guest.close();
        return;
      }
      await button(page,'Check in').click();
      const panel=page.getByRole('dialog');
      const confirm=button(page,'Confirm check-in');
      await expect(confirm).toBeDisabled();
      await expect(panel.getByLabel(/Room 2/)).toBeVisible();
      const first=panel.getByLabel(/Room 1/);
      const previous=await first.inputValue();
      const values=await first.locator('option').evaluateAll(options=>options.map(o=>(o as HTMLOptionElement).value));
      await first.selectOption(values.find(v=>v!==previous)!);
      await expect(panel.getByLabel(/Room 2/)).toBeEnabled();
      await panel.getByLabel('Guests in room 1').fill('Arrival Guest');
      await panel.getByLabel('Guests in room 2').fill('Second Occupant');
      await panel.getByLabel('Payment method').selectOption('UPI');
      await panel.getByLabel('I received').check();
      await confirm.click();
      await expect(page.getByText(/checked in\. Receipt/)).toBeVisible();
      const restart=async()=>{
        execFileSync('docker',['restart','stayinn-catalog-backend-1'],{timeout:60000});
        await expect.poll(async ()=>(await page.request.get('/v3/api-docs')).status(),{timeout:180000}).toBe(200);
      };
      if(!departing && process.env.STAYINN_DESK_RESTART==='1') await restart();
      await page.reload();
      await button(page,'Room occupancy').click();
      await expect(page.getByRole('button',{name:/Second Occupant/})).toBeVisible();
      await page.getByRole('button',{name:/Second Occupant/}).click();
      await expect(page.getByRole('dialog')).toContainText('Booking contact · Arrival Guest');
      await button(page,'View booking & checkout →').click();
      await page.getByRole('button',{name:/Current stays/}).click();
      await expect(page.locator('.stay')).toContainText('Arrival Guest');
      await expect(page.locator('.stay')).toContainText('0.00 due');
      await guest.reload();
      await expect(guest.getByText(/checked in/i).first()).toBeVisible();
      if(departing) await test.step('TC-US08-02 Return unused nights and verify checkout after restart',async()=>{
        await button(page,'Check out').click();
        const checkout=page.getByRole('dialog',{name:'Review checkout'});
        await expect(checkout.getByText(/Refundable ₹/)).toBeVisible();
        const amount=(await checkout.getByText(/Refundable ₹/).innerText()).split('₹')[1].split(' ')[0];
        expect(amount).not.toBe('0.00');
        await expect(button(page,'Confirm checkout')).toBeDisabled();
        await checkout.getByLabel('No refund').check();
        await expect(button(page,'Confirm checkout')).toBeEnabled();
        await checkout.getByLabel(/Refund ₹/).check();
        await expect(button(page,'Confirm checkout')).toBeDisabled();
        await checkout.getByLabel('Refund method').selectOption('UPI');
        await checkout.getByLabel('I returned').check();
        await button(page,'Confirm checkout').click();
        await expect(page.getByText(/Nights released per room: 2/)).toContainText('Desk refund recorded ₹'+amount);
        if(process.env.STAYINN_DESK_RESTART==='1') await restart();
        await page.reload();
        await page.getByRole('button',{name:/Current stays/}).click();
        await expect(page.getByText('No stays match this queue.')).toBeVisible();
        await guest.reload();
        await expect(guest.getByText('Completed',{exact:true})).toBeVisible();
        await expect(guest.getByText('Checkout refund ₹'+Number(amount).toLocaleString('en-IN',{minimumFractionDigits:2,maximumFractionDigits:2}))).toBeVisible();
      });
      await guest.close();
    });
    return;
  }
  await test.step('TC-US03-04 Owner gallery, switcher and Admin controls',async()=>{
    const first=page.url();
    const adminHotel=admin.url();
    const roomImage=await images.last().getAttribute('src');
    const edit=()=>page.getByRole('link',{name:'Edit hotel',exact:true}).click();
    await edit();
    await fill('Hotel description','Renovated terrace');
    await page.getByLabel(amenity).uncheck();
    await button(page,'Remove').click();
    await button(page,'Save changes').click();
    await expect(page.getByRole('alert')).toContainText('one hotel photo');
    await page.getByLabel('Hotel photos').setInputFiles(['public/sunlit-boutique.png','public/resort.jpg']);
    await button(page,'Set cover').click();
    await fits(page);
    await button(page,'Save changes').click();
    await expect(page).toHaveURL(first);
    await expect(page.getByText('Renovated terrace')).toBeVisible();
    await expect(images).toHaveCount(3);
    expect(await images.last().getAttribute('src')).toBe(roomImage);
    const replacement=(await images.first().getAttribute('src'))!;
    expect((await visitor.get(image)).status()).toBe(404);
    expect((await visitor.get(replacement)).status()).toBe(200);

    // The Admin still has the revision from before the edit.
    const suspend=async()=>{
      await button(admin,'Suspend hotel').click();
      await expect(button(admin,'Confirm suspension')).toBeDisabled();
      await admin.getByLabel('Reason for suspension').fill('Scheduled refurbishment');
      await button(admin,'Confirm suspension').click();
    };
    await suspend();
    await expect(admin.getByRole('alert')).toContainText('Refresh');
    await button(admin,'Refresh').click();
    await suspend();
    await status(admin,'Suspended');
    expect((await visitor.get(replacement)).status()).toBe(404);
    await page.reload();
    await status(page,'Suspended');
    await edit();
    await page.locator('hotel-photos figure').last().getByText('Remove').click();
    await button(page,'Save changes').click();
    await status(page,'Suspended');
    await loaded();
    await expect(page.getByText('Scheduled refurbishment',{exact:true})).toBeVisible();
    await admin.reload();
    const restore=async()=>{
      await button(admin,'Reactivate hotel').click();
      await button(admin,'Confirm reactivation').click();
    };
    await restore();
    await status(admin,'Approved');
    expect((await visitor.get(replacement)).status()).toBe(200);

    const second='Hill View '+key;
    await page.goto('/partner/hotels/new');
    await fill('Hotel name',second);
    await fill('Hotel description','In the hills');
    await page.getByLabel('City and state').selectOption({label:city+', Goa'});
    await fill('PIN code','403001');
    await fill('Street address','Hill Road');
    await fill('Contact mobile','9876543210');
    await fill('Contact email','hill@example.test');
    await next();
    await page.getByLabel('Hotel photos').setInputFiles('public/resort.jpg');
    await next();
    await fill('Room type name','Single');
    await fill('Nightly rate','1200');
    await fill('Room description','Quiet');
    await fill('Starting room number','01');
    await button(page,'Add rooms').click();
    await next();
    await button(page,'Submit hotel').click();
    await status(page,'Pending Approval');
    const switchTo=async(hotel:string)=>{
      await page.getByText('Switch hotel',{exact:true}).click();
      await fill('Search my hotels',hotel);
      await button(page,'Search').click();
      await page.locator('hotel-switcher').getByRole('link',{name:new RegExp(hotel)}).click();
    };
    await switchTo(name);
    await expect(page).toHaveURL(first);
    await expect(page.getByText('Renovated terrace')).toBeVisible();
    await expect(page.getByText('In the hills')).toHaveCount(0);
    await edit();
    await fill('Hotel description','Unsaved');
    page.once('dialog',dialog=>dialog.dismiss());
    await switchTo(second);
    await expect(page.getByLabel('Hotel description')).toHaveValue('Unsaved');
    page.once('dialog',dialog=>dialog.accept());
    await switchTo(second);
    await status(page,'Pending Approval');
    await expect(page.getByText('In the hills')).toBeVisible();
    await expect(page.getByText('Renovated terrace')).toHaveCount(0);

    await admin.goto('/admin/accounts');
    await admin.getByPlaceholder('Name or email').fill(email);
    await button(admin,'Apply filters').click();
    await button(admin,'Deactivate '+email).click();
    await admin.getByLabel('Reason for deactivation').fill('Owner request');
    await button(admin,'Confirm deactivation').click();
    await expect(button(admin,'Reactivate '+email)).toBeVisible();
    expect((await visitor.get(replacement)).status()).toBe(404);
    await button(admin,'Reactivate '+email).click();
    await button(admin,'Confirm reactivation').click();
    await expect(button(admin,'Deactivate '+email)).toBeVisible();
    await admin.goto(adminHotel);
    await status(admin,'Suspended');
    expect((await visitor.get(replacement)).status()).toBe(404);
    await restore();
    await status(admin,'Approved');
    expect((await visitor.get(replacement)).status()).toBe(200);
    await mail('StayInn hotel suspended');
    await mail('StayInn hotel reactivated');
  });
  await test.step('TC-US04-01 Manage two types, reject a duplicate and transfer a room',async()=>{
    await signIn(page,email,password);
    await expect(page).toHaveURL('/partner/dashboard');
    await page.getByRole('link',{name:'Manage hotels'}).click();
    await expect(page).toHaveURL('/partner/hotels');
    await page.locator('article').filter({hasText:name}).getByText('Open hotel').click();
    await page.getByRole('link',{name:'Rooms & room types',exact:true}).click();
    const types=page.locator('room-types article');
    const click=(label:string)=>button(page,label).click();
    for (const type of ['Deluxe','Standard']) {
      await click('Add room type');
      await fill('Room type name',type);
      await fill('Base nightly price','2075.09');
      await fill('Room description','Garden facing');
      await fill('Maximum occupancy','8');
      await expect(page.getByLabel('Maximum adults')).toHaveValue('8');
      await expect(page.getByLabel('Maximum children')).toHaveValue('8');
      await fill('Maximum children','4');
      if (type==='Deluxe') {
        await page.getByLabel(amenity).check();
        const fixture='public/test/room-valid.png';
        await page.getByLabel('Room photos').setInputFiles([existsSync(fixture)?fixture:'public/bright-hotel.png','public/resort.jpg']);
        await click('Move first');
        await fits(page);
      }
      await click('Save room type');
      await expect(types.filter({hasText:type})).toContainText('0 active rooms');
    }
    await click('Edit Deluxe');
    await expect(page.getByLabel(amenity)).toBeChecked();
    await expect(page.getByLabel('Base nightly price')).toHaveValue('2075.09');
    await page.locator('hotel-photos figure').last().getByText('Remove').click();
    await click('Save room type');
    await expect(types.filter({hasText:'Deluxe'}).locator('img')).toBeVisible();
    await click('Physical rooms');
    await fits(page);
    await click('Add room');
    const editor=page.locator('physical-rooms fieldset');
    await editor.getByLabel('Room type').selectOption({label:'Deluxe'});
    await editor.getByLabel('Room number').fill('a-101');
    await click('Save room');
    await expect(page.getByRole('alert')).toContainText('unique');
    await editor.getByLabel('Room number').fill('D-007');
    await fill('Floor (optional)','Ground');
    await click('Save room');
    await click('Edit room D-007');
    await editor.getByLabel('Room type').selectOption({label:'Standard'});
    page.once('dialog',d=>d.accept());
    await click('Save room');
    await expect(page.locator('physical-rooms article').filter({hasText:'D-007'})).toContainText('Standard');
    if (process.env.STAYINN_CATALOG_RESTART==='1') {
      execFileSync('docker',['restart','stayinn-catalog-backend-1'],{timeout:60000});
      await expect.poll(async ()=>(await page.request.get('/v3/api-docs')).status(),{timeout:180000}).toBe(200);
    }
    await page.reload();
    await expect(types.filter({hasText:'Deluxe'})).toContainText('0 active rooms');
    await expect(types.filter({hasText:'Standard'})).toContainText('1 active rooms');
    await click('Edit Standard');
    await page.getByLabel('Active room type').uncheck();
    page.once('dialog',d=>d.accept());
    await click('Save room type');
    await expect(types.filter({hasText:'Standard'})).toContainText('Inactive');
    await expect(types.filter({hasText:'Standard'})).toContainText('1 active rooms');
    await click('Edit Standard');
    await page.getByLabel('Active room type').check();
    await click('Save room type');
    await expect(types.filter({hasText:'Standard'})).toContainText('Active');
    await click('Physical rooms');
    await fill('Search room number','d-007');
    await expect(page.locator('physical-rooms article')).toHaveCount(1);
    await click('Edit room D-007');
    await page.getByLabel('Active room',{exact:true}).uncheck();
    page.once('dialog',d=>d.accept());
    await click('Save room');
    await expect(page.locator('physical-rooms article').filter({hasText:'D-007'})).toContainText('Inactive');
    await click('Room types');
    await expect(types.filter({hasText:'Standard'})).toContainText('0 active rooms');
  });
  await test.step('TC-US04-02 Calendar, maintenance conflicts and early release',async()=>{
    await page.getByRole('link',{name:'Availability & rates',exact:true}).click();
    const grid=page.locator('availability-grid');
    const suite=grid.getByRole('row').filter({hasText:'Suite'});
    const nights=suite.getByRole('button');
    await expect(nights).toHaveCount(30);
    await expect(nights.first()).toContainText('5 free');
    await nights.last().click();
    await expect(nights.last()).toHaveAttribute('aria-pressed','true');
    await fits(page);
    await nights.first().click();
    const tab=(name:string)=>page.getByRole('navigation',{name:'Inventory'}).getByRole('link',{name,exact:true}).click();
    await tab('Maintenance');
    await expect(page.getByRole('combobox',{name:'Room type',exact:true}).locator('option:checked')).toHaveText('Suite');
    const panel=page.locator('room-maintenance');
    await panel.getByLabel('Physical room').selectOption({label:'001'});
    const start=await panel.getByLabel('First blocked night').inputValue();
    const end=new Date(start+'T00:00:00Z');
    end.setUTCDate(end.getUTCDate()+2);
    const schedule=async()=>{
      await panel.getByLabel('Available again').fill(end.toISOString().slice(0,10));
      await panel.getByLabel('Maintenance reason').fill('Paint the balcony');
      await button(page,'Block room').click();
    };
    await schedule();
    await expect(page.getByText('Maintenance scheduled.')).toBeVisible();
    await tab('Availability');
    await expect(nights.first()).toContainText('4 free');
    await expect(nights.nth(1)).toContainText('1 blocked');
    await expect(nights.nth(2)).toContainText('5 free');
    await expect(grid.locator('dl')).toContainText('Sellable4');
    await tab('Maintenance');
    await button(page,'Manage').first().click();
    await schedule();
    await expect(panel.getByRole('alert')).toContainText(start);
    await expect(panel.locator('article')).toHaveCount(1);
    if (process.env.STAYINN_MAINTENANCE_RESTART==='1') {
      execFileSync('docker',['restart','stayinn-catalog-backend-1'],{timeout:60000});
      await expect.poll(async ()=>(await page.request.get('/v3/api-docs')).status(),{timeout:180000}).toBe(200);
    }
    await page.reload();
    await tab('Availability');
    await nights.first().click();
    await expect(nights.first()).toContainText('4 free');
    await tab('Maintenance');
    await button(page,'Manage').first().click();
    await expect(panel.getByText('Paint the balcony')).toBeVisible();
    page.once('dialog',dialog=>dialog.dismiss());
    await button(page,'Release block').click();
    await expect(panel.getByText('Paint the balcony')).toBeVisible();
    page.once('dialog',dialog=>dialog.accept());
    await button(page,'Release block').click();
    await expect(page.getByText('Maintenance released.')).toBeVisible();
    await expect(panel.getByText('Released',{exact:true})).toBeVisible();
    await tab('Availability');
    await expect(nights.first()).toContainText('5 free');
    await expect(nights.nth(1)).toContainText('0 blocked');
    await fits(page);
  });
  await test.step('TC-US04-03 Friday override, range replacement and base restoration',async()=>{
    const nights=page.locator('availability-grid').getByRole('row').filter({hasText:'Suite'}).getByRole('button');
    await page.getByRole('link',{name:'Pricing',exact:true}).click();
    const panel=page.locator('nightly-rates');
    const today=new Date(await panel.getByLabel('Rate start date').inputValue()+'T00:00:00Z');
    const index=(5-today.getUTCDay()+7)%7;
    const friday=nights.nth(index),saturday=nights.nth(index+1),sunday=nights.nth(index+2);
    const end=new Date(today.getTime()+(index+2)*86400000).toISOString().slice(0,10);
    await friday.click();
    await expect(friday).toContainText('4500.50');
    await panel.getByLabel('Nightly price').fill('5300.25');
    await button(page,'Preview rate').click();
    await button(page,'Save rate').click();
    await expect(friday).toContainText('5300.25');
    await expect(friday).toContainText('Override');
    await expect(saturday).toContainText('4500.50');
    await panel.getByLabel('Rate end date').fill(end);
    await panel.getByLabel('Nightly price').fill('6100');
    await button(page,'Preview rate').click();
    await expect(panel.locator('section')).toContainText('Override ₹5300.25');
    await expect(panel.locator('section')).toContainText('Base ₹4500.50');
    await fits(page);
    await button(page,'Cancel preview').click();
    await expect(friday).toContainText('5300.25');
    await button(page,'Preview rate').click();
    await button(page,'Confirm replacement').click();
    await expect(saturday).toContainText('6100.00');
    if (process.env.STAYINN_RATE_RESTART==='1') {
      execFileSync('docker',['restart','stayinn-catalog-backend-1'],{timeout:60000});
      await expect.poll(async ()=>(await page.request.get('/v3/api-docs')).status(),{timeout:180000}).toBe(200);
    }
    await page.reload();
    await friday.click();
    await expect(friday).toContainText('6100.00');
    await expect(sunday).toContainText('4500.50');
    await panel.getByLabel('Rate end date').fill(end);
    await button(page,'Preview removal').click();
    await button(page,'Confirm removal').click();
    await expect(page.getByText('Overrides removed.')).toBeVisible();
    for (const night of [friday,saturday]) {
      await expect(night).toContainText('4500.50');
      await expect(night).not.toContainText('Override');
      await expect(night).toHaveAccessibleName(/5 free/);
    }
  });
  await test.step('TC-US05-01 Compare a mixed stay, restore filters and refresh availability',async()=>{
    await page.getByRole('link',{name:'Rooms & room types',exact:true}).click();
    await button(page,'Physical rooms').click();
    await fill('Search room number','d-007');
    await button(page,'Edit room D-007').click();
    await page.getByLabel('Active room',{exact:true}).check();
    page.once('dialog',d=>d.accept());
    await button(page,'Save room').click();
    await expect(page.locator('physical-rooms article').filter({hasText:'D-007'})).toContainText('Active');
    const guest=await browser.newPage({baseURL:'https://localhost:8444'});
    await guest.goto('/');
    await guest.getByLabel('Destination').fill(city.toUpperCase());
    await guest.getByRole('option',{name:city+', Goa'}).click();
    const start=new Date((await guest.getByLabel('Check-in').inputValue())+'T00:00:00Z');
    start.setUTCDate(start.getUTCDate()+7+(8-start.getUTCDay())%7);
    await guest.getByLabel('Check-in').fill(start.toISOString().slice(0,10));
    await guest.locator('stay-search summary').click();
    await button(guest,'Add room').click();
    const secondRoom=guest.getByRole('group',{name:'Room 2',exact:true});
    await secondRoom.getByLabel('Adults').fill('0');
    await secondRoom.getByLabel('Children').fill('1');
    await expect(guest.locator('stay-search summary')).toContainText('2 rooms · 3 guests');
    await button(guest,'Search hotels').click();
    const card=guest.locator('article').filter({has:guest.getByRole('heading',{name,exact:true})});
    await expect(card).toContainText('Standard');
    await expect(card).toContainText('Suite');
    await expect(card).toContainText('7,364.66');
    await expect(card).toContainText('789.07');
    await expect.poll(()=>card.locator('img').evaluate((img:HTMLImageElement)=>img.naturalWidth)).toBeGreaterThan(0);
    await fits(guest);
    await guest.getByLabel('Sort by').selectOption('rating,desc');
    await guest.getByLabel('Maximum total').fill('7364.66');
    await expect(guest).toHaveURL(/maxPrice=7364.66/);
    const shared=guest.url();
    expect(new URL(shared).searchParams.getAll('room')).toEqual(['2,0','0,1']);
    await guest.reload();
    await expect(guest.getByLabel('Destination')).toHaveValue(city+', Goa');
    await expect(guest.getByLabel('Sort by')).toHaveValue('rating,desc');
    await expect(card).toContainText('New');
    await guest.setViewportSize({width:360,height:850});
    await button(guest,'Filters (1)').click();
    await guest.getByRole('dialog').getByLabel('Minimum rating').selectOption('4');
    await button(guest,'Apply filters').click();
    await expect(guest.getByText(/No matching stays/)).toBeVisible();
    await guest.goBack();
    await expect(guest).toHaveURL(shared);
    await expect(card).toContainText('7,364.66');
    await test.step('TC-US05-02 Inspect the gallery and select the last Standard manually',async()=>{
      await guest.getByRole('link',{name:'View details'}).click();
      await expect(guest.getByText('No guest reviews yet.')).toBeVisible();
      await expect(guest.locator('aside#summary')).toContainText('Choose a room');
      const enlarge=guest.getByRole('button',{name:/Enlarge .* photo/}).first();
      await enlarge.click();
      await expect(guest.getByRole('dialog')).toBeVisible();
      await guest.keyboard.press('Escape');
      await button(guest,'Select Standard for room 1').click();
      await expect(button(guest,'Remove Standard for room 1')).toBeVisible();
      await expect(button(guest,'Select Standard for room 2')).toHaveCount(0);
      await button(guest,'Select Suite for room 2').click();
      await expect(guest.locator('#summary')).toContainText('7,364.66');
      await guest.locator('#summary summary').first().click();
      await expect(guest.locator('#summary details').first()).toContainText('2,075.09');
      await fits(guest);
      await guest.locator('stay-picker').getByLabel('Adults').first().fill('9');
      await expect(guest.locator('stay-picker [role=alert]')).toContainText('Sold out');
      await expect(guest.locator('#summary')).not.toContainText('7,364.66');
      await guest.getByRole('link',{name:'Back to results'}).click();
      await expect(card).toContainText('7,364.66');
      await guest.setViewportSize({width:360,height:850});
    });
    await button(page,'Edit room D-007').click();
    await page.getByLabel('Active room',{exact:true}).uncheck();
    page.once('dialog',d=>d.accept());
    await button(page,'Save room').click();
    await expect(page.locator('physical-rooms article').filter({hasText:'D-007'})).toContainText('Inactive');
    await guest.reload();
    await expect(guest.getByText(/No matching stays/)).toBeVisible();
    await button(guest,'Filters (1)').click();
    await guest.getByRole('dialog').getByText('Clear filters').click();
    await expect(card).toContainText('10,081.12');
    await guest.close();
  });
  await visitor.dispose();
  await admin.close();
});

test('TC-US05-02 Restore an exact stay after registration and password login',async({browser,request})=>{
  test.skip(process.env.STAYINN_HOTEL_TEST!=='1','Use the isolated hotel journey data.');
  test.setTimeout(180000);
  // The preceding hotel journey leaves five Suites available in its unique destination.
  const cities=await (await request.get('/api/v1/cities?search=Bay%20City&size=50')).json();
  const start=new Date(Date.now()+14*86400000);
  const date=(offset:number)=>new Date(start.getTime()+offset*86400000).toISOString().slice(0,10);
  const checkIn=date(0),checkOut=date(2);
  let hotel='';
  let search='';
  for(const city of cities.items.sort((a:any,b:any)=>b.createdAt.localeCompare(a.createdAt))){
    const params=new URLSearchParams({cityId:city.id,checkIn,checkOut});
    params.append('room','2,0');
    params.append('room','0,1');
    const response=await request.get('/api/v1/hotels?'+params);
    const card=(await response.json()).items?.find((item:any)=>item.recommendation.every((r:any)=>r.name==='Suite'));
    if(card){
      hotel=card.hotelId;
      search=params.toString();
      break;
    }
  }
  expect(hotel).toBeTruthy();
  const email=randomUUID()+'@example.test',password=randomUUID()+'Aa1!';
  const availability='/api/v1/hotels/'+hotel+'/availability?'+search;
  const before=await (await request.get(availability)).json();
  for(const register of [true,false]) {
    const guest=await browser.newPage({baseURL:'https://localhost:8444'});
    const button=(name:string)=>guest.getByRole('button',{name,exact:true});
    let submissions=0;
    guest.on('request',req=>{
      if(req.method()==='POST' && new URL(req.url()).pathname==='/api/v1/bookings') submissions++;
    });
    await guest.goto('/hotels/'+hotel+'?'+search);
    await button('Select Suite for room 1').click();
    await expect(button('Remove Suite for room 1')).toBeVisible();
    await button('Select Suite for room 2').click();
    const summary=guest.locator('#summary');
    await expect(summary).toContainText('Stay total');
    const total=await summary.locator('.total h3').innerText();
    await guest.getByLabel('Check-out',{exact:true}).fill(date(3));
    await expect(summary).toContainText(new Intl.DateTimeFormat('en-IN',{day:'numeric',month:'short',year:'numeric',timeZone:'UTC'}).format(new Date(date(3))));
    await expect(summary.locator('.total h3')).not.toHaveText(total);
    await guest.getByLabel('Check-out',{exact:true}).fill(checkOut);
    await expect(summary.locator('.total h3')).toHaveText(total);
    await button(register?'Register to continue':'Sign in to continue').click();
    await guest.getByLabel('Email address').fill(email);
    await guest.locator('#password').fill(password);
    if(register){
      await guest.getByLabel('Full name').fill('Review Guest');
      await guest.getByLabel('Mobile number').fill('0123456789');
      await guest.getByLabel('Confirm password').fill(password);
      await button('Send verification code').click();
      let code='';
      await expect.poll(async()=>{
        const mail='http://localhost:8026/api/v1';
        const result=await guest.request.get(mail+'/search',{params:{query:'to:'+email}});
        const item=(await result.json()).messages[0];
        if(!item) return false;
        const message=await (await guest.request.get(mail+'/message/'+item.ID)).json();
        code=message.Text.match(/\b[0-9]{6}\b/)?.[0]??'';
        return code.length===6;
      },{timeout:45000}).toBe(true);
      await guest.getByLabel('Verification code',{exact:true}).fill(code);
      await button('Verify and create account').click();
    } else {
      await button('Sign in').click();
    }
    await expect(summary).toContainText('Review your stay');
    await expect(summary).toContainText('Room 2 · Suite');
    const second=summary.locator('article').filter({hasText:'Room 2 · Suite'});
    await expect(second.getByText('1 child',{exact:true})).toBeVisible();
    await expect(summary.locator('.total h3')).toHaveText(total);
    await expect(button('Continue to checkout')).toBeVisible();
    expect(submissions).toBe(0);
    expect(await guest.evaluate(()=>sessionStorage.getItem('stayinn.pendingStay'))).toBeNull();
    await button('Recheck price').click();
    await expect(summary).toContainText('Review your stay');
    await guest.close();
  }
  expect(await (await request.get(availability)).json()).toEqual(before);
});
