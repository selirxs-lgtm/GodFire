// Online lewat WebRTC (PeerJS). Salah satu HP menjadi host, tidak perlu server sendiri.
import {Peer} from 'peerjs';

const PREFIX = 'godfire-v1-';
const q = new URLSearchParams(location.search);
const OPTS = q.get('peerhost') ? {host:q.get('peerhost'), port:+q.get('peerport'), path:'/', secure:false} : {};

const open = id => new Promise((res, rej) => {
  const p = id ? new Peer(id, OPTS) : new Peer(OPTS);
  const timer = setTimeout(() => { p.destroy(); rej({type:'timeout'}); }, 8000);
  p.on('open', () => { clearTimeout(timer); res(p); });
  p.on('error', e => { clearTimeout(timer); rej(e); });
});

// Coba gabung ke host. Hasil: {peer, conn, welcome} atau null kalau tidak ada / penuh.
async function tryJoin(hostId, hello) {
  const peer = await open();
  return new Promise(res => {
    let done = false;
    const finish = v => { if (done) return; done = true; clearTimeout(timer); if (!v) peer.destroy(); res(v); };
    const timer = setTimeout(() => finish(null), 6000);
    peer.on('error', () => finish(null));
    const conn = peer.connect(hostId, {reliable:true});
    conn.on('open', () => conn.send(hello));
    conn.on('data', m => {
      if (m.t === 'welcome') finish({peer, conn, welcome:m});
      else if (m.t === 'busy') finish(null);
    });
    conn.on('close', () => finish(null));
  });
}

export async function matchmake(mode, code, hello) {
  const ids = code ? [`${PREFIX}${mode}-room-${code}`] : [0,1,2,3,4,5].map(i => `${PREFIX}${mode}-${i}`);
  // Coba jadi host dulu (cepat). Kalau nama room sudah dipakai, berarti ada host: gabung.
  for (const id of ids) {
    try {
      return {role:'host', peer: await open(id)};
    } catch (e) {
      if (e.type !== 'unavailable-id') throw e;
    }
    const j = await tryJoin(id, hello);
    if (j) return {role:'client', ...j};
  }
  throw new Error('Semua room sedang penuh');
}
