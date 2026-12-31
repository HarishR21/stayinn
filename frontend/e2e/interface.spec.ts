import { expect, test } from '@playwright/test';

test.use({ baseURL: process.env['STAYINN_ORIGIN'] ?? 'https://localhost:8443' });

for (const width of [360, 768, 1440]) {
  test('Find rooms from a catalog destination at ' + width, async ({ page }) => {
    await page.setViewportSize({width, height:850});
    const city = {id:'city-1', name:'Chennai', state:'Tamil Nadu'};
    await page.route('**/api/v1/cities**', route => route.fulfill({json:{items:[city],totalElements:1}}));
    await page.route('**/api/v1/hotels?**', route => route.fulfill({json:{items:[],totalElements:0}}));
    await page.goto('/');
    const party = page.locator('stay-search summary');
    await party.focus();
    await party.press('Enter');
    await page.getByRole('button',{name:'Add room'}).click();
    await expect(party).toContainText('2 rooms · 3 guests');
    await page.keyboard.press('Escape');
    await expect(party).toBeFocused();
    await expect(page.getByRole('button',{name:'Add room'})).toBeHidden();
    await page.getByRole('button',{name:'Chennai'}).click();
    await expect(page).toHaveURL(/search.*cityId=city-1/);
    expect(new URL(page.url()).searchParams.getAll('room')).toEqual(['2,0','1,0']);
    await expect(page.getByPlaceholder('City or state')).toHaveValue('Chennai, Tamil Nadu');
    await expect(page.getByText(/No matching stays/)).toBeVisible();
    await page.getByRole('button',{name:'Change destination'}).click();
    await expect(page.getByPlaceholder('City or state')).toBeFocused();
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  });
}

for (const role of ['PARTNER', 'ADMIN']) {
  test(role + ' navigation adapts without exposing other roles', async ({page}) => {
    const admin = role === 'ADMIN';
    await page.route('**/api/v1/**', route => route.fulfill({
      json: route.request().url().endsWith('/sessions/current')
        ? {role, status:'ACTIVE', idleMinutes:30, expiresAt:new Date(Date.now()+3600000).toISOString()}
        : {items:[],totalElements:0,page:0},
    }));
    await page.setViewportSize({width:1440,height:850});
    await page.goto(admin ? '/admin/accounts' : '/partner/hotels');
    const workspace = page.getByRole('navigation',{name:'Workspace'});
    const current = workspace.getByRole('link',{name:admin?'Accounts':'My hotels'});
    await expect(current).toHaveAttribute('aria-current','page');
    await expect(workspace.getByRole('link',{name:admin?'My hotels':'Accounts'})).toHaveCount(0);
    await expect(page.getByRole('link',{name:'Scheduled jobs'})).toHaveCount(0);
    await workspace.getByRole('button',{name:'Collapse sidebar'}).click();
    await expect(current).toBeVisible();
    await expect(current.locator('span').first()).toBeHidden();
    await page.reload();
    await workspace.getByRole('button',{name:'Expand sidebar'}).click();
    await expect(current.locator('span').first()).toBeVisible();
    await page.getByRole('button',{name:'Account menu'}).click();
    await expect(page.getByRole('link',{name:'Profile',exact:true})).toBeVisible();
    await page.keyboard.press('Escape');
    for(const width of [768,360,320]) {
      await page.setViewportSize({width,height:800});
      const menu = page.getByRole('button',{name:'Menu',exact:true});
      await menu.press('Enter');
      await expect(current).toBeVisible();
      await page.keyboard.press('Escape');
      await expect(menu).toBeFocused();
      expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    }
    await page.getByRole('button',{name:'Menu',exact:true}).click();
    await workspace.getByRole('link',{name:admin?'Inbox':'Notifications'}).click();
    await expect(page).toHaveURL(/notifications$/);
    await expect(page.getByRole('dialog')).toBeHidden();
  });
}

test('Restricted partners keep only application access',async ({page})=>{
  await page.route('**/api/v1/sessions/current', route => route.fulfill({json:{
    role:'PARTNER', status:'PENDING_APPROVAL', idleMinutes:30,
    expiresAt:new Date(Date.now()+3600000).toISOString(),
  }}));
  await page.goto('/');
  await expect(page.getByRole('link',{name:'Application'})).toBeVisible();
  await expect(page.getByRole('link',{name:/My hotels|Profile|Inbox/})).toHaveCount(0);
  await expect(page.getByRole('button',{name:/Notifications|menu/i})).toHaveCount(0);
});

test('Hotel sections, gallery and room choices work with a keyboard', async ({page})=>{
  const id='aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa';
  const room={name:'Garden Suite',roomTypeId:'garden',totalPrice:'3760.00',gst:'260.00',nights:[]};
  const hotel={
    profile:{id,name:'Garden House',address:'Main Road',city:'Chennai',state:'Tamil Nadu'},
    gallery:[{id:'cover'},{id:'view'}],
    types:[{id:'garden',description:'Courtyard view',maxOccupancy:3,maxAdults:2,maxChildren:1}],
  };
  await page.route('**/api/v1/hotels/**',route=>{
    const path = new URL(route.request().url()).pathname;
    const json = path.endsWith('/availability') ? [{room:1,options:[room]}]
      : path.endsWith('/reviews') ? {items:[]} : hotel;
    return route.fulfill({json});
  });
  await page.route('**/api/v1/images/**',route=>route.fulfill({path:'public/resort.jpg'}));
  await page.goto('/hotels/'+id);
  const photo=page.getByRole('button',{name:'Enlarge Garden House photo'});
  await photo.press('Enter');
  await page.keyboard.press('ArrowRight');
  await expect(page.getByRole('dialog')).toContainText('2 of 2');
  await page.keyboard.press('Escape');
  await expect(photo).toBeFocused();
  await page.getByRole('button',{name:'Rooms',exact:true}).press('Enter');
  await expect(page.locator('section:has(> stay-picker)')).toBeFocused();
  await expect(page.getByRole('button',{name:'Select Garden Suite for room 1'})).toBeVisible();
  for(const width of [1440,768,360,320]){
    await page.setViewportSize({width,height:850});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
});

test('Editorial destinations and FAQs remain useful with no catalog',async ({page})=>{
  await page.route('**/api/v1/cities**',route=>route.fulfill({json:{items:[],totalElements:0}}));
  await page.goto('/');
  await expect(page.locator('.place')).toHaveCount(3);
  await expect(page.locator('.place button, .listing')).toHaveCount(0);
  for(const image of await page.locator('.place img').all()){
    await expect.poll(()=>image.evaluate((img:HTMLImageElement)=>img.naturalWidth)).toBeGreaterThan(0);
  }
  await page.getByText('Can I pay at the hotel?').press('Enter');
  await expect(page.getByText(/Longer stays require online payment/)).toBeVisible();
  await page.getByRole('link',{name:'About',exact:true}).click();
  await expect(page.getByRole('heading',{name:'For hotel owners'})).toBeVisible();
  await expect(page.getByRole('link',{name:/Start a partner application/})).toHaveAttribute('href','/register/partner');
  for(const width of [320,768,1440]){
    await page.setViewportSize({width,height:850});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
});

test('Inbox groups by delivery day and keeps the original message order', async ({page})=>{
  const items=['2026-12-29','2026-12-29','2026-12-28'].map((day,i)=>({
    id:String(i),subject:'Update '+i,body:'Notice',deliveredAt:day+'T12:00:00Z',destination:'/my-trips'
  }));
  await page.route('**/api/v1/**',route=>route.fulfill({json:route.request().url().endsWith('/sessions/current')
    ? {role:'GUEST',status:'ACTIVE',idleMinutes:30,expiresAt:new Date(Date.now()+3600000).toISOString()}
    : {items,totalElements:3,page:0,unreadCount:3}}));
  await page.goto('/notifications');
  await expect(page.locator('main .day')).toHaveCount(2);
  await expect(page.locator('main article h2')).toHaveText(['Update 0','Update 1','Update 2']);
});
