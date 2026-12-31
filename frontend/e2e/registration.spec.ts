import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';

test.use({ baseURL: 'https://localhost:8443' });

test('TC-US02-01 and TC-US02-02 registration, password and email sign-in', async ({page}) => {
  test.setTimeout(process.env.STAYINN_RESTART_CHECK === '1' ? 270000 : 150000);
  const email = randomUUID()+'@example.test';
  const password = randomUUID()+'Aa1!';
  const openProfile = async () => {
    await expect(page).toHaveURL('/');
    await expect(page.getByText(/Welcome back, (StayInn|Returning)/i)).toBeVisible();
    await page.getByRole('link',{name:'Profile',exact:true}).click();
  };
  await page.goto('/');
  await page.getByRole('link',{name:'Register'}).click();
  await expect(page.getByRole('heading',{level:1})).toHaveText('Create your account');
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
  await expect(page.getByRole('heading',{level:1})).toHaveText('Check your email',{timeout:15000});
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
  await openProfile();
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
    await openProfile();
    await expect(page.getByText(email)).toBeVisible();
    await test.step('TC-US10-01 Guest authentication mail stays outside the inbox',async()=>{
      await page.getByRole('button',{name:'Notifications, 0 unread'}).click();
      await page.getByRole('link',{name:'View all notifications'}).click();
      await expect(page.locator('main')).toContainText('No notifications yet.');
      await page.getByRole('link',{name:'Profile',exact:true}).click();
      await expect(page.getByText(email)).toBeVisible();
    });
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
    await openProfile();
    await expect(page.getByText(email)).toBeVisible();
    await page.getByRole('button',{name:'Sign out'}).click();
    await expect(page).toHaveURL('/');
    expect((await page.request.get('/api/v1/sessions/current')).status()).toBe(401);
  });

  await test.step('TC-US02-03 edit profile, change password and recover access',async () => {
    const fits = async () => {
      for (const width of [360,768,1440]) {
        await page.setViewportSize({width,height:900});
        expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
      }
    };
    const tabTo = async (control:import('@playwright/test').Locator) => {
      await expect(control).toBeVisible();
      for (let i=0;i<25;i++) {
        if (await control.evaluate(el=>el===document.activeElement)) return;
        await page.keyboard.press('Tab');
      }
      await expect(control).toBeFocused();
    };
    const enter = async (control:import('@playwright/test').Locator) => {
      await tabTo(control);
      await page.keyboard.press('Enter');
    };
    const type = async (control:import('@playwright/test').Locator,value:string) => {
      await tabTo(control);
      await page.keyboard.press('ControlOrMeta+a');
      await page.keyboard.insertText(value);
    };
    const signIn = async (secret:string) => {
      await type(page.getByLabel('Email address'),email);
      await type(page.locator('input#password'),secret);
      await enter(page.getByRole('button',{name:'Sign in',exact:true}));
      await openProfile();
      await expect(page.getByText(email)).toBeVisible();
    };
    const choose = async (secret:string) => {
      await expect(page.getByLabel('New password',{exact:true})).toBeVisible();
      await fits();
      await type(page.getByLabel('New password',{exact:true}),secret);
      await type(page.getByLabel('Confirm new password',{exact:true}),secret);
    };
    await page.goto('/login');
    await signIn(password);
    await enter(page.getByRole('button',{name:'Edit',exact:true}));
    const editor = page.getByRole('dialog',{name:'Edit profile'});
    await expect(editor.getByLabel('Full name')).toBeFocused();
    await editor.getByLabel('Full name').fill('Discard this edit');
    await page.keyboard.press('Escape');
    await expect(editor).toBeHidden();
    await expect(page.getByRole('button',{name:'Edit',exact:true})).toBeFocused();
    await page.keyboard.press('Enter');
    await expect(editor.getByLabel('Full name')).toHaveValue('StayInn Guest');
    await fits();
    await type(page.getByLabel('Full name'),'Returning Guest');
    await type(page.getByLabel('Mobile number'),'0011223344');
    await enter(page.getByRole('button',{name:'Save changes'}));
    await expect(page.getByText('Your profile has been updated.')).toBeVisible();
    await page.reload();
    await expect(page.getByText('Returning Guest')).toBeVisible();
    await expect(page.getByText('+910011223344')).toBeVisible();
    await enter(page.getByRole('button',{name:'Change password'}));
    const security = page.getByRole('dialog',{name:'Change password'});
    await expect(security.getByLabel('Current password')).toBeFocused();
    await fits();
    await security.getByLabel('Current password').fill('discard');
    await security.getByRole('button',{name:'Cancel'}).click();
    await expect(security).toBeHidden();
    await enter(page.getByRole('button',{name:'Change password'}));
    await expect(security.getByLabel('Current password')).toHaveValue('');
    await type(security.getByLabel('Current password'),password);
    const changed = randomUUID()+'Aa1!';
    await choose(changed);
    await enter(page.getByRole('button',{name:'Save password'}));
    await expect(page.getByRole('status')).toContainText('Password updated');
    await signIn(changed);
    await enter(page.getByRole('button',{name:'Sign out'}));
    await expect(page).toHaveURL('/');
    await expect(page.getByRole('link',{name:'StayInn home'})).toBeFocused();
    await enter(page.getByRole('link',{name:'Sign in',exact:true}));
    await enter(page.getByRole('link',{name:'Forgot password?'}));
    for (const width of [360,768,1440]) {
      await page.setViewportSize({width,height:900});
      expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
      await expect(page.locator('.coast')).toBeVisible({visible:width===1440});
    }
    await type(page.getByLabel('Email address'),email);
    await enter(page.getByRole('button',{name:'Send reset link'}));
    await expect(page.getByRole('status')).toContainText('If an account exists');
    let link = '';
    await expect.poll(async () => {
      const inbox = await page.request.get(mail+'/search',{params:{query:'to:'+email}});
      const item = (await inbox.json()).messages.find((m:{Subject:string})=>m.Subject.startsWith('Reset'));
      if (!item) return false;
      const message = await (await page.request.get(mail+'/message/'+item.ID)).json();
      link = message.Text.match(/https:\/\/localhost:8443\/reset-password#[A-Za-z0-9_-]{43}/)?.[0] ?? '';
      return !!link;
    },{timeout:15000}).toBe(true);
    await page.goto(link);
    await expect.poll(()=>new URL(page.url()).hash.length).toBe(0);
    const recovered = randomUUID()+'Aa1!';
    await choose(recovered);
    await enter(page.getByRole('button',{name:'Reset password'}));
    await expect(page.getByRole('status')).toContainText('Password updated');
    if (process.env.STAYINN_RESTART_CHECK === '1') {
      const { execFileSync } = await import('node:child_process');
      execFileSync('docker',['restart','stayinn-local-backend-1'],{timeout:60000});
      await expect.poll(async () => (await page.request.get('/v3/api-docs')).status(),
        {timeout:60000}).toBe(200);
      await page.reload();
    }
    await signIn(recovered);
    await expect(page.getByText('+910011223344')).toBeVisible();
    await expect(page.getByText('Returning Guest')).toBeVisible();
    await enter(page.getByRole('button',{name:'Sign out'}));
    await expect(page).toHaveURL('/');
  });
});
