const stayDate=(day:string)=>new Intl.DateTimeFormat('en-IN',{day:'numeric',month:'short',year:'numeric',timeZone:'UTC'}).format(new Date(day));
const amountLabel=(amount:string)=>Number(amount).toLocaleString('en-IN',{minimumFractionDigits:2,maximumFractionDigits:2});
import { expect as baseExpect, test, Browser, Page, APIRequestContext } from '@playwright/test';
import { randomUUID } from 'node:crypto';

const expect=baseExpect.configure({timeout:20000});
test.use({baseURL:'https://localhost:8444',actionTimeout:20000});

async function review(browser:Browser,request:APIRequestContext,free:boolean,leadDays=14){
  const cities=await (await request.get('/api/v1/cities?search=Bay%20City&size=50')).json();
  const start=new Date(Date.now()+leadDays*86400000);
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
  const guest=await browser.newPage({baseURL:'https://localhost:8444'});
  const button=(name:string)=>guest.getByRole('button',{name,exact:true});
  await guest.goto('/hotels/'+hotel+'?'+search);
  await button('Select Suite for room 1').click();
  await expect(button('Remove Suite for room 1')).toBeVisible();
  await button('Select Suite for room 2').click();
  const summary=guest.locator('#summary');
  await expect(summary).toContainText('Stay total');
  const total=await summary.locator('.total h3').innerText();
  await button('Register to continue').click();
  await guest.getByLabel('Email address').fill(email);
  await guest.locator('#password').fill(password);
  await guest.getByLabel('Full name').fill('Review Guest');
  await guest.getByLabel('Mobile number').fill('0123456789');
  await guest.getByLabel('Confirm password').fill(password);
  await button('Send verification code').click();
  let otp='';
  await expect.poll(async()=>{
    const mail='http://localhost:8026/api/v1';
    const result=await guest.request.get(mail+'/search',{params:{query:'to:'+email}});
    const item=(await result.json()).messages[0];
    if(!item) return false;
    const message=await (await guest.request.get(mail+'/message/'+item.ID)).json();
    otp=message.Text.match(/\b[0-9]{6}\b/)?.[0]??'';
    return otp.length===6;
  },{timeout:45000}).toBe(true);
  await guest.getByLabel('Verification code',{exact:true}).fill(otp);
  await button('Verify and create account').click();
  await expect(summary).toContainText('Review your stay');
  await expect(summary.locator('.total h3')).toHaveText(total);
  const admin=await browser.newPage({baseURL:'https://localhost:8444'});
  await admin.goto('/login');
  await admin.getByLabel('Email address').fill('admin@example.test');
  await admin.locator('#password').fill(process.env.TEST_ADMIN_PASSWORD!);
  await admin.getByRole('button',{name:'Sign in',exact:true}).click();
  await admin.getByRole('link',{name:'Coupons',exact:true}).click();
  const code='SAVE_'+randomUUID().slice(0,8).toUpperCase();
  const dialog=admin.getByRole('dialog');
  const click=async(name:string)=>admin.getByRole('button',{name,exact:true}).click();
  await click('Create coupon');
  await dialog.getByLabel('Coupon code').fill(code);
  if(free){
    await dialog.getByLabel('Amount (₹)').fill('9999999');
  } else {
    await dialog.getByLabel('Discount type').selectOption('PERCENT');
    await dialog.getByLabel('Percentage (%)').fill('20');
    await dialog.getByLabel('Maximum discount').fill('500');
  }
  await dialog.getByLabel('Minimum nights').fill('2');
  await dialog.getByLabel('Total uses').fill('1');
  await dialog.getByLabel('Activate on creation').check();
  await click('Save coupon');
  await expect(dialog).toBeHidden();
  await admin.getByLabel('Search by code').fill(code);
  await click('Search');
  const row=admin.locator('tbody tr').filter({hasText:code});
  await expect(row).toContainText('0 used');
  const input=guest.getByLabel('Coupon code');
  return {guest,admin,button,click,dialog,row,summary,input,code,total,date,before,availability,email};
}

test('TC-US06-01 Admin manages offers and Guest previews without a hold',async({browser,request})=>{
  test.skip(!process.env.TEST_ADMIN_PASSWORD || process.env.STAYINN_COUPON_TEST!=='1',
    'Use the isolated development stack with an existing Bay City hotel and two available Suites.');
  test.setTimeout(180000);
  const {guest,admin,button,click,dialog,row,summary,input,code,total,date,before,availability}=await review(browser,request,false);
  await input.fill(code.toLowerCase());
  await button('Apply coupon').click();
  await expect(summary).toContainText('₹500.00 off before GST');
  await expect(summary.locator('.total h3')).not.toHaveText(total);
  await summary.locator('details summary').first().click();
  await expect(summary.getByText('Discount',{exact:true}).first()).toBeVisible();
  for(const width of [360,768,1440]){
    for(const p of [admin,guest]){
      await p.setViewportSize({width,height:850});
      await expect.poll(()=>p.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    }
  }
  await button('Remove coupon').click();
  await expect(summary.locator('.total h3')).toHaveText(total);
  await row.getByText('Edit',{exact:true}).click();
  await dialog.getByLabel('Discount type').selectOption('FLAT');
  await dialog.getByLabel('Amount (₹)').fill('9999999');
  await click('Save coupon');
  await expect(row).toContainText('9999999.00 off');
  await input.fill(code);
  await button('Apply coupon').click();
  await expect(summary.locator('.total h3')).toContainText('₹0.00');
  await expect(summary).toContainText('Includes ₹0.00 GST');
  await row.getByText('Deactivate',{exact:true}).click();
  await click('Confirm');
  await expect(row).toContainText('Inactive');
  await button('Apply coupon').click();
  await expect(summary).toContainText('unknown or inactive');
  await expect(summary.locator('.total h3')).toHaveText(total);
  await admin.reload();
  await admin.getByLabel('Search by code').fill(code);
  await click('Search');
  await expect(row).toContainText('0 used · 0 reserved');
  await row.getByText('Activate',{exact:true}).click();
  await click('Confirm');
  await expect(row.getByText('Active',{exact:true})).toBeVisible();
  await guest.getByLabel('Check-out',{exact:true}).fill(date(1));
  await expect(summary).toContainText(stayDate(date(1)));
  await button('Continue to review').click();
  await expect(summary).toContainText('Room 2 · Suite');
  await input.fill(code);
  await button('Apply coupon').click();
  await expect(summary).toContainText('Stay at least 2 nights');
  await admin.close();
  await guest.close();
  expect(await (await request.get(availability)).json()).toEqual(before);
});

test('TC-US06-02 Book, reload and cancel desk and zero-due stays',async({browser,request})=>{
  test.skip(!process.env.TEST_ADMIN_PASSWORD || process.env.STAYINN_BOOKING_TEST!=='1',
    'Use the existing isolated hotel and test Admin.');
  test.setTimeout(240000);
  const {guest,admin,button,click,dialog,row,summary,code,date,before,availability,email}=await review(browser,request,true);
  const stayUrl=guest.url();
  const confirm=async(free:boolean)=>{
    await button('Continue to checkout').click();
    const checkout=guest.getByRole('dialog');
    await expect(checkout.getByLabel('Account email')).toHaveValue(email);
    await expect(checkout.getByLabel('Primary guest')).toHaveValue('Review Guest');
    await expect(checkout).toContainText(free?'Nothing to pay':'Pay at Hotel');
    await checkout.getByLabel('Additional guest names').fill('Guest Two');
    await checkout.getByLabel('Special requests').fill('Quiet room');
    await checkout.getByLabel('I accept').check();
    await checkout.getByRole('button',{name:'Confirm booking'}).click();
    await expect(guest.getByRole('heading',{name:'Booking confirmed'})).toBeVisible();
    await expect(guest.getByText('Quiet room')).toBeVisible();
    await expect(guest.getByText('Additional guests · Guest Two')).toBeVisible();
    const reference=await guest.locator('main strong').filter({hasText:/STY-/}).first().innerText();
    expect(reference).toMatch(/^STY-[A-Z0-9]{10}$/);
    await guest.reload();
    await expect(guest.getByText(reference,{exact:true})).toBeVisible();
    if(free) await expect(guest.getByText('Amount due ₹0.00')).toBeVisible();
    await guest.getByRole('link',{name:'My Trips',exact:true}).click();
    await expect(guest.locator('article').filter({hasText:reference})).toBeVisible();
    await guest.getByRole('link',{name:'Manage booking'}).click();
    if(!free){
      await button('Change dates').click();
      const move=guest.getByRole('dialog');
      await move.getByLabel('New check-in').fill(date(1));
      await expect(move.getByLabel('New check-out')).toHaveValue(date(3));
      await expect(move.getByLabel('New check-out')).toHaveAttribute('readonly','');
      await button('Review change').click();
      await expect(move).toContainText('due on arrival');
      await expect(button('Confirm date change')).toBeDisabled();
      await move.getByLabel('I accept').check();
      await button('Confirm date change').click();
      await expect(guest.getByText(/Your dates have been updated\./)).toBeVisible();
      await guest.reload();
      await expect(guest.getByText('Check-in '+stayDate(date(1)),{exact:false})).toBeVisible();
      await expect(button('Change dates')).toHaveCount(0);
    }
    await button('Cancel booking').click();
    const cancel=guest.getByRole('dialog');
    await expect(cancel).toContainText('Refund ₹0.00');
    await expect(cancel).toContainText('Amount due ₹0.00');
    await expect(button('Confirm cancellation')).toBeDisabled();
    await cancel.getByLabel('I accept').check();
    await button('Confirm cancellation').click();
    await expect(guest.getByRole('heading',{name:'Booking cancelled'})).toBeVisible();
    await guest.getByRole('link',{name:/← My Trips/}).click();
    await expect(guest.locator('article').filter({hasText:reference})).toContainText('Cancelled');
    for(const width of [360,768,1440]){
      await guest.setViewportSize({width,height:850});
      await expect.poll(()=>guest.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    }
  };
  await confirm(false);
  await guest.goto(stayUrl);
  await button('Select Suite for room 1').click();
  await expect(button('Remove Suite for room 1')).toBeVisible();
  await button('Select Suite for room 2').click();
  await guest.getByLabel('Check-out',{exact:true}).fill(date(4));
  await expect(summary).toContainText(stayDate(date(4)));
  await button('Continue to review').click();
  await expect(button('Continue to checkout')).toBeVisible();
  await guest.getByLabel('Coupon code').fill(code);
  await button('Apply coupon').click();
  await expect(summary.locator('.total h3')).toHaveText('Stay total ₹0.00');
  await confirm(true);
  await click('Search');
  await expect(row).toContainText('1 used · 0 reserved');
  await row.getByText('Edit',{exact:true}).click();
  await expect(dialog.getByLabel('Amount (₹)')).toBeDisabled();
  await dialog.getByRole('button',{name:'Cancel'}).click();
  await admin.close();
  await guest.close();
  expect(await (await request.get(availability)).json()).toEqual(before);
});

test('TC-US07-01 reload an online hold and cancel at zero charge',async({browser,request})=>{
  test.skip(process.env['STAYINN_PAYMENT_TEST']!=='1','Requires isolated hotel and local test credentials');
  test.setTimeout(240000);
  const {guest,admin,button,before,availability}=await review(browser,request,false);
  await button('Continue to checkout').click();
  const checkout=guest.getByRole('dialog');
  await checkout.getByLabel('Pay online').check();
  await checkout.getByLabel('I accept').check();
  await button('Continue to payment').click();
  await expect(guest.getByRole('timer')).toBeVisible();
  const reference=await guest.locator('main strong').filter({hasText:/STY-/}).first().innerText();
  await guest.reload();
  await expect(guest.getByText(reference,{exact:true})).toBeVisible();
  await expect(guest.getByRole('timer')).toHaveText(/\d+:\d\d/);
  for(const width of [360,768,1440]){
    await guest.setViewportSize({width,height:850});
    await expect.poll(()=>guest.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  if(process.env['STAYINN_RAZORPAY_TEST']==='1'){
    try {
      const pending=guest.waitForResponse(r=>r.url().endsWith('/payment-attempts'));
      await guest.getByRole('button',{name:/^Pay /}).click();
      const response=await pending;
      expect.soft(response.status()).toBe(200);
      if(response.ok()){
        const order=await response.json();
        expect.soft(order.keyId.startsWith('rzp_test_')).toBeTruthy();
        await expect.soft(guest.locator('iframe.razorpay-checkout-frame')).toBeVisible();
      }
    } finally {
      await guest.reload();
    }
  }
  await button('Cancel booking').click();
  const cancel=guest.getByRole('dialog');
  await expect(cancel).toContainText('Amount due ₹0.00');
  await cancel.getByLabel('I accept').check();
  await button('Confirm cancellation').click();
  await expect(guest.getByRole('heading',{name:'Booking cancelled'})).toBeVisible();
  await admin.close();
  await guest.close();
  expect(await (await request.get(availability)).json()).toEqual(before);
});

test('TC-US07-01 TC-US07-02 capture a test payment and refund a paid cancellation',async({browser,request})=>{
  test.skip(process.env['STAYINN_CAPTURE_TEST']!=='1','Requires Razorpay test mode and the isolated fixture');
  const recover=process.env['STAYINN_RECONCILE_TEST']==='1';
  test.setTimeout(480000);
  const {guest,admin,button,before,availability}=await review(browser,request,false,recover?45:14);
  await button('Continue to checkout').click();
  const checkout=guest.getByRole('dialog');
  await checkout.getByLabel('Pay online').check();
  await checkout.getByLabel('I accept').check();
  await button('Continue to payment').click();
  await expect(guest.getByRole('timer')).toBeVisible();
  const path=new URL(guest.url()).pathname;
  const pending=guest.waitForResponse(r=>r.url().endsWith('/payment-attempts'));
  let confirmed=false;
  let paid='';
  try {
    await guest.getByRole('button',{name:/^Pay /}).click();
    const order=await (await pending).json();
    expect(order.keyId?.startsWith('rzp_test_')).toBe(true);
    const bank=await testBank(guest);
    if(recover){
      // Simulate closing checkout before evidence reaches StayInn, then reopen My Trips.
      await guest.route('**/payment-attempts/*/verify',route=>route.abort());
      const interrupted=guest.waitForEvent('requestfailed',r=>r.url().endsWith('/verify'));
      await bank.getByText('Success',{exact:true}).click();
      await interrupted;
      await expect.poll(async()=>{
        const response=await guest.request.get('/api/v1/bookings/'+path.split('/').pop());
        return (await response.json()).state;
      },{timeout:345000,intervals:[5000,10000]}).toBe('CONFIRMED');
      await guest.goto(path);
    } else {
      const verified=guest.waitForResponse(r=>r.url().endsWith('/verify'),{timeout:45000});
      await bank.getByText('Success',{exact:true}).click();
      expect((await verified).status()).toBe(200);
    }
    await expect(guest.getByRole('heading',{name:'Booking confirmed'})).toBeVisible({timeout:45000});
    await expect(guest.getByText(/Paid/)).toBeVisible();
    const entry=(await (await guest.request.get('/api/v1/bookings/'+path.split('/').pop()+'/payments')).json())[0];
    paid=entry.amount;
    expect(entry.applied).toBe(true);
    confirmed=true;
  } finally {
    if(!recover||!confirmed){
      await guest.goto(path);
      await button('Cancel booking').click();
      const cancel=guest.getByRole('dialog');
      if(confirmed){
        await expect(cancel).toContainText('Refund ₹'+amountLabel(paid));
        await expect(cancel.getByRole('list',{name:'Refund allocation'})).toContainText('₹'+amountLabel(paid));
        await expect(cancel).toContainText('Refunded or being processed ₹0.00');
        await guest.setViewportSize({width:360,height:740});
        await expect.poll(()=>cancel.evaluate(el=>el.scrollWidth<=el.clientWidth)).toBe(true);
        // Exercise the stale-response UI once. PostgreSQL tests cross the real policy cutoff.
        await guest.route('**/bookings/*/cancel',route=>route.fulfill({status:409,
          json:{code:'PREVIEW_STALE',detail:'Please review the new settlement.'}}),{times:1});
        await cancel.getByLabel('I accept').check();
        await button('Confirm cancellation').click();
        await expect(cancel.getByRole('alert')).toContainText('review');
        await button('Check charges again').click();
        await expect(cancel.getByLabel('I accept')).not.toBeChecked();
        await expect(button('Confirm cancellation')).toBeDisabled();
      }
      await cancel.getByLabel('I accept').check();
      await button('Confirm cancellation').click();
      await expect(guest.getByRole('heading',{name:'Booking cancelled'})).toBeVisible();
    }
  }
  if(recover){
    // Preserve the isolated confirmed stay for the restart check.
    await admin.close();
    await guest.close();
    return;
  }
  const history='/api/v1/bookings/'+path.split('/').pop()+'/payments';
  await expect.poll(async()=>{
    const response=await guest.request.get(history);
    const entries=await response.json();
    return entries.length===1 && entries[0].refunds.length===1 &&
      entries[0].refunds[0].amount===paid && entries[0].refunds[0].status;
  },{timeout:360000,intervals:[1000,2000,5000,10000]}).toBe('PROCESSED');
  await guest.reload();
  await expect(guest.getByText(/Refund .*Completed/)).toBeVisible();
  await expect(guest.locator('.payment')).toHaveCount(1);
  await expect(guest.locator('.portion')).toHaveCount(1);
  await expect(guest.locator('.settlement dd')).toHaveText(['₹'+amountLabel(paid),'₹'+amountLabel(paid),'₹'+amountLabel(paid)]);
  await expect(guest.getByText('Charge for this stay ₹0.00')).toBeVisible();
  await admin.close();
  await guest.close();
  expect(await (await request.get(availability)).json()).toEqual(before);
});

async function testBank(guest:Page){
    const frame=guest.frameLocator('iframe.razorpay-checkout-frame');
    await expect(frame.locator('body')).toBeVisible();
    await frame.getByPlaceholder('Mobile number').pressSequentially('9000090000',{delay:90});
    const next=frame.getByRole('button',{name:'Continue',exact:true});
    if(await next.isVisible()) await next.click();
    await frame.getByText('Netbanking',{exact:true}).first().click();
    await frame.getByPlaceholder('Search for Banks').fill('Yes');
    const popup=guest.waitForEvent('popup',{timeout:20000});
    await frame.getByText('Yes Bank',{exact:true}).first().click();
    const bank=await popup;
    await bank.waitForURL(/https:\/\/[^/]*razorpay\.com\//,{waitUntil:'domcontentloaded'});
    const url=new URL(bank.url());
    expect(url.protocol).toBe('https:');
    expect(url.hostname).toMatch(/(^|\.)razorpay\.com$/);
    return bank;
}

test('TC-US07-03 resume a move and settle both test receipts',async({browser,request})=>{
  test.skip(process.env['STAYINN_MOVE_TEST']!=='1','Requires isolated Razorpay Test Mode');
  test.setTimeout(600000);
  // Monday to Wednesday at standard rates, then Friday to Sunday at weekend rates.
  const lead=21+(8-new Date().getUTCDay())%7;
  const {guest,admin,button,date,before,availability}=await review(browser,request,false,lead);
  await button('Continue to checkout').click();
  const dialog=guest.getByRole('dialog');
  await dialog.getByLabel('Pay online').check();
  await dialog.getByLabel('I accept').check();
  await button('Continue to payment').click();
  await expect(guest.getByRole('timer')).toBeVisible();
  const path=new URL(guest.url()).pathname;
  const api='/api/v1/bookings/'+path.split('/').pop();
  const pay=async()=>{
    const pending=guest.waitForResponse(r=>r.url().includes('/payment-attempts')&&!r.url().endsWith('/verify'));
    await guest.getByRole('button',{name:/^Pay /}).click();
    const order=await (await pending).json();
    expect(order.keyId?.startsWith('rzp_test_')).toBe(true);
    const bank=await testBank(guest);
    const verified=guest.waitForResponse(r=>r.url().endsWith('/verify'),{timeout:45000});
    await bank.getByText('Success',{exact:true}).click();
    expect((await verified).status()).toBe(200);
    return order.amountPaise;
  };
  const original=await pay();
  await button('Change dates').click();
  await dialog.getByLabel('New check-in').fill(date(4));
  await button('Review change').click();
  await dialog.getByLabel('I accept').check();
  await button('Continue to payment').click();
  await expect(guest.getByText('Your original dates are still confirmed.')).toBeVisible();
  await guest.reload();
  await expect(guest.getByText('Check-in '+stayDate(date(0)),{exact:false})).toBeVisible();
  await expect(guest.getByText('Proposed stay '+stayDate(date(4)),{exact:false})).toBeVisible();
  const topUp=await pay();
  await expect(guest.getByText(/Your dates have been updated\./)).toBeVisible();
  const trip=await (await guest.request.get(api)).json();
  expect(trip.checkIn).toBe(date(4));
  expect(Math.round(Number(trip.totalPrice)*100)).toBe(original+topUp);
  await button('Cancel booking').click();
  await expect(dialog.getByRole('listitem')).toHaveCount(2);
  await dialog.getByLabel('I accept').check();
  await button('Confirm cancellation').click();
  await expect(guest.getByRole('heading',{name:'Booking cancelled'})).toBeVisible();
  await expect.poll(async()=>{
    const entries=await (await guest.request.get(api+'/payments')).json();
    return entries.filter((e:any)=>e.applied && e.refunds.length===1 &&
      e.refunds[0].amount===e.amount && e.refunds[0].status==='PROCESSED').length;
  },{timeout:380000,intervals:[2000,5000,10000]}).toBe(2);
  expect(await (await request.get(availability)).json()).toEqual(before);
  await guest.close();
  await admin.close();
});
