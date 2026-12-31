import { expect, Page, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { execFileSync } from 'node:child_process';

test.use({baseURL:'https://localhost:8443'});

test('TC-US03-01 Partner correction, independent approval and fresh sign-in',async ({page,browser})=>{
  test.skip(!process.env.TEST_ADMIN_PASSWORD,'Use the local development Admin fixture.');
  test.setTimeout(330000);
  const admin=await browser.newPage({baseURL:'https://localhost:8443'});
  const email=randomUUID()+'@example.test';
  const password=randomUUID()+'Aa1!';
  const button=(p:Page,name:string)=>p.getByRole('button',{name,exact:true});
  const signIn=async(p:Page,address:string,secret:string)=>{
    await p.goto('/login');
    await p.getByLabel('Email address').fill(address);
    await p.locator('#password').fill(secret);
    const signedIn=p.waitForResponse(r=>r.url().endsWith('/api/v1/sessions/password'));
    await button(p,'Sign in').click();
    expect((await signedIn).status()).toBe(200);
  };
  const mail=async(subject:string)=>{
    let id='';
    await expect.poll(async()=>{
      const res=await page.request.get('http://localhost:8025/api/v1/search',{params:{query:'to:'+email}});
      id=(await res.json()).messages.find((m:any)=>m.Subject.includes(subject))?.ID;
      return !!id;
    },{timeout:45000}).toBe(true);
    return (await (await page.request.get('http://localhost:8025/api/v1/message/'+id)).json()).Text as string;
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
  await expect(page.getByRole('button',{name:/Notifications,/})).toHaveCount(0);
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
  await button(admin,'Reject').click();
  await admin.keyboard.press('Escape');
  await expect(admin.getByRole('dialog')).toBeHidden();
  await button(admin,'Reject').click();
  await button(admin,'Confirm rejection').click();
  await expect(admin.getByRole('dialog')).toBeVisible();
  await admin.getByLabel('Reason for rejection').fill('Provide the full business name');
  await button(admin,'Confirm rejection').click();
  await expect(admin.getByText('Application rejected.')).toBeVisible();
  await button(page,'Refresh status').click();
  await expect(page.getByText('Provide the full business name')).toBeVisible();
  await fits(page);
  await page.getByLabel('Business name').fill('Lake View Hospitality');
  await button(page,'Resubmit application').click();
  await expect(page.getByText('Awaiting approval')).toBeVisible();
  if (process.env.STAYINN_RESTART_CHECK==='1') {
    execFileSync('docker',['restart','stayinn-local-backend-1'],{timeout:60000});
    await expect.poll(async ()=>(await page.request.get('/v3/api-docs')).status(),{timeout:180000}).toBe(200);
  }
  await page.reload();
  await expect(page.getByText('Lake View Hospitality')).toBeVisible();
  await button(admin,'Apply filters').click();
  await button(admin,'View application').click();
  await expect(admin.getByText('Provide the full business name')).toBeVisible();
  await admin.getByRole('dialog').getByRole('button',{name:'Approve',exact:true}).click();
  await button(admin,'Confirm approval').click();
  await expect(admin.getByText('Partner approved.')).toBeVisible();
  await button(page,'Refresh status').click();
  await expect(page).toHaveURL(/\/login/);
  await signIn(page,email,password);
  await expect(page).toHaveURL('/partner/dashboard');
  await expect(page.getByText('No hotels yet')).toBeVisible();
  await fits(page);
  for (const outcome of ['submitted','rejected','resubmitted','approved'])
    await mail('Partner application '+outcome);
  await test.step('TC-US10-01 retained Partner inbox and separate Admin access',async()=>{
    const bell=page.getByRole('button',{name:'Notifications, 4 unread'});
    await expect(bell).toBeVisible({timeout:45000});
    await bell.click();
    await page.keyboard.press('Escape');
    await expect(bell).toBeFocused();
    await bell.click();
    await page.getByRole('link',{name:'View all notifications'}).click();
    await expect(page.locator('article')).toHaveCount(4);
    await fits(page);
    const approved=page.locator('article').filter({hasText:'application approved'});
    await approved.getByRole('button',{name:'Mark as read'}).click();
    await expect(page.getByText('3 unread',{exact:true})).toBeVisible();
    await button(page,'Mark all as read').click();
    await expect(page.getByText('0 unread',{exact:true})).toBeVisible();
    await page.reload();
    await expect(page.locator('article')).toHaveCount(4);
    await expect(page.getByText('0 unread',{exact:true})).toBeVisible();
    await approved.getByRole('link').click();
    await expect(page).toHaveURL('/partner/hotels');
    await admin.goto('/notifications');
    await expect(admin.locator('article').filter({hasText:'application resubmitted'}).first()).toBeVisible();
    await expect(admin.locator('article').filter({hasText:'application approved'})).toHaveCount(0);
    await fits(admin);
  });
  await admin.close();
});
