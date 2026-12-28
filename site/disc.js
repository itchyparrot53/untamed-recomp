// Checks an Xbox 360 disc image the way the app does, in android/java/com/untamed/recomp/Disc.java.
// It reads a few small parts of the file, where it is. Nothing is sent anywhere.

const TITLE_ID = 0x545107DE;
// SHA-256 of the default.xex on the right disc.
const XEX_SHA256 = '966cfb0ca25816b10f639db7695b1bf98d95434faab95c0c2c56ead4dc279327';

const SECTOR = 2048;
const GAME_OFFSETS = [0, 0xFB20, 0x20600, 0x2080000, 0xFD90000];
const MAGIC = 'MICROSOFT*XBOX*MEDIA';
const MAX_TABLE = 32 << 20, MAX_PROGRAM = 64 << 20, MAX_ENTRIES = 200000, DIRECTORY = 0x10;

/** `problem` is not-a-disc, other-game, other-version, cut-short or damaged. */
export class DiscError extends Error {
  constructor(problem, detail) {
    super(detail);
    this.problem = problem;
  }
}

const latin = bytes => String.fromCharCode(...bytes);

async function read(file, offset, length, limit) {
  if (length > limit) throw new DiscError('damaged', 'a part is too large');
  if (offset + length > file.size) throw new DiscError('cut-short', 'ends early');
  return new DataView(await file.slice(offset, offset + length).arrayBuffer());
}
const bytes = (view, at, length) => new Uint8Array(view.buffer, view.byteOffset + at, length);

async function findGame(file) {
  for (const offset of GAME_OFFSETS) {
    const at = offset + 32 * SECTOR;
    if (at + MAGIC.length <= file.size && latin(bytes(await read(file, at, MAGIC.length, 64), 0, MAGIC.length)) === MAGIC) return offset;
  }
  throw new DiscError('not-a-disc', 'no Xbox 360 file system');
}

async function listFiles(file) {
  const game = await findGame(file), volume = await read(file, game + 32 * SECTOR + MAGIC.length, 8, 8);
  const folders = [{ path: '', offset: game + volume.getUint32(0, true) * SECTOR, length: volume.getUint32(4, true) }], files = [];
  let count = 0;
  for (const folder of folders) {
    if (!folder.length) continue;
    const table = await read(file, folder.offset, folder.length, MAX_TABLE), open = [0], seen = new Set();
    for (const at of open) {
      if (seen.has(at) || ++count > MAX_ENTRIES) throw new DiscError('damaged', 'file list repeats');
      seen.add(at);
      if (at + 14 > table.byteLength || at + 14 + table.getUint8(at + 13) > table.byteLength) throw new DiscError('damaged', 'file list ends early');
      const left = table.getUint16(at, true), right = table.getUint16(at + 2, true);
      // An empty part of the table is filled with FF.
      if (left === 0xFFFF && right === 0xFFFF) continue;
      if (left) open.push(left * 4);
      if (right) open.push(right * 4);
      const entry = {
        path: folder.path + latin(bytes(table, at + 14, table.getUint8(at + 13))),
        offset: game + table.getUint32(at + 4, true) * SECTOR,
        length: table.getUint32(at + 8, true),
      };
      if (table.getUint8(at + 12) & DIRECTORY) folders.push({ ...entry, path: entry.path + '/' });
      else files.push(entry);
    }
  }
  return files;
}

/** The title ID that the program names in its execution info. */
function titleId(xex) {
  if (xex.byteLength < 24 || xex.getUint32(0) !== 0x58455832) return 0;
  const count = xex.getUint32(20);
  for (let i = 0; i < count && 24 + i * 8 + 8 <= xex.byteLength; i++) {
    if (xex.getUint32(24 + i * 8) !== 0x40006) continue;
    const at = xex.getUint32(24 + i * 8 + 4);
    return at + 16 <= xex.byteLength ? xex.getUint32(at + 12) : 0;
  }
  return 0;
}

/** Resolves when `file` is the right disc, whole. Throws a DiscError when it is not. */
export async function check(file) {
  const files = await listFiles(file), xex = files.find(f => f.path.toLowerCase() === 'default.xex');
  if (!xex) throw new DiscError('other-game', 'no default.xex');
  // The files stand in any order: the last byte that one of them needs is what a whole image has.
  const needed = files.reduce((most, f) => Math.max(most, f.offset + f.length), 0);
  if (needed > file.size) throw new DiscError('cut-short', `needs ${needed} bytes, has ${file.size}`);
  const program = await read(file, xex.offset, xex.length, MAX_PROGRAM);
  if (titleId(program) !== TITLE_ID) throw new DiscError('other-game', `title ${titleId(program).toString(16)}`);
  const hash = [...new Uint8Array(await crypto.subtle.digest('SHA-256', program))].map(b => b.toString(16).padStart(2, '0')).join('');
  if (hash !== XEX_SHA256) throw new DiscError('other-version', `default.xex ${hash}`);
  return { files: files.length };
}
