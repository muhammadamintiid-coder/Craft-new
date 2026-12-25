# Metode Optimasi Tata Letak yang Dipakai Aplikasi

Aplikasi menyediakan dua heuristik perbaikan tata letak dengan **steepest descent** dan evaluasi biaya aktual grid hasil kandidat:

1. **CRAFT Tradisional** — dimulai dari layout manual pengguna. Mode bawaan adalah pertukaran **2-way**; pengguna dapat mengaktifkan kandidat **3-way** terbatas.
2. **Sequential (Urutan Departemen)** — layout dibangun dari urutan departemen pada band/aisle serpentine, lalu urutan diperbaiki dengan **2-change** dan, bila diaktifkan, **3-change**.

Pengguna juga dapat menjalankan **multi-start acak terseed** untuk kedua metode dan melihat beberapa alternatif unik terbaik. Semua hasil adalah **optimum lokal/terbaik yang ditemukan**, bukan jaminan optimum global dan bukan pengganti evaluasi Systematic Layout Planning (SLP), Activity Relationship Chart (ARC), keselamatan, sanitasi, jalur aisle operasional, titik ambil-letak, atau kelayakan operasional.

Cakupan fiturnya setara dengan cakupan utama Facility Layout add-in Jensen—CRAFT tradisional, sequential aisle layout, random multi-start/best solutions, k-change dasar, dan fixed points—dengan adaptasi constraint bentuk aplikasi. Ini bukan klaim identik baris-per-baris dengan implementasi Jensen.

## Objective

Untuk departemen nyata `i` dan `j`, serta titik tetap eksternal `p`:

```text
Z = Σi Σj flow[i][j] × cost[i][j] × distance[i][j]
  + Σp Σi [flow[p→i] × cost[p→i] + flow[i→p] × cost[i→p]] × distance[p][i]
distance = |x1 - x2| + |y1 - y2|
```

- `flow` adalah aliran terarah, misalnya perjalanan/hari.
- `cost` adalah biaya per satuan flow per satuan jarak, misalnya Rp/(perjalanan·m), bukan OMH total per perjalanan.
- Centroid departemen adalah rata-rata pusat sel yang ditempatinya.
- Koordinat titik tetap memakai asal yang sama dengan centroid: x ke kanan dan y ke atas dari sudut kiri bawah grid, dalam satuan jarak proyek.
- Jarak adalah jarak rectilinear antar-centroid/titik tetap, bukan jarak mengikuti jalur aisle sebenarnya.
- Laporan memisahkan biaya antar-departemen, biaya titik tetap, dan total.

## Grid dan entitas

- Nilai `> 0`: indeks departemen.
- Nilai `0`: dummy department/ruang kosong yang boleh dipertukarkan. Dummy tidak mempunyai flow/cost dan boleh terfragmentasi.
- Nilai `-1`: sel terblokir tetap, misalnya kolom, toilet, atau gang yang tidak boleh dipakai.
- Departemen `fixed` tidak dipertukarkan pada CRAFT tradisional. Pada Sequential, departemen fixed mempertahankan indeks urutannya dan lokasi tergambarnya.

Proyek lama yang sel kosongnya bernilai `0` memperlakukan sel tersebut sebagai dummy yang dapat dipertukarkan. Field metode, urutan, dan titik tetap pada proyek lama memakai default aman: CRAFT tradisional, 2-way, satu start, tanpa titik tetap.

## CRAFT Tradisional

Pada setiap iterasi, pasangan entitas movable hanya dipertimbangkan bila luasnya sama atau keduanya berbatasan sisi. Kandidat ditolak bila:

- mengubah departemen fixed atau sel terblokir;
- mengubah luas entitas;
- memfragmentasi departemen nyata;
- membuat aspek rasio bounding box departemen yang terlibat melebihi batas kebijakan bentuk (default 4:1, dapat diubah atau dimatikan).

Untuk luas sama, kedua entitas bertukar bentuk persis. Untuk luas berbeda, varian utama membagi ulang wilayah gabungan mengikuti sumbu utama wilayah yang lebih besar dan mempertahankan sisa luas di sisi menuju entitas yang lebih kecil. Varian arah potong/sisi lain hanya dipakai sebagai cadangan bila varian utama ditolak; di antara varian cadangan yang layak dipilih yang biayanya terendah. Pendekatan ini menjaga urutan contoh perhitungan tetap stabil.

Mode **2-way + 3-way** menambahkan kandidat tiga entitas movable. Kandidat 3-way hanya dievaluasi bila ketiganya sama luas atau graf ketetanggaannya terhubung. Entitas sama luas dirotasikan bentuk persisnya. Entitas luas berbeda direpartisi dari union selnya dengan urutan serpentine baris/kolom deterministik. Bila tidak ada repartisi yang kontinu dan memenuhi kebijakan bentuk, kandidat dicatat sebagai tidak dapat dibangun layak. Untuk membatasi ledakan kombinatorial, maksimum 240 kandidat 3-way berprioritas interaksi flow×cost dievaluasi per iterasi; kandidat yang dilewati dicatat.

## Sequential aisle layout

Pengguna mengatur lebar band dalam sel dan urutan awal departemen. Band adalah strip horizontal setinggi lebar tersebut. Di dalam band, jalur serpentine bergerak kolom demi kolom; band berikutnya dilalui dari sisi berlawanan. Departemen movable menerima segmen jalur berurutan sesuai luas targetnya, dan sisa sel menjadi dummy.

Adaptasi terhadap constraint grid aplikasi:

- Sel terblokir tidak pernah dipakai.
- Departemen fixed harus sudah tergambar tepat seluas targetnya; lokasi dan indeks urutannya dipertahankan.
- Departemen movable tidak harus digambar manual sebelum Sequential dijalankan.
- Bila sel terblokir/departemen fixed memotong konstruksi sehingga departemen terfragmentasi atau melanggar aspek rasio, konstruksi dinyatakan tidak layak dengan alasan eksplisit. Aplikasi tidak diam-diam menghasilkan layout invalid.

Optimasi urutan mencoba semua pasangan posisi movable (**2-change**). Bila mode 3-change aktif, permutasi tiga posisi movable juga dicoba, dibatasi 720 permutasi berprioritas interaksi flow×cost per iterasi. Setiap kandidat dibangun ulang, diperiksa kontinuitas/aspek rasionya, dan dinilai dengan objective aktual termasuk titik tetap. Kandidat layak dengan penurunan biaya terbesar dipilih; tie-break deterministik.

## Multi-start dan alternatif

Jumlah start dan seed tersimpan per proyek. Start pertama CRAFT tradisional adalah layout manual pengguna; start tambahan memakai urutan acak yang dibangun serpentine menjadi layout awal layak, lalu diperbaiki CRAFT. Start pertama Sequential memakai urutan pengguna; start tambahan mengacak posisi movable sambil mempertahankan indeks departemen fixed. Seed yang sama menghasilkan urutan start dan hasil yang sama.

Hasil start-start yang selesai dikumpulkan sebagai alternatif layout unik terurut biaya. Alternatif tidak menimpa layout proyek sampai pengguna secara eksplisit memilih dan menerapkannya. Pembatalan menghasilkan hasil sementara dan tidak disebut selesai/optimum lokal.

## Titik tetap eksternal

Titik tetap dapat berupa pintu, dermaga, lift, atau sambungan utilitas. Setiap titik mempunyai nama, koordinat X/Y, serta flow/cost dari titik ke setiap departemen dan dari setiap departemen ke titik. Objective semua metode memasukkan kedua arah dengan jarak rectilinear centroid departemen ke titik.

## Keterbatasan

- CRAFT tradisional, Sequential, multi-start, dan 3-way/3-change tetap heuristik; tidak ada jaminan optimum global.
- Kandidat 3-way/3-change dibatasi secara deterministik untuk menjaga waktu komputasi.
- Objective hanya biaya material handling berbasis centroid dan titik tetap.
- ARC, keselamatan, sanitasi, jalur aisle operasional, titik ambil-letak rinci, dan batas operasional lain belum dimodelkan otomatis.
- Bentuk departemen dapat non-persegi panjang selama kontinu dan memenuhi kebijakan bentuk.
