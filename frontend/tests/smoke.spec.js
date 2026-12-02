import { test, expect } from '@playwright/test';

const BASE_URL = process.env.BASE_URL || 'http://localhost:5173';

const USERS = {
  donor: {
    email: process.env.TEST_DONOR_EMAIL || 'donor@lifelink.org',
    password: process.env.TEST_DONOR_PASSWORD || 'Password@123',
    role: 'DONOR',
    home: '/donor',
    routes: ['/donor', '/donor/profile', '/donor/settings', '/donor/history', '/donor/eligibility', '/donor/nearby', '/donor/responses']
  },
  hospital: {
    email: process.env.TEST_HOSPITAL_EMAIL || 'hospital@lifelink.org',
    password: process.env.TEST_HOSPITAL_PASSWORD || 'Password@123',
    role: 'REQUESTER',
    home: '/hospital',
    routes: ['/hospital', '/hospital/create', '/hospital/history', '/hospital/profile', '/hospital/staff', '/hospital/settings']
  },
  admin: {
    email: process.env.TEST_ADMIN_EMAIL || 'admin@lifelink.org',
    password: process.env.TEST_ADMIN_PASSWORD || 'Password@123',
    role: 'ADMIN',
    home: '/admin',
    routes: ['/admin', '/admin/hospitals', '/admin/donors', '/admin/requests', '/admin/profile', '/admin/account', '/admin/email', '/admin/audit']
  }
};

async function loginAs(page, creds) {
  await page.goto(`${BASE_URL}/login`);
  await page.fill('input[type="email"]', creds.email);
  await page.fill('input[type="password"]', creds.password);
  await page.click('button[type="submit"]');
  await page.waitForURL(`**${creds.home}**`, { timeout: 10000 });
}

test.describe('GoldenHour Route, Map & Motion Smoke Tests', () => {
  test('Hospital account-menu pages in sequence do not trigger logout', async ({ page }) => {
    const consoleErrors = [];
    page.on('console', msg => {
      if (msg.type() === 'error') consoleErrors.push(msg.text());
    });

    await loginAs(page, USERS.hospital);

    const hospitalSequence = ['/hospital/profile', '/hospital/staff', '/hospital/settings'];
    for (const route of hospitalSequence) {
      await page.goto(`${BASE_URL}${route}`);
      await page.waitForLoadState('networkidle');

      expect(page.url()).not.toContain('/login');
      expect(page.url()).toContain(route);

      const token = await page.evaluate(() => localStorage.getItem('accessToken'));
      expect(token).toBeTruthy();

      const heading = page.locator('h1, h2');
      await expect(heading.first()).toBeVisible();
    }

    const fatalErrors = consoleErrors.filter(e => !e.includes('favicon') && !e.includes('404'));
    expect(fatalErrors).toHaveLength(0);
  });

  test('Donor profile loads without No QueryClient crash and stays logged in', async ({ page }) => {
    const consoleErrors = [];
    page.on('console', msg => {
      if (msg.type() === 'error') consoleErrors.push(msg.text());
    });

    await loginAs(page, USERS.donor);

    await page.goto(`${BASE_URL}/donor/profile`);
    await page.waitForLoadState('networkidle');

    expect(page.url()).toContain('/donor/profile');
    expect(page.url()).not.toContain('/login');

    const token = await page.evaluate(() => localStorage.getItem('accessToken'));
    expect(token).toBeTruthy();

    await expect(page.locator('text=No QueryClient set')).toHaveCount(0);
    await expect(page.locator('h1, h2').first()).toBeVisible();

    const fatalErrors = consoleErrors.filter(e => e.includes('QueryClient'));
    expect(fatalErrors).toHaveLength(0);
  });

  for (const [roleKey, config] of Object.entries(USERS)) {
    test(`Role ${roleKey} visits all registered routes`, async ({ page }) => {
      await loginAs(page, config);

      for (const route of config.routes) {
        await page.goto(`${BASE_URL}${route}`);
        await page.waitForLoadState('domcontentloaded');
        expect(page.url()).not.toContain('/login');
        const token = await page.evaluate(() => localStorage.getItem('accessToken'));
        expect(token).toBeTruthy();
      }
    });
  }

  for (const [roleKey, config] of Object.entries(USERS)) {
    const sampleQuestion =
      roleKey === 'donor' ? 'When can I donate next?' :
      roleKey === 'hospital' ? 'Is my hospital approved?' :
      'How many hospitals are pending?';

    test(`Jaanu assistant responds for ${roleKey} within 5s`, async ({ page }) => {
      await loginAs(page, config);

      const launcher = page.locator('button[aria-label="Open Jaanu assistant"]');
      await expect(launcher).toBeVisible({ timeout: 5000 });
      await launcher.click();

      const dialog = page.locator('div[role="dialog"][aria-label="Jaanu assistant"]');
      await expect(dialog).toBeVisible();
      await expect(dialog.locator('button:text-is("EN")')).toHaveCount(0);

      const chatResponsePromise = page.waitForResponse(
        res => res.url().includes('/api/v1/chat') && res.request().method() === 'POST',
        { timeout: 5000 }
      );

      const textarea = dialog.locator('textarea[aria-label="Type your message"]');
      await textarea.fill(sampleQuestion);
      await dialog.locator('button[type="submit"]').click();

      const chatRes = await chatResponsePromise;
      expect(chatRes.status()).toBe(200);

      const body = await chatRes.json();
      expect(body.reply).toBeTruthy();
      expect(body.source).not.toBe('error');

      await expect(dialog.getByText(body.reply)).toBeVisible({ timeout: 5000 });
      await expect(dialog.getByText(/unavailable right now|something went wrong/i)).toHaveCount(0);
    });
  }

  test('Donor /donor/nearby loads map cleanly with no 401/403 tiles, holds zoom after - - +, reveals © credits, and opens /credits', async ({ page }) => {
    const authFailures = [];
    page.on('response', (res) => {
      const url = res.url();
      const isTileUrl =
        url.includes('maptiler.com') ||
        url.includes('stadiamaps.com') ||
        url.includes('geoapify.com') ||
        url.includes('cartocdn.com') ||
        url.includes('/tiles/');
      if (isTileUrl && (res.status() === 401 || res.status() === 403)) {
        authFailures.push({ url, status: res.status() });
      }
    });

    await loginAs(page, USERS.donor);
    await page.goto(`${BASE_URL}/donor/nearby`);
    await page.waitForSelector('.leaflet-container', { timeout: 10000 });

    const staticGridVisible = await page.locator('[data-testid="map-static-grid"]').count();
    if (staticGridVisible === 0) {
      await page.waitForFunction(() => {
        const imgs = Array.from(document.querySelectorAll('.leaflet-tile-pane img.leaflet-tile'));
        return imgs.filter((img) => img.complete && img.naturalWidth > 0).length >= 4;
      }, { timeout: 15000 });
    }

    expect(authFailures).toEqual([]);
    await expect(page.locator('text=API KEY REQUIRED')).toHaveCount(0);
    await expect(page.locator('text=docs/MAP.md')).toHaveCount(0);

    const zoomOutBtn = page.locator('.leaflet-control-zoom-out');
    const zoomInBtn = page.locator('.leaflet-control-zoom-in');
    await zoomOutBtn.click();
    await page.waitForTimeout(300);
    await zoomOutBtn.click();
    await page.waitForTimeout(300);
    await zoomInBtn.click();
    await page.waitForTimeout(900);

    expect(authFailures).toEqual([]);

    if (staticGridVisible === 0) {
      const loadedTiles = await page.evaluate(() =>
        Array.from(document.querySelectorAll('.leaflet-tile-pane img.leaflet-tile'))
          .filter((img) => img.complete && img.naturalWidth > 0).length
      );
      expect(loadedTiles).toBeGreaterThanOrEqual(4);
    }

    const creditBtn = page.locator('button[aria-label="Map credits"]');
    await creditBtn.click();
    await expect(page.locator('[role="region"][aria-label="Map attribution"]')).toBeVisible();

    await page.goto(`${BASE_URL}/credits`);
    await expect(page.getByText('Map Credits & Attributions')).toBeVisible();
  });

  test('Donor dashboard transitions stay smooth (long tasks < 50ms) and primary controls respond within one frame', async ({ page }) => {
    await loginAs(page, USERS.donor);

    await page.evaluate(() => {
      window.__ghLongTasks = [];
      if ('PerformanceObserver' in window) {
        const obs = new PerformanceObserver((list) => {
          for (const entry of list.getEntries()) {
            window.__ghLongTasks.push(entry.duration);
          }
        });
        obs.observe({ entryTypes: ['longtask'] });
      }
    });

    await page.goto(`${BASE_URL}/donor`);
    await page.waitForLoadState('networkidle');

    const switchBtn = page.locator('button[role="switch"]');
    await expect(switchBtn).toBeVisible();
    const clickLatencyMs = await switchBtn.evaluate((el) => {
      const start = performance.now();
      el.dispatchEvent(new MouseEvent('click', { bubbles: true }));
      return performance.now() - start;
    });
    expect(clickLatencyMs).toBeLessThan(16);

    const longTasks = await page.evaluate(() => window.__ghLongTasks || []);
    const severeTasks = longTasks.filter((d) => d > 50);
    expect(severeTasks).toEqual([]);
  });
});
