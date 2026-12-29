# 🔥 GodFire
Game tembak-tembakan 3D online: 4 vs 4, Battle Royale, bot, looting, rank, dan spin skin.

## Download (Android)
**[⬇️ Download GodFire.apk](https://github.com/selirxs-lgtm/GodFire/releases/latest/download/GodFire.apk)**

Kalau HP bertanya, izinkan "Instal dari sumber tidak dikenal".

## Mode
- **4 vs 4**: 4 ronde, tanpa looting. Tiap awal ronde ada toko 10 detik. Koin pertandingan bertambah tiap ronde (800, 1800, 2600, 3400), plus 300 per kill dan 500 kalau menang ronde. Tim yang habis kalah ronde. Kalau skor 2-2, pemenang ditentukan total kill.
- **Battle Royale**: 16 pemain, looting senjata, zona mengecil.

Koin pertandingan hanya berlaku di satu match. **Gold** (dari kemenangan) dipakai untuk spin skin.

## Cara main
- **Lawan Bot**: tanpa internet. Bot makin jago sesuai rank.
- Inventori: 1 pistol + 2 senjata. Ada rumah berpintu dan berjendela untuk berlindung.
- **Main Online**: otomatis dicarikan room, slot kosong diisi bot setelah 20 detik.
- **Main bareng teman**: mode dan kode room sama. Orang pertama jadi host.
- Geser kiri untuk jalan, kanan untuk melihat. Sensitivitas di Pengaturan.

## Hadiah
| Hasil | Gold | RP |
|---|---|---|
| Menang 4 vs 4 | 100 + 5 per kill | +25 sampai +35 |
| Juara Battle Royale | 150 + 5 per kill | +40 sampai +50 |

## Batasan versi ini
- Online memakai server perantara publik gratis (broker.hivemq.com): bisa lag atau mati sewaktu-waktu, dan tidak privat.
- HP pembuat room jadi host. Kalau dia keluar atau meminimize game, match berhenti untuk yang lain.
- Belum ada anti-cheat. Rank, gold, dan skin tersimpan di HP.
- APK ditandatangani dengan kunci debug yang ada di repo (bukan untuk Play Store).

## Untuk developer
Java + OpenGL ES 2.0 + C++ (NDK, `arm64-v8a` dan `armeabi-v7a`) di `android/`. Gambar dan musik dibuat oleh `tools/make_art.py`. APK dibuat GitHub Actions tiap push ke `main`.
