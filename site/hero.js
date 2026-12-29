// The first thing on the page: a disc that turns into pixels, which become a handheld, and back again. It's an AYN Thor, seen from above, open.
// Drawn by the graphics chip, without a library. The page works the same without it.

const WIDE = 100, TALL = 126, R = 65, HOLE = 9; // in pixels of the picture

// ---------------------------------------------------------------- the handheld

const RIM = [.78, .75, .71], BODY = [.23, .215, .21], GAP = [.09, .085, .08], KEY = [.5, .48, .46], GOLD = [.94, .77, .4];

/** How far a point is from a box with round corners. Less than 0 is inside. */
function box(x, y, left, top, right, bottom, round) {
  const dx = Math.abs(x - (left + right) / 2) - (right - left) / 2 + round, dy = Math.abs(y - (top + bottom) / 2) - (bottom - top) / 2 + round;
  return Math.hypot(Math.max(dx, 0), Math.max(dy, 0)) + Math.min(Math.max(dx, dy), 0) - round;
}
/** A sunset, for the screens. down: 0 at the top, 1 at the bottom. */
const glow = down => [.34 + .6 * down, .05 + .56 * down ** 1.7, .09 + .13 * down];

/** The colour of a pixel, or nothing beside the handheld. */
function thor(x, y) {
  const lid = box(x, y, 0, 0, 100, 60, 5), base = box(x, y, 0, 64, 100, 126, 6), hinge = Math.min(box(x, y, 6, 59, 24, 65, 1), box(x, y, 76, 59, 94, 65, 1), box(x, y, 26, 60, 74, 64, 0));
  if (Math.min(lid, base, hinge) > 0) return;
  if (box(x, y, 6, 5, 94, 55, 1) < 0) return glow((y - 5) / 50);
  if (box(x, y, 25, 69, 75, 112, 1) < 0) return glow((y - 69) / 43).map(v => v * .62);
  for (const [cx, cy] of [[12.5, 79], [87.5, 99]]) {
    const r = Math.hypot(x - cx, y - cy);
    if (r < 5) return KEY;
    if (r < 6.2) return GAP;
    if (r < 7.3) return GOLD;
  }
  const cross = (out) => Math.min(box(x, y, 6 - out, 97 - out, 19 + out, 101 + out, 0), box(x, y, 10.5 - out, 92.5 - out, 14.5 + out, 105.5 + out, 0));
  if (cross(0) < 0) return KEY;
  if (cross(1.2) < 0) return GAP;
  for (const [dx, dy] of [[0, -5.5], [0, 5.5], [-5.5, 0], [5.5, 0]]) {
    const r = Math.hypot(x - 87.5 - dx, y - 80 - dy);
    if (r < 2.6) return KEY;
    if (r < 3.7) return GAP;
  }
  if (box(x, y, 8, 115, 17, 116, 0) < 0 || box(x, y, 83, 115, 92, 116, 0) < 0) return GAP;
  // Light falls on it from the top left.
  const light = 1.25 - .5 * (x + y) / (WIDE + TALL);
  return (Math.min(lid, base) > -1.1 && hinge > 0 ? RIM : BODY).map(v => v * light);
}

/** Every pixel's place in the disc, its place in the handheld, its colour there, and some chance. */
function pixels() {
  const disc = [], held = [];
  for (let y = -R; y < R; y++) for (let x = -R; x < R; x++) { const r = Math.hypot(x + .5, y + .5); if (r < R + .7 && r > HOLE - .7) disc.push([x + .5, y + .5]); }
  for (let y = 0; y < TALL; y++) for (let x = 0; x < WIDE; x++) { const c = thor(x + .5, y + .5); if (c) held.push([x + .5 - WIDE / 2, y + .5 - TALL / 2, ...c]); }
  const count = Math.max(disc.length, held.length), rows = [];
  // Both go from top to bottom, so nothing has far to go.
  for (let i = 0; i < count; i++) rows.push(...disc[Math.floor(i * disc.length / count)], ...held[Math.floor(i * held.length / count)], Math.random(), Math.random(), Math.random());
  return new Float32Array(rows);
}

// ---------------------------------------------------------------- how it's drawn

const VERTEX = `#version 300 es
precision highp float;
layout(location = 0) in vec2 from;
layout(location = 1) in vec2 to;
layout(location = 2) in vec3 paint;
layout(location = 3) in vec3 chance;
uniform vec2 screen, middle, pointer;
uniform float cell, become, time;
flat out vec2 place;
flat out vec3 color;
flat out float gone;
void main() {
  // They leave from one corner to the other, each by a small way round.
  float turn = clamp(become * 2. - (from.x + from.y + ${2 * R}.) / ${4 * R}. * .7 - chance.x * .3, 0., 1.);
  gone = turn * turn * (3. - 2. * turn);
  float away = sin(gone * 3.1416), a = chance.y * 6.2832;
  vec2 p = mix(from, to, gone) + vec2(cos(a), sin(a)) * away * (3. + 24. * chance.z * chance.z) + normalize(from) * away * 7.;
  // The pointer pushes them aside a little.
  vec2 off = p - pointer;
  p += normalize(off + .001) * 5. * smoothstep(13., 0., length(off));
  place = from;
  float light = fract(time * .13) * 420. - 120.;
  color = paint + vec3(1., .9, .75) * .3 * smoothstep(16., 0., abs(to.x + to.y * .5 + 60. - light));
  vec2 at = floor(middle + p * cell + .25) + .5 * mod(cell, 2.); // .25: a rounding error must not move it to the next place
  gl_Position = vec4(at.x / screen.x * 2. - 1., 1. - at.y / screen.y * 2., 0., 1.);
  gl_PointSize = cell;
}`;

const PIXEL = `#version 300 es
precision highp float;
flat in vec2 place;
flat in vec3 color;
flat in float gone;
uniform float grid, time, cell;
out vec4 result;
vec3 disc(vec2 p) {
  float r = length(p) / ${R}., w = atan(p.y, p.x);
  float sheen = pow(.5 + .5 * cos(2. * (w - time * .9)), 5.), thin = pow(.5 + .5 * cos(2. * (w - time * .9) - 1.3), 9.);
  vec3 c = vec3(.56, .55, .55) + .12 * cos(w - 2.2);
  c = mix(c, mix(vec3(1., .84, .5), vec3(.92, .2, .16), smoothstep(.35, .95, r)), sheen * .95) + thin * .35;
  c *= .94 + .06 * sin(r * 260.);
  if (r < .34) c = vec3(.4, .39, .39) + sheen * .25;                    // the part without data
  c *= 1. - .45 * smoothstep(.012, .0, abs(r - .34)) - .3 * smoothstep(.01, .0, abs(r - .22));
  return c + .25 * smoothstep(.02, 0., abs(r - .985));
}
void main() {
  vec2 in_ = gl_PointCoord - .5, p = place + in_ * (1. - grid);
  float r = length(p), whole = clamp((${R}. - r) * cell, 0., 1.) * clamp((r - ${HOLE}.) * cell, 0., 1.);
  // A thin line stays free between the pixels, if they're large enough for one.
  float line = cell < 4. ? 0. : floor(cell / 5. + .5) / cell;
  float alpha = mix(whole, 1., grid) * (max(gl_PointCoord.x, gl_PointCoord.y) > 1. - line ? 1. - grid : 1.);
  if (alpha < .01) discard;
  result = vec4(mix(disc(p), color, smoothstep(.35, .9, gone)) * alpha, alpha);
}`;

function program(gl) {
  const p = gl.createProgram();
  for (const [kind, text] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, PIXEL]]) {
    const s = gl.createShader(kind);
    gl.shaderSource(s, text);
    gl.compileShader(s);
    gl.attachShader(p, s);
  }
  gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw Error(gl.getAttachedShaders(p).map(s => gl.getShaderInfoLog(s)).join('') || gl.getProgramInfoLog(p));
  gl.useProgram(p);
  return Object.fromEntries(['screen', 'middle', 'pointer', 'cell', 'become', 'time', 'grid'].map(name => [name, gl.getUniformLocation(p, name)]));
}

/** Draws on the canvas, at the place on the page that spot has. Returns whether this browser can. */
export function start(canvas, spot) {
  const gl = canvas.getContext('webgl2', { antialias: false, depth: false, powerPreference: 'low-power' });
  if (!gl) return false;
  const still = matchMedia('(prefers-reduced-motion: reduce)'), at = program(gl), data = pixels(), row = 10;
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
  [[2, 0], [2, 2], [3, 4], [3, 7]].forEach(([size, from], i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, size, gl.FLOAT, false, row * 4, from * 4); });
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);

  let time = 0, before = 0, frame = 0, seen = true, mouse = null;
  // One round takes 12 seconds: the disc, its pixels, the handheld for 4.5 seconds, and the same way back.
  const ramp = (from, long) => Math.min(1, Math.max(0, (time % 12 - from) / long));
  const between = (there, back, long) => still.matches ? 1 : ramp(there, long) - ramp(back, long);

  function draw() {
    const page = canvas.getBoundingClientRect(), b = spot.getBoundingClientRect(), k = Math.min(devicePixelRatio || 1, 2);
    const w = Math.round(page.width * k), h = Math.round(page.height * k), cell = Math.max(1, Math.floor(b.height * k / (R * 2)));
    if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
    const x = (b.left + b.width / 2 - page.left) * k, y = (b.top + b.height / 2 - page.top) * k;
    gl.viewport(0, 0, w, h);
    gl.clear(gl.COLOR_BUFFER_BIT);
    gl.uniform2f(at.screen, w, h);
    gl.uniform2f(at.middle, Math.round(x), Math.round(y));
    if (mouse) gl.uniform2f(at.pointer, ((mouse[0] - page.left) * k - x) / cell, ((mouse[1] - page.top) * k - y) / cell); else gl.uniform2f(at.pointer, 1e4, 1e4);
    gl.uniform1f(at.cell, cell);
    gl.uniform1f(at.time, time);
    gl.uniform1f(at.grid, between(1.3, 11.1, .6));
    gl.uniform1f(at.become, between(1.8, 8.7, 2.4));
    gl.drawArrays(gl.POINTS, 0, data.length / row);
  }
  function tick(now) {
    time += Math.min(.05, Math.max(0, now - before) / 1000);
    before = now;
    draw();
    frame = requestAnimationFrame(tick);
  }
  function run() {
    cancelAnimationFrame(frame);
    if (still.matches) { time = 0; mouse = null; draw(); }
    else if (seen && !document.hidden) { before = performance.now(); frame = requestAnimationFrame(tick); }
  }

  canvas.parentElement.addEventListener('pointermove', e => { if (e.pointerType === 'mouse' && !still.matches) mouse = [e.clientX, e.clientY]; });
  canvas.parentElement.addEventListener('pointerleave', () => { mouse = null; });
  new IntersectionObserver(([e]) => { seen = e.isIntersecting; run(); }).observe(canvas);
  new ResizeObserver(() => { if (still.matches) draw(); }).observe(canvas);
  document.addEventListener('visibilitychange', run);
  still.addEventListener('change', run);
  canvas.addEventListener('webglcontextlost', () => { cancelAnimationFrame(frame); canvas.hidden = true; });
  run();
  return true;
}
