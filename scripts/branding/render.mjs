import { createRequire } from 'node:module';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const require = createRequire(path.join(root, 'services/frontend/package.json'));
const { chromium } = require('@playwright/test');
const svg = await readFile(path.join(root, 'assets/brand/narto-symbol.svg'), 'utf8');
const browser = await chromium.launch({ channel: 'chromium' });
try {
  for (const size of [32, 180, 192, 512]) {
    const page = await browser.newPage({ viewport: { width: size, height: size } });
    await page.setContent(`<style>body{margin:0}svg{display:block;width:100vw;height:100vh}</style>${svg}`);
    await page.screenshot({ path: path.join(root, `services/frontend/public/icon-${size}.png`), omitBackground: true });
    await page.close();
  }
} finally { await browser.close(); }
