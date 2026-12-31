import { expect, test } from '@playwright/test';

test.use({baseURL:'https://localhost:8443'});

test('Shared Partner switches context, queues and hotel-only notifications',async({page})=>{
  const hotels=['Lake View','Bay House'].map((name,i)=>({name,id:String(i+1),city:'Goa',status:'APPROVED',roomCount:4}));
  const scopes:(string|null)[]=[];
  const read=new Set<string>();
  const messages=['1','2',''].map((id,i)=>({id:String(i),hotel:id,hotelName:hotels[i]?.name,
    subject:['Lake update','Bay update','Account update'][i],deliveredAt:'2026-12-30T12:00:00Z'}));
  const date='2026-12-31';
  await page.route('**/api/v1/**',route=>{
    const url=new URL(route.request().url());
    const path=url.pathname.slice('/api/v1/'.length);
    const reply=(json:unknown)=>route.fulfill({json});
    if(path==='sessions/current') return reply({role:'PARTNER',status:'ACTIVE',idleMinutes:30,
      expiresAt:new Date(Date.now()+3600000).toISOString()});
    if(path.startsWith('notifications')){
      const scope=url.searchParams.get('hotelId');
      scopes.push(scope);
      const items=messages.filter(m=>!scope || m.hotel===scope);
      if(path.endsWith('mark-all-read')) for(const item of items)read.add(item.id);
      return reply({items:items.map(m=>({...m,readAt:read.has(m.id)?date:null})),
        totalElements:items.length,unreadCount:items.filter(m=>!read.has(m.id)).length});
    }
    if(path==='hotel-submissions')return reply({items:hotels,page:0,size:10,totalElements:2});
    const hotel=hotels.find(h=>h.id===path.split('/')[1]);
    if(path.endsWith('/room-types')) return reply({version:1,items:[{id:'s',name:'Suite',active:true,count:1}]});
    if(path.endsWith('/rooms')) return reply({version:1,items:[{id:'a',number:'101',typeId:'s',active:true}]});
    if(path.endsWith('occupancy'))return reply([
      {roomId:'a',number:'101',typeName:'Suite',status:'OCCUPIED',bookingId:'one',contact:'Anu',occupants:'Priya',reference:'STY-1',due:'0.00'},
      {roomId:'b',number:'102',typeName:'Suite',status:'VACANT'},
      {roomId:'c',number:'103',typeName:'Suite',status:'OVERDUE',bookingId:'two',contact:'Sam',reference:'STY-2'}]);
    if(path.endsWith('front-desk'))return reply({hotel:{...hotel,zone:'Asia/Kolkata'},now:'2026-12-31T04:00:00Z',
      items:[],counts:{ARRIVALS:0,DEPARTURES:0,CURRENT:0,BALANCES:0}});
    if(path.endsWith('availability-calendar'))return reply({hotelName:hotel?.name,zone:'Asia/Kolkata',today:date,
      types:[{name:'Suite',id:'s',active:true,nights:[{date,price:'1200',blocked:1,free:3,sold:0,held:0,total:4}]}],rooms:[]});
    return reply({hotel,fullName:'Partner'});
  });
  const nav=page.getByRole('navigation',{name:'Workspace'});
  const link=(name:string)=>nav.getByRole('link',{name,exact:true});
  const main=page.getByRole('main');
  await page.setViewportSize({width:1440,height:850});
  await page.goto('/partner/hotels/1/overview');
  await expect(page.getByRole('button',{name:'Notifications, 1 unread'})).toBeVisible();
  expect(scopes.length).toBeGreaterThan(0);
  expect(scopes.every(scope=>scope==='1')).toBe(true);
  await page.goto('/partner/dashboard');
  await expect(main).toContainText('3 unread');
  await expect(link('List another hotel')).toHaveCount(0);
  await main.getByRole('link',{name:/Lake View.*Open hotel/}).click();
  await expect(link('Overview')).toHaveAttribute('aria-current','page');
  await main.getByRole('link',{name:/Departures 0/}).click();
  await expect(page.getByRole('button',{name:/Departures 0/})).toHaveAttribute('aria-pressed','true');
  await expect(main.getByRole('link',{name:'Hotel details'})).toHaveCount(0);
  await expect(main.getByRole('heading',{name:'Lake View'})).toHaveCount(0);
  await main.getByRole('button',{name:'Room occupancy'}).click();
  await main.getByRole('button',{name:'Refresh',exact:true}).click();
  await main.getByLabel('Find a room or guest').fill('Priya');
  await expect(main.getByText('1 of 3 rooms')).toBeVisible();
  await main.getByRole('button',{name:/101.*Priya/}).click();
  await expect(page.getByRole('dialog')).toContainText('Booking contact · Anu');
  await page.keyboard.press('Escape');
  await main.getByLabel('Find a room or guest').fill('103');
  await main.getByRole('button',{name:'List view'}).click();
  await main.getByRole('button',{name:/103.*Sam/}).click();
  await expect(page.getByRole('dialog')).toContainText('Individual occupants not recorded');
  await page.getByRole('button',{name:/View booking/}).click();
  await expect(main.getByLabel('Booking reference or guest name')).toHaveValue('STY-2');
  await link('Rooms & room types').click();
  const heading=main.locator('.section-heading');
  await expect(heading.getByRole('button',{name:'Add room type'})).toBeVisible();
  await main.getByRole('button',{name:'Physical rooms'}).click();
  await expect(heading.getByRole('button',{name:'Add room',exact:true})).toBeVisible();
  await main.getByLabel('Rows per page').selectOption({label:'25'});
  for(const width of [1440,360]){
    await page.setViewportSize({width,height:850});
    expect(await heading.evaluate(el=>{
      const title=el.querySelector('h2')!.getBoundingClientRect();
      const button=el.querySelector('button')!.getBoundingClientRect();
      return button.top<title.bottom && button.bottom>title.top && Math.abs(button.right-el.getBoundingClientRect().right)<2;
    })).toBe(true);
    expect(await main.getByLabel('Rows per page').evaluate(select=>{
      const label=select.closest('label')!.getBoundingClientRect();
      const field=select.getBoundingClientRect();
      return field.left>label.left && Math.abs(field.top+field.bottom-label.top-label.bottom)<2;
    })).toBe(true);
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  await page.setViewportSize({width:1440,height:850});
  await link('Availability & rates').click();
  await expect(main.locator('.page-heading').getByRole('button',{name:'Refresh availability'})).toBeVisible();
  await expect(page.locator('availability-grid')).toBeVisible();
  await expect(page.locator('nightly-rates')).toHaveCount(0);
  await main.getByRole('link',{name:'Pricing'}).click();
  await expect(page.locator('nightly-rates')).toBeVisible();
  await expect(page.locator('room-maintenance')).toHaveCount(0);
  await main.getByRole('link',{name:'Maintenance'}).click();
  await expect(page.locator('room-maintenance')).toBeVisible();
  await expect(page.locator('nightly-rates')).toHaveCount(0);
  await link('Notifications').click();
  await expect(main.locator('article')).toHaveCount(1);
  await expect(main).toContainText('Lake update');
  await main.getByRole('button',{name:'Mark hotel updates as read'}).click();
  await expect(main).toContainText('0 unread');
  await page.getByText('Switch hotel',{exact:true}).click();
  await page.locator('hotel-switcher').getByRole('link',{name:/Bay House/}).click();
  await expect(page).toHaveURL('/partner/hotels/2/notifications');
  await expect(main).toContainText('Bay update');
  await expect(main).not.toContainText('Lake update');
  await expect(page.getByRole('button',{name:'Notifications, 1 unread'})).toBeVisible();
  for(const width of [768,360,320]){
    await page.setViewportSize({width,height:800});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  await main.getByRole('link',{name:'Dashboard'}).click();
  await expect(main).toContainText('2 unread');
  await expect(main).toContainText('Account update');
});
