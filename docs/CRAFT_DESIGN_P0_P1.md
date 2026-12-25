# Desain Perbaikan CRAFT P0 + P1

Repo: `muhammadamintiid-coder/Craft-new`
Status: disetujui pengguna dan diimplementasikan pada branch `fix/craft-p0-p1`

## 1. Tujuan dan posisi aplikasi

Aplikasi adalah alat akademik yang layak dipakai menghitung layout nyata sebagai pembangkit alternatif kuantitatif dalam Systematic Layout Planning (SLP). Objective CRAFT hanya meminimalkan biaya material handling berbasis centroid. Hasilnya adalah optimum lokal/terbaik yang ditemukan, bukan optimum global dan bukan pengganti evaluasi ARC, keselamatan, sanitasi, atau kelayakan operasional.

Metode yang dinyatakan di aplikasi dan laporan:

> CRAFT varian 2-way pairwise exchange dengan steepest descent dan evaluasi biaya aktual grid hasil pertukaran.

## 2. P0 — Baseline source dan build

### Struktur repo yang diusulkan

```text
Craft-new/
  app/
  gradle/wrapper/
  gradlew
  gradlew.bat
  settings.gradle.kts
  build.gradle.kts
  gradle.properties
  README.md
  docs/
    CRAFT_METHOD.md
    CRAFT_LOGIC_AUDIT.md
  archive/
    legacy-zips/
      README.md
      *.zip
  .github/workflows/
    android-ci.yml
```

Keputusan:

- Source `CRAFT-Android-Advanced-v1.zip` menjadi kandidat source utama setelah literal `\n` pada import diperbaiki dan fiturnya terverifikasi.
- ZIP lama tidak langsung dihapus; dipindah ke `archive/legacy-zips/` agar riwayat tetap ada tetapi tidak membingungkan source aktif.
- Workflow tidak lagi mengekstrak ZIP dan tidak menambal source saat build. Semua perbaikan harus masuk ke source.
- CI menjalankan unit test dan build debug APK. APK menjadi artifact.
- Gradle Wrapper lengkap ditambahkan agar proyek dapat dibuka dan dibangun konsisten di Android Studio maupun CI.
- Perubahan dikerjakan di branch khusus dan diajukan sebagai pull request, bukan langsung mengubah `main`.

### Pemisahan engine

Engine CRAFT dibuat sebagai logika Kotlin murni yang dapat diuji tanpa Android:

- `model`: data proyek, departemen, hasil, evaluasi.
- `engine.geometry`: centroid, jarak rectilinear, kontinuitas, bounding box/aspek rasio.
- `engine.validation`: validasi struktural dan kelayakan.
- `engine.exchange`: pembuatan kandidat pertukaran.
- `engine.optimizer`: iterasi steepest descent dan snapshot.
- `viewmodel`: menjalankan optimizer, pause/resume/cancel, dan meneruskan progress ke UI.

Delay animasi dan coroutine tidak berada di fungsi hitung inti.

## 3. Model data

### Jenis sel grid

Grid tetap disimpan sebagai bilangan agar kompatibel:

- `> 0`: indeks departemen (1-based).
- `0`: dummy department/ruang kosong yang boleh dipertukarkan.
- `-1`: sel terblokir/tetap, misalnya kolom, toilet, atau gang yang tidak boleh dipakai.

Departemen `isFixed = true` tetap dipakai untuk departemen nyata yang tidak boleh berpindah. Sel terblokir dipakai untuk area bukan departemen yang wajib tetap.

### Departemen

Data utama:

- `id`, `code`, `name`
- `areaCells`
- `isFixed`
- `notes`, `colorIndex`

`widthDim` dan `lengthDim` tidak lagi menjadi data otoritatif karena bentuk departemen dapat berubah setelah pertukaran. Laporan menampilkan:

- luas sel;
- luas fisik `areaCells * cellWidth * cellHeight`;
- dimensi bounding box bentuk awal dan akhir;
- centroid awal dan akhir.

Data lama yang masih mempunyai `widthDim`/`lengthDim` tetap dapat dibaca saat migrasi, tetapi tidak dipakai untuk perhitungan.

### Proyek dan satuan

- `rows`, `cols`
- `cellWidth`, `cellHeight`
- `distanceUnit`, misalnya `m`
- `flowUnit`, misalnya `perjalanan/hari` atau `unit/hari`
- `costUnit`, misalnya `Rp/(perjalanan·m)`
- `maxIterations`
- `shapePolicy`

Matriks flow dan cost bersifat terarah Dari-Ke. Diagonal dipaksa nol/diabaikan. Cost berarti biaya per satuan flow per satuan jarak, bukan OMH total per perjalanan.

### Kebijakan bentuk

Usulan awal:

```text
requireContiguousDepartments = true
maxBoundingAspectRatio = 4.0 (dapat diubah atau dimatikan)
```

- Fragmentasi departemen ditolak keras.
- Bentuk L/non-persegi panjang yang kontinu diizinkan.
- Bounding box yang lebih memanjang dari batas aspek rasio ditolak dengan alasan yang ditampilkan pada tabel evaluasi.
- Dummy department boleh terfragmentasi karena ruang kosong dapat terdiri dari beberapa kantong.
- Sel terblokir dan departemen fixed tidak pernah berubah.

## 4. Validasi

Proyek boleh disimpan sebagai draf walaupun belum valid, tetapi simulasi hanya dapat dijalankan bila tidak ada error.

Error yang memblokir simulasi:

- dimensi grid tidak sama dengan `rows x cols`;
- nilai sel bukan `-1`, `0`, atau indeks departemen yang dikenal;
- jumlah sel departemen tidak sama dengan `areaCells`;
- departemen tidak ditempatkan atau terfragmentasi pada layout awal;
- kode departemen kosong/ganda;
- ukuran matriks bukan `n x n`;
- flow/cost negatif, NaN, atau tak hingga;
- ukuran sel tidak positif/tidak hingga;
- maksimum iterasi di luar rentang yang ditetapkan;
- kurang dari dua entitas yang dapat dipertukarkan, dengan dummy dihitung sebagai entitas bila sel dummy ada.

Peringatan yang tidak memblokir:

- hanya sedikit kandidat yang layak;
- bentuk awal mendekati batas aspek rasio;
- flow/cost seluruhnya nol sehingga objective tidak membedakan layout;
- tidak ada sel dummy sehingga ruang gerak pertukaran terbatas.

## 5. Algoritma P1

Objective:

```text
Z = Σi Σj flow[i][j] * cost[i][j] * distance[i][j]
distance[i][j] = |x_i - x_j| + |y_i - y_j|
```

Centroid adalah rata-rata pusat sel departemen. Dummy tidak mempunyai flow/cost dan tidak masuk objective, tetapi dapat dipertukarkan untuk memindahkan ruang kosong.

Pada setiap iterasi:

1. Bentuk daftar entitas movable: departemen tidak fixed dan dummy bila ada.
2. Untuk setiap pasangan entitas:
   - tolak bila salah satu fixed/terblokir;
   - layak dipertimbangkan bila luas sama atau berbatasan sisi;
   - buat kandidat grid;
   - periksa luas tetap, sel fixed/terblokir tetap, kontinuitas departemen, dan aspek rasio;
   - hitung biaya aktual kandidat yang layak.
3. Pilih kandidat layak dengan biaya terendah yang benar-benar lebih kecil dari biaya saat ini.
4. Terapkan satu pertukaran terbaik, hitung ulang centroid/jarak/biaya, lalu ulangi.
5. Berhenti bila tidak ada kandidat layak yang menurunkan biaya atau maksimum iterasi tercapai.

### Kandidat luas sama

Sel kedua entitas ditukar persis sehingga masing-masing mengambil bentuk entitas lain. Kandidat tetap diperiksa kontinuitasnya.

### Kandidat luas berbeda

Wilayah gabungan dibagi ulang dengan mempertahankan luas masing-masing. Agar tidak bergantung pada satu arah potong yang dapat memfragmentasi departemen, generator membuat varian potong yang berbeda:

- sumbu potong vertikal/horizontal;
- sisi sisa luas besar dipertahankan di sisi dekat/jauh.

Varian yang duplikat dibuang. Implementasi memakai **varian utama deterministik** terlebih dahulu: sumbu utama wilayah yang lebih besar dengan sisa luas dipertahankan di sisi menuju entitas yang lebih kecil. Varian arah potong/sisi lain hanya menjadi **cadangan** bila varian utama ditolak karena fragmentasi atau kebijakan bentuk; di antara cadangan yang layak dipilih biaya terendah. Keputusan ini menjaga urutan regresi contoh perhitungan 1.020 -> 985 -> 955 -> 927, yang berubah bila semua varian potong langsung dipilih termurah. Tabel evaluasi pasangan menampilkan varian utama/cadangan yang dipakai atau alasan varian ditolak.

### Tie-breaking dan toleransi

- Perbaikan harus melewati toleransi relatif kecil agar floating-point tidak menyebabkan iterasi semu.
- Bila biaya seri, urutan pasangan dan varian yang deterministik dipakai agar hasil dapat direproduksi.

### Snapshot dan alasan berhenti

Setiap iterasi menyimpan grid, centroid, matriks jarak, matriks biaya, daftar evaluasi, kandidat terpilih, dan alasan kandidat lain tidak dipilih/ditolak. Alasan berhenti dibedakan:

- tidak ada pertukaran layak yang menurunkan biaya;
- maksimum iterasi tercapai;
- simulasi dibatalkan pengguna.

Hasil dibatalkan tidak diberi label selesai/optimal.

## 6. UI dan laporan

Alur yang diusulkan:

1. Pengaturan proyek dan satuan.
2. Departemen dan status fixed.
3. Layout designer dengan mode cat departemen, dummy, dan terblokir.
4. Matriks flow terarah.
5. Matriks cost dengan penjelasan satuan.
6. Panel validasi.
7. Simulasi dan tabel evaluasi iterasi.
8. Hasil akhir sebagai optimum lokal, termasuk asumsi dan keterbatasan.

Layout designer menampilkan target/actual sel dan indikator kontinuitas tiap departemen. Tombol jalankan simulasi nonaktif bila validasi error, dengan daftar error yang dapat ditindaklanjuti.

Laporan PDF/CSV mencantumkan rumus objective, satuan, kebijakan bentuk, status dummy/terblokir, iterasi, alasan berhenti, dan pernyataan bahwa hasil adalah optimum lokal dari layout awal yang diberikan.

## 7. Multi-start Advanced pada P1

Kode multi-start yang sudah ada di Advanced tidak langsung diaktifkan sebagai fitur utama P1. Pilihannya:

- disembunyikan di balik feature flag sampai generator start terbukti menghasilkan layout kontinu dan layak; atau
- diaktifkan hanya setelah memakai filter kelayakan yang sama dan lulus test khusus.

Rekomendasi: sembunyikan dulu pada rilis P0+P1, aktifkan pada P2 bersama pertukaran 3-way dan penyimpanan beberapa alternatif.

## 8. Migrasi data lama

- Proyek lama tetap dapat dibuka.
- Sel `0` lama menjadi dummy yang dapat dipertukarkan; perubahan perilaku ini dijelaskan di catatan rilis.
- Field baru memakai nilai default yang aman.
- `widthDim`/`lengthDim` lama dibaca untuk kompatibilitas, lalu diabaikan sebagai data otoritatif.
- Laporan lama tidak diubah.

## 9. Pengujian dan kriteria selesai

Unit test minimum:

- centroid dan jarak rectilinear;
- objective dataset contoh perhitungan dan iterasi 1.020 -> 985 -> 955 -> 927;
- departemen fixed dan sel terblokir tidak berubah;
- luas semua entitas tetap setelah swap luas sama/berbeda;
- kandidat yang memfragmentasi departemen ditolak;
- dummy dapat dipertukarkan dan dummy terfragmentasi tidak membuat kandidat otomatis gagal;
- validasi matriks, nilai negatif/NaN, grid, dan kontinuitas awal;
- tie-breaking deterministik dan alasan berhenti;
- property test acak terbatas: setiap kandidat yang diterima mempertahankan luas, kontinuitas, fixed, dan blocked.

Kriteria selesai P0+P1:

- source utama ada di root repo dan workflow tidak memakai ZIP/patch;
- unit test dan build APK lulus di CI;
- dataset contoh perhitungan tetap menghasilkan 927;
- tidak ada hasil akhir dengan departemen terfragmentasi;
- UI/laporan menyebut optimum lokal dan satuan secara benar;
- proyek lama tetap dapat dibuka.

## 10. Keputusan yang perlu disetujui

1. Sel kosong menjadi dummy dan sel terblokir memakai nilai `-1`.
2. Batas aspek rasio bounding box awal 4:1 dan dapat diubah/dimatikan.
3. Layout awal terfragmentasi memblokir simulasi, tetapi proyek tetap dapat disimpan sebagai draf.
4. Swap luas berbeda mencoba beberapa varian arah potong, bukan satu varian saja.
5. Multi-start Advanced disembunyikan sampai P2.
6. ZIP lama dipindah ke arsip, bukan dihapus.
