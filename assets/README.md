# Assets — Ijazah Gus Baha

Semua asset visual untuk Play Store disimpan di sini. Tidak ada asset yang
di-hardcode ke project Android selain App Icon (yang diintegrasikan ke
`android/app/src/main/res/`).

## app-icon/

Dibuat oleh **user** (bukan AI agent). File yang dibutuhkan:

- `play-store-icon-512.png` — 512 × 512 px, PNG 32-bit, tanpa alpha (syarat Play Console).
- `adaptive-icon-foreground.png` — 432 × 432 px (atau 1024 × 1024 px) dengan safe zone
  konten di 66% area tengah; dipakai untuk `res/mipmap-*/ic_launcher_foreground.png`.
- `adaptive-icon-background.png` atau warna background (hex) — untuk `ic_launcher_background`.

Setelah file tersedia, agent mengintegrasikan ke:

```
android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml
android/app/src/main/res/mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher.png
android/app/src/main/res/mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher_foreground.png
android/app/src/main/res/values/ic_launcher_background.xml
```

## feature-graphic/

- `feature-graphic-1024x500.png` — 1024 × 500 px, PNG/JPEG ≤ 1 MB.
- Tidak boleh berisi screenshot mentah, harga, atau ajakan "download sekarang".
- `prompt.md` — prompt image generation + catatan revisi (kalau dibuat dengan AI).

## screenshots/

Diambil lewat otomasi (instrumentation test + `adb pull`), bukan manual.
Ukuran minimal 1080 px sisi pendek, rasio 9:16 atau 16:9, 2–8 file.

Target minimal:

1. Galeri (light)
2. Playlist (light)
3. Player (light)
4. Favorit (light)
5. Pengaturan (light)
6. Galeri (dark)

Lokasi di device saat capture: `/sdcard/Android/data/com.henrisusanto.creativeislandhub/files/screenshots/`.
