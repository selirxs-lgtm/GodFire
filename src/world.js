// Peta, tabrakan, dan raycast. Dibuat dari seed supaya semua pemain melihat peta yang sama.
export function rng(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function makeMap(seed, size) {
  const r = rng(seed), boxes = [];
  const add = (x, z, w, d, h, color, y = 0) => boxes.push({x0:x-w/2, x1:x+w/2, y0:y, y1:y+h, z0:z-d/2, z1:z+d/2, color});
  for (const s of [-1, 1]) { add(s*(size+1), 0, 2, size*2+4, 6, 0x4a5568); add(0, s*(size+1), size*2+4, 2, 6, 0x4a5568); }
  const spots = [];
  const free = (x, z, rad) => spots.every(p => Math.hypot(p.x - x, p.z - z) > p.r + rad);
  const place = (n, rad, fn) => {
    for (let i = 0, made = 0; i < n * 8 && made < n; i++) {
      const x = (r() * 2 - 1) * (size - rad - 1), z = (r() * 2 - 1) * (size - rad - 1);
      if (!free(x, z, rad)) continue;
      spots.push({x, z, r:rad}); fn(x, z); made++;
    }
  };
  const big = size > 60;
  place(big ? 16 : 4, 8, (x, z) => { // rumah dengan 2 pintu
    const c = [0xb5651d, 0x8d99ae, 0xa8763e, 0x6d597a][r()*4|0], W = 9, D = 8, H = 3.4;
    for (const s of [-1, 1]) {
      add(x - 3, z + s*D/2, 3, .4, H, c); add(x + 3, z + s*D/2, 3, .4, H, c);
      add(x + s*W/2, z, .4, D - .4, H, c);
    }
    add(x - 2, z, 1.4, 1.4, 1, 0x7a5230);
  });
  place(big ? 70 : 18, 2.5, (x, z) => { // peti dan tembok pendek
    const k = r();
    if (k < .5) add(x, z, 2, 2, 1.1, 0x9c6b30);
    else if (k < .75) add(x, z, 4, .8, 2.4, 0x718096);
    else add(x, z, .8, 4, 2.4, 0x718096);
  });
  place(big ? 90 : 10, 1.5, (x, z) => { // pohon
    add(x, z, .7, .7, 2.6, 0x6b4226); add(x, z, 2.6, 2.6, 1.8, 0x2f7d32, 2.6);
  });
  return {size, boxes};
}

const R = .42, H = 1.8;
function blocked(map, x, y, z) {
  for (const b of map.boxes)
    if (x + R > b.x0 && x - R < b.x1 && z + R > b.z0 && z - R < b.z1 && y + H > b.y0 && y + .45 < b.y1) return true;
  return false;
}
export function groundAt(map, x, y, z) {
  let g = 0;
  for (const b of map.boxes)
    if (x + R > b.x0 && x - R < b.x1 && z + R > b.z0 && z - R < b.z1 && b.y1 <= y + .46 && b.y1 > g) g = b.y1;
  return g;
}
// Gerakkan aktor; mengembalikan true kalau tertahan tembok.
export function moveActor(map, a, dx, dz, dt) {
  let hit = false;
  if (!blocked(map, a.x + dx, a.y, a.z)) a.x += dx; else hit = true;
  if (!blocked(map, a.x, a.y, a.z + dz)) a.z += dz; else hit = true;
  a.vy = (a.vy || 0) - 20 * dt;
  let ny = a.y + a.vy * dt;
  const g = groundAt(map, a.x, a.y, a.z);
  if (ny <= g) { ny = g; a.vy = 0; a.ground = true; } else a.ground = false;
  a.y = ny;
  return hit;
}

function slab(ox, oy, oz, dx, dy, dz, x0, x1, y0, y1, z0, z1) {
  let t0 = 0, t1 = 1e9;
  for (const [o, d, lo, hi] of [[ox,dx,x0,x1],[oy,dy,y0,y1],[oz,dz,z0,z1]]) {
    if (Math.abs(d) < 1e-9) { if (o < lo || o > hi) return Infinity; continue; }
    let a = (lo - o) / d, b = (hi - o) / d;
    if (a > b) [a, b] = [b, a];
    if (a > t0) t0 = a;
    if (b < t1) t1 = b;
    if (t0 > t1) return Infinity;
  }
  return t0;
}
export function rayWall(map, o, d, max) {
  let t = max;
  if (d[1] < 0) t = Math.min(t, -o[1] / d[1]);
  for (const b of map.boxes) t = Math.min(t, slab(o[0],o[1],o[2],d[0],d[1],d[2],b.x0,b.x1,b.y0,b.y1,b.z0,b.z1));
  return t;
}
export function rayActor(a, o, d) {
  const body = slab(o[0],o[1],o[2],d[0],d[1],d[2], a.x-.45,a.x+.45, a.y,a.y+1.45, a.z-.45,a.z+.45);
  const head = slab(o[0],o[1],o[2],d[0],d[1],d[2], a.x-.28,a.x+.28, a.y+1.45,a.y+2, a.z-.28,a.z+.28);
  return head <= body ? {t:head, head:true} : {t:body, head:false};
}
export function lineOfSight(map, a, b) {
  const o = [a.x, a.y + 1.6, a.z], d = [b.x - a.x, b.y + 1.2 - o[1], b.z - a.z], len = Math.hypot(...d) || 1;
  return rayWall(map, o, d.map(v => v / len), len) >= len - .01;
}
export function freeSpot(map, r, cx = 0, cz = 0, rad = map.size - 2) {
  for (let i = 0; i < 60; i++) {
    const x = Math.max(-map.size+2, Math.min(map.size-2, cx + (r()*2-1)*rad));
    const z = Math.max(-map.size+2, Math.min(map.size-2, cz + (r()*2-1)*rad));
    if (!blocked(map, x, 0, z)) return {x, z};
  }
  return {x:cx, z:cz};
}
