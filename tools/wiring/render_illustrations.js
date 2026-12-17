// Renders every SVG of a folder to PNG (used by illustrations.py). Usage: node render_illustrations.js <svgDir> <outDir> <w> <h>
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');
(async () => {
  const [dir, out, w, h] = process.argv.slice(2);
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: +w, height: +h }, deviceScaleFactor: 1.5 });
  for (const f of fs.readdirSync(dir).filter(n => n.endsWith('.svg'))) {
    await page.setContent(`<html><body style="margin:0">${fs.readFileSync(path.join(dir, f), 'utf8')}</body></html>`);
    await page.screenshot({ path: path.join(out, f.replace(/\.svg$/, '.png')), clip: { x: 0, y: 0, width: +w, height: +h } });
  }
  await browser.close();
})();
