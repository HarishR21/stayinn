import { expect, test } from '@playwright/test';

test.use({baseURL:'https://localhost:8443'});

test('Partner adds numbered and custom rooms and reviews the exact inventory', async ({page})=>{
  const button=(name:string)=>page.getByRole('button',{name,exact:true});
  const field=(name:string)=>page.getByLabel(name,{exact:true});
  const next=()=>button('Continue').click();
  await page.route('**/api/v1/**',route=>{
    const url=route.request().url();
    const json=url.endsWith('/sessions/current')
      ? {role:'PARTNER',status:'ACTIVE',idleMinutes:30,expiresAt:new Date(Date.now()+3600000).toISOString()}
      : url.includes('/cities') ? {items:[{id:'1',name:'Chennai',state:'Tamil Nadu'}],totalElements:1}
      : {items:[],totalElements:0};
    return route.fulfill({json});
  });
  await page.goto('/partner/hotels/new');
  for (const [label,value] of Object.entries({
    'Hotel name':'Garden Court','Hotel description':'Courtyard rooms','PIN code':'600001',
    'Street address':'Main Road','Contact mobile':'9876543210','Contact email':'desk@example.test',
  })) await page.getByLabel(label).fill(value);
  await page.getByLabel('City and state').selectOption('1');
  await next();
  await field('Hotel photos').setInputFiles('public/home-stay.jpg');
  await expect(page.getByText('Cover',{exact:true})).toBeVisible();
  await next();
  await expect(page.locator('[aria-current=step]')).toContainText('Rooms');
  await field('Room type name').fill('Deluxe');
  await field('Nightly rate (₹)').fill('2500');
  await field('Room description').fill('Garden view');
  await page.setViewportSize({width:1440,height:850});
  const bottom=async (target:ReturnType<typeof field>)=>target.evaluate(el=>el.getBoundingClientRect().bottom);
  for(const name of ['Number of rooms','Starting room number','Floor (optional)']){
    expect(Math.abs(await bottom(field(name))-await bottom(button('Add rooms')))).toBeLessThan(2);
  }
  await button('Increase occupancy').click();
  await expect(field('Maximum children')).toHaveValue('3');
  await button('Decrease adults').click();
  await button('Increase occupancy').click();
  await expect(field('Maximum adults')).toHaveValue('2');
  await field('Maximum adults').fill('3');
  await field('Maximum children').fill('2');
  await field('Maximum occupancy').fill('5');
  await expect(field('Maximum adults')).toHaveValue('3');
  await expect(field('Maximum children')).toHaveValue('2');
  await field('Maximum occupancy').fill('4');
  await field('Number of rooms').fill('5');
  await button('Decrease room count').click();
  await expect(field('Number of rooms')).toHaveValue('4');
  await button('Increase room count').click();
  await field('Starting room number').fill('101');
  await field('Floor (optional)').fill('1');
  await next();
  await expect(button('Add rooms')).toBeFocused();
  await expect(page.getByRole('alert')).toContainText('Clear entry');
  await expect(page.getByText('Preview · 101 – 105')).toBeVisible();
  await button('Add rooms').click();
  await expect(page.getByRole('alert')).toHaveCount(0);
  await expect(page.getByText('5 rooms added',{exact:true})).toBeVisible();
  await button('Remove room 105').click();
  await button('Custom numbers').click();
  await field('Room numbers').fill('G01, 102');
  await button('Add rooms').click();
  await expect(page.getByText(/Room 102 is already used/)).toBeVisible();
  await expect(button('Remove room G01')).toHaveCount(0);
  await field('Room numbers').fill('G01');
  await field('Room numbers').press('Enter');
  await expect(button('Remove room G01')).toBeVisible();
  for(const width of [320,360,768,1440]){
    await page.setViewportSize({width,height:850});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  await next();
  await expect(page.locator('.review')).toContainText('1 room type · 5 rooms · 1 hotel photo');
  await expect(page.locator('listing-summary')).toContainText('101 · Floor 1');
  await expect(page.locator('listing-summary')).toContainText('Up to 4 guests · 3 adults max · 2 children max');
  await button('Back').click();
  await field('Maximum occupancy').fill('6');
  await expect(field('Maximum adults')).toHaveValue('3');
  await expect(field('Maximum children')).toHaveValue('2');
  await expect(button('Remove room G01')).toBeVisible();
});
