import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test.use({baseURL:'https://localhost:8443'});

test('TC-US02-04 invite, activate, deactivate and restore access',async ({page})=>{
  test.skip(!process.env.TEST_ADMIN_PASSWORD,'Opt in with the local development Admin fixture.');
  test.setTimeout(150000);
  page.setDefaultTimeout(12000);
  const member = randomUUID()+'@example.test';
  const invited = randomUUID()+'@example.test';
  const password = randomUUID()+'Aa1!';
  const button = (name:string)=>page.getByRole('button',{name,exact:true});
  const mail = async (email:string,pattern:RegExp)=>{
    let value = '';
    await expect.poll(async ()=>{
      const inbox = await page.request.get('http://localhost:8025/api/v1/search',{params:{query:'to:'+email}});
      const item = (await inbox.json()).messages[0];
      if (!item) return false;
      const message = await page.request.get('http://localhost:8025/api/v1/message/'+item.ID);
      value = (await message.json()).Text.match(pattern)?.[0] ?? '';
      return !!value;
    },{timeout:15000}).toBe(true);
    return value;
  };
  const signIn = async (email:string,secret:string)=>{
    await page.goto('/login');
    await page.getByLabel('Email address').fill(email);
    await page.locator('#password').fill(secret);
    await button('Sign in').click();
    if (email === member) {
      await expect(page).toHaveURL('/');
      await page.getByRole('link',{name:'Profile',exact:true}).click();
      await expect(page.getByText(email)).toBeVisible();
    } else {
      await expect(page).toHaveURL('/admin/dashboard');
      await expect(page.getByRole('heading',{name:'Awaiting review'})).toBeVisible();
      await expect(page.getByText('Active partners')).toBeVisible();
      await page.getByRole('link',{name:'My profile'}).click();
      await expect(page.getByText(email)).toBeVisible();
    }
  };
  const logout = async ()=>{
    await button('Sign out').click();
    await expect(page).toHaveURL('/');
  };
  await page.goto('/register');
  await page.getByLabel('Full name').fill('Administration Guest');
  await page.getByLabel('Email address').fill(member);
  await page.getByLabel('Mobile number').fill('1234567890');
  await page.locator('#password').fill(password);
  await page.getByLabel('Confirm password').fill(password);
  await button('Send verification code').click();
  await page.getByLabel('Verification code',{exact:true}).fill(await mail(member,/\b[0-9]{6}\b/));
  const verified=page.waitForResponse(r=>/\/api\/v1\/registrations\/[^/]+\/verify$/.test(r.url()));
  await button('Verify and create account').click();
  expect((await verified).status()).toBe(200);
  await expect(page).toHaveURL('/');
  await page.getByRole('link',{name:'Profile',exact:true}).click();
  await expect(page).toHaveURL('/profile');
  await expect(page.getByText('+911234567890')).toBeVisible();
  await expect(page.getByRole('link',{name:'Scheduled jobs'})).toHaveCount(0);
  await page.goto('/admin/jobs');
  await expect(page).toHaveURL('/');
  await page.goto('/admin/accounts');
  await expect(page).toHaveURL('/profile');
  await button('Deactivate account').click();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog')).toBeHidden();
  await button('Deactivate account').click();
  await page.getByLabel('Current password').fill(password);
  await button('Confirm deactivation').click();
  await expect(page.getByRole('status')).toContainText('Account deactivated');

  await signIn('admin@example.test',process.env.TEST_ADMIN_PASSWORD!);
  await expect(button('Deactivate account')).toHaveCount(0);
  await test.step('TC-US10-02 Run a normal sweep in private development',async()=>{
    await page.getByRole('link',{name:'Scheduled jobs'}).click();
    await expect(page.locator('article')).toHaveCount(7);
    for(const width of [360,768,1440]){
      await page.setViewportSize({width,height:850});
      expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    }
    const sweep=button('Run sweep for Payment holds');
    await sweep.focus();
    const response=page.waitForResponse(r=>r.url().endsWith('/scheduled-jobs/PAYMENT_HOLDS/runs'));
    await sweep.press('Enter');
    const result=await response;
    expect(result.request().postData()).toBeFalsy();
    expect(result.status()).toBe(200);
    const run=await result.json();
    expect(run.outcome).toBe('SUCCEEDED');
    await expect(page.getByText('Sweep complete')).toBeVisible();
    await expect(page.getByText('Run '+run.runId)).toBeVisible();
  });
  await page.getByRole('link',{name:'Accounts'}).click();
  await button('Admins').click();
  await expect(page.getByRole('table')).toContainText('Read-only');
  await expect(page.getByRole('table').getByRole('button',{name:/Deactivate/})).toHaveCount(0);
  await button('Invite Admin').click();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog')).toBeHidden();
  await button('Invite Admin').click();
  await page.getByLabel('Full name').fill('Invited Admin');
  await page.getByLabel('Email address').fill(invited);
  await button('Send invitation').click();
  await expect(page.getByText(/Invitation sent/)).toBeVisible();
  const url = await mail(invited,/https:\/\/localhost:8443\/activate-admin#[A-Za-z0-9_-]{43}/);
  await page.getByRole('link',{name:'Profile'}).click();
  await logout();
  const activate = async (expected:number)=>{
    await page.goto(url);
    await expect.poll(()=>new URL(page.url()).hash.length).toBe(0);
    await page.getByLabel('Mobile number').fill('0123456789');
    await page.getByLabel('New password',{exact:true}).fill(password);
    await page.getByLabel('Confirm new password').fill(password);
    const accepted=page.waitForResponse(r=>r.url().endsWith('/api/v1/admin-invitations/accept'));
    await button('Activate account').click();
    expect((await accepted).status()).toBe(expected);
  };
  await activate(204);
  await expect(page.getByRole('status')).toContainText('Admin account activated');
  await activate(400);
  await expect(page.getByText('Invitation unavailable')).toBeVisible();
  await signIn(invited,password);
  await page.getByRole('link',{name:'Accounts'}).click();
  await page.getByPlaceholder('Name or email').fill(member);
  await button('Apply filters').click();
  await expect(button('Reactivate '+member)).toBeVisible();
  for (const width of [360,768,1440]) {
    await page.setViewportSize({width,height:900});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  const restore = async ()=>{
    await button('Reactivate '+member).click();
    await button('Confirm reactivation').click();
    await expect(button('Deactivate '+member)).toBeVisible();
  };
  await restore();
  await button('Deactivate '+member).click();
  await page.getByLabel('Reason for deactivation').fill('Member request');
  await button('Confirm deactivation').click();
  await restore();
  await page.getByRole('link',{name:'Profile'}).click();
  await logout();
  await signIn(member,password);
  await logout();
});
