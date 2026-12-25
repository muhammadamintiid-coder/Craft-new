# CRAFT — Facility Layout Optimization System

Aplikasi Android untuk **Perancangan Tata Letak Fasilitas (Facility Layout Planning)** dengan **CRAFT Tradisional** (*Computerized Relative Allocation of Facilities Technique*) dan **Sequential aisle layout**, keduanya memakai **steepest descent** dan evaluasi biaya aktual grid hasil kandidat.

Cakupan fiturnya setara dengan cakupan utama Facility Layout add-in Jensen—CRAFT tradisional, sequential, random multi-start/best solutions, k-change dasar, dan fixed points—dengan adaptasi constraint bentuk aplikasi. Ini bukan klaim identik baris-per-baris dengan implementasi Jensen.

Hasil simulasi adalah **optimum lokal/terbaik yang ditemukan**, bukan jaminan optimum global. Hasilnya perlu dievaluasi lagi dengan Systematic Layout Planning (SLP), Activity Relationship Chart (ARC), keselamatan, sanitasi, jalur aisle operasional, dan kelayakan operasional.

**Dikembangkan oleh Muhammad Amin**

## Fitur utama

1. **Identitas lokal dan SQLite offline-first** untuk profil pengguna, proyek, dan laporan.
2. **Proyek manual dan contoh perhitungan opsional**: pengguna dapat membuat proyek kosong dan mengisi seluruh data sendiri, atau memuat contoh perhitungan 4 departemen pada grid 4×8 dari Beranda. Dataset contoh mempunyai biaya awal 1.020 dan hasil regresi 927, tetapi tidak dibuat otomatis saat instalasi pertama.
3. **Manajemen proyek** untuk membuat, menduplikasi, mengganti nama, dan menghapus proyek.
4. **Input departemen dan matriks terarah** Flow (Dari–Ke) dan Cost, termasuk paste dari Excel/CSV.
   - Flow memakai satuan seperti perjalanan/hari.
   - Cost adalah biaya **per satuan flow per satuan jarak**, misalnya Rp/(perjalanan·m), bukan OMH total per perjalanan.
5. **Layout designer berbasis grid**:
   - nilai `> 0` adalah departemen;
   - nilai `0` adalah dummy department/ruang kosong yang boleh dipertukarkan;
   - nilai `-1` adalah sel terblokir tetap;
   - departemen dapat ditandai fixed.
6. **Validasi sebelum simulasi** untuk grid, luas, kontinuitas departemen, matriks, nilai numerik, satuan, dan kebijakan bentuk. Departemen nyata tidak boleh terfragmentasi; batas aspek rasio bounding box default 4:1 dan dapat diubah/dimatikan.
7. **Dua metode optimasi**:
   - CRAFT Tradisional 2-way, dengan opsi kandidat 3-way terbatas;
   - Sequential aisle layout serpentine dengan urutan departemen yang dapat diatur, lebar band, 2-change, dan opsi 3-change terbatas.
8. **Multi-start acak terseed** untuk kedua metode, pause/resume/cancel, log evaluasi kandidat, alasan penolakan/berhenti, dan beberapa alternatif unik terbaik yang hanya diterapkan ke layout proyek atas pilihan eksplisit pengguna.
9. **Titik tetap eksternal** (pintu, dermaga, lift, utilitas) dengan koordinat serta flow/cost dua arah ke setiap departemen; objective dan laporan memisahkan biaya antar-departemen dan titik tetap.
10. **Laporan PDF dan ekspor CSV** yang mencantumkan metode, seed/start, urutan sequential, alternatif, titik tetap, satuan, kebijakan bentuk, iterasi, alasan berhenti, serta status optimum lokal.
11. **Mode terang/gelap dan profil pengguna**.

## Metode dan keterbatasan

Penjelasan metode, objective, aturan kandidat, dummy/blocked, kebijakan bentuk, dan keterbatasannya ada di [docs/CRAFT_METHOD.md](docs/CRAFT_METHOD.md). Audit logika dan desain perbaikan P0+P1 ada di [docs/CRAFT_LOGIC_AUDIT.md](docs/CRAFT_LOGIC_AUDIT.md) dan [docs/CRAFT_DESIGN_P0_P1.md](docs/CRAFT_DESIGN_P0_P1.md).

Catatan migrasi: pada proyek lama, sel kosong bernilai `0` sekarang diperlakukan sebagai dummy department yang dapat dipertukarkan. Area yang wajib tetap harus ditandai sebagai sel terblokir `-1` atau departemen fixed. Field metode/urutan/titik tetap yang belum ada pada proyek lama memakai default CRAFT Tradisional, 2-way, satu start, dan tanpa titik tetap.

## Build dan test

Prasyarat: JDK 17 dan Android SDK 34.

```bash
./gradlew testDebugUnitTest assembleDebug
```

APK debug dihasilkan di `app/build/outputs/apk/debug/app-debug.apk`.

Workflow GitHub Actions [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) menjalankan unit test dan build debug APK langsung dari source aktif di root repository, lalu mengunggah APK sebagai artifact. Workflow tidak mengekstrak ZIP dan tidak menambal source saat build.

## Struktur repository

- `app/` — source Android aktif.
- `docs/` — metode, audit, dan desain.
- `archive/legacy-zips/` — enam ZIP historis; bukan source aktif.
- `archive/advanced-check/` — smoke test/JAR lama dari Advanced; bukan source aktif dan bukan dasar verifikasi.
