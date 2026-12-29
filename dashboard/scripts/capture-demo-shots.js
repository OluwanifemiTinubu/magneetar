/**
 * Capture real dashboard screenshots from the demo account.
 *
 *   MT_DEMO_TOKEN=<jwt> node scripts/capture-demo-shots.js
 *
 * The token comes from `POST /api/auth/user/login` (or from
 * `create_user_tokens()` on the server). Output goes to MT_SHOT_DIR
 * (default /tmp/demo-shots). Use these pictures in docs and the store
 * listing so every picture comes from the product itself.
 */
const { chromium } = require('playwright');
const fs = require('fs');

const BASE = process.env.MT_DASH_URL || 'http://localhost:3000';
const OUT = process.env.MT_SHOT_DIR || '/tmp/demo-shots';
const TOKEN = process.env.MT_DEMO_TOKEN || '';

fs.mkdirSync(OUT, { recursive: true });

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const PERSISTED = {
  state: {
    serverUrl: 'https://api.magneetar.me',
    apiKey: TOKEN,
    isAuthenticated: true,
    isConnected: true,
    sidebarOpen: true,
    mapCenter: { lat: 6.45, lng: 3.42 },
    followDevice: false,
    showTrail: true,
  },
  version: 0,
};

async function openDashboard(page, { openPanel = true, sidebarOpen = true } = {}) {
  const state = { ...PERSISTED, state: { ...PERSISTED.state, sidebarOpen } };
  await page.addInitScript((data) => {
    window.localStorage.setItem('magneetar-storage', JSON.stringify(data));
    // The dashboard layout also keeps the short-lived session copy.
    window.sessionStorage.setItem('mt_server_url', 'https://api.magneetar.me');
    window.sessionStorage.setItem('mt_api_key', data.state.apiKey);
  }, state);
  await page.goto(BASE + '/dashboard', { waitUntil: 'domcontentloaded', timeout: 90000 });
  await sleep(4000);
  // Close the first-run \"Install Magneetar\" sheet.
  const skip = page.locator('button:has-text("Skip for now")').first();
  if (await skip.isVisible().catch(() => false)) await skip.click();
  await sleep(3000);
  // Open the right panel; the sidebar is already open from the stored state.
  if (openPanel) {
    const panel = page.locator('button:has-text("Panel")').first();
    if (await panel.isVisible().catch(() => false)) await panel.click();
    await sleep(5000);
  }
  // Zoom out over the map so the whole Lagos route fits in the frame.
  const box = await page.locator('.leaflet-container').first().boundingBox();
  if (box) {
    await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
    for (let i = 0; i < 5; i += 1) {
      await page.mouse.wheel(0, 260);
      await sleep(500);
    }
  }
  await sleep(4000);
}

async function clickTab(page, label) {
  const tab = page.locator(`button:has-text("${label}")`).first();
  await tab.click({ timeout: 15000 }).catch(() => {});
  await sleep(3000);
}

(async () => {
  if (!TOKEN) throw new Error('Set MT_DEMO_TOKEN');
  const browser = await chromium.launch({ channel: 'chrome' });

  const desktop = await browser.newPage({
    viewport: { width: 1440, height: 900 },
    deviceScaleFactor: 2,
  });
  await openDashboard(desktop);

  const shots = [
    ['dashboard-waari', null],
    ['dashboard-commands', 'Commands'],
    ['dashboard-evidence', 'Evidence'],
    ['dashboard-media', 'Media'],
    ['dashboard-zones', 'Zones'],
  ];
  for (const [name, tab] of shots) {
    if (tab) await clickTab(desktop, tab);
    await desktop.screenshot({ path: `${OUT}/${name}.png` });
  }

  const mobile = await browser.newPage({
    viewport: { width: 414, height: 896 },
    deviceScaleFactor: 3,
    isMobile: true,
    hasTouch: true,
  });
  // The phone shot is the phone dashboard itself (map, device card, bottom
  // sheet), not a side drawer over a blurred map.
  await openDashboard(mobile, { openPanel: false, sidebarOpen: false });
  // Pick the first device from the phone's device list, so the bottom sheet
  // shows a real device card instead of "No device selected".
  const list = mobile.locator('button[aria-label="Open device list"]').first();
  if (await list.isVisible().catch(() => false)) await list.click();
  await sleep(1200);
  const firstDevice = mobile.locator('button:has-text("demo-pixel-8")').first();
  if (await firstDevice.isVisible().catch(() => false)) await firstDevice.click();
  await sleep(2000);
  // Tap outside the drawer (its backdrop) so the map is visible again.
  await mobile.mouse.click(390, 480).catch(() => {});
  await sleep(3500);
  await mobile.screenshot({ path: `${OUT}/dashboard-mobile.png` });

  await browser.close();
  console.log('shots in ' + OUT);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
