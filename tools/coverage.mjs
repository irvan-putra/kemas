#!/usr/bin/env node
// Measures what the site's own script executes in a real browser.
//
//     node tools/coverage.mjs
//
// Serves site/ over http (the page loads its wasm runtime and its model, which
// file:// refuses), loads it in headless Chrome, puts the repository's own test
// photo in both slots, presses Compare and waits for the page to finish, then
// prints the ranges V8 executed. Exits non-zero when a check fails, so a run
// that breaks the page is red.
//
// Needs Node 22 or newer (the CDP client is the global WebSocket) and a
// Chrome/Chromium binary (CHROME_PATH overrides the search).

import { readFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { createRequire } from 'node:module';
import { dirname, extname, join, normalize } from 'node:path';
import { fileURLToPath } from 'node:url';

const require = createRequire(import.meta.url);
const { collect } = require('./v8-coverage.cjs');

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const SITE = join(ROOT, 'site');
const PHOTO = join(ROOT, 'app', 'src', 'test', 'resources', 'testdata', 'overlay.jpg');
const TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.tflite': 'application/octet-stream',
  '.wasm': 'application/wasm',
};

const server = createServer(async (request, response) => {
  const path = normalize(decodeURIComponent(new URL(request.url, 'http://x').pathname));
  const file = join(SITE, path === '/' ? 'index.html' : path);
  try {
    const body = await readFile(file);
    response.writeHead(200, { 'content-type': TYPES[extname(file)] || 'application/octet-stream' });
    response.end(body);
  } catch {
    response.writeHead(404);
    response.end('not found');
  }
});
await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
const base = `http://127.0.0.1:${server.address().port}/`;

const checks = [];
function check(name, ok, detail) {
  checks.push({ name, ok, detail });
}

async function evaluate(cdp, sessionId, expression) {
  const result = await cdp.send(
    'Runtime.evaluate',
    { expression, returnByValue: true, awaitPromise: true },
    sessionId
  );
  if (result.exceptionDetails) {
    throw new Error(result.exceptionDetails.exception?.description || result.exceptionDetails.text);
  }
  return result.result.value;
}

async function setFile(cdp, sessionId, selector, path) {
  const { root } = await cdp.send('DOM.getDocument', { depth: -1 }, sessionId);
  const { nodeId } = await cdp.send('DOM.querySelector', { nodeId: root.nodeId, selector }, sessionId);
  if (!nodeId) throw new Error(`no element matched ${selector}`);
  await cdp.send('DOM.setFileInputFiles', { files: [path], nodeId }, sessionId);
}

let result;
try {
  result = await collect({
    url: base,
    settleMs: 300,
    setup: async ({ cdp, sessionId, sleep }) => {
      check(
        'compare starts disabled with no photos',
        (await evaluate(cdp, sessionId, 'document.getElementById("go").disabled')) === true,
        'enabled'
      );

      await setFile(cdp, sessionId, '#fB2', PHOTO);
      await setFile(cdp, sessionId, '#fA2', PHOTO);

      let ready = '';
      for (let i = 0; i < 100; i += 1) {
        ready = await evaluate(cdp, sessionId, 'document.getElementById("status").textContent');
        if (ready === 'Ready.') break;
        await sleep(100);
      }
      check('both photos load and the page says Ready.', ready === 'Ready.', ready);
      check(
        'compare enables once both photos are in',
        (await evaluate(cdp, sessionId, 'document.getElementById("go").disabled')) === false,
        'disabled'
      );

      await evaluate(cdp, sessionId, 'document.getElementById("go").click()');

      let status = '';
      for (let i = 0; i < 600; i += 1) {
        status = await evaluate(cdp, sessionId, 'document.getElementById("status").textContent');
        if (status.startsWith('Done in') || status.startsWith('Error:')) break;
        await sleep(100);
      }
      check('the run finishes', status.startsWith('Done in'), status);

      // The same photo in both slots is the no-change case: no changed pixels,
      // and the verdict has to say a count says nothing about washing.
      const pct = await evaluate(cdp, sessionId, 'document.getElementById("pct").textContent');
      check('no pixels changed between two copies of one photo', pct === '0.0%', pct);

      const out = await evaluate(
        cdp,
        sessionId,
        'JSON.stringify([document.getElementById("out").hidden, document.getElementById("verdict").textContent.slice(0, 40)])'
      );
      const [hidden, verdict] = JSON.parse(out);
      check('the result card is shown', hidden === false, String(hidden));
      check(
        'the verdict does not read a count as a wash',
        /^(Can't assess this one|Same number of recognized items)/.test(verdict),
        verdict
      );

      const overlay = await evaluate(
        cdp,
        sessionId,
        '(function () { var c = document.getElementById("ov"); return c.width + "x" + c.height; })()'
      );
      check('the change view is drawn at the cropped size', /^\d+x\d+$/.test(overlay), overlay);
    },
  });
} finally {
  server.close();
}

for (const { name, ok, detail } of checks) {
  console.log(`${ok ? 'PASS' : 'FAIL'} ${name}${ok ? '' : ' :: got ' + detail}`);
}

const totals = new Map();
for (const entry of result.scripts) {
  if (!entry.url) continue;
  let covered = 0;
  let total = 0;
  for (const fn of entry.functions) {
    for (const range of fn.ranges) {
      total += 1;
      if (range.count > 0) covered += 1;
    }
  }
  const previous = totals.get(entry.url) || { covered: 0, total: 0 };
  totals.set(entry.url, { covered: previous.covered + covered, total: previous.total + total });
}
const files = [...totals.entries()]
  .map(([url, counts]) => ({ url, ...counts }))
  .sort((a, b) => a.url.localeCompare(b.url));
const covered = files.reduce((n, f) => n + f.covered, 0);
const total = files.reduce((n, f) => n + f.total, 0);
console.log(`browser coverage (kemas): ${files.length} scripts, ranges ${covered}/${total}`);
for (const f of files) console.log(`  ${new URL(f.url).pathname} ${f.covered}/${f.total}`);
for (const error of result.consoleErrors) console.error(`page error: ${error}`);

process.exit(checks.every((c) => c.ok) ? 0 : 1);
