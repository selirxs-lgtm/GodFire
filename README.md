# 🔥 GodFire
Game tembak-tembakan 3D online: 4 vs 4, Battle Royale, bot, looting, rank, dan spin skin.

## Download (Android)
**[⬇️ Download GodFire.apk](https://github.com/selirxs-lgtm/GodFire/releases/latest/download/GodFire.apk)**

Kalau HP bertanya, izinkan "Instal dari sumber tidak dikenal".

## Cara main
- **Lawan Bot**: langsung main, tidak perlu internet.
- **Main Online**: otomatis dicarikan room. Menunggu 20 detik, slot kosong diisi bot.
- **Main bareng teman**: semua isi kode room dan mode yang sama, lalu tekan Main Online. Orang pertama jadi host.
- Geser kiri untuk jalan, geser kanan untuk melihat. Sensitivitas ada di Pengaturan.
- Dekati senjata bertiang kuning, lalu tekan AMBIL.

## Hadiah
| Hasil | Gold | RP |
|---|---|---|
| Menang 4v4 | 100 + 5 per kill | +25 sampai +35 |
| Juara Battle Royale | 150 + 5 per kill | +40 sampai +50 |

Spin = 100 gold. Rank: Bronze, Silver, Gold, Platinum, Diamond, Master, GodFire.

## Batasan versi ini
- Online memakai P2P (PeerJS publik): HP pembuat room jadi server. Kalau dia keluar, match berhenti. Sebagian jaringan seluler bisa memblokir P2P.
- Rank, gold, dan skin tersimpan di HP (hilang kalau data aplikasi dihapus).
- Belum ada anti-cheat.
- APK ditandatangani dengan kunci debug yang ikut di repo, cocok untuk dibagikan ke teman, bukan untuk Play Store.

## Untuk developer
`npm ci && node build.mjs` menghasilkan `docs/index.html`. APK dibuat otomatis oleh GitHub Actions setiap push ke `main`.
