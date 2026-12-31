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
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  });
}
