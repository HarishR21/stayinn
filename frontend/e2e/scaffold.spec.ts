import { expect, test } from '@playwright/test';

test.use({ baseURL: process.env['STAYINN_ORIGIN'] ?? 'https://localhost:8443' });

for (const width of [360, 768, 1440]) {
  test('TC-US01-01 navigation at ' + width, async ({ page }) => {
    await page.setViewportSize({ width, height: 800 });
    await page.goto('/');
    await expect(page.getByRole('heading', {level:1})).toContainText('Find your place');
    await expect(page.getByRole('img', {name:'StayInn'})).toHaveJSProperty('complete', true);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    await page.keyboard.press('Tab');
    await expect(page.getByText('Skip to content')).toBeFocused();
    await page.getByRole('link', { name: 'About', exact: true }).click();
    await expect(page).toHaveURL(/\/about$/);
    await page.reload();
    await expect(page.getByRole('heading',{level:1})).toContainText('From check-in');
  });
}

test('AC-OPS-01 documentation and unknown API requests', async ({ page }) => {
  await page.goto('/swagger-ui.html');
  await expect(page.getByRole('heading', { name: /StayInn API/ })).toBeVisible();
  const api = await page.request.get('/v3/api-docs');
  expect((await api.json()).info.title).toBe('StayInn API');
  const missing = await page.request.get('/api/v1/unknown');
  expect(missing.status()).toBe(404);
  expect(missing.headers()['content-type']).toContain('application/problem+json');
  expect(await missing.json()).toMatchObject({
    code: 'RESOURCE_NOT_FOUND', correlationId: missing.headers()['x-correlation-id'],
  });
  expect((await page.request.get('/actuator/metrics')).status()).toBe(404);
});
