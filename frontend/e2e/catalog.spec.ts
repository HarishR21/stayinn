import { expect as baseExpect, test } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';

const expect=baseExpect.configure({timeout:20000});

// Keep test destinations and amenities out of the regular development volume.
test.use({baseURL:'https://localhost:8444'});

test('TC-US03-02 Admin catalogs, public lookup and persistence',async ({page,playwright})=>{
  test.skip(!process.env.TEST_ADMIN_PASSWORD || process.env.STAYINN_CATALOG_TEST!=='1',
    'Start the isolated stayinn-catalog Compose stack on 8444 and opt in.');
  test.setTimeout(330000);
  const visitor=await playwright.request.newContext({baseURL:'https://localhost:8444'});
  const key=randomUUID().slice(0,8);
  const city='Test City '+key;
  const amenity='Test Pool '+key;
  const button=(name:string)=>page.getByRole('button',{name,exact:true});
  const dialog=page.getByRole('dialog');
  const results=async(resource:string,params:Record<string,string>={})=>{
    const res=await visitor.get('/api/v1/'+resource,{params:{search:key.toUpperCase(),...params}});
    expect(res.status()).toBe(200);
    return (await res.json()).totalElements;
  };
  const fits=async()=>{
    for (const width of [360,768,1440]) {
      await page.setViewportSize({width,height:850});
      await expect.poll(()=>page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    }
  };
  await page.goto('/admin/catalogs');
  await expect(page).toHaveURL('/login');
  await page.getByLabel('Email address').fill('admin@example.test');
  await page.locator('#password').fill(process.env.TEST_ADMIN_PASSWORD!);
  await button('Sign in').click();
  await page.getByRole('link',{name:'Cities & amenities'}).click();
  await page.getByLabel('Search cities').fill(key);
  await button('Apply filters').click();
  await button('Add city').click();
  await page.keyboard.press('Escape');
  await expect(dialog).toBeHidden();
  const addCity=async(name:string)=>{
    await button('Add city').click();
    await dialog.getByLabel('City name').fill(name);
    await dialog.getByLabel('State or union territory').selectOption('Tamil Nadu');
    await button('Save city').click();
  };
  await addCity(city);
  await expect(page.getByText(city,{exact:true})).toBeVisible();
  await fits();
  expect(await results('cities')).toBe(1);
  await addCity(city.toUpperCase());
  await expect(dialog.getByRole('alert')).toContainText('already exists');
  await button('Cancel').click();
  await button('Edit').click();
  await dialog.getByLabel('City name').fill(city+' East');
  await button('Save city').click();
  await expect(page.getByText(city+' East',{exact:true})).toBeVisible();
  await button('Deactivate').click();
  await button('Confirm').click();
  await expect(page.getByText('City deactivated.')).toBeVisible();
  expect(await results('cities')).toBe(0);
  await button('Reactivate').click();
  await button('Confirm').click();
  await expect(page.getByText('City reactivated.')).toBeVisible();
  await page.getByRole('tab',{name:'Amenities'}).click();
  await page.getByLabel('Search amenities').fill(key);
  await button('Apply filters').click();
  await button('Add amenity').click();
  await dialog.getByLabel('Amenity name').fill(amenity);
  await button('Save amenity').click();
  await expect(dialog.getByText('Choose a scope.')).toBeVisible();
  await dialog.getByLabel('Applies to').selectOption('ROOM_TYPE');
  await button('Save amenity').click();
  await expect(page.getByText(amenity,{exact:true})).toBeVisible();
  expect(await results('amenities',{appliesTo:'HOTEL'})).toBe(0);
  expect(await results('amenities',{appliesTo:'ROOM_TYPE'})).toBe(1);
  await fits();
  await button('Edit').click();
  await dialog.getByLabel('Applies to').selectOption('BOTH');
  await button('Save amenity').click();
  await expect(page.getByText('Amenity updated.')).toBeVisible();
  if (process.env.STAYINN_CATALOG_RESTART==='1') {
    execFileSync('docker',['restart','stayinn-catalog-backend-1'],{timeout:60000});
    await expect.poll(async()=>(await visitor.get('/v3/api-docs')).status(),{timeout:180000}).toBe(200);
  }
  await page.reload();
  await expect(page.getByRole('heading',{name:'Cities & amenities'})).toBeVisible();
  expect(await results('cities')).toBe(1);
  expect(await results('amenities',{appliesTo:'HOTEL'})).toBe(1);
  await visitor.dispose();
});
