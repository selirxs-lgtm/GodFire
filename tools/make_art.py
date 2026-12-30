#!/usr/bin/env python3
"""Membuat semua gambar dan musik GodFire. Jalankan: python3 tools/make_art.py"""
import math, random, wave
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

RES = 'android/app/src/main/res'
OUT = 'art/'  # tidak ikut APK mentah; dikunci oleh tools/pack_art.py
import os; os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(7); random.seed(7)

def noise(n, cells):
    """noise halus yang bisa diulang (tileable)"""
    g = rng.random((cells, cells))
    x = np.arange(n) * cells / n; i = x.astype(int); f = x - i; f = f * f * (3 - 2 * f); j = (i + 1) % cells
    a = g[i][:, i] * (1 - f) + g[i][:, j] * f
    b = g[j][:, i] * (1 - f) + g[j][:, j] * f
    return a * (1 - f[:, None]) + b * f[:, None]
def fbm(n, c=4): return sum(noise(n, c * 2**k) * 0.5**k for k in range(5)) / 1.94
def rgb(h): return np.array([h >> 16 & 255, h >> 8 & 255, h & 255], float)
def img(a): return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGB')
def shade(base, v, k): return rgb(base) * (1 + (v - .5)[..., None] * k)
def blend(a, mask, color): return a * (1 - mask[..., None]) + rgb(color) * mask[..., None]

N = 512
# ---------- tekstur dunia ----------
def tex_grass():
    a = shade(0x5f9440, fbm(N, 6), .9) + rng.normal(0, 9, (N, N, 1))
    return blend(a, (fbm(N, 10) > .62) * .5, 0x8a7a45)
def tex_brick():
    y, x = np.mgrid[0:N, 0:N]; row = y // 64; xx = (x + (row % 2) * 64) % 128
    a = shade(0xb4603c, fbm(N, 8), .7) * (1 + (rng.random((8, 8))[row, ((x + (row % 2) * 64) // 128) % 4] - .5)[..., None] * .35)
    return blend(a, ((y % 64 < 6) | (xx < 6)) * 1.0, 0xc9bfae) + rng.normal(0, 6, (N, N, 1))
def tex_concrete():
    a = shade(0x9aa1ab, fbm(N, 5), .55) + rng.normal(0, 10, (N, N, 1))
    y, x = np.mgrid[0:N, 0:N]
    return blend(a, ((y % 256 < 4) | (x % 256 < 4)) * .7, 0x555b66)
def tex_wood():
    y, x = np.mgrid[0:N, 0:N]; grain = np.sin(y / N * math.pi * 40 + fbm(N, 3) * 14) * .5 + .5
    a = shade(0x9c6b30, grain, .45) + rng.normal(0, 6, (N, N, 1))
    d = np.minimum(np.abs((x % 256) - (y % 256)), 255) < 14
    edge = (x % 256 < 22) | (x % 256 > 233) | (y % 256 < 22) | (y % 256 > 233)
    return blend(a, (edge | d) * .55, 0x4a2f12)
def tex_leaves():
    im = img(shade(0x24611f, fbm(N, 8), .8)); d = ImageDraw.Draw(im)
    for _ in range(2600):
        x, y, r = random.randrange(N), random.randrange(N), random.randint(5, 13)
        d.ellipse([x-r, y-r//2, x+r, y+r//2], fill=random.choice([(52,128,42),(70,150,48),(38,100,34),(96,166,60)]))
    return np.array(im, float)
for name, f in [('grass', tex_grass), ('brick', tex_brick), ('concrete', tex_concrete), ('wood', tex_wood), ('leaves', tex_leaves)]:
    img(f()).save(OUT + f'tex_{name}.png')

# ---------- pola skin ----------
M = 512
def camo(c0, c1, c2, c3):
    a = np.ones((M, M, 3)) * rgb(c0)
    for c in (c1, c2, c3): a = blend(a, (fbm(M, 4) > .57) * 1.0, c)
    return img(a)
def digital(cols):
    g = fbm(64, 6); idx = np.digitize(g, [.42, .5, .58])
    return img(np.array([rgb(c) for c in cols])[idx]).resize((M, M), Image.NEAREST)
def waves():
    y, x = np.mgrid[0:M, 0:M]; v = np.sin(y / M * 2*math.pi*8 + np.sin(x / M * 2*math.pi*3) * 3 + fbm(M) * 4)
    return img(blend(blend(np.ones((M, M, 3)) * rgb(0x0d47a1), (v > .2) * 1.0, 0x1e88e5), (v > .85) * 1.0, 0xbbdefb))
def lines(bg, core, glow, cells):
    n = fbm(M, cells); v = np.clip(1 - np.abs(n - .5) * 28, 0, 1); g = np.clip(1 - np.abs(n - .5) * 8, 0, 1)
    return img(blend(blend(shade(bg, fbm(M, 6), .6), g * .8, glow), v, core))
def circuit():
    im = Image.new('RGB', (M, M), (6, 24, 26)); d = ImageDraw.Draw(im)
    for _ in range(90):
        x, y = random.randrange(0, M, 32), random.randrange(0, M, 32); pts = [(x, y)]
        for k in range(3):
            l = random.choice([-96, -64, 64, 96]); x, y = (x + l, y) if k % 2 == 0 else (x, y + l); pts.append((x, y))
        d.line(pts, fill=(18, 247, 192), width=5); d.ellipse([x-9, y-9, x+9, y+9], outline=(160, 255, 230), width=4)
    return im
def galaxy():
    a = blend(blend(np.ones((M, M, 3)) * rgb(0x12032e), np.clip((fbm(M, 3) - .45) * 3, 0, 1), 0x8e24ff), np.clip((fbm(M, 5) - .55) * 4, 0, 1), 0xff4fd8)
    im = img(a); d = ImageDraw.Draw(im)
    for _ in range(350):
        x, y, r = random.randrange(M), random.randrange(M), random.choice([1, 1, 2, 3]); d.ellipse([x-r, y-r, x+r, y+r], fill=(255, 255, 255))
    return im
def gold(flame):
    y, x = np.mgrid[0:M, 0:M]; v = np.sin((x + y) / M * 2*math.pi*5 + fbm(M) * 5) * .5 + .5
    a = shade(0xe0a100, v, .8) + (v > .93)[..., None] * 90
    if flame:
        f = np.clip((fbm(M, 5) - .5 + (y / M - .5) * .5) * 4, 0, 1)
        a = blend(blend(a, f, 0xd32f00), np.clip(f - .6, 0, 1) * 2, 0x400800)
    im = img(a); d = ImageDraw.Draw(im)
    for cx in range(64, M, 128):
        for cy in range(64, M, 128):
            d.arc([cx-44, cy-44, cx+44, cy+44], 20, 300, fill=(122, 74, 0), width=7)
            d.arc([cx-22, cy-22, cx+22, cy+22], 200, 120, fill=(255, 236, 150), width=6)
    return im
def hexes():
    im = img(shade(0x1b1f28, fbm(M, 4), .5)); d = ImageDraw.Draw(im)
    for r in range(-1, 14):
        for c in range(-1, 13):
            cx, cy = c * 48 + (r % 2) * 24, r * 42
            d.line([(cx + 26*math.sin(k*math.pi/3), cy + 26*math.cos(k*math.pi/3)) for k in range(7)], fill=(90, 70, 160) if (r*c) % 7 == 0 else (60, 66, 80), width=3)
    return im
def stripes():
    y, x = np.mgrid[0:M, 0:M]; v = ((x + y + (fbm(M) * 60).astype(int)) // 48) % 3
    return img(np.array([rgb(0xe67e22), rgb(0x2b1a0e), rgb(0xffab40)])[v] * (1 + (fbm(M, 8) - .5)[..., None] * .4))
def sakura():
    im = img(shade(0x3b1530, fbm(M, 3), .6)); d = ImageDraw.Draw(im)
    for _ in range(75):
        x, y, r = random.randrange(M), random.randrange(M), random.randint(12, 30); a0 = random.random() * 6
        for k in range(5):
            a = a0 + k * 2*math.pi/5; px, py = x + math.cos(a)*r*.65, y + math.sin(a)*r*.65
            d.ellipse([px-r*.45, py-r*.45, px+r*.45, py+r*.45], fill=random.choice([(255,111,165), (255,160,196)]))
        d.ellipse([x-r*.25, y-r*.25, x+r*.25, y+r*.25], fill=(255, 225, 120))
    return im
def ice():
    im = img(shade(0x2fb8e0, fbm(M, 5), .9)); d = ImageDraw.Draw(im)
    for _ in range(130):
        x, y, r = random.randrange(M), random.randrange(M), random.randint(14, 55); a = random.random() * 6
        d.polygon([(x + math.cos(a+k*2.1)*r*(1 if k == 0 else .35), y + math.sin(a+k*2.1)*r*(1 if k == 0 else .35)) for k in range(3)], fill=random.choice([(210,250,255), (150,230,255), (255,255,255)]))
    return im

patterns = [
    camo(0x4c7a34, 0x2e4d22, 0x6b5a32, 0x1d2b16), camo(0xc9ab6e, 0xa88a52, 0xdfc998, 0x7d6540), digital([0xf5f8fc, 0xd4dde8, 0xaebccd, 0x71839b]),
    waves(), lines(0x3a0705, 0xfff0a0, 0xff3d00, 6), circuit(), galaxy(), gold(False),
    hexes(), stripes(), sakura(), ice(), gold(True)]
for i, p in enumerate(patterns):
    p.resize((256, 256), Image.LANCZOS).save(OUT + f'pat_{i}.png')

# ---------- kartu skin ----------
W, H = 640, 360
RARITY = [0x9aa4b2, 0x3fa9ff, 0xc061ff, 0xffb000]
KIND_RARITY = [0,0,0,1,1,2,2,3, 0,0,1,2,3, 0,1,2]
def background(color):
    y, x = np.mgrid[0:H, 0:W]; d = np.hypot((x - W/2) / W, (y - H/2) / H)
    a = blend(np.ones((H, W, 3)) * rgb(0x0e1018), np.clip(1 - d * 1.8, 0, 1) * .65, color)
    rays = (np.sin(np.arctan2(y - H/2, x - W/2) * 18) > .6) * np.clip(d, 0, .6) * .25
    a = blend(a, rays, color) + rng.normal(0, 3, (H, W, 1))
    return img(a).convert('RGBA')
def frame(im, color):
    d = ImageDraw.Draw(im); c = tuple(int(v) for v in rgb(color))
    d.rectangle([4, 4, W-5, H-5], outline=c, width=8)
    for x, y in [(4, 4), (W-44, 4), (4, H-44), (W-44, H-44)]: d.rectangle([x, y, x+39, y+39], outline=c, width=4)
    return im.convert('RGB')
def paint(base, mask, pattern, glow):
    """tempel pola ke siluet, beri garis tepi, bayangan, dan cahaya"""
    g = Image.new('RGBA', base.size, tuple(int(v) for v in rgb(glow)) + (0,))
    g.putalpha(mask.filter(ImageFilter.GaussianBlur(16)).point(lambda v: int(v * .85))); base.alpha_composite(g)
    outline = mask.filter(ImageFilter.MaxFilter(11))
    base.paste((8, 9, 12, 255), (0, 0), outline)
    body = pattern.resize((W, W)).crop((0, (W - H)//2, W, (W - H)//2 + H))
    light = np.linspace(1.35, .65, H)[:, None, None]
    base.paste(img(np.array(body, float) * light).convert('RGBA'), (0, 0), mask)
def rifle_mask():
    m = Image.new('L', (W, H), 0); d = ImageDraw.Draw(m)
    d.polygon([(40,150),(150,140),(175,170),(150,185),(60,235),(38,225)], fill=255)          # popor
    d.rounded_rectangle([150,128,415,188], 12, fill=255)                                      # badan
    d.rounded_rectangle([405,138,530,176], 8, fill=255)                                       # pelindung
    d.rectangle([525,147,590,163], fill=255); d.rectangle([585,140,612,170], fill=255)        # laras
    d.polygon([(235,185),(290,185),(278,275),(225,268)], fill=255)                            # pegangan
    d.polygon([(312,185),(370,185),(398,278),(350,292),(325,240)], fill=255)                  # magasin
    d.rectangle([225,104,345,122], fill=255); d.rectangle([240,118,256,132], fill=255); d.rectangle([312,118,328,132], fill=255)
    d.polygon([(470,138),(482,112),(496,112),(500,138)], fill=255)
    for x in range(420, 520, 26): d.rounded_rectangle([x,150,x+14,164], 5, fill=0)
    d.polygon([(70,178),(125,170),(128,176),(75,205)], fill=0)
    return m
def char_mask():
    m = Image.new('L', (W, H), 0); d = ImageDraw.Draw(m)
    d.rounded_rectangle([262,48,378,150], 14, fill=255)
    d.polygon([(232,156),(408,156),(394,290),(246,290)], fill=255)
    d.polygon([(226,160),(186,175),(166,275),(206,286),(236,210)], fill=255)
    d.polygon([(414,160),(454,175),(474,275),(434,286),(404,210)], fill=255)
    d.rectangle([248,292,312,345], fill=255); d.rectangle([328,292,392,345], fill=255)
    return m
def reticle(kind, color, size, s):
    m = Image.new('RGBA', (size, size), (0,0,0,0)); d = ImageDraw.Draw(m); c = size/2; col = tuple(int(v) for v in rgb(color)) + (255,)
    def ring(r, w): d.ellipse([c-r*s, c-r*s, c+r*s, c+r*s], outline=col, width=max(2, int(w*s)))
    def bar(a, r0, r1, w): d.line([(c+math.cos(a)*r0*s, c+math.sin(a)*r0*s), (c+math.cos(a)*r1*s, c+math.sin(a)*r1*s)], fill=col, width=max(2, int(w*s)))
    if kind == 0:
        for k in range(4): bar(k*math.pi/2, 10, 30, 6)
        d.ellipse([c-4*s, c-4*s, c+4*s, c+4*s], fill=col)
    elif kind == 1:
        ring(22, 5)
        for k in range(4): bar(k*math.pi/2 + math.pi/4, 22, 32, 5)
        d.ellipse([c-4*s, c-4*s, c+4*s, c+4*s], fill=col)
    else:
        ring(28, 3); ring(10, 3)
        for k in range(3): bar(k*2*math.pi/3 - math.pi/2, 14, 34, 6)
    return m
accent = [0x6fbf5a,0xd8bd80,0xdfe9f5,0x2a86ff,0xff4a1c,0x12f7c0,0xa24dff,0xffc107, 0x6a5acd,0xff8c1a,0xff6fa5,0x40e0ff,0xff6a00]
for i in range(16):
    rc = RARITY[KIND_RARITY[i]]; base = background(rc)
    if i < 13:
        paint(base, rifle_mask() if i < 8 else char_mask(), patterns[i], accent[i])
        d = ImageDraw.Draw(base)
        if i >= 8:
            d.rounded_rectangle([278,82,362,112], 8, fill=(12,14,20,255)); d.line([(286,97),(354,97)], fill=tuple(int(v) for v in rgb(accent[i]))+(255,), width=8)
            d.rectangle([246,262,394,278], fill=(20,22,28,255)); d.rectangle([304,260,336,280], fill=tuple(int(v) for v in rgb(rc))+(255,))
        else:
            d.line([(160,140),(400,140)], fill=(255,255,255,170), width=4); d.ellipse([255,150,275,170], fill=(20,22,28,255))
    else:
        r = reticle(i - 13, [0xff3b3b, 0x00e5ff, 0xffd54a][i - 13], W, 4.2).crop((0, (W-H)//2, W, (W-H)//2 + H))
        base.alpha_composite(r.filter(ImageFilter.GaussianBlur(12))); base.alpha_composite(r)
        reticle(i - 13, [0xff3b3b, 0x00e5ff, 0xffd54a][i - 13], 96, 1.3).save(OUT + f'xh_{i}.png')
    frame(base, rc).save(OUT + f'skin_{i}.png')

# ---------- ikon toko ----------
def icon(n, draw):
    im = Image.new('RGBA', (200, 80), (0,0,0,0)); draw(ImageDraw.Draw(im)); im.save(OUT + f'item_{n}.png')
G, K = (205,212,224,255), (120,128,145,255)
icon(1, lambda d: (d.rounded_rectangle([60,22,150,44],5,fill=G), d.rectangle([148,28,172,36],fill=K), d.polygon([(72,44),(92,44),(84,70),(66,68)],fill=K), d.rectangle([104,44,120,76],fill=G), d.rectangle([34,26,60,34],fill=K)))
icon(2, lambda d: (d.polygon([(10,30),(60,24),(66,44),(18,62)],fill=K), d.rectangle([60,24,110,46],fill=G), d.rectangle([108,24,190,32],fill=G), d.rectangle([108,36,184,42],fill=K), d.rounded_rectangle([118,34,156,52],5,fill=G), d.polygon([(68,46),(86,46),(78,68),(62,66)],fill=K)))
icon(3, lambda d: (d.polygon([(6,32),(44,28),(52,46),(10,58)],fill=K), d.rectangle([42,26,130,46],fill=G), d.rectangle([128,30,166,44],fill=K), d.rectangle([164,34,194,40],fill=G), d.polygon([(66,46),(82,46),(76,70),(60,68)],fill=K), d.polygon([(94,46),(112,46),(124,74),(108,78)],fill=G), d.rectangle([66,18,104,26],fill=G)))
icon(4, lambda d: (d.polygon([(4,34),(46,30),(52,50),(8,60)],fill=K), d.rectangle([44,32,120,48],fill=G), d.rectangle([118,36,196,42],fill=G), d.rounded_rectangle([58,10,118,26],7,fill=K), d.rectangle([74,24,82,34],fill=K), d.polygon([(64,48),(80,48),(74,70),(58,68)],fill=K), d.rectangle([92,48,106,62],fill=G)))
def medkit():
    """tas P3K 256 x 256"""
    im = Image.new('RGBA', (256, 256), (0,0,0,0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle([84,28,172,86], 22, outline=(30,34,44,255), width=18)
    d.rounded_rectangle([14,62,242,232], 30, fill=(120,18,18,255))
    d.rounded_rectangle([20,66,236,218], 26, fill=(214,45,45,255))
    d.rounded_rectangle([32,74,224,104], 14, fill=(240,90,80,255))
    d.rectangle([20,108,236,116], fill=(130,22,22,255))
    for x in (52, 178): d.rounded_rectangle([x,96,x+26,134], 6, fill=(255,196,30,255), outline=(120,80,0,255), width=4)
    d.ellipse([78,108,178,208], fill=(250,250,250,255))
    d.rectangle([116,124,140,192], fill=(214,45,45,255)); d.rectangle([94,146,162,170], fill=(214,45,45,255))
    return im
medkit().save(OUT + 'medkit.png')
item5 = Image.new('RGBA', (200, 80), (0,0,0,0)); item5.alpha_composite(medkit().resize((80, 80), Image.LANCZOS), (60, 0)); item5.save(OUT + 'item_5.png')
icon(6, lambda d: (d.polygon([(64,8),(84,8),(100,22),(116,8),(136,8),(150,30),(134,40),(130,74),(70,74),(66,40),(50,30)],fill=(63,169,255,255)), d.line([(100,24),(100,70)],fill=(10,58,102,255),width=4)))

# ---------- layar pembuka dan ikon aplikasi ----------
def flame(d, cx, cy, s, color):
    d.polygon([(cx+x*s, cy+y*s) for x, y in [(0,-44),(8,-22),(32,-12),(32,12),(22,30),(0,40),(-22,30),(-32,12),(-32,-2),(-18,-18),(-16,-4),(-6,0),(-10,-20)]], fill=color)
def title(im, y, size):
    d = ImageDraw.Draw(im)
    try: f = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-BoldOblique.ttf', size)
    except OSError: f = ImageFont.load_default(size)
    d.text((im.width/2, y), 'GODFIRE', font=f, anchor='mm', fill=(255,193,7), stroke_width=size//14, stroke_fill=(90,20,0))
def splash():
    w, h = 1600, 900; y, x = np.mgrid[0:h, 0:w]
    a = blend(np.ones((h, w, 3)) * rgb(0x0d0a10), np.clip((y / h - .15), 0, 1) ** 1.6, 0x8a2400)
    n = np.array(img(np.repeat(fbm(512, 6)[..., None] * 255, 3, 2)).resize((w, h)).convert('L'), float) / 255
    a = blend(a, np.clip((n - .48) * 4 * (y / h), 0, 1), 0xff6a00)
    im = img(a); d = ImageDraw.Draw(im)
    for _ in range(420):
        px, py, r = random.randrange(w), int(h - random.random()**2 * h), random.choice([1,2,2,3,4]); d.ellipse([px-r,py-r,px+r,py+r], fill=(255, random.randint(120,230), 40))
    flame(d, 800, 300, 5, (255, 90, 0)); flame(d, 800, 350, 2.8, (255, 213, 74)); title(im, 640, 190)
    return im
splash().save(OUT + 'splash.png')
ic = Image.new('RGB', (432, 432), (26, 10, 5)); d = ImageDraw.Draw(ic)
flame(d, 216, 200, 4.2, (255, 90, 0)); flame(d, 216, 250, 2.2, (255, 213, 74)); title(ic, 362, 54)
ic.save(RES + '/drawable-nodpi/icon.png')

# ---------- musik latar (loop) ----------
HZ, BPM = 22050, 128
beat = 60 / BPM; total = int(HZ * beat * 64); mix = np.zeros(total)
def add(at, sig):
    s = int(at * HZ); e = min(total, s + len(sig)); mix[s:e] += sig[:e - s]
def tone(f, dur, vol, saw=False):
    t = np.arange(int(HZ * dur)) / HZ
    w = sum(np.sin(2*math.pi*f*k*t) / k for k in (range(1, 7) if saw else [1]))
    return w * vol * np.minimum(1, t * 200) * np.exp(-3 * t / dur)
t = np.arange(int(HZ * .25)) / HZ
kick = np.sin(2*math.pi*(50*t + 90*(1 - np.exp(-t*30))/30)) * np.exp(-t*14) * .9
roots = [55, 43.65, 65.41, 49]  # Am F C G
for bar in range(16):
    r = roots[(bar // 2) % 4]
    for b in range(4):
        at = (bar*4 + b) * beat; add(at, kick)
        add(at + beat/2, rng.normal(0, 1, int(HZ*.05)) * np.exp(-np.arange(int(HZ*.05)) / HZ * 90) * .18)
        if b % 2: add(at, rng.normal(0, 1, int(HZ*.16)) * np.exp(-np.arange(int(HZ*.16)) / HZ * 30) * .28)
        add(at, tone(r*2, beat*.45, .16, True)); add(at + beat/2, tone(r*(4 if b == 3 else 2), beat*.45, .12, True))
    if bar >= 4:
        for k, m in enumerate([1, 1.5, 2, 1.189 if (bar//2) % 4 == 0 else 1.26, 2, 1.5, 1, 1.5]):
            add((bar*4 + k*.5) * beat, tone(r*8*m, beat*.5, .07))
mix = np.tanh(mix) * .8
with wave.open(RES + '/raw/music.wav', 'wb') as f:
    f.setnchannels(1); f.setsampwidth(2); f.setframerate(HZ); f.writeframes((mix * 32000).astype('<i2').tobytes())

# ---------- latar lobby ----------
def lobby_bg():
    w, h = 1600, 720; hz = 470
    y, x = np.mgrid[0:h, 0:w]
    a = blend(np.ones((h, w, 3)) * rgb(0x0b1030), np.clip(y / hz, 0, 1) ** 1.5, 0xc2451a)
    a = blend(a, np.clip(1 - np.hypot(x - w/2, (y - hz) * 1.8) / 520, 0, 1) ** 1.6, 0xffc04a)
    im = img(a); d = ImageDraw.Draw(im); r = random.Random(3)
    for _ in range(160):
        px, py = r.randrange(w), r.randrange(260); d.point((px, py), fill=(220, 225, 255))
    for color, base, lo, hi, step in [((74, 28, 40), hz, 90, 200, 130), ((38, 16, 30), hz, 50, 150, 80)]:
        px = -40
        while px < w:
            bw, bh = r.randint(step//2, step), r.randint(lo, hi)
            if abs(px + bw/2 - w/2) < 230: bh //= 3
            d.rectangle([px, base - bh, px + bw, base], fill=color)
            for wy in range(base - bh + 14, base - 10, 22):
                for wx in range(px + 10, px + bw - 12, 20):
                    if r.random() < .22: d.rectangle([wx, wy, wx + 7, wy + 9], fill=(255, 176, 60))
            px += bw + r.randint(2, 18)
    d.rectangle([0, hz, w, h], fill=(22, 16, 26))
    for i in range(-20, 21): d.line([(w/2 + i*60, hz), (w/2 + i*330, h)], fill=(92, 45, 40), width=2)
    k = 6
    while k < h - hz:
        d.line([(0, hz + k), (w, hz + k)], fill=(92, 45, 40), width=2); k = int(k * 1.45) + 3
    return im
lobby_bg().save(OUT + 'lobby_bg.png')

# ---------- pola baju tambahan ----------
def cloth(base, line, step, diag):
    im = img(shade(base, fbm(M, 6), .5) + rng.normal(0, 5, (M, M, 1))); d = ImageDraw.Draw(im)
    for k in range(-M, M * 2, step):
        d.line([(k, 0), (k + (M if diag else 0), M)], fill=tuple(int(v) for v in rgb(line)), width=step // 8)
    return im
for i, p in {16: cloth(0x4f8a5b, 0xdfe8da, 96, False), 17: cloth(0x8e1414, 0x2a0505, 64, True),
             18: cloth(0x1e4fd9, 0xffc107, 128, True), 19: cloth(0x25252d, 0x8b8b99, 48, False)}.items():
    p.resize((256, 256), Image.LANCZOS).save(OUT + f'pat_{i}.png')

# ---------- skin senjata dan gloo wall tambahan ----------
import os, sys; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from skins_extra import *
def scale(c, k): return tuple(int(min(255, max(0, v))) for v in rgb(c) * k)
def mix_hex(c, k): r, g, b = scale(c, k); return r << 16 | g << 8 | b
def variant(c, style):
    dark, mid, light = mix_hex(c, .25), mix_hex(c, .6), mix_hex(c, 1.6)
    if style == 0: return camo(c, mid, dark, light)
    if style == 1: return digital([light, c, mid, dark])
    if style == 2: return lines(dark, light, c, 6)
    im = img(shade(mid if style != 4 else dark, fbm(M, 5), .7)); d = ImageDraw.Draw(im)
    if style == 3:
        for k in range(-M, M * 2, 90): d.polygon([(k, 0), (k + 36, 0), (k - M + 36, M), (k - M, M)], fill=scale(c, 1.25))
    elif style == 4:
        for _ in range(70):
            x, y, r = random.randrange(M), random.randrange(M), random.randint(12, 46)
            d.polygon([(x, y - r), (x + r * .6, y), (x, y + r), (x - r * .6, y)], fill=scale(c, random.uniform(.8, 1.7)), outline=scale(c, 1.9))
    else:
        for r in range(0, M + 96, 80):
            for k in range(0, M + 96, 96): d.ellipse([k + (r // 80 % 2) * 48 - 52, r - 52, k + (r // 80 % 2) * 48 + 52, r + 52], outline=scale(c, 1.5), width=9)
    return im
def wall_mask():
    m = Image.new('L', (W, H), 0); d = ImageDraw.Draw(m)
    d.polygon([(130, 90), (200, 62), (270, 96), (340, 56), (420, 90), (505, 70), (515, 300), (125, 300)], fill=255)
    d.line([(255, 120), (285, 190), (265, 270)], fill=0, width=6)
    return m
for k, (rc, color) in enumerate(list(zip(GUN_RARITY, GUN_COLOR)) + list(zip(WALL_RARITY, WALL_COLOR))):
    i = 20 + k; pat = variant(color, k % 6).resize((M, M))
    pat.resize((192, 192), Image.LANCZOS).save(OUT + f'pat_{i}.png')
    base = background(RARITY[rc])
    paint(base, rifle_mask() if k < len(GUN_COLOR) else wall_mask(), pat, color)
    frame(base, RARITY[rc]).save(OUT + f'skin_{i}.png')
# kartu diperkecil supaya APK tidak membengkak
for i in range(20 + len(GUN_COLOR) + len(WALL_COLOR)):
    f = OUT + f'skin_{i}.png'
    if os.path.exists(f): Image.open(f).resize((320, 180), Image.LANCZOS).quantize(255).save(f)
