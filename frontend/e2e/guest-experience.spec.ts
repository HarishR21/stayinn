import { expect, test } from '@playwright/test';

test.use({baseURL:'https://localhost:8443'});

test('A guest can return to a confirmed stay and recognise an unpaid booking',async({page})=>{
  const trip={bookingId:'trip',bookingReference:'STY-1234',hotelName:'Bay House',state:'CONFIRMED',
    checkIn:'2027-01-14',checkOut:'2027-01-16',cover:'picture',totalPrice:'12345.00',amountDue:'12345.00',
    method:'PAY_AT_HOTEL',selection:{stay:{rooms:[{adults:1,children:1}]}},quote:{rooms:[{name:'Suite'}],gst:'1100.00'}};
  const unpaid={...trip,bookingId:'second',state:'PENDING_PAYMENT',method:'ONLINE',cover:null,
    expiresAt:new Date(Date.now()+550000).toISOString()};
  await page.route('**/api/v1/**',route=>{
    const url=new URL(route.request().url()), path=url.pathname;
    const reply=(json:unknown)=>route.fulfill({json});
    if(path.endsWith('/sessions/current')) return reply({role:'GUEST',status:'ACTIVE',idleMinutes:30,
      expiresAt:new Date(Date.now()+3600000).toISOString()});
    if(path.endsWith('/users/me'))return reply({fullName:'Priya Rao'});
    if(path.endsWith('/images/picture'))return route.fulfill({path:'public/home-stay.jpg'});
    if(path.endsWith('/bookings'))return reply({items:[url.searchParams.get('group')==='PENDING'?unpaid:trip],totalElements:1});
    if(path.endsWith('/bookings/trip'))return reply(trip);
    if(path.endsWith('/bookings/second'))return reply(unpaid);
    if(path.endsWith('/payments'))return reply([]);
    return reply({items:[],totalElements:0});
  });
  const main=page.getByRole('main');
  await page.goto('/');
  await expect(main).toContainText('Welcome back, Priya');
  await expect(page.getByText('API documentation')).toHaveCount(0);
  await main.getByRole('link',{name:/Manage booking/}).click();
  await expect(main).toContainText('Booking confirmed');
  await expect(main).toContainText('14 Jan 2027');
  await expect(main).toContainText('₹12,345.00');
  await page.goto('/my-trips');
  await expect(main.locator('article img')).toHaveAttribute('src','/api/v1/images/picture');
  await expect(main).toContainText('2 guests');
  for(const width of [320,360,768,1440]){
    await page.setViewportSize({width,height:850});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  await main.getByRole('button',{name:'Awaiting payment'}).click();
  await main.getByRole('link',{name:'Continue to payment'}).click();
  await expect(main.getByRole('timer')).toBeVisible();
  await expect(main).not.toContainText(/hold|PENDING_PAYMENT|quote/i);
  await expect(main.getByRole('button',{name:'Pay ₹12,345.00'})).toBeEnabled();
});
