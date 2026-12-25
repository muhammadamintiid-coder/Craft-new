# Audit Logika CRAFT — muhammadamintiid-coder/Craft-new

Tanggal audit: 22 Desember 2026

## Kesimpulan

Inti aplikasi yang dibangun workflow saat ini (`CRAFT-Android-GitHub-fixeds.zip`) sudah benar sebagai varian CRAFT 2-way pairwise exchange dengan steepest descent. Aplikasi ini belum dapat disebut implementasi CRAFT penuh dan hasil akhirnya belum layak disebut optimum global.

## Bagian yang sudah benar

- Memulai dari layout awal (improvement algorithm).
- Centroid dihitung dari rata-rata pusat sel departemen, termasuk lebar dan tinggi sel.
- Jarak antar-departemen memakai jarak rectilinear antar-centroid.
- Biaya total dihitung sebagai jumlah seluruh pasangan terarah `flow[i][j] * cost[i][j] * distance[i][j]`.
- Departemen fixed tidak dipertukarkan.
- Kandidat pertukaran 2 departemen hanya yang luasnya sama atau berbatasan sisi.
- Setiap iterasi memilih penurunan biaya terbesar (steepest descent), lalu menghitung ulang centroid, jarak, dan biaya.
- Berhenti ketika tidak ada pertukaran yang menurunkan biaya.
- Luas departemen dipertahankan pada pertukaran luas sama maupun luas berbeda.
- Dataset contoh perhitungan terverifikasi: biaya awal 1.020; iterasi B-D menjadi 985; C-D menjadi 955; A-B menjadi 927; kandidat terbaik berikutnya 932 sehingga berhenti.

## Penyimpangan dan risiko

1. Belum ada pertukaran 3-way seperti CRAFT klasik; yang tersedia hanya 2-way.
2. Kandidat dinilai dari biaya aktual grid hasil pertukaran, bukan estimasi pertukaran centroid ala prosedur CRAFT klasik. Ini varian yang masuk akal, tetapi perlu dinyatakan sebagai varian pairwise-exchange.
3. Pertukaran departemen luas berbeda membagi ulang wilayah gabungan berdasarkan urutan sel. Cara ini dapat menghasilkan departemen terfragmentasi/tidak kontinu dan bentuk yang tidak praktis; belum ada penolakan kandidat yang melanggar kontinuitas atau batas bentuk/aspek rasio.
4. Sel kosong tidak diperlakukan sebagai dummy department yang dapat dipertukarkan, sehingga ruang kosong/aisle tidak dapat dimanfaatkan algoritma.
5. Versi yang dibangun workflow belum mempunyai multi-start, sehingga hasil sangat bergantung pada layout awal dan hanya optimum lokal. Label UI "Tata Letak Akhir Optimal" terlalu kuat.
6. Validasi versi terbangun belum memeriksa dimensi grid aktual, rentang nilai sel, ukuran setiap baris matriks, nilai negatif/NaN/tak hingga, kontinuitas departemen, serta konsistensi dimensi fisik departemen terhadap luas sel dan ukuran sel.
7. `widthDim` dan `lengthDim` departemen tidak dipakai engine dan tidak berubah mengikuti bentuk hasil pertukaran, sehingga laporan dapat menampilkan dimensi fisik yang tidak lagi mewakili bentuk akhir.
8. Matriks flow bersifat terarah Dari-Ke dan cost harus berarti biaya per satuan flow per satuan jarak. Label UI perlu menegaskan satuan ini agar pengguna tidak memasukkan OMH total per perjalanan lalu jarak ikut dikalikan lagi.
9. Objective hanya biaya material handling berbasis centroid. ARC/kedekatan kualitatif, keselamatan, sanitasi, titik ambil-letak, jalur aisle sebenarnya, dan batas bentuk ruangan belum dipertimbangkan.

## Status versi Advanced

`CRAFT-Android-Advanced-v1.zip` menambahkan validasi yang lebih baik dan multi-start, tetapi workflow repo belum membangun ZIP ini. Source Advanced juga mempunyai literal `\n` pada baris import di `CraftEngine.kt` dan `DataAndLayoutScreens.kt`, sehingga berpotensi gagal kompilasi. Multi-start-nya pun masih dapat menghasilkan start terfragmentasi karena pertukaran acaknya memakai fungsi swap yang sama tanpa pemeriksaan kontinuitas.

## Prioritas perbaikan

1. Jadikan satu source Android sebagai source utama di root repo, bukan beberapa ZIP.
2. Perbaiki import Advanced dan arahkan workflow ke source utama.
3. Tambahkan constraint kontinuitas dan kelayakan bentuk pada setiap kandidat.
4. Perkuat validasi input dan satuan flow/cost.
5. Ubah klaim hasil menjadi "terbaik yang ditemukan / optimum lokal", kecuali pencarian global memang dilakukan.
6. Tambahkan multi-start yang valid dan pertimbangkan pertukaran 3-way.
7. Tambahkan unit test untuk contoh 1.020 -> 927, departemen fixed, luas sama/berbeda, kontinuitas, dummy/empty cell, dan input tidak valid.

## Roadmap prioritas yang direkomendasikan

### P0 — Baseline yang bisa dipercaya
1. Tetapkan satu source utama di root repo; ZIP lama dipindah ke arsip/legacy atau release, bukan menjadi source aktif.
2. Gunakan Advanced sebagai kandidat source utama hanya setelah import literal `\n` diperbaiki dan seluruh fiturnya terverifikasi build.
3. Arahkan workflow ke source utama dan jalankan unit test di CI.
4. Kunci perilaku saat ini dengan test contoh 1.020 -> 927, luas tetap, dan departemen fixed tidak bergerak.

### P1 — Kebenaran dan kelayakan layout
1. Tolak kandidat yang membuat departemen terfragmentasi.
2. Tambahkan batas bentuk/aspek rasio atau penalti bentuk yang dinyatakan eksplisit.
3. Perkuat validasi grid, matriks, nilai numerik, kontinuitas awal, dan konsistensi luas/dimensi.
4. Tegaskan satuan flow dan cost; ubah label hasil menjadi optimum lokal/terbaik yang ditemukan.
5. Putuskan perlakuan sel kosong: gang tetap, ruang bebas, atau dummy department.

### P2 — Kelengkapan pencarian CRAFT
1. Multi-start dengan layout awal yang tetap kontinu dan layak.
2. Pertukaran 3-way.
3. Dummy department bila sel kosong memang boleh dipertukarkan.
4. Simpan beberapa alternatif terbaik, bukan hanya satu hasil akhir.

### P3 — Kesesuaian lapangan
1. Titik ambil-letak departemen dan jarak jalur aisle, bukan hanya centroid.
2. Constraint ARC, keselamatan, sanitasi, zona fixed, dan kedekatan wajib/terlarang.
3. Analisis sensitivitas flow/cost dan perbandingan alternatif untuk evaluasi SLP.

Urutan ini penting: multi-start dan 3-way sebelum constraint kontinuitas hanya akan membuat algoritma lebih cepat menemukan layout murah yang tidak layak.

## Rekomendasi keputusan

Target yang direkomendasikan adalah aplikasi akademik yang juga layak dipakai menghitung layout nyata sebagai pembangkit alternatif kuantitatif dalam SLP, bukan langsung aplikasi profesional penuh dan bukan pengganti penilaian ARC/keselamatan/sanitasi.

- Rilis perbaikan pertama: P0 + P1. Pertahankan varian 2-way exact-cost, tambahkan penolakan fragmentasi, validasi, kejelasan satuan, dan label optimum lokal.
- Sel kosong direkomendasikan menjadi dummy department yang dapat dipertukarkan; area yang wajib tetap (kolom, toilet, gang tetap) dimodelkan sebagai departemen fixed.
- Bentuk non-persegi panjang yang kontinu tetap diizinkan; fragmentasi ditolak keras, sedangkan bentuk ekstrem diberi batas/penalti yang dapat dikonfigurasi.
- Rilis berikutnya: multi-start yang layak, pertukaran 3-way, dan beberapa alternatif terbaik.
- Constraint aisle/ARC/keselamatan ditunda sampai engine dasar terbukti benar dan teruji.


## Catatan implementasi P0+P1

Varian potong luas berbeda diimplementasikan sebagai varian utama klasik dengan varian arah potong/sisi lain sebagai cadangan kelayakan. Ini menjaga urutan regresi contoh perhitungan 1.020 -> 985 -> 955 -> 927, sambil tetap memberi kandidat cadangan bila varian utama memfragmentasi departemen atau melanggar kebijakan bentuk.
