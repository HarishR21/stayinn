// TC-US11-03. Only pass --cancel against a disposable demo.
import assert from 'node:assert/strict';
import { chromium } from '@playwright/test';

const baseURL='https://localhost:8445';
const password=process.env.STAYINN_DEMO_PASSWORD;
assert.ok(password,'Supply STAYINN_DEMO_PASSWORD');
const browser=await chromium.launch();
const api='/api/v1/';
let otherHotel,otherTrip;
async function read(page,path) {
  const response=await page.request.get(api+path);
  assert.equal(response.status(),200,path+' returned '+response.status());
  return response.json();
}
async function check(user) {
  const page=await browser.newPage({baseURL,ignoreHTTPSErrors:true});
  const failures=[];
  page.on('response',r=>{if(r.status()>=500) failures.push(r.url());});
  await page.goto('/login');
  await page.getByLabel('Email address').fill(user+'@stayinn.example');
  await page.locator('#password').fill(password);
  const session=page.waitForResponse(r=>r.url().endsWith('/sessions/password'));
  await page.getByRole('button',{name:'Sign in',exact:true}).click();
  const login=await session;
  assert.equal(login.status(),200,user);
  const role=(await login.json()).role;
  assert.equal(role,user.replace(/\d/g,'').toUpperCase());
  await page.waitForURL(url=>url.pathname!='/login');
  if(role==='GUEST') {
    const past=await read(page,'bookings?group=PAST');
    assert.ok(past.items.length);
    if(otherTrip) assert.equal((await page.request.get(api+'bookings/'+otherTrip)).status(),404);
    otherTrip=past.items[0].bookingId;
    await page.goto('/my-trips');
    await page.getByRole('heading',{name:'My Trips',exact:true}).waitFor();
    const upcoming=await read(page,'bookings');
    if(user==='guest1') {
      const cities=await read(page,'cities');
      assert.equal(cities.items.length,3);
      const date=n=>new Date(Date.now()+n*86400000).toISOString().slice(0,10);
      for(const city of cities.items) {
        const results=await read(page,'hotels?'+new URLSearchParams({
          cityId:city.id,checkIn:date(7),checkOut:date(9),room:'2,0'
        }));
        assert.equal(results.items.length,4);
        for(const hotel of results.items) await read(page,'hotels/'+hotel.hotelId);
      }
    }
    if(user==='guest2' && process.argv.includes('--cancel')) {
      const trip=upcoming.items.find(t=>t.method==='ONLINE' && Date.parse(t.checkIn)>Date.now()+172800000);
      assert.ok(trip,'Need an online stay eligible for a full refund');
      const path='bookings/'+trip.bookingId;
      const preview=await read(page,path+'/cancellation-preview');
      assert.equal(preview.refund,trip.totalPrice);
      await page.request.get(api+'csrf');
      const xsrf=(await page.context().cookies()).find(c=>c.name==='XSRF-TOKEN');
      for(let i=0;i<2;i++) {
        const response=await page.request.post(api+path+'/cancel',{
          headers:{'X-XSRF-TOKEN':decodeURIComponent(xsrf.value)},
          data:{previewId:preview.previewId,consent:true}
        });
        assert.equal(response.status(),200);
        assert.equal((await response.json()).refunded,trip.totalPrice);
      }
      const refunds=(await read(page,path+'/payments')).flatMap(p=>p.refunds);
      assert.equal(refunds.length,1);
      assert.equal(refunds[0].status,'PROCESSED');
      assert.match(refunds[0].providerId,/^demo_rfnd_/);
      console.log('Demo refund and idempotent replay passed');
    }
  } else {
    const hotels=await read(page,'hotel-submissions?size=50');
    assert.equal(hotels.items.filter(h=>h.status==='APPROVED').length,role==='ADMIN'?12:6);
    if(role==='PARTNER' && otherHotel) {
      const denied=await page.request.get(api+'hotel-submissions/'+otherHotel);
      assert.ok([403,404].includes(denied.status()));
    }
    for(const h of hotels.items.filter(h=>h.status==='APPROVED')) {
      await read(page,'hotel-submissions/'+h.id);
      const photo=await page.request.get(api+'images/'+h.cover);
      assert.equal(photo.status(),200);
      if(role==='PARTNER') otherHotel=h.id;
    }
  }
  if(role!=='ADMIN') assert.ok((await read(page,'notifications')).items.length);
  assert.deepEqual(failures,[]);
  console.log(user,role,'passed');
  await page.close();
}
try {
  for(const user of ['admin','partner1','partner2','guest1','guest2','guest3','guest4','guest5']) await check(user);
} finally { await browser.close(); }
