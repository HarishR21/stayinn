import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { execFileSync } from 'node:child_process';

test.use({baseURL:'https://localhost:8444',viewport:{width:360,height:800}});

test('TC-US09-01 Publish from Past stays and read as a visitor',async({page,playwright})=>{
  test.skip(process.env.STAYINN_REVIEW_TEST!=='1','Requires isolated catalog with TC-US08-02 history.');
  test.setTimeout(300000);
  const mail='http://localhost:8026/api/v1';
  const email = randomUUID()+'@example.test';
  const password = randomUUID()+'Aa1!';
  await page.goto('/');
  await page.getByRole('link',{name:'Register'}).click();
  await page.getByLabel('Full name').fill('StayInn Guest');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Mobile number').fill('0123456789');
  await page.locator('input#password').fill(password);
  await page.getByLabel('Confirm password').fill(password);
  await page.getByRole('button',{name:'Send verification code'}).click();
  await expect(page.getByRole('heading',{level:1})).toHaveText('Check your email',{timeout:15000});
  await expect(page.getByRole('button',{name:/Resend code/})).toBeDisabled();
  let code = '';
  await expect.poll(async () => {
    const response = await page.request.get(mail+'/search',{params:{query:'to:'+email}});
    const item = (await response.json()).messages[0];
    if (!item) return false;
    const message = await (await page.request.get(mail+'/message/'+item.ID)).json();
    code = message.Text.match(/\b[0-9]{6}\b/)?.[0] ?? '';
    return code.length===6;
  },{timeout:45000}).toBe(true);
  await page.getByLabel('Verification code',{exact:true}).fill(code);
  await page.getByRole('button',{name:'Verify and create account'}).click();
  await expect(page).toHaveURL('/',{timeout:10000});
  await expect(page.getByText(/Welcome back, StayInn/i)).toBeVisible();

  // Copy a two-room trip projection for this test account. Leave the original stay and inventory alone.
  const hotel=execFileSync('docker',['exec','-i','stayinn-catalog-db-1','sh','-c',
    'exec psql -X -U "$POSTGRES_USER" -d stayinn -Atq -v ON_ERROR_STOP=1 -v account="$1"','--',email],
    {encoding:'utf8',input:`
      with source as (
        select s,b.request_body from booked_stay s join booking b on b.id=s.booking_id
        join sellable_hotel h on h.id=s.hotel_id
        where s.state='CHECKED_OUT' and jsonb_array_length(s.quote->'rooms')=2
        order by s.checked_out_at desc limit 1
      ), fixture as (
        insert into booking(id,guest_id,reference,creation_key,request_body)
        select gen_random_uuid(),a.id,'STY-'||upper(left(gen_random_uuid()::text,8))||'AB',gen_random_uuid(),
          (request_body::jsonb || '{"primaryName":"StayInn Guest","mobile":"0123456789","occupants":[],"requests":null}')::text
        from source,account a where a.email=:'account' returning id
      )
      insert into booked_stay select (jsonb_populate_record(null::booked_stay,
        to_jsonb(source.s)||jsonb_build_object('booking_id',fixture.id,'email',:'account'))).*
      from source,fixture returning hotel_id;
    `}).trim();
  expect(hotel).toMatch(/^[0-9a-f-]{36}$/);
  const visitor=await playwright.request.newContext({baseURL:'https://localhost:8444'});
  try {
    const url='/api/v1/hotels/'+hotel;
    const before=await (await visitor.get(url)).json();
    await page.goto('/my-trips?group=PAST');
    await page.getByRole('link',{name:'Write a review'}).click();
    const publish=page.getByRole('button',{name:'Publish review'});
    await expect(publish).toBeDisabled();
    await page.getByRole('radio',{name:'5'}).check();
    const text='A quiet stay <b>'+randomUUID()+'</b>';
    await page.getByLabel('Feedback (optional)').fill(text);
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(360);
    await publish.click();
    await expect(page.getByText('Your review is published.')).toBeVisible();
    if(process.env.STAYINN_REVIEW_RESTART==='1'){
      execFileSync('docker',['restart','stayinn-catalog-backend-1'],{timeout:60000});
      await expect.poll(async()=>(await visitor.get(url)).status(),{timeout:180000}).toBe(200);
    }
    await page.reload();
    await expect(page.getByText('Your review is published.')).toBeVisible();
    await expect(publish).toHaveCount(0);
    const after=await (await visitor.get(url)).json();
    expect(after.reviewCount).toBe(before.reviewCount+1);
    const reviews=await (await visitor.get(url+'/reviews')).json();
    expect(reviews.items[0]).toEqual({firstName:'StayInn',rating:5,stayMonth:expect.any(String),text});
    await page.goto('/hotels/'+hotel);
    await expect(page.getByText(text,{exact:true})).toBeVisible();
  } finally { await visitor.dispose(); }
});
