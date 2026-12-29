import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test.use({ baseURL: 'https://localhost:8443' });

test('TC-US02-01 and TC-US02-02 registration, password and email sign-in', async ({page}) => {
  test.setTimeout(90000);
  const email = randomUUID()+'@example.test';
  const password = randomUUID()+'Aa1!';
  await page.goto('/');
  await page.getByRole('link',{name:'Register'}).click();
  await expect(page.getByRole('heading')).toHaveText('Create your account');
  for (const width of [360,768,1440]) {
    await page.setViewportSize({width,height:900});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    await expect(page.locator('.courtyard')).toBeVisible({visible:width===1440});
  }
  const fill = async () => {
    await page.getByLabel('Full name').fill('StayInn Guest');
    await page.getByLabel('Email address').fill(email);
    await page.getByLabel('Mobile number').fill('0123456789');
    await page.locator('input#password').fill(password);
    await page.getByLabel('Confirm password').fill(password);
    await page.getByRole('button',{name:'Send verification code'}).click();
  };
  await page.getByRole('button',{name:'Send verification code'}).click();
  await expect(page.getByLabel('Full name')).toBeFocused();
  await fill();
  await expect(page.getByRole('heading')).toHaveText('Check your email',{timeout:15000});
  await expect(page.getByRole('button',{name:/Resend code/})).toBeDisabled();
  expect((await page.request.get('/api/v1/users/me')).status()).toBe(401);
  const mail = 'http://localhost:8025/api/v1';
  let code = '';
  await expect.poll(async () => {
    const response = await page.request.get(mail+'/search',{params:{query:'to:'+email}});
    const item = (await response.json()).messages[0];
    if (!item) return false;
    const message = await (await page.request.get(mail+'/message/'+item.ID)).json();
    code = message.Text.match(/\b[0-9]{6}\b/)?.[0] ?? '';
    return code.length===6;
  }).toBe(true);
  await page.getByLabel('Verification code',{exact:true}).fill(code);
  await page.getByRole('button',{name:'Verify and create account'}).click();
  await expect(page.getByText(email)).toBeVisible({timeout:10000});
  await expect(page.getByText('+910123456789')).toBeVisible();
  const cookie = (await page.context().cookies()).find(c=>c.name==='SESSION');
  expect(cookie?.secure && cookie?.httpOnly && cookie.sameSite==='Lax').toBeTruthy();
  const session = await page.request.get('/api/v1/sessions/current');
  expect(await session.json()).toMatchObject({role:'GUEST',status:'ACTIVE',idleMinutes:30});
  expect(session.headers()['cache-control']).toContain('no-store');
  await page.reload();
  await expect(page.getByText('Verified',{exact:true})).toBeVisible();
  await page.getByRole('button',{name:'Sign out'}).click();
  await expect(page).toHaveURL('/');
  await page.goto('/profile');
  await expect(page).toHaveURL('/');
  expect((await page.request.get('/api/v1/users/me')).status()).toBe(401);
  await page.goto('/register');
  await fill();
  await expect(page.getByRole('alert')).toHaveText('An account already exists with this email.');

  await test.step('Password method and private profile', async () => {
    await page.getByRole('link',{name:'Sign in',exact:true}).first().click();
    await expect(page.getByRole('tab',{name:'Password'})).toHaveAttribute('aria-selected','true');
    for (const width of [360,768,1440]) {
      await page.setViewportSize({width,height:900});
      expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
      await expect(page.locator('.room')).toBeVisible({visible:width===1440});
    }
    await page.getByLabel('Email address').fill(email);
    await page.locator('input#password').fill(randomUUID());
    await page.getByRole('button',{name:'Sign in',exact:true}).click();
    await expect(page.getByRole('alert')).toHaveText('Incorrect email or password.');
    await page.locator('input#password').fill(password);
    await page.getByRole('button',{name:'Sign in',exact:true}).click();
    await expect(page.getByText(email)).toBeVisible();
    await page.reload();
    await page.getByRole('button',{name:'Sign out'}).click();
    await expect(page).toHaveURL('/');
  });

  await test.step('One-time email code and logout', async () => {
    await page.getByRole('link',{name:'Sign in',exact:true}).click();
    await page.getByRole('tab',{name:'Password'}).press('ArrowRight');
    await expect(page.getByRole('tab',{name:'Email OTP'})).toBeFocused();
    await page.getByLabel('Email address').fill(email);
    await page.getByRole('button',{name:'Send sign-in code'}).click();
    await expect(page.getByRole('button',{name:/Resend in/})).toBeDisabled();
    let loginCode = '';
    await expect.poll(async () => {
      const inbox = await page.request.get(mail+'/search',{params:{query:'to:'+email}});
      const item = (await inbox.json()).messages.find((m:{Subject:string})=>m.Subject.includes('sign-in'));
      if (!item) return false;
      const message = await (await page.request.get(mail+'/message/'+item.ID)).json();
      loginCode = message.Text.match(/\b[0-9]{6}\b/)?.[0] ?? '';
      return loginCode.length===6;
    }).toBe(true);
    await page.getByLabel('Sign-in code',{exact:true}).fill(loginCode);
    await page.getByRole('button',{name:'Verify and sign in'}).click();
    await expect(page.getByText(email)).toBeVisible();
    await page.getByRole('button',{name:'Sign out'}).click();
    await expect(page).toHaveURL('/');
    expect((await page.request.get('/api/v1/sessions/current')).status()).toBe(401);
  });
});
