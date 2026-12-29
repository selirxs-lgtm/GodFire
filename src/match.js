// Satu pertandingan: kontrol pemain lokal, HUD, dan sinkronisasi online.
import {WEAPONS, MODES, skinById} from './data.js';
import {makeMap, moveActor, rayWall, rayActor} from './world.js';
import {Sim, gun} from './sim.js';
import {View} from './view.js';
import {shotSound, beep} from './audio.js';

const $ = id => document.getElementById(id);
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const LOOT_NAME = k => k === 'med' ? 'Medkit' : k === 'armor' ? 'Armor' : WEAPONS[k].name;

export class Match {
  // net: null (offline) | {role:'host', peer, conns:Map} | {role:'client', peer, conn}
  constructor({mode, seed, humans, myId, tier, sameTeam, net, settings, profile, onEnd}) {
    Object.assign(this, {mode, net, myId, settings, onEnd});
    this.cfg = MODES[mode];
    this.isHost = !net || net.role === 'host';
    this.queue = [];
    if (this.isHost) {
      this.sim = new Sim({mode, seed, humans, tier, sameTeam, emit:e => { this.queue.push(e); this.broadcast(e); }});
      this.map = this.sim.map;
    } else this.map = makeMap(seed, this.cfg.size);
    this.view = new View($('canvas'), this.map, settings.quality === 'high');
    this.actors = new Map(); this.loot = new Map(); this.score = [0,0]; this.time = 0; this.zoneR = 0;
    this.me = {w:[gun('pistol'), null], cur:0, meds:1, cool:0, reload:0, heal:0, fire:false, ads:false, moveX:0, moveY:0, jump:false};
    this.skin = profile.equip.gun; this.done = false; this.netT = 0; this.dmgT = 0;
    const cross = skinById(profile.equip.cross);
    $('cross').style.color = cross ? '#' + cross.color.toString(16).padStart(6, '0') : '#fff';
    $('feed').innerHTML = ''; $('toast').textContent = '';
    this.bindInput();
  }
  // dipanggil host: daftar awal untuk klien
  initData() {
    const s = this.sim;
    return {actors:s.actors.map(a => ({id:a.id, name:a.name, bot:a.bot, team:a.team, skin:a.skin, char:a.char, x:a.x, y:a.y, z:a.z, yaw:a.yaw})), loot:s.loot};
  }
  start(init) {
    const data = init || this.initData();
    for (const a of data.actors) this.actors.set(a.id, {y:0, pitch:0, hp:100, armor:0, alive:true, kills:0, gun:'pistol', ...a});
    for (const l of data.loot) { this.loot.set(l.id, l); this.view.addLoot(l); }
    this.self = this.actors.get(this.myId);
    this.yaw = this.self.yaw; this.pitch = 0;
    this.last = performance.now();
    const loop = now => {
      if (this.done) return;
      const dt = Math.min(.05, (now - this.last) / 1000); this.last = now;
      this.frame(dt, true);
      this.raf = requestAnimationFrame(loop);
    };
    this.raf = requestAnimationFrame(loop);
    // Kalau layar host diminimize, simulasi tetap jalan untuk pemain lain.
    this.bg = setInterval(() => {
      const now = performance.now();
      if (!this.done && this.net && now - this.last > 300) { const dt = Math.min(.1, (now - this.last) / 1000); this.last = now; this.frame(dt, false); }
    }, 100);
  }

  broadcast(msg, except) {
    if (this.net?.role !== 'host') return;
    for (const [id, c] of this.net.conns) if (id !== except && c.open) c.send(msg);
  }
  // pesan dari klien (di host)
  fromClient(id, m) {
    const a = this.sim.byId(id);
    if (!a) return;
    if (m.t === 'st' && a.alive) {
      a.x = +m.x || 0; a.y = +m.y || 0; a.z = +m.z || 0; a.yaw = +m.yaw || 0; a.pitch = +m.pitch || 0;
      a.w = m.w.map(t => WEAPONS[t] ? {t, ammo:1} : null); a.cur = m.cur ? 1 : 0;
      if (!a.w[a.cur]) a.cur = 0;
    } else if (m.t === 'shot' && WEAPONS[m.w]) {
      const e = {t:'shot', who:id, w:m.w, o:m.o, ends:m.ends.slice(0, 8)};
      this.queue.push(e); this.broadcast(e, id);
    } else if (m.t === 'hit' && WEAPONS[m.w]) {
      const b = this.sim.byId(m.id);
      if (b && a.alive) for (let i = 0; i < Math.min(m.n, WEAPONS[m.w].pellets); i++) this.sim.damage(a, b, WEAPONS[m.w].dmg, m.head);
    } else if (m.t === 'drop' && WEAPONS[m.k] && m.k !== 'pistol' && this.sim.loot.length < 140) this.sim.addLoot(m.k, a.x, a.z);
    else if (m.t === 'pick') this.sim.takeLoot(a, m.id);
    else if (m.t === 'heal' && a.alive) a.hp = Math.min(100, a.hp + 60);
  }
  dropPlayer(id) { // pemain keluar, digantikan bot
    const a = this.sim?.byId(id);
    if (a) { a.bot = true; a.name += ' [BOT]'; if (!a.w[a.cur]) a.cur = 0; }
  }
  request(m) { this.isHost ? this.fromClient(this.myId, m) : this.net.conn.send(m); }

  event(e) {
    const me = this.myId, A = id => this.actors.get(id);
    if (e.t === 'snap') {
      this.time = e.time; this.score = e.score; this.zoneR = this.mode === 'br' ? e.zr : 0;
      for (const [id, x, y, z, yaw, pitch, hp, armor, alive, g, kills] of e.a) {
        const a = A(id); if (!a) continue;
        Object.assign(a, {hp, armor, alive:!!alive, kills});
        if (id !== me) Object.assign(a, {x, y, z, yaw, pitch, gun:g});
      }
    } else if (e.t === 'shot') {
      for (const end of e.ends) this.view.tracer([e.o[0], e.o[1] - .15, e.o[2]], end);
      const d = Math.hypot(e.o[0] - this.self.x, e.o[2] - this.self.z);
      shotSound(WEAPONS[e.w].sfx, .35 * Math.max(0, 1 - d / 70));
    } else if (e.t === 'hit') {
      if (e.who === me) {
        this.dmgT = .5; this.me.heal = 0; beep(110, .1);
        const ang = Math.atan2(-(e.x - this.self.x), -(e.z - this.self.z)) - this.yaw;
        $('dmgdir').style.transform = `translate(-50%,-50%) rotate(${-ang}rad)`;
      }
      if (e.by === me) { beep(e.head ? 1500 : 950, .05); this.hitMark = .15; $('hitmark').style.color = e.head ? '#ff4040' : '#fff'; }
    } else if (e.t === 'kill') {
      const v = A(e.who), k = A(e.by);
      if (!v) return;
      v.alive = false;
      const row = document.createElement('div');
      row.textContent = k ? `${k.name} ${e.head ? '🎯' : '🔫'} ${v.name}` : `${v.name} gugur di luar zona`;
      if (e.by === me) { row.className = 'mine'; this.toast(`Kamu mengalahkan ${v.name}`); beep(1200, .2); }
      $('feed').prepend(row);
      while ($('feed').children.length > 4) $('feed').lastChild.remove();
      if (e.who === me) { this.me.fire = false; this.me.ads = false; this.toast(this.mode === 'br' ? 'Kamu gugur' : 'Respawn 3 detik...'); }
    } else if (e.t === 'spawn') {
      const a = A(e.who); if (!a) return;
      Object.assign(a, {x:e.x, z:e.z, y:0, alive:true, hp:100, armor:0});
      if (e.who === me) {
        a.vy = 0; this.yaw = e.yaw; this.pitch = 0;
        this.me.w.forEach(g => g && (g.ammo = WEAPONS[g.t].mag)); this.me.reload = 0; this.me.meds = Math.max(1, this.me.meds);
      }
    } else if (e.t === 'loot+') { this.loot.set(e.l.id, e.l); this.view.addLoot(e.l); }
    else if (e.t === 'loot-') { this.loot.delete(e.id); this.view.removeLoot(e.id); }
    else if (e.t === 'got' && e.who === me) {
      beep(660, .1); this.toast('Ambil ' + LOOT_NAME(e.k));
      const m = this.me;
      if (e.k === 'med') m.meds++;
      else if (e.k !== 'armor') {
        const slot = m.w[1] ? (m.cur || 1) : 1, old = m.w[slot];
        if (old) this.request({t:'drop', k:old.t});
        m.w[slot] = gun(e.k); m.cur = slot; m.reload = 0;
      }
    } else if (e.t === 'end') this.finish(e);
  }

  finish(e) {
    if (this.done) return;
    const row = e.table.find(r => r.id === this.myId);
    const result = {mode:this.mode, win: this.mode === 'tdm' ? e.winner === row.team : row.place === 1,
      draw: e.winner === -1, place:row.place, kills:row.kills, deaths:row.deaths, team:row.team, score:e.score, table:e.table};
    this.stop();
    this.onEnd(result);
  }
  stop() {
    this.done = true;
    cancelAnimationFrame(this.raf); clearInterval(this.bg);
    this.unbind();
    this.view.dispose();
  }

  toast(t) { $('toast').textContent = t; this.toastT = 2; }

  shoot() {
    const m = this.me, g = m.w[m.cur], W = WEAPONS[g.t], s = this.self;
    if (g.ammo <= 0) return this.startReload();
    g.ammo--; m.cool = W.rate; m.heal = 0; this.view.kick = 1; shotSound(W.sfx, .5);
    const o = [s.x, s.y + 1.6, s.z], cp = Math.cos(this.pitch);
    const f = [-Math.sin(this.yaw) * cp, Math.sin(this.pitch), -Math.cos(this.yaw) * cp];
    const spread = W.spread * (m.ads ? .35 : g.t === 'sniper' ? 25 : 1);
    const ends = [], hits = new Map();
    for (let i = 0; i < W.pellets; i++) {
      const d = f.map(c => c + (Math.random() - .5) * 2 * spread), n = Math.hypot(...d);
      d.forEach((c, k) => d[k] = c / n);
      let dist = rayWall(this.map, o, d, W.range), target = null, head = false;
      for (const a of this.actors.values()) {
        if (!a.alive || a === s) continue;
        const h = rayActor(a, o, d);
        if (h.t < dist) { dist = h.t; target = a; head = h.head; }
      }
      ends.push(o.map((c, k) => c + d[k] * dist));
      if (target && target.team !== s.team) {
        const key = target.id + (head ? 'h' : 'b');
        const rec = hits.get(key) || {t:'hit', id:target.id, w:g.t, head, n:0};
        rec.n++; hits.set(key, rec);
      }
    }
    const shot = {t:'shot', who:this.myId, w:g.t, o, ends};
    for (const end of ends) this.view.tracer([o[0] + f[0] - Math.cos(this.yaw)*-.15, o[1] - .2, o[2] + f[2]], end);
    if (this.isHost) this.broadcast(shot); else this.net.conn.send(shot);
    for (const h of hits.values()) this.request(h);
    this.pitch = clamp(this.pitch + (g.t === 'sniper' ? .03 : .006), -1.45, 1.45);
    if (g.ammo === 0) this.startReload();
  }
  startReload() {
    const m = this.me, g = m.w[m.cur];
    if (m.reload <= 0 && g.ammo < WEAPONS[g.t].mag) { m.reload = WEAPONS[g.t].reload; beep(300, .06); }
  }
  swap(i) {
    const m = this.me;
    if (i === undefined) i = 1 - m.cur;
    if (m.w[i] && i !== m.cur) { m.cur = i; m.reload = 0; m.cool = .3; m.ads = false; }
  }
  nearLoot() {
    let best = null, bd = 2.5;
    for (const l of this.loot.values()) { const d = Math.hypot(l.x - this.self.x, l.z - this.self.z); if (d < bd) { best = l; bd = d; } }
    return best;
  }
  pickup() { const l = this.nearLoot(); if (l && this.self.alive) this.request({t:'pick', id:l.id}); }
  useMed() {
    const m = this.me;
    if (m.meds > 0 && m.heal <= 0 && this.self.alive && this.self.hp < 100) m.heal = 2.5;
  }
  aimingAtEnemy() {
    const s = this.self, W = WEAPONS[this.me.w[this.me.cur].t], cp = Math.cos(this.pitch);
    const o = [s.x, s.y + 1.6, s.z], d = [-Math.sin(this.yaw)*cp, Math.sin(this.pitch), -Math.cos(this.yaw)*cp];
    const wall = rayWall(this.map, o, d, W.range);
    return [...this.actors.values()].some(a => a.alive && a !== s && a.team !== s.team && rayActor(a, o, d).t < wall);
  }

  frame(dt, draw) {
    // kejadian dari host
    if (this.isHost) this.sim.update(dt);
    const events = this.queue.splice(0);
    for (const e of events) { this.event(e); if (this.done) return; }
    if (this.isHost) {
      this.event(this.sim.snapshot());
      for (const [id, a] of this.actors) if (id !== this.myId) a.name = this.sim.byId(id).name;
    }
    const m = this.me, s = this.self;
    m.cool -= dt;
    if (s.alive) {
      const k = this.keys;
      let mx = m.moveX + (k.d ? 1 : 0) - (k.a ? 1 : 0), my = m.moveY + (k.w ? 1 : 0) - (k.s ? 1 : 0);
      const len = Math.hypot(mx, my); if (len > 1) { mx /= len; my /= len; }
      const speed = (m.ads || m.heal > 0 ? 3 : 6) * dt;
      const sin = Math.sin(this.yaw), cos = Math.cos(this.yaw);
      if (m.jump && s.ground) s.vy = 7.2;
      m.jump = false;
      moveActor(this.map, s, (mx*cos - my*sin) * speed, (-mx*sin - my*cos) * speed, dt);
      s.yaw = this.yaw; s.pitch = this.pitch;
      if (m.reload > 0 && (m.reload -= dt) <= 0) m.w[m.cur].ammo = WEAPONS[m.w[m.cur].t].mag;
      if (m.heal > 0 && (m.heal -= dt) <= 0) { m.meds--; this.request({t:'heal'}); beep(880, .2); }
      const W = WEAPONS[m.w[m.cur].t];
      const auto = this.settings.autofire && this.aimingAtEnemy();
      if ((m.fire || auto) && m.cool <= 0 && m.reload <= 0) {
        this.shoot();
        if (!W.auto && !auto) m.fire = false;
      }
    }
    // kirim ke jaringan
    this.netT -= dt;
    if (this.net && this.netT <= 0) {
      this.netT = .066;
      if (this.isHost) this.broadcast(this.sim.snapshot());
      else if (this.net.conn.open) this.net.conn.send({t:'st', x:s.x, y:s.y, z:s.z, yaw:this.yaw, pitch:this.pitch, w:m.w.map(g => g?.t || null), cur:m.cur});
    }
    if (draw) this.draw(dt);
  }

  draw(dt) {
    const m = this.me, s = this.self, v = this.view;
    let eye = s;
    if (!s.alive) eye = [...this.actors.values()].find(a => a.alive && (this.mode === 'br' || a.team === s.team)) || s;
    for (const [id, a] of this.actors) v.updateActor(id === this.myId ? {...a, alive:false} : a, this.mode === 'tdm' && a.team === s.team, dt);
    const g = m.w[m.cur], scoped = m.ads && g.t === 'sniper' && s.alive;
    const fov = m.ads ? (g.t === 'sniper' ? 22 : 52) : 75;
    if (Math.abs(v.camera.fov - fov) > .5) { v.camera.fov += (fov - v.camera.fov) * Math.min(1, dt * 14); v.camera.updateProjectionMatrix(); }
    v.camera.position.set(eye.x, eye.y + 1.6, eye.z);
    v.camera.rotation.set(s.alive ? this.pitch : -.15, s.alive ? this.yaw : eye.yaw, 0);
    v.setViewGun(g.t, this.skin, dt, m.ads, m.reload > 0);
    v.vm.visible = s.alive && !scoped;
    v.render(dt, this.zoneR);

    $('scope').hidden = !scoped;
    $('cross').hidden = scoped || !s.alive;
    $('hp').style.width = clamp(s.hp, 0, 100) + '%';
    $('armor').style.width = clamp(s.armor, 0, 100) + '%';
    $('hptext').textContent = Math.max(0, Math.ceil(s.hp));
    $('ammo').textContent = m.reload > 0 ? 'ISI ULANG...' : `${g.ammo} / ∞`;
    [0, 1].forEach(i => { const b = $('slot' + i); b.textContent = m.w[i] ? WEAPONS[m.w[i].t].name : '—'; b.classList.toggle('on', m.cur === i); });
    $('b-med').textContent = m.heal > 0 ? m.heal.toFixed(1) : '✚ ' + m.meds;
    const near = s.alive && this.nearLoot();
    $('b-pick').hidden = !near;
    if (near) $('b-pick').textContent = 'AMBIL ' + LOOT_NAME(near.k);
    const left = Math.max(0, this.cfg.time - this.time), clock = `${left/60|0}:${String(left%60|0).padStart(2,'0')}`;
    if (this.mode === 'tdm') {
      $('top').innerHTML = `<b class="blue">${this.score[s.team]}</b> <span>${clock} · target ${this.cfg.target}</span> <b class="red">${this.score[1 - s.team]}</b>`;
    } else {
      const alive = [...this.actors.values()].filter(a => a.alive).length;
      const out = s.alive && Math.hypot(s.x, s.z) > this.zoneR;
      $('top').innerHTML = `<span>Sisa ${alive} · Kill ${s.kills} · ${clock}</span>${out ? '<b class="red">MASUK ZONA!</b>' : ''}`;
    }
    if ((this.toastT -= dt) <= 0) $('toast').textContent = '';
    this.dmgT = Math.max(0, this.dmgT - dt); this.hitMark = Math.max(0, (this.hitMark || 0) - dt);
    $('hurt').style.opacity = this.dmgT * 1.4; $('dmgdir').style.opacity = this.dmgT * 2;
    $('hitmark').style.opacity = this.hitMark > 0 ? 1 : 0;
    this.minimap();
  }
  minimap() {
    const c = $('map'), x = c.getContext('2d'), size = this.map.size, k = c.width / (size*2), s = this.self;
    const P = (wx, wz) => [(wx + size) * k, (wz + size) * k];
    x.clearRect(0, 0, c.width, c.height);
    x.fillStyle = 'rgba(255,255,255,.3)';
    for (const b of this.map.boxes) if (b.y0 === 0 && b.y1 > 2) x.fillRect(...P(b.x0, b.z0), (b.x1-b.x0)*k, (b.z1-b.z0)*k);
    if (this.zoneR) { x.strokeStyle = '#ff7a2f'; x.lineWidth = 2; x.beginPath(); x.arc(...P(0, 0), this.zoneR*k, 0, 7); x.stroke(); }
    for (const a of this.actors.values()) {
      if (!a.alive || a === s || this.mode !== 'tdm' || a.team !== s.team) continue;
      x.fillStyle = '#4aa8ff'; const [px, pz] = P(a.x, a.z); x.fillRect(px-2, pz-2, 4, 4);
    }
    const [px, pz] = P(s.x, s.z);
    x.save(); x.translate(px, pz); x.rotate(-this.yaw); x.fillStyle = '#ffd54a';
    x.beginPath(); x.moveTo(0, -6); x.lineTo(4, 4); x.lineTo(-4, 4); x.fill(); x.restore();
  }

  bindInput() {
    const off = [], on = (el, ev, fn, opt) => { el.addEventListener(ev, fn, opt); off.push(() => el.removeEventListener(ev, fn, opt)); };
    this.unbind = () => { off.forEach(f => f()); document.exitPointerLock?.(); };
    this.keys = {};
    const m = () => this.me, set = this.settings;
    const look = (dx, dy, k) => {
      const sens = k * (m().ads ? set.adsSens * (m().w[m().cur].t === 'sniper' ? .35 : .7) : set.sens);
      this.yaw -= dx * sens; this.pitch = clamp(this.pitch - dy * sens * (set.invert ? -1 : 1), -1.45, 1.45);
    };
    const pointers = new Map(), hud = $('hud'), stick = $('stick'), knob = $('knob');
    on(hud, 'pointerdown', e => {
      if (e.pointerType === 'mouse') {
        if (document.pointerLockElement !== hud) hud.requestPointerLock?.();
        if (e.button === 0) m().fire = true;
        if (e.button === 2) m().ads = !m().ads;
        if (!e.target.closest('button')) return;
      }
      e.preventDefault();
      const id = e.target.closest('button')?.id;
      const p = {x:e.clientX, y:e.clientY, sx:e.clientX, sy:e.clientY, type:'look'};
      if (id === 'b-fire' || id === 'b-fire2') { p.type = 'fire'; m().fire = true; }
      else if (id === 'b-jump') { m().jump = true; p.type = 'btn'; }
      else if (id === 'b-reload') { this.startReload(); p.type = 'btn'; }
      else if (id === 'b-ads') { m().ads = !m().ads; p.type = 'btn'; }
      else if (id === 'b-pick') { this.pickup(); p.type = 'btn'; }
      else if (id === 'b-med') { this.useMed(); p.type = 'btn'; }
      else if (id === 'slot0' || id === 'slot1') { this.swap(+id[4]); p.type = 'btn'; }
      else if (id === 'b-quit') { p.type = 'btn'; this.quit?.(); }
      else if (e.clientX < innerWidth * .4) {
        p.type = 'move'; stick.style.left = e.clientX + 'px'; stick.style.top = e.clientY + 'px'; stick.classList.add('on');
      }
      pointers.set(e.pointerId, p);
    });
    on(window, 'pointermove', e => {
      if (e.pointerType === 'mouse') { if (document.pointerLockElement === hud) look(e.movementX, e.movementY, .0022); return; }
      const p = pointers.get(e.pointerId);
      if (!p) return;
      const dx = e.clientX - p.x, dy = e.clientY - p.y;
      p.x = e.clientX; p.y = e.clientY;
      if (p.type === 'move') {
        let ox = e.clientX - p.sx, oy = e.clientY - p.sy;
        const l = Math.hypot(ox, oy); if (l > 50) { ox *= 50/l; oy *= 50/l; }
        m().moveX = ox / 50; m().moveY = -oy / 50; knob.style.transform = `translate(${ox}px,${oy}px)`;
      } else if (p.type === 'look' || p.type === 'fire') look(dx, dy, .006);
    });
    const up = e => {
      if (e.pointerType === 'mouse') { if (e.button === 0) m().fire = false; }
      const p = pointers.get(e.pointerId);
      if (!p) return;
      pointers.delete(e.pointerId);
      if (p.type === 'fire') m().fire = false;
      if (p.type === 'move') { m().moveX = m().moveY = 0; knob.style.transform = ''; stick.classList.remove('on'); }
    };
    on(window, 'pointerup', up); on(window, 'pointercancel', up);
    on(hud, 'contextmenu', e => e.preventDefault());
    on(window, 'keydown', e => {
      const k = e.key.toLowerCase(); this.keys[k] = true;
      if (k === ' ') m().jump = true;
      if (k === 'r') this.startReload();
      if (k === 'e') this.pickup();
      if (k === 'f') this.useMed();
      if (k === 'q') this.swap();
      if (k === '1' || k === '2') this.swap(+k - 1);
    });
    on(window, 'keyup', e => { this.keys[e.key.toLowerCase()] = false; });
    on(window, 'resize', () => this.view.resize());
  }
}
