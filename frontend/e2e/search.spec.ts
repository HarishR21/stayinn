import { expect, test } from '@playwright/test';

test.use({baseURL:process.env['STAYINN_ORIGIN']??'https://localhost:8443'});

test('AC-SRC-07 shared page two restores room order, filters and live totals',async({page})=>{
  const city={id:'city',name:'Bay',state:'Goa'};
  await page.route('**/api/v1/cities?*',route=>route.fulfill({json:{items:[city]}}));
  await page.route('**/api/v1/amenities?*',route=>route.fulfill({json:{items:[{name:'Pool',id:'pool',scope:'HOTEL'}]}}));
  await page.route('**/api/v1/images/cover',route=>route.fulfill({path:'public/resort.jpg'}));
  let price='12345.67';
  await page.route('**/api/v1/hotels?*',route=>{
    const params=new URL(route.request().url()).searchParams;
    expect(params.getAll('room')).toEqual(['2,0','1,1']);
    expect(params.get('amenityIds')).toBe('pool');
    expect(params.get('sort')).toBe('totalPrice,desc');
    expect(params.get('maxPrice')).toBe('15000.00');
    const index=Number(params.get('page'));
    const items=Array.from({length:index===1?1:10},(_,i)=>({
      hotelId:String(index*10+i),name:'Hotel '+(index*10+i+1),cover:'cover',city:'Bay',address:'Pier',
      roomCount:2,nights:1,totalPrice:price,gst:'1250.00',recommendation:[{name:'Standard'},{name:'Deluxe'}]
    }));
    return route.fulfill({json:{items,page:index,totalElements:11}});
  });
  const link='/search?cityId=city&checkIn=2027-01-12&checkOut=2027-01-13&room=2,0&room=1,1&amenityIds=pool&maxPrice=15000.00&sort=totalPrice,desc&page=1';
  await page.goto(link);
  await expect(page.locator('article')).toContainText('Hotel 11');
  await expect(page.getByLabel('Maximum total')).toHaveValue('15000.00');
  await expect(page.getByLabel('Pool · Hotel')).toBeChecked();
  await page.getByRole('button',{name:'Previous'}).click();
  await expect(page.locator('article')).toHaveCount(10);
  price='12999.99';
  await page.goBack();
  await expect(page.locator('article')).toHaveCount(1);
  await expect(page.locator('article')).toContainText('₹12,999.99');
  await page.reload();
  await expect(page.locator('article')).toContainText('Hotel 11');
  await expect(page.getByRole('button',{name:'Next'})).toBeDisabled();
  await page.route('**/api/v1/hotels/10',route=>route.fulfill({json:{profile:{id:'10',name:'Hotel 11'},gallery:[]}}));
  await page.route('**/api/v1/hotels/10/reviews*',route=>route.fulfill({json:{items:[]}}));
  await page.route('**/api/v1/hotels/10/availability*',route=>route.fulfill({json:[]}));
  await page.getByRole('link',{name:'View details'}).click();
  await expect(page).toHaveURL(/\/hotels\/10\?/);
  await expect(page.getByRole('heading',{name:'Hotel 11',level:1})).toBeVisible();
  await page.goBack();
  await expect(page).toHaveURL(/\/search\?/);
  await expect(page.locator('article')).toContainText('Hotel 11');
  expect(new URL(page.url()).searchParams.get('page')).toBe('1');
  await expect(page.getByLabel('Maximum total')).toHaveValue('15000.00');
});
