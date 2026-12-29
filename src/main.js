// Menu, profil (rank, gold, skin), spin, dan lobby online.
import {MODES, RANKS, rankIndex, rankLabel, SKINS, skinById, RARITY, SPIN_COST, DUP_REFUND} from './data.js';
import {Match} from './match.js';
import {matchmake} from './net.js';
import {audio, unlockAudio, beep} from './audio.js';

const $ = id => document.getElementById(id);
const DEF = {name:'Player' + (100 + Math.random()*900 | 0), rp:0, gold:100, wins:0, games:0, owned:[], equip:{gun:null, char:null, cross:null},
  settings:{sens:1, adsSens:1, volume:.7, quality:'high', autofire:true, invert:false}};
let P = structuredCloneSafe(DEF);
try { const s = JSON.parse(localStorage.getItem('godfire')); if (s) P = {...P, ...s, equip:{...P.equip, ...s.equip}, settings:{...P.settings, ...s.settings}}; } catch {}
function structuredCloneSafe(o) { return JSON.parse(JSON.stringify(o)); }
const save = () => { try { localStorage.setItem('godfire', JSON.stringify(P)); } catch {} };
audio.vol = P.settings.volume;

let mode = 'tdm', match = null, session = null;

function show(id) {
  for (const s of document.querySelectorAll('.screen')) s.hidden = s.id !== id;
  $('game').hidden = id !== 'game';
}
function home() {
  leave();
  $('name').value = P.name;
  $('stats').innerHTML = `<b class="rank">🔥 ${rankLabel(P.rp)}</b><b class="gold">🪙 ${P.gold}</b><span>Menang ${P.wins}/${P.games}</span>`;
  for (const k in MODES) $('m-' + k).classList.toggle('on', k === mode);
  show('menu');
}
function leave() {
  match?.stop(); match = null;
  if (session) { session.dead = true; clearInterval(session.timer); try { session.net?.peer.destroy(); } catch {} session = null; }
}
const hello = () => ({t:'hello', name:P.name, skin:P.equip.gun, char:P.equip.char});
const clean = h => ({name:String(h.name || 'Player').slice(0, 14), skin:skinById(h.skin)?.id || null, char:skinById(h.char)?.id || null});

function fullscreen() {
  unlockAudio();
  if (matchMedia('(pointer:coarse)').matches)
    document.documentElement.requestFullscreen?.().then(() => screen.orientation.lock?.('landscape')).catch(() => {});
}

function begin(opts) {
  show('game');
  match = new Match({mode, settings:P.settings, profile:P, onEnd:result, ...opts});
  match.quit = () => { if (confirm('Keluar dari pertandingan?')) home(); };
  return match;
}
function playBots() {
  leave(); fullscreen();
  begin({seed:Math.random()*1e9|0, humans:[{id:'me', ...clean(hello())}], myId:'me', tier:rankIndex(P.rp), net:null}).start();
}

function lobby(text, players, isHost) {
  show('lobby');
  $('lobbytext').textContent = text;
  $('players').innerHTML = '';
  for (const n of players) { const li = document.createElement('li'); li.textContent = n; $('players').append(li); }
  $('startnow').hidden = !isHost;
  $('samewrap').hidden = !(isHost && mode === 'tdm');
}

async function playOnline() {
  leave(); fullscreen();
  const code = $('code').value.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
  const S = session = {dead:false};
  lobby('Mencari pemain...', [P.name], false);
  let net;
  try { net = await matchmake(mode, code, hello()); }
  catch (e) {
    if (S.dead) return;
    lobby('Tidak bisa tersambung online (' + (e.message || e.type) + '). Kembali lalu pilih LAWAN BOT.', [], false);
    return;
  }
  if (S.dead) { net.peer.destroy(); return; }
  S.net = net;
  net.role === 'host' ? hostLobby(S, code) : clientLobby(S, net);
}

function hostLobby(S, code) {
  const net = S.net, humans = [{id:'me', ...clean(hello())}];
  net.conns = new Map();
  let started = false, left = code ? 0 : 20;
  const names = () => humans.map(h => h.name);
  const title = () => code ? `Room ${code} · ajak teman, lalu tekan Mulai` : `Menunggu pemain... mulai dalam ${left} dtk (slot kosong diisi bot)`;
  const refresh = () => {
    if (started) return;
    lobby(title(), names(), true);
    for (const c of net.conns.values()) c.send({t:'lobby', players:names()});
  };
  const start = () => {
    if (started || S.dead) return;
    started = true; clearInterval(S.timer);
    const seed = Math.random()*1e9|0;
    const m = begin({seed, humans, myId:'me', tier:rankIndex(P.rp), sameTeam:$('same').checked, net});
    const init = m.initData();
    for (const [id, c] of net.conns) c.send({t:'start', mode, seed, you:id, init});
    m.start(init);
  };
  net.peer.on('connection', conn => {
    const id = conn.peer;
    conn.on('data', msg => {
      if (S.dead) return;
      if (msg.t === 'hello') {
        if (started || humans.length >= MODES[mode].players) { conn.send({t:'busy'}); return; }
        humans.push({id, ...clean(msg)}); net.conns.set(id, conn);
        conn.send({t:'welcome', players:names()});
        refresh();
      } else if (started && net.conns.has(id)) match?.fromClient(id, msg);
    });
    conn.on('close', () => {
      net.conns.delete(id);
      const i = humans.findIndex(h => h.id === id);
      if (!started && i >= 0) { humans.splice(i, 1); refresh(); }
      else match?.dropPlayer(id);
    });
  });
  // koneksi ke server pencari room putus tidak menghentikan pertandingan
  net.peer.on('error', () => {});
  $('startnow').onclick = start;
  refresh();
  if (!code) S.timer = setInterval(() => { left--; if (left <= 0) start(); else refresh(); }, 1000);
}

function clientLobby(S, net) {
  lobby('Tersambung. Menunggu host memulai...', net.welcome.players, false);
  net.conn.on('data', msg => {
    if (S.dead) return;
    if (msg.t === 'lobby') lobby('Tersambung. Menunggu host memulai...', msg.players, false);
    else if (msg.t === 'start') {
      mode = msg.mode;
      begin({seed:msg.seed, myId:msg.you, net}).start(msg.init);
    } else match?.queue.push(msg);
  });
  net.conn.on('close', () => {
    if (S.dead || (match && match.done)) return;
    alert('Host keluar, pertandingan dibatalkan.'); home();
  });
}

function result(r) {
  P.games++;
  const before = P.rp;
  let gold = 0, rp;
  if (r.win) { P.wins++; gold = (r.mode === 'br' ? 150 : 100) + r.kills * 5; rp = (r.mode === 'br' ? 40 : 25) + Math.min(10, r.kills * 2); }
  else if (r.draw) rp = 0;
  else if (r.mode === 'br' && r.place && r.place <= 4) rp = 10 + Math.min(10, r.kills * 2);
  else rp = -15 + Math.min(10, r.kills);
  P.gold += gold; P.rp = Math.max(0, P.rp + rp); save();
  $('r-title').textContent = r.win ? '🏆 KAMU MENANG!' : r.draw ? 'SERI' : r.mode === 'br' && r.place ? `Peringkat #${r.place}` : 'KALAH';
  $('r-info').innerHTML = `Kill ${r.kills} · Mati ${r.deaths}<br><b class="gold">+${gold} gold</b> · ${P.rp - before >= 0 ? '+' : ''}${P.rp - before} RP<br><b class="rank">${rankLabel(P.rp)}</b>` +
    (rankIndex(P.rp) > rankIndex(before) ? `<br>⬆️ Naik ke ${RANKS[rankIndex(P.rp)]}!` : '');
  const tb = $('r-table'); tb.innerHTML = '';
  [...r.table].sort((a, b) => b.kills - a.kills).slice(0, 8).forEach(x => {
    const tr = tb.insertRow();
    tr.className = r.mode === 'tdm' ? (x.team === r.team ? 'blue' : 'red') : '';
    for (const v of [x.name, x.kills, x.deaths]) tr.insertCell().textContent = v;
  });
  beep(r.win ? 900 : 200, .4);
  const old = session;
  match = null;
  if (old) setTimeout(() => { if (session === old) { old.dead = true; try { old.net.peer.destroy(); } catch {} session = null; } }, 1500);
  show('result');
}

// ---------- spin & koleksi ----------
const hex = c => '#' + c.toString(16).padStart(6, '0');
function card(s) {
  return `<i style="background:${hex(s.color)}"></i><b>${s.name}</b><small style="color:${RARITY[s.rarity].color}">${s.rarity}</small>`;
}
function roll() {
  let r = Math.random() * 100;
  for (const [name, v] of Object.entries(RARITY)) if ((r -= v.w) < 0) {
    const list = SKINS.filter(s => s.rarity === name);
    return list[Math.random()*list.length | 0];
  }
  return SKINS[0];
}
let spinning = false;
function spin() {
  if (spinning) return;
  if (P.gold < SPIN_COST) { $('spinmsg').textContent = `Gold kurang. Butuh ${SPIN_COST}, menangkan pertandingan dulu.`; return; }
  unlockAudio(); spinning = true; P.gold -= SPIN_COST;
  const prize = roll(), dup = P.owned.includes(prize.id);
  if (dup) P.gold += DUP_REFUND; else P.owned.push(prize.id);
  save(); // hadiah disimpan dulu, animasi hanya tampilan
  let n = 0;
  const tick = () => {
    n++;
    $('reel').innerHTML = card(n < 22 ? SKINS[Math.random()*SKINS.length|0] : prize);
    beep(500 + n*25, .04, .15);
    if (n < 22) return setTimeout(tick, 50 + n*n*.5);
    spinning = false; beep(1400, .3);
    $('spinmsg').textContent = dup ? `Sudah punya, dikembalikan ${DUP_REFUND} gold.` : 'Skin baru! Pakai di koleksi bawah.';
    shop();
  };
  $('spinmsg').textContent = '';
  tick();
  $('spingold').textContent = '🪙 ' + P.gold;
}
function shop() {
  $('spingold').textContent = '🪙 ' + P.gold;
  const box = $('inv'); box.innerHTML = '';
  for (const s of SKINS) {
    const has = P.owned.includes(s.id), used = P.equip[s.kind] === s.id;
    const b = document.createElement('button');
    b.className = 'item' + (used ? ' on' : '') + (has ? '' : ' locked');
    b.innerHTML = card(s) + `<small>${used ? 'DIPAKAI' : has ? 'ketuk = pakai' : '🔒'}</small>`;
    b.onclick = () => { if (!has) return; P.equip[s.kind] = used ? null : s.id; save(); shop(); };
    box.append(b);
  }
}

// ---------- pengaturan ----------
function bindSettings() {
  const s = P.settings;
  for (const [id, key, type] of [['s-sens','sens','num'],['s-ads','adsSens','num'],['s-vol','volume','num'],['s-q','quality','str'],['s-auto','autofire','bool'],['s-inv','invert','bool']]) {
    const el = $(id), out = $(id + '-v');
    if (type === 'bool') el.checked = s[key]; else el.value = s[key];
    if (out) out.textContent = (+s[key]).toFixed(2);
    el.oninput = () => {
      s[key] = type === 'bool' ? el.checked : type === 'num' ? +el.value : el.value;
      if (out) out.textContent = (+s[key]).toFixed(2);
      audio.vol = s.volume; save();
    };
  }
}

$('name').onchange = e => { P.name = e.target.value.trim().slice(0, 14) || P.name; save(); home(); };
for (const k in MODES) $('m-' + k).onclick = () => { mode = k; home(); };
$('play-online').onclick = playOnline;
$('play-bot').onclick = playBots;
$('open-spin').onclick = () => { $('spinmsg').textContent = ''; shop(); show('spin'); };
$('spinbtn').onclick = spin;
$('open-set').onclick = () => show('settings');
for (const b of document.querySelectorAll('.back')) b.onclick = home;
bindSettings();
home();
if (location.search.includes('test')) window.__gf = {get match() { return match; }, get P() { return P; }};
