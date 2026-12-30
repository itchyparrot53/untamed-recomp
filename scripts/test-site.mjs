// Tests the website: that the pages are whole, and its disc check, with small made-up images. It has to look for the same
// disc as the app.
//     node scripts/test-site.mjs [your.iso]
// With your own disc image, which is only read, it also tests that one, and one cut short.
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { open } from 'node:fs/promises';
import { check } from '../site/disc.js';

const root = new URL('..', import.meta.url);
let failed = 0;
const expect = (what, good) => { console.log(good ? 'ok     ' : 'FAILED ', what); failed += good ? 0 : 1; };
const result = file => check(file).then(() => 'right', e => e.problem ?? `${e}`);

const app = readFileSync(new URL('android/java/com/untamed/recomp/Disc.java', root), 'utf8');
const site = readFileSync(new URL('site/disc.js', root), 'utf8');
for (const constant of [/XEX_SHA256 = ["']([0-9a-f]{64})/, /TITLE_ID = (\w+)/, /GAME_OFFSETS = [{[](.+)[}\]];/]) {
  expect(`same as the app: ${constant.source.split(' ')[0]}`, app.match(constant)[1] === site.match(constant)[1]);
}

// The pages. Their rules for the browser forbid styles and scripts inside them, so one that slips in would just not work.
const all = pattern => text => [...text.matchAll(pattern)].map(m => m[1]);
const page = readFileSync(new URL('site/index.html', root), 'utf8'), ids = all(/\bid="([^"]+)"/g)(page);
const files = new Set(all(/\b(?:src|srcset|poster|href)="([^":#]+)"/g)(page).filter(f => f !== './'));
for (const f of all(/url\("([^"]+)"\)/g)(readFileSync(new URL('site/style.css', root), 'utf8'))) files.add(f);
const missing = [...files].filter(f => !existsSync(new URL(`site/${f}`, root)));
const lost = [...all(/href="#([^"]+)"/g)(page), ...all(/(?:aria-controls|aria-labelledby|popovertarget)="([^"]+)"/g)(page)].filter(id => !ids.includes(id));
const used = [...files, 'assets/share.png', 'assets/fonts/LICENSE.txt'];
const unused = readdirSync(new URL('site/assets/', root), { recursive: true, withFileTypes: true }).filter(f => f.isFile())
  .map(f => `${f.parentPath ?? f.path}/${f.name}`.replaceAll('\\', '/').replace(/^.*?\/site\//, '').replaceAll('//', '/')).filter(f => !used.includes(f));
expect(`every file is there${missing.length ? `: not ${missing}` : ''}`, !missing.length);
expect(`every file is used${unused.length ? `: not ${unused}` : ''}`, !unused.length);
expect(`every link inside the page goes somewhere${lost.length ? `: not ${lost}` : ''}`, !lost.length);
expect('every name is used once', new Set(ids).size === ids.length);
expect('no styles or scripts inside the page', !/\sstyle=|\son\w+=|<style|<script(?![^>]*\ssrc=)/.test(page));
expect('nothing is loaded from elsewhere', !/\b(?:src|srcset)="https?:|<link rel="(?:stylesheet|preload|icon)" href="https?:/.test(page));
expect('every picture has words and a size', all(/<img ([^>]+)>/g)(page).every(img => / alt="/.test(` ${img}`) && /width="\d+" height="\d+"/.test(img)));
expect('it names this version', page.includes(`v${readFileSync(new URL('VERSION', root), 'utf8').trim()}<`));

/** A small image with one file. */
function disc(name, content, listed = content.length) {
  const data = new Uint8Array(36 * 2048), view = new DataView(data.buffer), text = new TextEncoder(), table = 33 * 2048;
  data.set(text.encode('MICROSOFT*XBOX*MEDIA'), 32 * 2048);
  view.setUint32(32 * 2048 + 20, 33, true);
  view.setUint32(32 * 2048 + 24, 2048, true);
  view.setUint32(table + 4, 34, true);
  view.setUint32(table + 8, listed, true);
  data[table + 13] = name.length;
  data.set(text.encode(name), table + 14);
  data.set(content, 34 * 2048);
  return new Blob([data]);
}
function xex(title) {
  const data = new DataView(new ArrayBuffer(64));
  for (const [at, value] of [[0, 0x58455832], [20, 1], [24, 0x40006], [28, 40], [52, title]]) data.setUint32(at, value);
  return new Uint8Array(data.buffer);
}

for (const [what, file, problem] of [
  ['a zip', new Blob(['PK\x03\x04']), 'not-a-disc'],
  ['an empty file', new Blob([]), 'not-a-disc'],
  ['a disc without a program', disc('readme.txt', new Uint8Array(100)), 'other-game'],
  ['another game', disc('default.xex', xex(0x11223344)), 'other-game'],
  ['another version', disc('default.xex', xex(0x545107DE)), 'other-version'],
  ['a disc cut short', disc('default.xex', xex(0x545107DE), 1 << 20), 'cut-short'],
]) expect(`${what}: ${problem}`, await result(file) === problem);

if (process.argv[2]) {
  // Node's own openAsBlob gets the size wrong above 4 GB, so this stands in for the browser's File.
  const image = await open(process.argv[2], 'r'), whole = (await image.stat()).size, start = performance.now();
  const upTo = size => ({ size, slice: (from, to) => ({
    arrayBuffer: async () => { const part = new Uint8Array(to - from); await image.read(part, 0, part.length, from); return part.buffer; },
  }) });
  expect('your disc: right', await result(upTo(whole)) === 'right');
  console.log(`        in ${Math.round(performance.now() - start)} ms`);
  expect('your disc cut short: cut-short', await result(upTo(300 * 2 ** 20)) === 'cut-short');
  await image.close();
}
console.log(failed ? `${failed} FAILED` : 'PASS');
process.exit(failed ? 1 : 0);
