// Tampilan 3D.
import * as THREE from 'three';
import {WEAPONS, skinById} from './data.js';

const cube = new THREE.BoxGeometry(1, 1, 1);
const mats = new Map();
function mat(color, glow = 0) {
  const k = color + ':' + glow;
  if (!mats.has(k)) mats.set(k, new THREE.MeshLambertMaterial({color, emissive:glow}));
  return mats.get(k);
}
function box(parent, w, h, d, color, x, y, z, glow) {
  const m = new THREE.Mesh(cube, mat(color, glow));
  m.scale.set(w, h, d); m.position.set(x, y, z); parent.add(m);
  return m;
}
export function gunModel(type, skinId) {
  const g = new THREE.Group(), W = WEAPONS[type], s = skinById(skinId);
  const c = s?.color ?? 0x2b2f36, glow = s?.glow || 0, L = W.len;
  box(g, .09, .13, L, c, 0, 0, -L/2, glow);
  box(g, .05, .05, L*.5, 0x14171c, 0, .03, -L*1.2);
  box(g, .07, .18, .1, 0x14171c, 0, -.13, -.08);
  if (type !== 'pistol') box(g, .08, .1, .25, c, 0, -.02, .12, glow);
  if (type === 'ar' || type === 'smg') box(g, .06, .2, .1, 0x14171c, 0, -.14, -L*.55);
  if (type === 'sniper') box(g, .08, .08, .35, 0x111111, 0, .12, -L*.45);
  return g;
}
function label(text, color) {
  const c = document.createElement('canvas'); c.width = 256; c.height = 48;
  const x = c.getContext('2d');
  x.font = 'bold 28px sans-serif'; x.textAlign = 'center';
  x.lineWidth = 5; x.strokeStyle = '#000'; x.strokeText(text, 128, 34);
  x.fillStyle = color; x.fillText(text, 128, 34);
  const s = new THREE.Sprite(new THREE.SpriteMaterial({map:new THREE.CanvasTexture(c), depthTest:false}));
  s.scale.set(2.2, .42, 1); s.position.y = 2.35;
  return s;
}

export class View {
  constructor(canvas, map, high) {
    this.renderer = new THREE.WebGLRenderer({canvas, antialias:high, powerPreference:'high-performance'});
    this.renderer.setPixelRatio(Math.min(devicePixelRatio, high ? 1.75 : 1));
    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color(0x87b9e8);
    this.scene.fog = new THREE.Fog(0x87b9e8, 40, high ? 160 : 100);
    this.camera = new THREE.PerspectiveCamera(75, 1, .05, 400);
    this.camera.rotation.order = 'YXZ';
    this.scene.add(this.camera, new THREE.HemisphereLight(0xffffff, 0x556644, 2.2));
    const sun = new THREE.DirectionalLight(0xfff2cc, 1.4); sun.position.set(30, 60, 20); this.scene.add(sun);
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(map.size*2, map.size*2), mat(0x6a9a4b));
    floor.rotation.x = -Math.PI/2; this.scene.add(floor);
    const grid = new THREE.GridHelper(map.size*2, map.size/2, 0x5c8a40, 0x5c8a40); grid.position.y = .01; this.scene.add(grid);
    for (const b of map.boxes) box(this.scene, b.x1-b.x0, b.y1-b.y0, b.z1-b.z0, b.color, (b.x0+b.x1)/2, (b.y0+b.y1)/2, (b.z0+b.z1)/2);
    this.zone = new THREE.Mesh(new THREE.CylinderGeometry(1, 1, 30, 48, 1, true),
      new THREE.MeshBasicMaterial({color:0xff5a1f, transparent:true, opacity:.25, side:THREE.DoubleSide, depthWrite:false}));
    this.zone.position.y = 15; this.zone.visible = false; this.scene.add(this.zone);
    this.actors = new Map(); this.loot = new Map(); this.tracers = [];
    this.vm = new THREE.Group(); this.camera.add(this.vm); this.vmKey = ''; this.kick = 0;
    this.resize();
  }
  resize() {
    this.renderer.setSize(innerWidth, innerHeight, false);
    this.camera.aspect = innerWidth / innerHeight; this.camera.updateProjectionMatrix();
  }
  actor(a, mate) {
    let v = this.actors.get(a.id);
    if (v) return v;
    const root = new THREE.Group(), s = skinById(a.char);
    const shirt = s?.color ?? (mate ? 0x2f6fed : 0xd63a3a), glow = s?.glow || 0;
    const legs = [-.17, .17].map(x => {
      const p = new THREE.Group(); p.position.set(x, .75, 0); root.add(p);
      box(p, .28, .75, .3, 0x333a48, 0, -.37, 0); return p;
    });
    box(root, .72, .7, .4, shirt, 0, 1.1, 0, glow);
    box(root, .44, .44, .44, 0xe0ac7e, 0, 1.68, 0);
    box(root, .48, .14, .48, mate ? 0x2f6fed : 0xd63a3a, 0, 1.93, 0);
    box(root, .2, .2, .55, shirt, .44, 1.2, -.2, glow);
    const hand = new THREE.Group(); hand.position.set(.34, 1.2, -.4); root.add(hand);
    if (mate) root.add(label(a.name, '#8fd0ff'));
    this.scene.add(root);
    v = {root, legs, hand, gun:'', walk:0, px:a.x, pz:a.z};
    this.actors.set(a.id, v);
    return v;
  }
  updateActor(a, mate, dt) {
    const v = this.actor(a, mate);
    v.root.visible = a.alive;
    const k = Math.min(1, dt * 15), p = v.root.position;
    if (Math.hypot(a.x - p.x, a.z - p.z) > 4) p.set(a.x, a.y, a.z);
    p.x += (a.x - p.x) * k; p.y += (a.y - p.y) * k; p.z += (a.z - p.z) * k;
    v.root.rotation.y = a.yaw;
    const moving = Math.hypot(a.x - v.px, a.z - v.pz) > .005;
    v.px = a.x; v.pz = a.z;
    v.walk = moving ? v.walk + dt * 10 : 0;
    v.legs[0].rotation.x = Math.sin(v.walk) * .7; v.legs[1].rotation.x = -v.legs[0].rotation.x;
    if (v.gun !== a.gun) { v.gun = a.gun; v.hand.clear(); v.hand.add(gunModel(a.gun, a.skin)); }
    v.hand.rotation.x = a.pitch;
  }
  setViewGun(type, skin, dt, ads, reloading) {
    const key = type + skin;
    if (key !== this.vmKey) { this.vmKey = key; this.vm.clear(); this.vm.add(gunModel(type, skin)); }
    this.kick = Math.max(0, this.kick - dt * 6);
    this.vm.position.set(ads ? 0 : .24, (ads ? -.16 : -.24) - (reloading ? .18 : 0), -.42 + this.kick * .08);
    this.vm.rotation.x = this.kick * .12 - (reloading ? .6 : 0);
  }
  addLoot(l) {
    const g = new THREE.Group();
    if (l.k === 'med') { box(g, .6, .35, .45, 0xffffff, 0, 0, 0); box(g, .3, .37, .1, 0xe53935, 0, 0, 0); box(g, .1, .37, .3, 0xe53935, 0, 0, 0); }
    else if (l.k === 'armor') box(g, .6, .65, .25, 0x3fa9ff, 0, 0, 0, 0x0a3a66);
    else { const m = gunModel(l.k); m.scale.setScalar(1.3); g.add(m); }
    box(g, .08, 1.6, .08, 0xffd54a, 0, 1.1, 0, 0xaa8800);
    g.position.set(l.x, .55, l.z); this.scene.add(g); this.loot.set(l.id, g);
  }
  removeLoot(id) { const g = this.loot.get(id); if (g) { this.scene.remove(g); this.loot.delete(id); } }
  tracer(from, to) {
    const geo = new THREE.BufferGeometry().setFromPoints([new THREE.Vector3(...from), new THREE.Vector3(...to)]);
    const l = new THREE.Line(geo, new THREE.LineBasicMaterial({color:0xffe08a}));
    this.scene.add(l); this.tracers.push({l, life:.07});
  }
  render(dt, zoneR) {
    if (zoneR) { this.zone.visible = true; this.zone.scale.set(zoneR, 1, zoneR); }
    for (const g of this.loot.values()) g.rotation.y += dt * 1.5;
    this.tracers = this.tracers.filter(t => {
      if ((t.life -= dt) > 0) return true;
      this.scene.remove(t.l); t.l.geometry.dispose(); t.l.material.dispose(); return false;
    });
    this.renderer.render(this.scene, this.camera);
  }
  dispose() { this.renderer.dispose(); }
}
