import { check } from './disc.js';
import { start } from './hero.js';

const $ = id => document.getElementById(id);

// ---------------------------------------------------------------- the disc check

const SAYS = {
  'not-a-disc': (name, packed) => packed
    ? [`${name} is a packed file.`, 'Unpack it first, then choose the .iso inside.']
    : [`${name} isn’t an Xbox 360 disc.`, 'The right file ends in .iso and is about 7 to 8 GB.'],
  'other-game': name => [`${name} is another game.`, 'It’s an Xbox 360 disc, but not MX vs. ATV Untamed.'],
  'other-version': () => ['That’s the right game, but the wrong release.', 'Only the World version works with this app.'],
  'cut-short': name => [`${name} isn’t complete.`, 'The copy stopped early. Copy it again.'],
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
    result = ['good', ['It’s the right disc, and it’s complete.', 'Copy it to your device and you’re ready.']];
  } catch (e) {
    result = ['bad', e.problem ? SAYS[e.problem](file.name, /\.(zip|7z|rar)$/i.test(file.name)) : ['Your browser couldn’t read that file.', 'Try again, or let the app check it.']];
  }
  if (mine === turn) say(...result);
}
$('choose').onclick = () => $('file').click();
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

// ---------------------------------------------------------------- the menu on small screens

$('menu').addEventListener('click', e => { if (e.target.closest('a')) $('menu').hidePopover?.(); });

// ---------------------------------------------------------------- the app's screens

const tabs = [...document.querySelectorAll('[role="tab"]')];
function show(tab) {
  for (const t of tabs) {
    const on = t === tab;
    t.ariaSelected = String(on);
    t.tabIndex = on ? 0 : -1;
    $(t.getAttribute('aria-controls')).hidden = !on;
  }
  tab.scrollIntoView({ block: 'nearest', inline: 'nearest' });
}
const KEYS = { ArrowRight: at => at + 1, ArrowLeft: at => at - 1, Home: () => 0, End: () => -1 };
for (const [at, tab] of tabs.entries()) {
  tab.onclick = () => show(tab);
  tab.onkeydown = e => {
    if (!KEYS[e.key]) return;
    e.preventDefault();
    const next = tabs.at(KEYS[e.key](at) % tabs.length);
    show(next);
    next.focus();
  };
}

// ---------------------------------------------------------------- the race

// It plays while it is on the screen, unless you paused it. For those who ask for less movement it waits to be started.
if (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
  const race = $('race');
  let on = true;
  new IntersectionObserver(([{ isIntersecting: seen }]) => {
    if (seen && on) race.play().catch(() => {});
    if (seen || !race.currentTime) return;
    on = !race.paused;
    race.pause();
  }, { threshold: 0.4 }).observe(race);
}

// ---------------------------------------------------------------- before and after

$('compareAt').oninput = e => $('compare').style.setProperty('--at', `${e.target.value}%`);

// ---------------------------------------------------------------- the right words for this device

const agent = navigator.userAgent, android = agent.match(/Android (\d+)/);
if (android && +android[1] < 13) $('where').textContent = `This device has Android ${android[1]}. The app needs 13 or newer.`;
else if (/iPhone|iPad/.test(agent) || (/Mac/.test(agent) && navigator.maxTouchPoints > 1)) $('where').textContent = 'It’s for Android, so it can’t run on this device.';
else if (!android) $('where').textContent = 'Open this page on your handheld, or download it here and copy it over.';

document.documentElement.classList.add('ready');

// Last, so that everything else works on a device that can't draw it.
if (!start($('scene'), $('handheld'))) $('handheld').hidden = true;
