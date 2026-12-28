import { check } from './disc.js';

const $ = id => document.getElementById(id);
const still = matchMedia('(prefers-reduced-motion: reduce)');

// ---------------------------------------------------------------- the disc check

const SAYS = {
  'not-a-disc': (name, packed) => packed
    ? [`${name} is packed.`, 'Unpack it first, then choose the .iso that was inside.']
    : [`${name} isn’t an Xbox 360 disc.`, 'The right file ends in .iso and is about 7 to 8 GB.'],
  'other-game': name => [`${name} is another game.`, 'It’s an Xbox 360 disc, but not MX vs. ATV Untamed.'],
  'other-version': () => ['Right game, wrong release.', 'Only the World version works with this app.'],
  'cut-short': name => [`${name} isn’t whole.`, 'The copy stopped early. Copy it again.'],
  damaged: name => [`${name} is damaged.`, 'Make a new copy from your disc.'],
};

let turn = 0;
function say(state, [title, more]) {
  $('drop').className = `drop ${state}`;
  $('verdict').textContent = title;
  $('verdictMore').textContent = more;
  $('choose').textContent = state === '' ? 'Choose the file' : 'Choose another file';
}
async function look(file) {
  if (!file) return;
  const mine = ++turn;
  say('checking', ['Checking…', file.name]);
  let result;
  try {
    await check(file);
    result = ['good', ['It’s the right disc, and it’s whole.', 'Copy it to your device, and you’re ready.']];
  } catch (e) {
    result = ['bad', e.problem ? SAYS[e.problem](file.name, /\.(zip|7z|rar)$/i.test(file.name)) : ['Your browser couldn’t read that file.', 'Try again, or let the app check it.']];
  }
  if (mine === turn) say(...result);
}
$('choose').onclick = () => $('file').click();
$('file').tabIndex = -1;
$('file').onchange = e => { look(e.target.files[0]); e.target.value = ''; };

// A file dropped beside the box would make the browser open it, so the whole page takes it.
let over = 0;
const hasFile = e => e.dataTransfer?.types.includes('Files');
addEventListener('dragenter', e => { if (hasFile(e)) { over++; $('drop').classList.add('over'); } });
addEventListener('dragleave', e => { if (hasFile(e) && --over <= 0) { over = 0; $('drop').classList.remove('over'); } });
addEventListener('dragover', e => { if (hasFile(e)) e.preventDefault(); });
addEventListener('drop', e => {
  if (!hasFile(e)) return;
  e.preventDefault();
  over = 0;
  look(e.dataTransfer.files[0]);
  $('check').scrollIntoView({ block: 'nearest' });
});

// ---------------------------------------------------------------- the jump

const RIDES = [['trophy', 'A truck'], ['bike', 'A motocross bike'], ['quad', 'A quad'], ['monster', 'A monster truck'], ['rail', 'A sand rail'], ['racer', 'A buggy']];
const ride = $('ride'), vehicle = $('vehicle'), canvas = $('dirt'), scene = $('scene'), ink = canvas.getContext('2d');
let at = 0, busy = false, dirt = [], thrown = 0;

$('next').onclick = async () => {
  if (busy) return;
  busy = true;
  at = (at + 1) % RIDES.length;
  const [name, words] = RIDES[at], next = new Image(), far = scene.clientWidth / 2 + ride.clientWidth;
  next.src = `assets/vehicles/${name}.svg`;
  await next.decode().catch(() => {});
  if (!still.matches) await ride.animate([{ transform: 'none' }, { transform: `translate(${far * .5}px,-6%) rotate(8deg)`, offset: .5 }, { transform: `translate(${far}px,45%) rotate(24deg)` }], { duration: 550, easing: 'ease-in' }).finished;
  vehicle.src = next.src;
  vehicle.width = next.naturalWidth;
  vehicle.height = next.naturalHeight;
  vehicle.alt = `${words} jumping over a desert at sunset`;
  dirt = [];
  if (still.matches) settle();
  else {
    thrown = 70;
    await ride.animate([{ transform: `translate(${-far}px,90%) rotate(-22deg)` }, { transform: `translate(${-far * .35}px,-4%) rotate(-10deg)`, offset: .55 }, { transform: 'none' }], { duration: 900, easing: 'cubic-bezier(.2,.6,.3,1)' }).finished;
  }
  busy = false;
};

/** Throws a bit of dirt from the back wheel, up and to the left. */
function throwDirt() {
  const at = ride.getBoundingClientRect(), b = canvas.getBoundingClientRect(), width = vehicle.offsetWidth, height = vehicle.offsetHeight;
  const left = at.left - b.left + (at.width - width) / 2, top = at.top - b.top, scale = ride.clientWidth / 480, puff = Math.random() < .3;
  return {
    x: left + width * (.2 + Math.random() * .12), y: top + height * (.92 + Math.random() * .12),
    dx: -(40 + Math.random() * 110) * scale, dy: (puff ? 10 : -50 + Math.random() * 70) * scale,
    size: (puff ? 9 + Math.random() * 15 : .8 + Math.random() * 2.4) * scale, fall: (puff ? 14 : 150) * scale, puff, age: 0, life: 1.1 + Math.random() * .9,
  };
}
function move(p, t) { p.age += t; p.dy += p.fall * t; p.x += p.dx * t; p.y += p.dy * t; if (p.puff) p.size += 9 * t; }
function draw() {
  const w = scene.clientWidth, h = scene.clientHeight, k = Math.min(devicePixelRatio, 2);
  if (canvas.width !== Math.round(w * k) || canvas.height !== Math.round(h * k)) { canvas.width = Math.round(w * k); canvas.height = Math.round(h * k); }
  ink.setTransform(k, 0, 0, k, 0, 0);
  ink.clearRect(0, 0, w, h);
  for (const p of dirt) {
    const left = 1 - p.age / p.life;
    if (p.puff) {
      const g = ink.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.size);
      g.addColorStop(0, `rgb(92 62 26/${.42 * left})`);
      g.addColorStop(1, 'rgb(92 62 26/0)');
      ink.fillStyle = g;
    } else ink.fillStyle = `rgb(26 16 8/${Math.min(1, left * 2)})`;
    ink.beginPath();
    ink.arc(p.x, p.y, p.size, 0, 7);
    ink.fill();
  }
}
/** One picture of the dirt in the air, for people who don't want things to move. */
function settle() {
  dirt = Array.from({ length: 90 }, () => { const p = throwDirt(), t = Math.random() * p.life * .9; for (let i = 0; i < 20; i++) move(p, t / 20); return p; });
  draw();
}

let before = 0, frame = 0, seen = false;
function tick(now) {
  const t = Math.min(.05, (now - before) / 1000);
  before = now;
  thrown += t * 42;
  for (; thrown >= 1; thrown--) dirt.push(throwDirt());
  for (const p of dirt) move(p, t);
  dirt = dirt.filter(p => p.age < p.life);
  draw();
  frame = requestAnimationFrame(tick);
}
function run() {
  cancelAnimationFrame(frame);
  if (still.matches) return settle();
  if (seen && !document.hidden) { before = performance.now(); frame = requestAnimationFrame(tick); }
}
new IntersectionObserver(([e]) => { seen = e.isIntersecting; run(); }).observe(scene);
document.addEventListener('visibilitychange', run);
still.addEventListener('change', () => { dirt = []; run(); });
addEventListener('resize', () => { if (still.matches) settle(); });

// ---------------------------------------------------------------- the right words for this device

const agent = navigator.userAgent, android = agent.match(/Android (\d+)/);
if (android && +android[1] < 13) $('where').textContent = `This device has Android ${android[1]}. The app needs 13 or newer.`;
else if (/iPhone|iPad/.test(agent) || (/Mac/.test(agent) && navigator.maxTouchPoints > 1)) $('where').textContent = 'It’s for Android, so it can’t run on this device.';
else if (!android) $('where').textContent = 'Open this page on your handheld, or download it here and copy it over.';

document.documentElement.classList.add('ready');
