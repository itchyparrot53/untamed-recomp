// Tests the website's disc check with small made-up images, and that it looks for the same disc as the app.
//     node scripts/test-site.mjs [your.iso]
// With your own disc image, which is only read, it also tests that one, and one cut short.
import { readFileSync } from 'node:fs';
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
