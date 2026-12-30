import { expect as baseExpect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';

const expect=baseExpect.configure({timeout:20000});
test.use({baseURL:'https://localhost:8444',actionTimeout:20000});

test('TC-US06-01 Admin manages offers and Guest previews without a hold',async({browser,request})=>{
  test.skip(!process.env.TEST_ADMIN_PASSWORD || process.env.STAYINN_COUPON_TEST!=='1',
    'Use the isolated development stack with an existing Bay City hotel and two available Suites.');
  test.setTimeout(180000);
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
  await dialog.getByLabel('Discount type').selectOption('PERCENT');
  await dialog.getByLabel('Percentage (%)').fill('20');
  await dialog.getByLabel('Maximum discount').fill('500');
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
  await expect(summary).toContainText(date(1));
  await button('Continue to review').click();
  await expect(summary).toContainText('Room 2 · Suite');
  await input.fill(code);
  await button('Apply coupon').click();
  await expect(summary).toContainText('Stay at least 2 nights');
  await admin.close();
  await guest.close();
  expect(await (await request.get(availability)).json()).toEqual(before);
});
