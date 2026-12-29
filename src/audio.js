// Suara dibuat langsung oleh browser, tanpa file.
let ctx, noise;
export const audio = {vol:.7};
function init() {
  if (!ctx) {
    ctx = new (window.AudioContext || window.webkitAudioContext)();
    noise = ctx.createBuffer(1, ctx.sampleRate * .4, ctx.sampleRate);
    const d = noise.getChannelData(0);
    for (let i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
  }
  if (ctx.state === 'suspended') ctx.resume();
}
export const unlockAudio = () => { try { init(); } catch {} };
export function shotSound(freq, gain) {
  if (!ctx || gain <= .01) return;
  const t = ctx.currentTime, s = ctx.createBufferSource(), f = ctx.createBiquadFilter(), g = ctx.createGain();
  s.buffer = noise; f.type = 'lowpass'; f.frequency.value = freq * 5;
  g.gain.setValueAtTime(gain * audio.vol, t); g.gain.exponentialRampToValueAtTime(.001, t + (freq < 250 ? .35 : .14));
  s.connect(f).connect(g).connect(ctx.destination); s.start(t); s.stop(t + .4);
}
export function beep(freq, dur = .08, gain = .25) {
  if (!ctx) return;
  const t = ctx.currentTime, o = ctx.createOscillator(), g = ctx.createGain();
  o.frequency.value = freq; o.type = 'triangle';
  g.gain.setValueAtTime(gain * audio.vol, t); g.gain.exponentialRampToValueAtTime(.001, t + dur);
  o.connect(g).connect(ctx.destination); o.start(t); o.stop(t + dur);
}
