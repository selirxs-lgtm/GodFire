# 🔥 GodFire
Game tembak-tembakan 3D online: 4 vs 4, Battle Royale, bot, looting, rank, dan spin skin.

## Download (Android)
**[⬇️ Download GodFire.apk](https://github.com/selirxs-lgtm/GodFire/releases/latest/download/GodFire.apk)**

Kalau HP bertanya, izinkan "Instal dari sumber tidak dikenal".

## Mode
- **1 VS 1**: duel cepat, menang 3 ronde.
- **Latihan**: target bergerak di jarak 8-35 m, tidak menembak balik, tidak mengubah rank.
- **4 vs 4**: siapa duluan menang **4 ronde** (tanpa seri). Tanpa looting. Tiap awal ronde ada toko 10 detik. Koin pertandingan bertambah (800, 1800, 2600, lalu 3400 per ronde), plus 300 per kill dan 500 kalau menang ronde.
- **Zombie Mafia**: 4 pemain lawan 5 gelombang zombie dengan bos yang makin besar.
- **Skill** mengikuti baju: Dash Api, Asap Emas, atau Shield.
- **Bos DON** muncul di Battle Royale saat tersisa 10; kalahkan dia untuk skin Legenda.
- **Battle Royale**: 16 pemain, looting senjata, zona mengecil.

Koin pertandingan hanya berlaku di satu match. **Gold** (dari kemenangan) dipakai untuk spin skin.

## Cara main
- **Karakter** memakai model membulat buatan sendiri (wajah, rambut/topi, rompi, ransel, sepatu bot) dengan baju sesuai skin.
- **CHAT** di dalam match: pesan cepat ke tim dan penanda lokasi; bot satu tim ikut menuju penanda.
- **Grafis** Rendah/Sedang/Tinggi di Pengaturan; riwayat 20 pertandingan ada di Profil.
- **Lobby**: profil, rank, koleksi di kiri; pilih mode di kanan, lalu tekan tombol oranye.
- **Custom Room** bisa diatur: khusus sniper, nyawa 200%, gravitasi rendah.
- **Pet** (lewat spin) memungut +2 gold per kill. Ada juga killcam, spray, prestige, dan suara karakter.
- **Lawan Bot**: tanpa internet. Bot makin jago sesuai rank.
- Tombol lompat dan jongkok. Letak, ukuran, dan kejelasan tombol bisa diatur di Pengaturan > Atur HUD.
- **Aim lengket**: bidikan menempel ke musuh saat menembak; geser ke atas untuk ke kepala.
- Spin terpisah untuk senjata, baju, dan gloo wall.
- 30 senjata (SMG, shotgun, rifle, sniper), dinding gloo, misi dan login harian, cuaca berganti.
- Rank: Bronze sampai Master, lalu Elit Master 1 sampai 10000.
- Custom Room: buat atau gabung pakai kode, bisa dengan atau tanpa bot.
- 30 senjata, dinding gloo, banyak skin senjata, baju, dan gloo wall.
- Rank Bronze sampai Master, lalu Elit Master 1-10000 dengan logo.
- Misi harian, hadiah login, emote di lobby, cuaca siang/senja/hujan malam.
- **Custom Room**: buat atau gabung pakai kode, dengan atau tanpa bot.
- Inventori: 1 pistol + 2 senjata. Ada rumah berpintu dan berjendela untuk berlindung, termasuk rumah 2 lantai dengan tangga luar.
- Damage beda tiap senjata dan tiap bagian tubuh (kepala, dada, badan, kaki), dengan angka damage melayang saat kena.
- Menu admin: 55 cheat, termasuk AIM Silent dengan pilihan bagian tubuh.
- Chat cepat 14 pesan.
- Spin terpisah: rambut, topi, baju, celana, sepatu, wajah, tas, sarung tangan, gloo wall, pet.
- Tiap senjata punya koleksi skin sendiri.
- 16 emot yang bisa di-spin, dipakai di lobby dan saat main (kamera pindah melihat karaktermu).
- Lobby simetris: satu tombol MODE, tombol MULAI di tengah, pilihan ONLINE/BOT.
- Event: Tahun Baru, gold x2 (mode harian dan akhir pekan), misi mingguan berhadiah barang.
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
Java + OpenGL ES 2.0 + C++ (NDK, `arm64-v8a` dan `armeabi-v7a`) di `android/`. Gambar dibuat oleh `tools/make_art.py`, lalu dikunci ke `assets/godfire.dat` oleh `tools/pack_art.py` (dibuka oleh C++). Ini menyulitkan bongkar APK biasa, bukan jaminan anti-bongkar. APK dibuat GitHub Actions tiap push ke `main`.
