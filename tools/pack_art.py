#!/usr/bin/env python3
"""Mengunci semua gambar di art/ jadi assets/godfire.dat. Jalankan setelah make_art.py."""
import glob, hashlib, os, struct
from cryptography.hazmat.primitives.ciphers import Cipher, algorithms

files = sorted(glob.glob('art/*.png'))
plain = struct.pack('>I', len(files))
for f in files:
    name = os.path.basename(f)[:-4].encode(); data = open(f, 'rb').read()
    plain += bytes([len(name)]) + name + struct.pack('>I', len(data)) + data
a, b, nonce = os.urandom(32), os.urandom(32), os.urandom(12)
key = bytes(a[i] ^ b[(i * 7) % 32] for i in range(32))
locked = Cipher(algorithms.ChaCha20(key, struct.pack('<I', 1) + nonce), None).encryptor().update(plain)
os.makedirs('android/app/src/main/assets', exist_ok=True)
open('android/app/src/main/assets/godfire.dat', 'wb').write(b'GFA1' + nonce + locked)
def c(name, data): return f'static const unsigned char {name}[32] = {{{",".join(str(x) for x in data)}}};\n'
open('android/app/src/main/cpp/art_key.h', 'w').write('// Dibuat oleh tools/pack_art.py\n' + c('kKeyA', a) + c('kKeyB', b) + c('kHash', hashlib.sha256(plain).digest()))
print(len(files), 'gambar dikunci')
