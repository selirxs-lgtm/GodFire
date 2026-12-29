// Logika pertandingan. Hanya dijalankan oleh HOST (termasuk saat main offline).
import {WEAPONS, MODES, BOT_NAMES} from './data.js';
import {makeMap, moveActor, rayWall, rayActor, lineOfSight, freeSpot} from './world.js';

const pick = arr => arr[Math.random() * arr.length | 0];
export const gun = t => ({t, ammo: WEAPONS[t].mag});

export class Sim {
  // humans: [{id,name,skin,char}], emit: kirim event ke semua pemain
  constructor({mode, seed, humans, tier, sameTeam, emit}) {
    this.mode = mode; this.cfg = MODES[mode]; this.map = makeMap(seed, this.cfg.size);
    this.emit = emit; this.tier = tier; this.time = 0; this.over = false;
    this.score = [0, 0]; this.actors = []; this.loot = []; this.lootId = 1; this.placed = [];
    this.zone = {x:0, z:0, r:this.cfg.size * 1.45};
    const total = Math.max(this.cfg.players, humans.length), names = [...BOT_NAMES].sort(() => Math.random() - .5);
    for (let i = 0; i < total; i++) {
      const h = humans[i];
      const team = mode === 'tdm' ? (h && sameTeam ? 0 : -1) : i;
      this.actors.push({
        id: h ? h.id : 'b' + i, name: h ? h.name : names[i % names.length] + ' [BOT]', bot: !h,
        team, skin: h?.skin || null, char: h?.char || null,
        x:0, y:0, z:0, vy:0, yaw:0, pitch:0, hp:100, armor:0, alive:true, kills:0, deaths:0, place:0,
        w:[gun('pistol'), null], cur:0, ai:{cool:1, react:0, think:0, dir:Math.random()*6.28, goal:null, target:null, strafe:1},
      });
    }
    if (mode === 'tdm') {
      const count = [this.actors.filter(a => a.team === 0).length, 0];
      for (const a of this.actors) if (a.team < 0) { a.team = count[0] <= count[1] ? 0 : 1; count[a.team]++; }
    }
    this.actors.forEach(a => this.spawn(a));
    const n = mode === 'br' ? 90 : 16;
    for (let i = 0; i < n; i++) {
      const p = freeSpot(this.map, Math.random);
      const k = Math.random();
      this.addLoot(k < .68 ? pick(['smg','ar','ar','shotgun','sniper']) : k < .84 ? 'med' : 'armor', p.x, p.z, false);
    }
  }
  spawn(a) {
    const s = this.cfg.size;
    let p = this.mode === 'tdm'
      ? freeSpot(this.map, Math.random, a.team ? s - 7 : -s + 7, 0, 7)
      : freeSpot(this.map, Math.random);
    if (this.mode === 'br') // jangan muncul terlalu dekat pemain lain
      for (let i = 0; i < 30 && this.placed.some(o => Math.hypot(o.x - p.x, o.z - p.z) < 30); i++) p = freeSpot(this.map, Math.random);
    this.placed.push(p);
    a.x = p.x; a.z = p.z; a.y = 0; a.vy = 0; a.hp = 100; a.alive = true; a.safe = this.time + 2;
    a.yaw = Math.atan2(a.x, a.z); // menghadap ke tengah
  }
  addLoot(k, x, z, tell = true) {
    const l = {id:this.lootId++, k, x, z};
    this.loot.push(l);
    if (tell) this.emit({t:'loot+', l});
  }
  byId(id) { return this.actors.find(a => a.id === id); }
  enemies(a, b) { return a !== b && a.team !== b.team; }

  takeLoot(a, lid) {
    const i = this.loot.findIndex(l => l.id === lid);
    if (i < 0 || !a.alive) return;
    const l = this.loot[i];
    if (Math.hypot(l.x - a.x, l.z - a.z) > 3.5) return;
    this.loot.splice(i, 1);
    this.emit({t:'loot-', id:lid});
    if (l.k === 'armor') a.armor = 100;
    else if (l.k !== 'med') {
      const slot = a.w[1] ? (a.cur || 1) : 1;
      const old = a.w[slot];
      if (old && a.bot) this.addLoot(old.t, a.x, a.z);
      if (a.bot) { a.w[slot] = gun(l.k); a.cur = slot; }
    }
    this.emit({t:'got', who:a.id, k:l.k});
  }

  damage(from, to, dmg, head) {
    if (this.over || !to.alive || !this.enemies(from, to) || this.time < to.safe) return;
    let d = dmg * (head ? 1.7 : 1);
    if (to.armor > 0) { const ab = Math.min(to.armor, d * .5); to.armor -= ab; d -= ab; }
    to.hp -= d;
    this.emit({t:'hit', who:to.id, by:from.id, d:Math.round(d), head, x:from.x, z:from.z});
    if (to.hp <= 0) this.kill(to, from, head);
  }
  kill(a, by, head) {
    a.hp = 0; a.alive = false; a.deaths++;
    if (by) by.kills++;
    this.emit({t:'kill', who:a.id, by:by?.id || null, head:!!head});
    const w = a.w[a.cur];
    if (this.mode === 'br') {
      a.place = this.actors.filter(x => x.alive).length + 1;
      a.w.forEach(g => g && g.t !== 'pistol' && this.addLoot(g.t, a.x + Math.random() - .5, a.z + Math.random() - .5));
      if (Math.random() < .5) this.addLoot('med', a.x + 1, a.z);
    } else {
      if (by) this.score[by.team]++;
      if (w && w.t !== 'pistol' && this.loot.length < 40) this.addLoot(w.t, a.x, a.z);
      a.respawn = this.time + 3;
    }
  }

  update(dt) {
    if (this.over) return;
    this.time += dt;
    if (this.mode === 'br') {
      const z = this.zone, s = this.cfg.size;
      z.r = Math.max(6, s * 1.45 - Math.max(0, this.time - 30) * (s * 1.4 / 240));
      for (const a of this.actors)
        if (a.alive && Math.hypot(a.x - z.x, a.z - z.z) > z.r) {
          a.hp -= (3 + this.time / 40) * dt;
          if (a.hp <= 0) this.kill(a, null);
        }
    }
    for (const a of this.actors) {
      if (!a.alive) {
        if (this.mode === 'tdm' && this.time >= a.respawn) {
          this.spawn(a); a.armor = 0;
          if (a.bot) { a.w = [gun('pistol'), Math.random() < .7 ? gun(pick(['smg','ar','shotgun'])) : null]; a.cur = a.w[1] ? 1 : 0; }
          this.emit({t:'spawn', who:a.id, x:a.x, z:a.z, yaw:a.yaw});
        }
      } else if (a.bot) this.think(a, dt);
    }
    this.checkEnd();
  }

  checkEnd() {
    let done = false, winner = null;
    if (this.mode === 'tdm') {
      if (Math.max(...this.score) >= this.cfg.target || this.time >= this.cfg.time) {
        done = true; winner = this.score[0] === this.score[1] ? -1 : this.score[0] > this.score[1] ? 0 : 1;
      }
    } else {
      const alive = this.actors.filter(a => a.alive);
      if (alive.length <= 1 || !alive.some(a => !a.bot) || this.time >= this.cfg.time) {
        done = true;
        alive.sort((a, b) => b.hp - a.hp);
        // kalau semua manusia sudah gugur, bot yang tersisa berbagi peringkat atas
        if (alive[0]) { alive[0].place = 1; winner = alive[0].team; }
      }
    }
    if (!done) return;
    this.over = true;
    this.emit({t:'end', winner, score:this.score, table:this.actors.map(a => ({id:a.id, name:a.name, team:a.team, kills:a.kills, deaths:a.deaths, place:a.place}))});
  }

  think(a, dt) {
    const ai = a.ai, tier = this.tier;
    ai.think -= dt; ai.cool -= dt;
    if (ai.think <= 0) {
      ai.think = .25 + Math.random() * .15;
      let best = null, bd = 45 + tier * 4;
      for (const b of this.actors) {
        if (!b.alive || !this.enemies(a, b)) continue;
        const d = Math.hypot(b.x - a.x, b.z - a.z);
        if (d < bd && lineOfSight(this.map, a, b)) { best = b; bd = d; }
      }
      if (best !== ai.target) ai.react = .75 - tier * .07 + Math.random() * .3;
      ai.target = best;
      if (Math.random() < .2) ai.strafe *= -1;
      // cari tujuan kalau tidak sedang bertarung
      const zoneOut = this.mode === 'br' && Math.hypot(a.x, a.z) > this.zone.r * .85;
      if (zoneOut) ai.goal = {x:0, z:0};
      else if (!best) {
        let l = null, ld = 18;
        for (const c of this.loot) {
          if (c.k === 'med' ? a.hp > 70 : c.k === 'armor' ? a.armor > 50 : !!a.w[1]) continue;
          const d = Math.hypot(c.x - a.x, c.z - a.z);
          if (d < ld) { l = c; ld = d; }
        }
        if (l) { ai.goal = {x:l.x, z:l.z}; if (ld < 1.6) this.takeLoot(a, l.id); }
        else if (!ai.goal || Math.hypot(ai.goal.x - a.x, ai.goal.z - a.z) < 3 || Math.random() < .03) {
          const rad = this.mode === 'br' ? Math.min(this.zone.r * .7, this.map.size) : this.map.size * .7;
          ai.goal = freeSpot(this.map, Math.random, 0, 0, rad);
        }
      }
    }
    const t = ai.target, W = WEAPONS[a.w[a.cur].t];
    let mx = 0, mz = 0;
    const speed = 3.6 + tier * .25;
    if (t && t.alive) {
      const dx = t.x - a.x, dz = t.z - a.z, d = Math.hypot(dx, dz) || 1;
      a.yaw = Math.atan2(-dx, -dz);
      a.pitch = Math.atan2(t.y - a.y - .4, d);
      const want = a.w[a.cur].t === 'shotgun' ? 6 : a.w[a.cur].t === 'sniper' ? 35 : 14;
      const fwd = d > want ? 1 : d < want * .5 ? -1 : 0;
      mx = dx/d*fwd - dz/d*ai.strafe*.7; mz = dz/d*fwd + dx/d*ai.strafe*.7;
      ai.react -= dt;
      if (ai.react <= 0 && ai.cool <= 0 && d < W.range) this.botShoot(a, t, W);
    } else if (ai.goal) {
      let dx = ai.goal.x - a.x, dz = ai.goal.z - a.z;
      const d = Math.hypot(dx, dz);
      if (d > .8) {
        if (ai.detour > 0) { ai.detour -= dt; dx = Math.cos(ai.dir); dz = Math.sin(ai.dir); }
        const n = Math.hypot(dx, dz); mx = dx/n; mz = dz/n;
        a.yaw = Math.atan2(-mx, -mz); a.pitch = 0;
      }
    }
    const hit = moveActor(this.map, a, mx * speed * dt, mz * speed * dt, dt);
    if (hit && (mx || mz)) {
      if (a.ground && Math.random() < .08) a.vy = 7;
      if (!(ai.detour > 0)) { ai.detour = .7; ai.dir = Math.atan2(mz, mx) + (Math.random() < .5 ? 1.6 : -1.6); ai.strafe *= -1; }
    }
  }
  botShoot(a, t, W) {
    const g = a.w[a.cur];
    if (g.ammo <= 0) { g.ammo = W.mag; a.ai.cool = W.reload; return; }
    g.ammo--;
    a.ai.cool = W.rate * (W.auto ? 1.6 : 1.3) + (Math.random() < .12 ? .7 : 0);
    const o = [a.x, a.y + 1.55, a.z];
    const v = [t.x - o[0], t.y + 1.1 - o[1], t.z - o[2]], len = Math.hypot(...v) || 1;
    const err = Math.max(.012, .085 - this.tier * .012);
    const ends = [];
    for (let i = 0; i < W.pellets; i++) {
      const d = v.map(c => c / len + (Math.random() - .5) * 2 * (err + W.spread));
      const n = Math.hypot(...d); d.forEach((c, k) => d[k] = c / n);
      let dist = rayWall(this.map, o, d, W.range), target = null, head = false;
      for (const b of this.actors) {
        if (!b.alive || b === a) continue;
        const h = rayActor(b, o, d);
        if (h.t < dist) { dist = h.t; target = b; head = h.head; }
      }
      ends.push(o.map((c, k) => c + d[k] * dist));
      if (target) this.damage(a, target, W.dmg * (.55 + this.tier * .06), head);
    }
    this.emit({t:'shot', who:a.id, w:g.t, o, ends});
  }

  snapshot() {
    const r = v => Math.round(v * 100) / 100;
    return {t:'snap', time:r(this.time), score:this.score, zr:r(this.zone.r),
      a:this.actors.map(a => [a.id, r(a.x), r(a.y), r(a.z), r(a.yaw), r(a.pitch), Math.ceil(a.hp), Math.round(a.armor), a.alive?1:0, a.w[a.cur]?.t || 'pistol', a.kills])};
  }
}
