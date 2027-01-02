## Catatan Rilis

### v2.1.5 (Build 298)
- **PIN dan kode Telegram kini kotak kaca Liquid Glass:** jumlah kotak menyesuaikan panjangnya — PIN 4, 5, atau 6 kotak mengikuti PIN kamu, kode Telegram selalu 6 kotak. Digit masuk dengan pop, kotak aktif menyala warna tema, PIN tetap tersamar titik, digit kode Telegram terlihat jelas, dan layar PIN serta layar kode Telegram tetap dibedakan tegas. Keypad angka saja, tanpa huruf, dan tombolnya menyusut serta menyala warna tema saat ditekan.
- **Lengkap langsung verifikasi:** begitu digit terakhir masuk, PIN/kode langsung diperiksa tanpa tombol tambahan. Benar: kotak melebur jadi lingkaran spinner lalu centang hijau sebelum brankas terbuka. Salah: kotak goyang merah, kosong lagi, dan siap ketik ulang. Membuat PIN baru tetap memakai tombol Lanjut karena panjangnya kamu yang menentukan, dan konfirmasi PIN mengikuti panjang PIN yang baru dibuat. PIN yang sudah ada sebelum versi ini: buka pertama kali kotaknya tumbuh mengikuti ketikan dan memakai tombol Buka, setelah itu jumlah kotaknya tetap dan verifikasi otomatis.
- **Keamanan PIN/kode tidak berubah:** PIN tetap hash PBKDF2 di vault terenkripsi (yang dicatat hanya panjangnya untuk jumlah kotak, bukan PIN-nya), kode Telegram tetap hash, sekali pakai, 10 menit, maksimal 5 percobaan, kirim ulang tetap menunggu hitungan mundur yang terlihat tidak bisa ditekan, lockout PIN salah dan kunci ulang saat meninggalkan layar tetap berlaku, dan digit kode yang sudah diketik tetap bertahan saat pindah ke Telegram lalu kembali.
- **Tombol kini terasa hidup saat ditekan:** tombol utama, chip pilihan, tab segmen (termasuk pilihan tema), dan kartu yang bisa ditekan menyusut sedikit dan menyala glow warna tema begitu disentuh, lalu kembali dengan spring halus satu overshoot kecil. Tidak ada lagi ripple datar dan layout tidak bergeser. Knob switch meregang saat ditekan dan meluncur, hati Love membesar sesaat saat ditandai, dan ikon play/pause player musik bermorph dengan spring. Mode Performa memakai susutan jauh lebih kecil tanpa glow dan tanpa overshoot, dan semua warna mengikuti tema serta mode terang/gelap yang dipilih.
- **Pilih per tanggal di Koleksi:** pada mode Pilih Banyak, setiap header tanggal kini memiliki lingkaran kecil di samping jumlah item. Lingkaran kosong berarti belum ada item tanggal itu yang dipilih, titik di tengah berarti sebagian, dan centang penuh berarti semuanya terpilih. Mengetuk lingkaran yang sebagian akan melengkapi pilihan tanggal tersebut, sedangkan mengetuk lingkaran yang penuh hanya membatalkan pilihan tanggal itu tanpa mengganggu pilihan dari tanggal lain.
- **Sembunyikan banyak file sekaligus:** tombol Pilih Semua pada bilah Pilih Banyak digantikan ikon mata tertutup untuk memasukkan seluruh file terpilih ke File Tersembunyi dalam satu proses, termasuk file yang hanya ada di perangkat dan belum dicadangkan. Tombol tidak dapat ditekan berulang selama proses berjalan. Lagu yang sedang diputar atau berada dalam antrean tidak ikut disembunyikan dan tetap terpilih, begitu pula pilihan yang tidak ditemukan, dengan jumlah yang dilaporkan secara jujur pada pesan hasil.
- **Urungkan dari pesan hasil:** setelah file disembunyikan, pesan hasil menyediakan tombol Urungkan yang tampil lebih lama. Urungkan hanya menampilkan kembali file yang baru disembunyikan pada proses tersebut; file yang sudah berada di File Tersembunyi sebelumnya tetap tersembunyi. Pratinjau atau rincian file yang baru disembunyikan juga ditutup agar tidak tertinggal di layar.

### v2.1.5-beta.3 (Build 297)
- **Pilih per tanggal di Koleksi:** pada mode Pilih Banyak, setiap header tanggal kini memiliki lingkaran kecil di samping jumlah item. Lingkaran kosong berarti belum ada item tanggal itu yang dipilih, titik di tengah berarti sebagian, dan centang penuh berarti semuanya terpilih. Mengetuk lingkaran yang sebagian akan melengkapi pilihan tanggal tersebut, sedangkan mengetuk lingkaran yang penuh hanya membatalkan pilihan tanggal itu tanpa mengganggu pilihan dari tanggal lain.
- **Sembunyikan banyak file sekaligus:** tombol Pilih Semua pada bilah Pilih Banyak digantikan ikon mata tertutup untuk memasukkan seluruh file terpilih ke File Tersembunyi dalam satu proses, termasuk file yang hanya ada di perangkat dan belum dicadangkan. Tombol tidak dapat ditekan berulang selama proses berjalan. Lagu yang sedang diputar atau berada dalam antrean tidak ikut disembunyikan dan tetap terpilih, begitu pula pilihan yang tidak ditemukan, dengan jumlah yang dilaporkan secara jujur pada pesan hasil.
- **Urungkan dari pesan hasil:** setelah file disembunyikan, pesan hasil menyediakan tombol Urungkan yang tampil lebih lama. Urungkan hanya menampilkan kembali file yang baru disembunyikan pada proses tersebut; file yang sudah berada di File Tersembunyi sebelumnya tetap tersembunyi. Pratinjau atau rincian file yang baru disembunyikan juga ditutup agar tidak tertinggal di layar.

### v2.1.5-beta.2 (Build 296)
- **Tombol kini terasa hidup saat ditekan:** tombol utama, chip pilihan, tab segmen (termasuk pilihan tema), dan kartu yang bisa ditekan menyusut sedikit dan menyala glow warna tema begitu disentuh, lalu kembali dengan spring halus satu overshoot kecil. Tidak ada lagi ripple datar dan layout tidak bergeser.
- **Switch meregang saat meluncur:** knob switch memanjang saat ditekan dan bergerak ke posisi baru, lalu membulat lagi saat menetap, jadi keadaan on/off terasa fisik.
- **Ikon berubah dengan pop:** hati Love membesar sesaat saat ditandai lalu menetap terisi, dan ikon play/pause player musik bermorph dengan spring saat berganti. Keadaan akhir tetap tampil di tombolnya sendiri.
- **Tetap ringan:** Mode Performa memakai susutan jauh lebih kecil tanpa glow dan tanpa overshoot, dan semua warna mengikuti tema serta mode terang/gelap yang dipilih.

### v2.1.5-beta.1 (Build 295)
- **PIN dan kode Telegram kini kotak kaca Liquid Glass:** jumlah kotak menyesuaikan panjangnya — PIN 4, 5, atau 6 kotak mengikuti PIN kamu, kode Telegram selalu 6 kotak. Digit masuk dengan pop, kotak aktif menyala warna tema, PIN tetap tersamar titik, dan digit kode Telegram terlihat jelas. Layar PIN dan layar kode Telegram tetap dibedakan tegas.
- **Lengkap langsung verifikasi:** begitu digit terakhir masuk, PIN/kode langsung diperiksa tanpa tombol tambahan. Benar: kotak melebur jadi lingkaran spinner lalu centang hijau sebelum brankas terbuka. Salah: kotak goyang merah, kosong lagi, dan siap ketik ulang. Membuat PIN baru tetap memakai tombol Lanjut karena panjangnya kamu yang menentukan, dan konfirmasi PIN mengikuti panjang PIN yang baru dibuat. PIN yang sudah ada sebelum versi ini: buka pertama kali kotaknya tumbuh mengikuti ketikan dan memakai tombol Buka, setelah itu jumlah kotaknya tetap dan verifikasi otomatis.
- **Keypad memberi feedback tekan:** tombol angka menyusut dan menyala warna tema saat ditekan, lalu kembali dengan spring halus.
- **Keamanan tidak berubah:** PIN tetap hash PBKDF2 di vault terenkripsi (yang dicatat hanya panjangnya untuk jumlah kotak, bukan PIN-nya), kode Telegram tetap hash, sekali pakai, 10 menit, maksimal 5 percobaan, kirim ulang tetap menunggu hitungan mundur yang terlihat tidak bisa ditekan, lockout PIN salah dan kunci ulang saat meninggalkan layar tetap berlaku, dan digit kode yang sudah diketik tetap bertahan saat pindah ke Telegram lalu kembali.

### v2.1.2 (Build 294)
- **Tombol Unduh Asli kini memberi respons:** di penampil foto/video/musik, menu Koleksi, dan dialog rincian, tombol langsung berubah mengikuti prosesnya — Menyiapkan, Mengunduh beserta persen, Menyusun, Verifikasi, Menyimpan, lalu Tersimpan — dan tidak bisa ditekan berulang selama unduhan berjalan. Pesan proses tidak lagi tertutup di belakang penampil.
- **Tidak ada lagi unduhan dobel:** menekan tombol berkali-kali tetap satu unduhan, termasuk lewat entri duplikat file yang sama. File yang terbukti sudah ada di Download/TelegramAutoBackup (nama, ukuran, dan SHA-256 cocok) tidak diunduh ulang dan tidak melahirkan salinan (1), (2); menu Koleksi dan rincian menyediakan Unduh Lagi eksplisit bila salinan tambahan memang diinginkan.
- **Unduh Asli memakai cache pratinjau:** foto/video/lagu cloud yang sudah dibuka sampai utuh kini langsung disimpan dari cache pratinjau setelah diverifikasi SHA-256, tanpa mengunduh ulang dari Telegram. Cache yang hash-nya tidak cocok tidak dipakai dan unduhan berjalan normal.
- **Unduhan melanjutkan part yang sudah ada:** bagian file yang sudah terunduh saat pratinjau (misalnya menonton sampai 30%) menjadi modal Unduh Asli, persen mulai dari titik itu. Bagian yang sedang diunduh pratinjau ditunggu lalu dipakai, bukan diunduh dua kali; sisanya dibagi, pratinjau dari depan agar pemutaran tidak macet dan unduhan dari belakang, bertemu di tengah. Menutup penampil di tengah jalan tetap melanjutkan unduhan di latar belakang dari part terverifikasi.
- **Status lokal/cloud dan tombol Unduh Asli kini sinkron:** file yang baru disimpan ke Download/TelegramAutoBackup langsung terbaca Lokal + Cloud di Koleksi, penampil foto/video/musik, dan rincian, tanpa menunggu pemindaian galeri berikutnya. Salinan hasil unduhan dihitung sebagai bukti file ada di perangkat, termasuk untuk file yang aslinya sudah dihapus dari galeri.
- **Hapus file lokal mengembalikan tombol Unduh Asli:** setelah file lokal (termasuk salinan hasil unduhan di Download/TelegramAutoBackup) dihapus lewat Keepbox, status kembali Hanya di Cloud dan tombol kembali bisa ditekan untuk mengunduh lagi, tidak lagi terkunci pada tulisan Di Perangkat. Mengunduh lagi sesudahnya tersimpan normal tanpa salinan (1) yang tidak perlu.
- **Pengaman unduhan:** membersihkan cache tidak lagi menghapus file yang sedang dipakai unduhan aktif, menghapus item membatalkan unduhannya agar tidak hidup lagi, nama file tersembunyi tidak muncul di notifikasi unduhan selesai, dan file hasil unduhan diverifikasi hash-nya saat disimpan dengan nama aktual tercatat.

### v2.1.2-beta.2 (Build 293)
- **Status lokal/cloud dan tombol Unduh Asli kini sinkron:** file yang baru disimpan ke Download/TelegramAutoBackup langsung terbaca Lokal + Cloud di Koleksi, penampil foto/video/musik, dan rincian, tanpa menunggu pemindaian galeri berikutnya. Salinan hasil unduhan dihitung sebagai bukti file ada di perangkat, termasuk untuk file yang aslinya sudah dihapus dari galeri.
- **Hapus file lokal mengembalikan tombol Unduh Asli:** setelah file lokal (termasuk salinan hasil unduhan di Download/TelegramAutoBackup) dihapus lewat Keepbox, status kembali Hanya di Cloud dan tombol kembali bisa ditekan untuk mengunduh lagi, tidak lagi terkunci pada tulisan Di Perangkat. Mengunduh lagi sesudahnya tersimpan normal tanpa salinan (1) yang tidak perlu.

### v2.1.2-beta.1 (Build 292)
- **Tombol Unduh Asli kini memberi respons:** di penampil foto/video/musik, menu Koleksi, dan dialog rincian, tombol langsung berubah mengikuti prosesnya — Menyiapkan, Mengunduh beserta persen, Menyusun, Verifikasi, Menyimpan, lalu Tersimpan — dan tidak bisa ditekan berulang selama unduhan berjalan. Pesan proses tidak lagi tertutup di belakang penampil.
- **Tidak ada lagi unduhan dobel:** menekan tombol berkali-kali tetap satu unduhan, termasuk lewat entri duplikat file yang sama. File yang terbukti sudah ada di Download/TelegramAutoBackup (nama, ukuran, dan SHA-256 cocok) tidak diunduh ulang dan tidak melahirkan salinan (1), (2); menu Koleksi dan rincian menyediakan Unduh Lagi eksplisit bila salinan tambahan memang diinginkan.
- **Unduh Asli memakai cache pratinjau:** foto/video/lagu cloud yang sudah dibuka sampai utuh kini langsung disimpan dari cache pratinjau setelah diverifikasi SHA-256, tanpa mengunduh ulang dari Telegram. Cache yang hash-nya tidak cocok tidak dipakai dan unduhan berjalan normal.
- **Unduhan melanjutkan part yang sudah ada:** bagian file yang sudah terunduh saat pratinjau (misalnya menonton sampai 30%) menjadi modal Unduh Asli, persen mulai dari titik itu. Bagian yang sedang diunduh pratinjau ditunggu lalu dipakai, bukan diunduh dua kali; sisanya dibagi, pratinjau dari depan agar pemutaran tidak macet dan unduhan dari belakang, bertemu di tengah. Menutup penampil di tengah jalan tetap melanjutkan unduhan di latar belakang dari part terverifikasi.
- **Pengaman unduhan:** membersihkan cache tidak lagi menghapus file yang sedang dipakai unduhan aktif, menghapus item membatalkan unduhannya agar tidak hidup lagi, nama file tersembunyi tidak muncul di notifikasi unduhan selesai, dan file hasil unduhan diverifikasi hash-nya saat disimpan dengan nama aktual tercatat.

### v2.1.1 (Build 291)
- **Tombol widget lebih responsif:** tombol play/pause dan next di widget 4x2 kini mengirim perintah langsung ke service musik, jalur yang sama dengan tombol notifikasi musik, tidak lagi lewat broadcast dan antrean latar belakang yang bisa tertahan beberapa detik. Ikon play/pause langsung berubah begitu perintah diterima, dan ketukan saat aplikasi baru bangun menunggu pemulihan sesi selesai lalu dijalankan, bukan hilang.
- **Widget lebih hemat saat backup massal:** perubahan jumlah dan ukuran file aman menggambar ulang widget paling cepat tiap 2 detik selama file selesai beruntun, dan sampul serta latar gradien memakai cache. Angka file tetap akurat; perubahan lagu, status Siaga/Jeda, dan tema tetap tampil segera.
- **Next lebih cepat di mode Lokal/Cloud saja:** lagu berikutnya yang cocok dengan Sumber Putar dicari di depan sejak lagu sekarang mulai atau antrean, acak, mode ulang, sumber, dan status jaringan berubah, jadi menekan Next tidak lagi memindai antrean saat itu juga. Kandidat tetap diverifikasi saat Next ditekan, dengan pencarian biasa sebagai cadangan bila file lokalnya terhapus atau keadaannya berubah.
- **Sesi musik pulih lebih ringan:** pemulihan sesi terakhir hanya mengambil lagu-lagu antreannya dari database, bukan seluruh daftar file, sehingga mini player lebih cepat muncul dan memori lebih hemat seiring koleksi membesar.
- **Antrian musik lebih ringan dibuka:** selama panel Antrian terbuka, pembaruan posisi seekbar diperlambat agar daftar tidak digambar ulang terus-menerus, thumbnail baris dimuat setelah animasi halaman mendarat dengan decode dibatasi dan tanpa menulis file, urutan tampil hanya dihitung ulang saat antrean/acak/lagu aktif berubah, dan pencarian lagu berikutnya diberi jeda singkat agar tidak berebut CPU/IO saat tombol acak ditekan. Semantik acak, seret, geser-hapus, sapuan lirik, dan morfosis sampul tidak berubah.
- **PIN dan kode Telegram benar lebih cepat membuka:** kode pemulihan Telegram yang benar tidak lagi menunggu penghapusan pesan kode di chat selesai — kode sudah hangus sebelum penghapusan, yang kini berjalan di latar belakang. Brankas File Tersembunyi menggambar kerangkanya dulu, sampul yang sudah di cache langsung tampil saat scroll, dan tombol PIN/kode menampilkan indikator "Memeriksa…/Membuka…" selama proses. Kekuatan keamanan PIN tidak dikurangi.
- **APK ARM saja, jauh lebih kecil:** APK hanya membawa library prosesor HP — armeabi-v7a (HP lama 32-bit) dan arm64-v8a (HP baru 64-bit) dalam satu APK yang sama, Android memilih sendiri yang cocok. Library x86/x86_64 untuk emulator Intel dan Chromebook dibuang, jadi ukuran APK turun dari 71,9 MB menjadi 41,3 MB tanpa fitur yang hilang di HP. Emulator Intel tidak lagi bisa memasang Keepbox.

### v2.1.1-beta.5 (Build 290)
- **Antrian musik lebih ringan dibuka:** selama panel Antrian terbuka, pembaruan posisi seekbar diperlambat agar tidak menggambar ulang daftar terus-menerus, thumbnail baris baru dimuat setelah animasi halaman mendarat (sampul dari cache tetap instan) dan decode-nya dibatasi 3 bersamaan tanpa menulis file, urutan tampil antrean hanya dihitung ulang saat antrean/acak/lagu aktif berubah, dan pencarian lagu berikutnya di mode Lokal/Cloud diberi jeda singkat agar tidak berebut CPU/IO dengan frame pertama Antrian saat tombol acak ditekan. Semantik acak, seret, geser-hapus, sapuan lirik, dan morfosis sampul tidak berubah.

### v2.1.1-beta.4 (Build 289)
- **Fitur Beta 2 dihidupkan lagi:** next di mode Lokal/Cloud saja kembali disiapkan di depan (dengan verifikasi saat Next ditekan dan pencarian biasa sebagai cadangan), pemulihan sesi musik kembali hanya mengambil lagu antreannya dari database, dan ketukan play/next saat aplikasi baru bangun kembali menunggu pemulihan selesai lalu dijalankan. Perbaikan widget Beta 1, PIN/kode Telegram Beta 3, dan APK ARM saja tetap dipertahankan.
- **Thumbnail File Tersembunyi tidak abu-abu lama saat scroll:** sampul yang sudah ada di cache memori dan sel yang pernah tampil kini langsung muncul tanpa antre giliran, dan giliran awal muatan sampul dipersingkat jauh. Frame pertama brankas tetap dilindungi dari badai decode thumbnail, tapi scroll ke bawah dan kembali ke atas tidak lagi menunggu sekitar 2 detik per sel.

### v2.1.1-beta.3 (Build 288)
- **Kembali ke perilaku Beta 1:** perubahan Beta 2 (next disiapkan di depan, pemulihan sesi antrean-saja, ketukan dingin menunggu pemulihan) dibatalkan seluruhnya; mesin musik kembali persis seperti Beta 1 yang responsif dan tanpa error di widget. Perbaikan tombol widget Beta 1 tetap dipertahankan.
- **PIN dan kode Telegram benar lebih cepat membuka:** kode pemulihan Telegram yang benar tidak lagi menunggu penghapusan pesan kode di chat selesai — kode sudah hangus sebelum penghapusan, yang kini berjalan di latar belakang. Brankas File Tersembunyi menggambar kerangkanya dulu dan memuat sampul bergiliran (maks. 3 bersamaan) agar tidak berebut CPU dengan frame pertama, dan tombol PIN/kode menampilkan indikator "Memeriksa…/Membuka…" selama proses. Kekuatan keamanan PIN tidak dikurangi.
- **APK ARM saja, jauh lebih kecil:** APK kini hanya membawa library prosesor HP — armeabi-v7a (HP lama 32-bit) dan arm64-v8a (HP baru 64-bit) dalam satu APK yang sama, Android memilih sendiri yang cocok. Library x86/x86_64 untuk emulator Intel dan Chromebook dibuang, jadi ukuran APK turun dari sekitar 71,9 MB ke kisaran 40 MB tanpa fitur yang hilang di HP. Emulator Intel tidak lagi bisa memasang Keepbox.

### v2.1.1-beta.2 (Build 287)
- **Next lebih cepat di mode Lokal/Cloud saja:** lagu berikutnya yang cocok dengan Sumber Putar kini dicari di depan sejak lagu sekarang mulai atau antrean, acak, mode ulang, sumber, dan status jaringan berubah, jadi menekan Next tidak lagi memindai antrean saat itu juga. Kandidat tetap diverifikasi saat Next ditekan; bila file lokalnya sudah terhapus atau keadaannya berubah, pencarian biasa berjalan sebagai cadangan. Mode Keduanya tidak berubah.
- **Sesi musik pulih lebih ringan:** saat aplikasi bangun, pemulihan sesi terakhir kini hanya mengambil lagu-lagu antreannya dari database, bukan seluruh daftar file, sehingga mini player lebih cepat muncul dan memori lebih hemat seiring koleksi membesar.
- **Ketukan widget saat aplikasi baru bangun tidak hilang:** play/pause dan next dari widget atau notifikasi yang ditekan sebelum sesi musik selesai dipulihkan kini menunggu pemulihan selesai lalu dijalankan, bukan dibuang.

### v2.1.1-beta.1 (Build 286)
- **Tombol widget lebih responsif:** tombol play/pause dan next di widget 4x2 kini mengirim perintah langsung ke service musik, jalur yang sama dengan tombol notifikasi musik, tidak lagi lewat broadcast dan antrean latar belakang yang bisa tertahan beberapa detik. Ikon play/pause langsung berubah begitu perintah diterima, tanpa menunggu lagu selesai disiapkan. Widget lama yang belum ter-render ulang setelah update tetap meneruskan ketukan ke jalur baru ini.
- **Widget lebih hemat saat backup massal:** perubahan jumlah dan ukuran file aman kini menggambar ulang widget paling cepat tiap 2 detik selama file selesai beruntun, dan sampul serta latar gradien memakai cache. Angka file tetap akurat dan perubahan lagu, status Siaga/Jeda, serta tema tetap tampil segera.

### v2.1.0 (Build 285)
- **Widget layar utama:** Keepbox kini punya dua widget. Widget 4x2 menampilkan status Siaga/Jeda, jumlah file aman dan total ukurannya, serta mini player musik (sampul, judul/artis, play/pause, next); latarnya mengikuti warna sampul lagu aktif, dan tanpa lagu/sampul mengikuti tema app. Widget 2x2 menampilkan status, jumlah, dan ukuran file saja tanpa musik, warnanya mengikuti tema app. Warna digelapkan dan dilapisi scrim agar teks tetap terbaca walau sampul/tema terang. Mengetuk widget membuka aplikasi; sengaja tanpa tombol backup karena backup berjalan otomatis. Widget diperbarui saat status, pengaturan, atau lagu berubah, tanpa polling berkala agar hemat baterai.
- **Mini player sesi terakhir langsung normal:** saat aplikasi dibuka dan sesi musik terakhir dipulihkan, mini player langsung menampilkan sampul, warna sampul, serta judul/artis asli. Mengetuknya membuka player penuh dalam keadaan pause tanpa harus play dulu; audio belum dimuat sampai play ditekan dan posisi lanjut dipertahankan. Seek sebelum play menggeser posisi lanjut tanpa unduhan palsu, dan posisi restore tidak bocor ke lagu berikutnya.

### v2.1.0-beta.4 (Build 284)
- **Widget 4x2 tanpa musik mengikuti tema app:** bila tidak ada lagu yang aktif (atau lagu tanpa sampul), widget besar 4x2 kini latar dan aksennya mengikuti tema warna yang dipilih di Pengaturan — sama seperti widget 2x2 — bukan lagi warna bawaan tetap. Saat lagu bersampul aktif, widget tetap mengikuti warna sampulnya. Warna tetap digelapkan dan dilapisi scrim agar teks terbaca.

### v2.1.0-beta.3 (Build 283)
- **Widget 2x2 mengikuti tema app:** widget kecil 2x2 kini latar dan aksennya mengikuti tema warna yang dipilih di Pengaturan (Senja Cyan, Abu, dan lainnya), digelapkan dan dilapisi scrim agar teks tetap terbaca; mengganti tema langsung mengubah warna widget. Widget 4x2 tetap mengikuti warna sampul lagu yang aktif seperti sebelumnya.

### v2.1.0-beta.2 (Build 282)
- **Widget 2x2 baru + warna adaptif:** kini ada widget kecil 2x2 berisi status Siaga serta jumlah dan ukuran file aman saja — tanpa musik. Widget 4x2 yang ada musiknya kini latarnya mengikuti warna sampul lagu yang aktif, digelapkan dan dilapisi scrim gelap agar teks putih tetap terbaca jelas walau sampulnya terang; tanpa lagu atau sampul, tampilannya kembali ke kaca Senja Cyan seperti sebelumnya.

### v2.1.0-beta.1 (Build 281)
- **Widget layar utama:** widget Keepbox baru menampilkan status Siaga, jumlah file aman beserta total ukurannya, dan mini player musik (sampul, judul/artis, tombol play/pause dan next). Mengetuk widget membuka aplikasi. Sengaja tanpa tombol backup karena backup Keepbox berjalan otomatis. Widget diperbarui saat status backup, pengaturan, atau lagu berubah — tanpa polling berkala agar hemat baterai.

### v2.0.3-beta.1 (Build 280)
- **Mini player sesi terakhir langsung normal:** saat aplikasi dibuka dan sesi musik terakhir dipulihkan, mini player kini langsung menampilkan sampul, warna sampul, serta judul/artis asli — tidak lagi hanya nama tanpa sampul/warna. Mengetuknya langsung membuka player penuh dalam keadaan pause, tanpa harus menekan play dulu; audio tetap belum dimuat sampai play ditekan dan posisi lanjut tetap dipertahankan. Menggeser seekbar sebelum play menggeser posisi lanjut tanpa unduhan/buffering palsu, dan posisi restore tidak bocor ke lagu berikutnya bila langsung next/prev.

### v2.0.2 (Build 279)
- **Instruksi Tambahan terjemahan AI:** Pengaturan terjemahan lirik AI kini punya kolom untuk menulis gaya terjemahan versimu sendiri (mis. puitis dan alami, jangan harfiah kata per kata). Instruksi tersimpan, ikut dipakai setiap terjemahan AI termasuk Tes Koneksi, dan ikut tersimpan di index JSON. Kosong berarti bawaan seperti sebelumnya. Instruksi dibersihkan jadi satu baris terbatas dan aturan jumlah baris tetap ditegaskan sesudahnya, jadi validasi baris tidak bisa rusak; hasil dengan instruksi berbeda diterjemahkan ulang, sedangkan instruksi kosong tetap memakai cache lama.
- **Setelan Terjemahan AI tidak lagi berubah diam-diam:** provider, model, base URL, temperatur, instruksi tambahan, dan kunci API kini hanya tersimpan saat tombol **Simpan** ditekan. Keluar sub-halaman atau pindah tab tanpa Simpan membuang perubahan dan kembali ke nilai tersimpan.
- **Kunci API tampil bertopeng:** bila kunci sudah tersimpan, kolomnya menampilkan ••••; ikon mata menampilkan kunci aslinya dan menekannya lagi menyembunyikan. Mengetik di kolom bertopeng memulai kunci baru, dan topeng •••• tidak pernah tersimpan, terkirim, atau masuk log.
- **Hapus cache terpisah:** Pengaturan punya kartu **Cache Terjemahan Lirik** dan **Cache Sampul & Thumbnail** sendiri-sendiri, masing-masing dengan ukuran dan dialog konfirmasi berisi ukurannya sebelum menghapus. Menghapus terjemahan tidak membuat sampul musik serta thumbnail foto & video di Koleksi hilang/loading ulang, dan menghapus sampul/thumbnail tidak menyentuh terjemahan lirik. Lagu, file, dan backup Telegram tidak disentuh; terjemahan dan sampul dibuat ulang saat dibutuhkan (terjemahan AI memakai kuota lagi).
- **Terjemahan di player ikut segar:** mengganti instruksi tambahan, sumber/provider/model/temperatur terjemahan, atau menghapus cache terjemahan langsung membuang hasil lama yang sedang tampil dan menerjemahkan ulang bila terjemahan menyala — tidak perlu ganti lagu dulu.
- **Sumber terjemahan jujur:** halaman lirik menampilkan penanda kecil sumber hasil yang tampil — AI, MyMemory, "AI gagal, memakai MyMemory", atau "Kunci AI kosong, memakai MyMemory" — jadi fallback tidak lagi diam-diam.

### v2.0.2-beta.3 (Build 278)
- **Hapus cache kini terpisah:** Pengaturan punya kartu **Cache Terjemahan Lirik** dan **Cache Sampul & Thumbnail** sendiri-sendiri, masing-masing dengan ukuran dan dialog konfirmasi. Menghapus terjemahan tidak lagi membuat sampul musik serta thumbnail foto & video di Koleksi hilang/loading ulang, dan menghapus sampul/thumbnail tidak menyentuh terjemahan lirik.
- **Terjemahan di player ikut segar:** mengganti instruksi tambahan, sumber/provider/model/temperatur terjemahan, atau menghapus cache terjemahan langsung membuang hasil lama yang sedang tampil dan menerjemahkan ulang bila terjemahan menyala — tidak perlu ganti lagu dulu.
- **Sumber terjemahan jujur:** halaman lirik menampilkan penanda kecil sumber hasil yang tampil — AI, MyMemory, "AI gagal, memakai MyMemory", atau "Kunci AI kosong, memakai MyMemory" — jadi fallback tidak lagi diam-diam.

### v2.0.2-beta.2 (Build 277)
- **Hapus Cache Musik Tersimpan** di Pengaturan → Cache Pratinjau: kartu baru menunjukkan ukuran terjemahan lirik dan sampul Koleksi yang tersimpan di HP, dengan dialog konfirmasi berisi ukurannya sebelum menghapus. Lagu, file, dan backup Telegram tidak disentuh; terjemahan dan sampul dibuat ulang saat dibutuhkan (terjemahan AI memakai kuota lagi), dan terjemahan yang sedang tampil berlaku sampai lagu diganti.
- **Setelan Terjemahan AI tidak lagi berubah diam-diam:** provider, model, base URL, temperatur, instruksi tambahan, dan kunci API kini hanya tersimpan saat tombol **Simpan** ditekan. Keluar sub-halaman atau pindah tab tanpa Simpan membuang perubahan dan kembali ke nilai tersimpan.
- **Kunci API tampil bertopeng:** bila kunci sudah tersimpan, kolomnya menampilkan ••••; ikon mata menampilkan kunci aslinya dan menekannya lagi menyembunyikan. Mengetik di kolom bertopeng memulai kunci baru, dan topeng •••• tidak pernah tersimpan, terkirim, atau masuk log.

### v2.0.2-beta.1 (Build 276)
- Terjemahan lirik AI kini punya kolom **Instruksi Tambahan** di Pengaturan: tulis gaya terjemahan versimu sendiri (mis. "terjemahannya harus 100% betul, tetap puitis"), tersimpan dan ikut dipakai setiap terjemahan AI termasuk Tes Koneksi. Kosong berarti bawaan seperti sebelumnya. Instruksi dibersihkan jadi satu baris terbatas dan aturan jumlah baris tetap ditegaskan sesudahnya, jadi validasi baris tidak bisa rusak; hasil cache dengan instruksi berbeda diterjemahkan ulang, sedangkan instruksi kosong tetap memakai cache lama. Instruksi ikut tersimpan di index JSON.

### v2.0.1 (Build 275)
- Tema warna baru **Abu**: abu-abu netral tenang dengan aksen perak-putih, tersedia mode gelap dan terang di pilihan tema Pengaturan. Tema lama dan tema bawaan tidak berubah; pilihan tema ikut tersimpan di index JSON seperti tema lain.

### v2.0.1-beta.1 (Build 274)
- Tema warna baru **Abu**: abu-abu netral tenang dengan aksen perak-putih, tersedia mode gelap dan terang di pilihan tema Pengaturan. Tema lama dan tema bawaan tidak berubah; pilihan tema ikut tersimpan di index JSON seperti tema lain.

### v2.0.0 (Build 273)

- **Previous tidak nyasar lagi:** menekan lagu lain secara manual kini menyimpan lagu yang ditinggalkan ke riwayat, jadi tombol Previous kembali ke lagu yang barusan diputar — termasuk bila lagu ditekan dari daftar lain. Menyalakan atau mematikan acak juga tidak lagi menghapus riwayat, dan label posisi mengikuti urutan siklus acak yang sebenarnya.
- **Empat mode putaran:** tombol ulang di tempat yang sama kini bergilir Antrian (habis, berhenti), Ulangi Antrian, Ulangi Lagu, dan Satu Lagu (selesai, berhenti). Tahan tombol untuk memilih langsung dari daftar; ikon berubah per mode dengan penanda angka 1 yang terbaca utuh, ukuran dan lingkaran latar tombol seragam dengan tombol lain, warna mengikuti tema, dan mode tersimpan. Putaran acak yang diulang diacak ulang dengan lagu pembuka bukan yang baru selesai. Tombol acak tetap satu tugas: nyala atau mati.
- **Sumber Putar:** chip baru di samping format file untuk memilih Lokal Saja, Cloud Saja, atau Keduanya; pilihan tersimpan dan warna mengikuti tema, dan chip membungkus ke baris berikutnya di layar sempit atau HP navigasi tombol agar teksnya tidak terjepit. Cloud Saja hanya memutar lagu berstatus Cloud murni (tanpa file lokal), Lokal Saja mencakup file di HP termasuk status Lokal+Cloud, dan Keduanya semua lagu. Lagu yang tidak cocok sumber dilewati, bukan dihapus dari antrean, dan mengganti sumber tidak memotong lagu yang sedang diputar.
- **Auto-switch tetap mulus:** bila jaringan hilang, putaran otomatis pindah sementara ke lagu lokal dengan label chip "Sumber: Lokal (sementara)"; saat jaringan pulih, kembali ke pilihan awal. Bila pilihan awal memang Lokal Saja, tetap lokal terus.
- **Antrian bisa diutak-atik:** tiap baris kini bernomor urut sesuai urutan putar sebenarnya, lagu yang sudah diputar redup dengan penanda centang, geser kiri jauh yang disengaja mengeluarkan lagu dari antrean (lagu aktif dilindungi, jentikan pendek tidak menghapus, ada getaran saat melewati ambang dan latar merah menguat bertahap) lengkap dengan tombol Urungkan, dan pegangan seret di kanan memindah nomor antrian secara manual — termasuk saat acak menyala, urutan hasil seretan menjadi urutan putar sebenarnya.
- **Seret antrian halus dan aman:** baris yang digeser mengikuti jari, baris lain bergeser dengan animasi penempatan tanpa loncat-loncat atau bayangan ganda, menahan jari di tepi atas/bawah otomatis menggulir daftar, dan seret jauh ke atas tidak lagi membuat lagu hilang atau antrian macet. Transisi perbatasan sudah-diputar/belum-diputar tidak leg, dan pelepasan pegangan tidak melompat.
- **Sesi antrian selamat:** antrean, lagu aktif, acak, mode putaran, sumber, dan posisi tersimpan; setelah proses dibunuh atau HP restart, sesi pulih dalam keadaan jeda di mini player dan melanjutkan dari posisi terakhir saat diputar lagi. Tombol stop tetap mengakhiri sesi.
- **Tap lagu jauh di Antrian diringankan:** urutan tampil antrean besar kini dihitung di luar main thread dan hanya sekali per perubahan, pembangunan siklus acak dibuat linear, dan cover baris antrian tetap dari cache dengan dekode kecil. Ini menyasar lag/ANR saat memilih lagu jauh di antrean ratusan lagu mode acak.
- **Player judul panjang rapi:** teks status buffering tidak kepotong lagi saat judul lagu panjang dua baris; ukuran sampul menyesuaikan cadangan ruang judul/artis/chip dan slot status selalu dipesan tetap sehingga layout tidak lompat saat status muncul/hilang.
- **File Tersembunyi lebih rapi:** tab Foto / Video / Musik / File seperti Koleksi, lengkap dengan jumlah tiap tab dan keadaan kosong per tab. Foto, video, lagu, dan file lain tidak campur aduk lagi; memutar lagu dari brankas tetap hanya mengantre lagu. PIN, pemulihan kode Telegram, dan aturan anti-bocor tidak berubah.

### v2.0.0-beta.10 (Build 272)
- File Tersembunyi lebih rapi dengan tab Foto / Video / Musik / File seperti Koleksi, lengkap dengan jumlah tiap tab dan keadaan kosong per tab. Foto, video, lagu, dan file lain tidak campur aduk lagi; memutar lagu dari brankas tetap hanya mengantre lagu. PIN, pemulihan kode Telegram, dan aturan anti-bocor tidak berubah.

### v2.0.0-beta.9 (Build 271)
- Teks status biru (buffering) di player tidak kepotong lagi saat judul lagu panjang dua baris: ukuran sampul kini menyesuaikan cadangan ruang judul/artis/chip, dan slot status selalu dipesan tetap sehingga layout tidak lompat saat status muncul/hilang.

### v2.0.0-beta.8 (Build 270)
- Seret antrian jauh tidak lelet lagi: pertukaran baris kini proporsional dengan jarak jari (maksimal tiga per frame, target tidak pernah melebihi posisi jari) dan auto-scroll tepi lebih cepat — seret ke bawah jauh mengikuti jari, seret ke atas tidak kendat-kendut (animasi baris lain tanpa pantulan, bayangan baris seretan lebih ringan).
- Banner/garis offline di player dihapus; status offline cukup ditunjukkan label chip "Sumber: Lokal (sementara)".

### v2.0.0-beta.7 (Build 269)
- Seret antrian satu pemilik gerakan: maksimal satu pertukaran baris per frame, sisa offset dibatasi, baris selalu dekat posisi jari — tidak ada lagi loncat-loncat/teleport, termasuk seret jauh ke atas melewati lagu yang diputar.
- Bug lagu hilang + antrian macet saat seret ke atas diperbaiki: baris yang diseret selalu disisakan satu baris penyangga di dalam layar, dan penjaga otomatis memulihkan antrian bila gestur batal di tengah.
- Pelepasan pegangan tidak melompat: urutan hasil seretan langsung menjadi urutan tampil tanpa dibuat ulang.
- Perbatasan sudah-diputar/belum-diputar dihitung dari urutan selama seretan dan redupnya lewat warna (tanpa lapisan transparan per baris), jadi transisinya tidak leg lagi.
- Geser-hapus: jentikan pendek tidak lagi menghapus, ada getaran saat melewati ambang hapus, dan latar merah menguat bertahap mengikuti jarak geser.
- Auto-scroll tepi lebih pelan dan proporsional; lagu berganti tidak menggerakkan daftar saat pegangan sedang diseret.

### v2.0.0-beta.6 (Build 268)
- Seret antrian ke atas diperbaiki: swap tidak lagi keluar area terlihat (lagu tidak hilang/batal di tengah seretan), auto-scroll tepi atas meneruskan perpindahan.
- Geser-hapus hanya aktif untuk geser kiri jauh yang disengaja dan mati selama seret vertikal; pegangan seret hanya membaca gerakan vertikal.
- Baris yang diseret buram penuh, tidak ada bayangan tembus.


### v2.0.0-beta.5 (Build 267)

- **Seret Antrian halus:** baris yang digeser mengikuti jari, baris lain bergeser dengan animasi penempatan (tidak melompat/patah-patah dan tidak ada bayangan ganda), dan menahan jari di tepi atas/bawah otomatis menggulir daftar sambil terus mengikuti jari.
- **Frame seretan diringankan:** gerakan jari hanya menggerakkan lapisan baris yang diseret, dekode cover baru dijeda selama seretan, dan scroll daftar dikunci selama pegangan diseret agar gestur tidak berebut.

### v2.0.0-beta.4 (Build 266)

- **Latar merah Antrian tidak bocor lagi:** baris antrean kini buram (opaque) dan latar merah "Hapus dari antrian" hanya muncul saat baris benar-benar digeser, bukan di semua baris.
- **Seret antrian tidak melompat:** tinggi baris diukur nyata untuk kompensasi seretan, jadi lagu yang diseret mengikuti jari dengan mulus.
- **Banner offline tidak sipit:** chip format/sumber dan banner "Jaringan hilang" punya tinggi minimum sehingga teksnya terbaca di HP navigasi tombol.
- **Sesi antrian selamat:** antrean, lagu aktif, acak, mode putaran, sumber, dan posisi tersimpan; setelah proses dibunuh/restart, sesi pulih dalam keadaan jeda di mini player dan melanjutkan dari posisi terakhir saat diputar lagi. Tombol stop tetap mengakhiri sesi.

### v2.0.0-beta.3 (Build 265)

- **Definisi Sumber Putar dibetulkan:** Cloud Saja kini hanya lagu berstatus Cloud murni (tanpa file lokal); lagu Lokal+Cloud tidak lagi ikut mode Cloud. Lokal Saja mencakup file di HP termasuk status Lokal+Cloud, dan Keduanya tetap semua lagu. Label pilihan sumber diperjelas mengikuti definisi ini.
- **Antrian bisa diutak-atik:** tiap baris kini bernomor urut, lagu yang sudah diputar redup dengan penanda centang, geser kiri mengeluarkan lagu dari antrean (lagu aktif dilindungi) lengkap dengan tombol Urungkan, dan pegangan seret di kanan memindah nomor antrian secara manual — termasuk saat acak menyala, urutan hasil seretan menjadi urutan putar sebenarnya.
- **Tap lagu jauh di Antrian diringankan:** urutan tampil antrean besar kini dihitung di luar main thread dan hanya sekali per perubahan, normalisasi antrean yang sama dilewati, dan pembangunan siklus acak dibuat linear. Cover baris antrian tetap dari cache memori/file permanen dengan dekode kecil di IO. Ini menyasar lag/ANR saat memilih lagu jauh di antrean ratusan lagu mode acak.
- **Penanda angka 1 tidak kepotong:** badge Ulangi Lagu digeser masuk dari tepi lingkaran tombol ulang sehingga terbaca utuh.

### v2.0.0-beta.2 (Build 264)

- **Tombol ulang kembali seragam:** ukuran dan lingkaran latar tombol mode putaran kini sama persis dengan tombol acak dan tombol lain di baris kontrol, penanda angka 1 tetap ada.
- **Sumber Putar:** chip baru di samping format file untuk memilih Lokal Saja, Cloud Saja, atau Keduanya; pilihan tersimpan dan warna mengikuti tema. Lagu yang tidak cocok sumber dilewati, bukan dihapus dari antrean.
- **Auto-switch tetap mulus:** bila jaringan hilang, putaran otomatis pindah sementara ke lagu lokal dengan label "Lokal (sementara)" dan banner jaringan hilang; saat jaringan pulih, kembali ke pilihan awal. Bila pilihan awal memang Lokal Saja, tetap lokal terus.


### v2.0.0-beta.1 (Build 263)

- **Previous tidak nyasar lagi:** menekan lagu lain secara manual kini menyimpan lagu yang ditinggalkan ke riwayat, jadi tombol Previous kembali ke lagu yang barusan diputar — termasuk bila lagu ditekan dari daftar lain. Menyalakan atau mematikan acak juga tidak lagi menghapus riwayat, dan label posisi mengikuti urutan siklus acak yang sebenarnya.
- **Empat mode putaran:** tombol ulang di tempat yang sama kini bergilir Antrian (habis, berhenti), Ulangi Antrian, Ulangi Lagu, dan Satu Lagu (selesai, berhenti). Tahan tombol untuk memilih langsung dari daftar; ikon berubah per mode dengan penanda angka 1, warna mengikuti tema, dan mode tersimpan. Putaran acak yang diulang diacak ulang dengan lagu pembuka bukan yang baru selesai. Tombol acak tetap satu tugas: nyala atau mati.

### v1.9.6 (Build 262)

- **Unduhan file backup jalan di latar belakang:** mengunduh file yang sudah ter-backup kini dimiliki engine Keepbox, bukan layar. Keluar aplikasi, menekan Back, atau menggeser dari Recents tidak lagi membatalkan unduhan; progres tetap tampil di notifikasi, dengan aksi Jeda/Batal, dan ada notifikasi saat unduhan selesai atau gagal.
- **Lanjut dari bagian terakhir:** bagian file yang sudah terunduh dan terverifikasi SHA-256 dipertahankan di penyimpanan aplikasi, jadi unduhan yang terputus — termasuk proses dihentikan sistem — dilanjutkan otomatis dari bagian yang belum ada saat engine bangun, bukan mengulang dari nol. Bagian yang rusak diunduh ulang, dan folder sementara dibersihkan setelah unduhan berhasil.
- **Log scan lebih jujur:** scan media yang dibatalkan karena digantikan scan lebih baru atau dihentikan sistem lalu dijadwalkan ulang kini dicatat satu kali sebagai peringatan, bukan dua kali sebagai error, dan tidak lagi menandai status penjadwalan sebagai gagal.

### v1.9.6-beta.1 (Build 261)

- **Unduhan file backup jalan di latar belakang:** mengunduh file yang sudah ter-backup kini dimiliki engine Keepbox, bukan layar. Keluar aplikasi, menekan Back, atau menggeser dari Recents tidak lagi membatalkan unduhan; progres tetap tampil di notifikasi dan ada notifikasi saat unduhan selesai atau gagal.
- **Lanjut dari bagian terakhir:** bagian file yang sudah terunduh dan terverifikasi SHA-256 dipertahankan, jadi unduhan yang terputus (termasuk proses dihentikan sistem) dilanjutkan otomatis dari bagian yang belum ada, bukan mengulang dari nol. Folder sementara dibersihkan setelah unduhan berhasil.
- **Log scan lebih jujur:** scan media yang dibatalkan karena digantikan scan lebih baru atau dihentikan sistem lalu dijadwalkan ulang kini dicatat satu kali sebagai peringatan, bukan dua kali sebagai error, dan tidak lagi menandai status penjadwalan sebagai gagal.

### v1.9.5 (Build 260)

- **File Tersembunyi:** sembunyikan file apa pun dari menu titik tiga di Koleksi. File tersembunyi hilang dari semua tab Koleksi, pencarian, sampul dan hitungan folder, badge Koleksi, total Beranda, dan riwayat Aktivitas, sehingga lagu yang tidak disukai atau file lain tidak mengganggu Koleksi dan antrean musik. Pekerjaan transfer yang aktif, notifikasi transfer, dan log baru tetap tampil dengan nama generik, dan cache pratinjau file dibersihkan saat disembunyikan.
- **Brankas di Pengaturan:** file tersembunyi hanya bisa dibuka lewat Pengaturan → File Tersembunyi, tampil sebagai grid 3 kolom seperti Koleksi lengkap dengan sampul foto, frame video, dan artwork musik. Menu titik tiga berisi Tampilkan Lagi, Love, Rincian, dan Hapus. Memutar lagu dari sana hanya mengantre isi File Tersembunyi; lagu yang sedang diputar atau antre belum bisa disembunyikan.
- **PIN opsional:** kunci File Tersembunyi dengan PIN 4-6 digit yang diminta setiap kali dibuka dan terkunci lagi saat keluar halaman, pindah tab, atau aplikasi ke latar. PIN disimpan sebagai hash PBKDF2 bersalt di vault terenkripsi dan tidak pernah disimpan sebagai teks biasa, masuk log, indeks JSON, atau snapshot. Percobaan salah beruntun dikunci sementara secara bertingkat, layar PIN dan brankas dilindungi dari tangkapan layar selama PIN aktif, dan mengganti atau mematikan PIN wajib PIN lama atau kode Telegram.
- **Lupa PIN lewat Telegram:** kode acak 6 digit sekali pakai dikirim Backup Bot ke chat tujuan backup terverifikasi, berlaku 10 menit dengan maksimal 5 percobaan, jeda kirim ulang 60 detik, dan batas 3 kode per jam. Kode yang gagal terkirim tidak aktif, pesan kode dihapus dari chat setelah berhasil dipakai, lalu pengguna memilih membuat PIN baru atau mematikan PIN. Peringatan ditampilkan bila Backup Bot belum terverifikasi atau tujuan backup adalah grup yang anggotanya bisa membaca kode.
- **Layar kode yang tidak tertukar dengan PIN:** layar lupa PIN tampil sangat berbeda dari layar PIN, dengan ikon kirim Telegram, label besar "KODE TELEGRAM", penanda "BUKAN PIN", dan enam kotak kode. Tombol kirim ulang menjadi abu-abu dengan hitungan mundur selama jeda, dan pindah ke Telegram untuk membaca kode lalu kembali mempertahankan layar kode beserta angka yang sudah dimasukkan selama kode masih berlaku.
- **Jujur soal batasnya:** ini penyembunyian di dalam aplikasi, bukan enkripsi. File tetap terlihat di galeri perangkat dan di chat tujuan backup, dan auto-backup tetap berjalan. Indeks JSON ikut membawa daftar file tersembunyi agar statusnya terbawa saat pemulihan di perangkat lain, tetapi PIN tidak pernah ikut; perangkat hasil pemulihan mulai tanpa PIN. Nama file tersembunyi ikut terbaca di file JSON, jadi jangan bagikan file indeks ke orang lain.

### v1.9.5-beta.7 (Build 259)

- **Layar kode Telegram tidak lagi tertukar dengan PIN:** layar lupa PIN kini tampil sangat berbeda dari layar PIN, dengan ikon kirim Telegram, label besar "KODE TELEGRAM", penanda "BUKAN PIN", dan enam kotak kode; layar PIN memakai ikon gembok, label PIN, dan titik PIN.
- **Pindah ke Telegram tidak mereset pemulihan:** selama kode masih berlaku, membuka Telegram untuk membaca kode lalu kembali ke Keepbox mempertahankan layar kode dan angka yang sudah dimasukkan, bukan kembali ke layar PIN. Brankas tetap terkunci, kode tetap wajib diverifikasi dengan masa berlaku dan batas percobaan yang sama, dan perlindungan tangkapan layar tetap aktif. Bila kode kedaluwarsa selama pengguna pergi, aplikasi kembali ke PIN dengan penjelasan untuk meminta kode baru.

### v1.9.5-beta.6 (Build 258)

- **Tombol kirim kode lupa PIN lebih jelas:** setelah kode terkirim, tombol kirim ulang menjadi abu-abu dan tidak bisa ditekan selama jeda 60 detik, dengan hitungan mundur yang berjalan. Keadaan yang sama ditampilkan saat kode sedang dikirim dan saat batas 3 kode per jam tercapai, lengkap dengan sisa waktunya, lalu tombol aktif lagi dengan sendirinya.

### v1.9.5-beta.5 (Build 257)

- **Perbaikan kode lupa PIN:** kolom kode/PIN kini dikosongkan setelah salah dan saat meminta kode baru, sehingga kode lama yang salah tidak terkirim ulang saat verifikasi kode berikutnya. State kode dimuat ulang setelah pengiriman Telegram agar tidak menimpa perubahan lain, dan cache vault terenkripsi dikunci pada isi berkas persis agar state kode terbaru tidak tertimpa salinan basi.

### v1.9.5-beta.4 (Build 256)

- **PIN opsional File Tersembunyi:** aktifkan dari Pengaturan → File Tersembunyi. PIN 4-6 digit diminta setiap membuka File Tersembunyi, terkunci lagi saat keluar halaman, pindah tab, atau aplikasi ke latar. PIN disimpan sebagai hash PBKDF2 bersalt di vault terenkripsi, percobaan salah beruntun dikunci sementara secara bertingkat, dan layar PIN/brankas dilindungi dari tangkapan layar selama PIN aktif. Mengganti atau mematikan PIN wajib PIN lama atau kode Telegram.
- **Lupa PIN lewat Telegram:** kode acak 6 digit sekali pakai dikirim Backup Bot ke chat tujuan backup terverifikasi, berlaku 10 menit, maksimal 5 percobaan, dengan jeda kirim ulang dan batas per jam. Kode yang gagal terkirim tidak aktif, pesan kode dihapus dari chat setelah berhasil dipakai, lalu pengguna memilih membuat PIN baru atau mematikan PIN. Peringatan ditampilkan bila Backup Bot belum terverifikasi atau tujuan backup adalah grup yang anggotanya bisa membaca kode.
- PIN dan kode tidak pernah masuk log, indeks JSON, atau snapshot; perangkat hasil pemulihan indeks mulai tanpa PIN.

### v1.9.5-beta.3 (Build 255)

- **PIN opsional File Tersembunyi:** aktifkan dari Pengaturan → File Tersembunyi. PIN 4-6 digit diminta setiap membuka File Tersembunyi, terkunci lagi saat keluar halaman, pindah tab, atau aplikasi ke latar. PIN disimpan sebagai hash PBKDF2 bersalt di vault terenkripsi, percobaan salah beruntun dikunci sementara secara bertingkat, dan layar PIN/brankas dilindungi dari tangkapan layar selama PIN aktif. Mengganti atau mematikan PIN wajib PIN lama atau kode Telegram.
- **Lupa PIN lewat Telegram:** kode acak 6 digit sekali pakai dikirim Backup Bot ke chat tujuan backup terverifikasi, berlaku 10 menit, maksimal 5 percobaan, dengan jeda kirim ulang dan batas per jam. Kode yang gagal terkirim tidak aktif, pesan kode dihapus dari chat setelah berhasil dipakai, lalu pengguna memilih membuat PIN baru atau mematikan PIN. Peringatan ditampilkan bila Backup Bot belum terverifikasi atau tujuan backup adalah grup yang anggotanya bisa membaca kode.
- PIN dan kode tidak pernah masuk log, indeks JSON, atau snapshot; perangkat hasil pemulihan indeks mulai tanpa PIN.

### v1.9.5-beta.2 (Build 254)

- **File Tersembunyi tampil sebagai grid:** isi Pengaturan → File Tersembunyi kini grid 3 kolom seperti Koleksi, lengkap dengan sampul foto, frame video, dan artwork musik dari cache sampul yang sama. Nama dan ukuran file tampil di bawah sampul, menu titik tiga tetap berisi Tampilkan Lagi, Love, Rincian, dan Hapus, dan mengetuk file membukanya seperti sebelumnya.
- PIN dan pemulihan lupa PIN lewat Telegram masih menyusul di beta berikutnya; status PIN mati tetap ditampilkan.

### v1.9.5-beta.1 (Build 253)

- **File Tersembunyi (beta, tanpa PIN):** sembunyikan file dari menu titik tiga di Koleksi. File tersembunyi hilang dari semua tab Koleksi, pencarian, sampul dan hitungan folder, badge Koleksi, total Beranda, dan riwayat Aktivitas; pekerjaan transfer yang aktif tetap tampil dengan nama generik, begitu juga notifikasi transfer dan log.
- File tersembunyi hanya bisa dibuka lewat Pengaturan → File Tersembunyi, dengan menu Tampilkan Lagi, Love, Rincian, dan Hapus. Memutar lagu dari sana hanya mengantre isi File Tersembunyi. Lagu yang sedang diputar atau antre belum bisa disembunyikan.
- Ini penyembunyian di dalam aplikasi, bukan enkripsi: file tetap terlihat di galeri perangkat dan di chat tujuan backup, dan auto-backup tetap berjalan. Cache pratinjau file dibersihkan saat disembunyikan.
- Indeks JSON ikut membawa daftar file tersembunyi (Gabung menggabungkan, Pulihkan Persis menyamakan), sehingga pemulihan di perangkat lain tidak memunculkannya kembali. Nama file tersembunyi ikut terbaca di file JSON, jadi jangan bagikan file indeks ke orang lain.
- PIN dan pemulihan lupa PIN lewat Telegram menyusul di beta berikutnya; menu Pengaturan menampilkan status PIN mati.

### v1.9.1 (Build 252)

- Memperbaiki garis-garis dan pita pucat pada permukaan kaca serta tombol sekunder di mode terang: kilau putih material Liquid Glass dilembutkan khusus mode terang, shimmer tepi Senja Cyan diturunkan kekuatannya di mode terang, dan bayangan tombol sekunder dimatikan khusus mode terang karena terlihat menembus latar tombol yang tembus pandang.
- Warna Senja Cyan mode terang dihidupkan: perpaduan biru dan oranye dibuat lebih segar seperti pill navigasi Beranda, latar dan tint kaca tidak lagi kusam, dan knob sakelar menjadi putih di mode terang.
- Efek kaca, animasi, dan mode gelap tidak berubah sama sekali.

### v1.9.1-beta.2 (Build 251)

- Memperbaiki pita pucat di tengah tombol sekunder mode terang: bayangan tombol dimatikan khusus mode terang karena terlihat menembus latar tombol yang tembus pandang. Warna Senja Cyan mode terang dihidupkan, perpaduan biru dan oranye dibuat lebih segar seperti pill navigasi Beranda, dan knob sakelar menjadi putih di mode terang. Efek kaca, shimmer, dan mode gelap tidak berubah sama sekali.

### v1.9.1-beta.1 (Build 250)

- Memperbaiki garis-garis pada permukaan kaca di mode terang: kilau putih material Liquid Glass dilembutkan khusus mode terang dan transisinya dibuat lebih landai, serta shimmer tepi Senja Cyan diturunkan kekuatannya di mode terang agar tidak terbaca sebagai garis keras. Mode gelap tidak berubah sama sekali.

### v1.9.0 (Build 249)

- **Pemutar musik baru:** tampilan bersih yang menonjolkan sampul persegi 1:1 tanpa distorsi, dengan rim dan glow Liquid Glass yang mengikuti warna sampul lagu. Judul, artis, format file, bar progres gradien, dan kontrol putar tersusun rapi; lirik tidak ditampilkan secara bawaan.
- **Preview lirik sinkron:** satu baris lirik di halaman Sampul tersapu per kata dengan timing yang sama persis seperti halaman lirik, termasuk terjemahan bila aktif. Ketuk preview untuk membuka lirik penuh.
- **Halaman lirik:** baris aktif terang dengan sapuan karaoke, terjemahan di bawah baris, ketuk baris untuk melompat ke posisi tersebut, dan gulir otomatis mengikuti lagu. Kontrol menyembunyi otomatis saat lagu diputar dan muncul kembali dengan ketukan tanpa membuat lirik melompat. Tombol Lirik selalu bisa dibuka; lagu tanpa lirik menampilkan penjelasan yang jelas.
- **Antrian sebenarnya:** panel Antrian menampilkan urutan putar yang sebenarnya, termasuk urutan acak saat shuffle menyala, mengikuti lagu yang sedang diputar, dan menampilkan thumbnail sampul tiap lagu. Lagu tanpa sampul memakai ikon musik.
- **Gerakan sampul mulus:** sampul berpindah antara Sampul, Lirik, dan Antrian sebagai satu elemen yang meluncur kontinu mengecil dan membesar ke header, dengan ukuran yang pas dan isi halaman muncul setelah sampul hampir mendarat.
- **Geser tutup:** geser ke bawah untuk menutup pemutar mengikuti jari dalam satu gerakan kontinu, menyatu dengan animasi tutup biasa dan mini player. Sentuhan tak terlihat setelah pemutar ditutup tidak lagi menggeser posisi lagu.
- **Equalizer lebih hidup:** slider EQ berubah langsung saat digeser, rentang ±12 dB dengan langkah 0,5 dB, preset lebih lembut termasuk Hipdut, serta Penguat Suara −10 sampai +10 dB di Pengaturan → Equalizer Musik.
- **Mode Performa:** pilihan baru di Pengaturan → Tampilan Liquid Glass, mati secara bawaan. Saat aktif, efek kaca, shimmer Senja Cyan, dan animasi orb Beranda diringankan serta thumbnail diperkecil agar lebih enteng di perangkat lemah. Saat mati, tampilan penuh seperti sebelumnya. Hanya visual; backup dan data tidak berubah.

### v1.9.0-beta.16 (Build 248)

- Memperbaiki ukuran sampul pemutar musik yang membesar kelewat besar lalu menyusut mendadak saat kembali ke Sampul: ukuran tujuan kini dihitung dari area yang stabil di semua halaman, dengan penyesuaian halus bila target terkoreksi di tengah gerakan. Isi dan judul halaman kini muncul setelah sampul hampir mendarat, sehingga tidak tertutup atau dobel. Kontrol, geser tutup, Mode Performa, dan perbaikan sentuhan beta.14 tidak berubah.

### v1.9.0-beta.15 (Build 247)

- Sampul pemutar musik kini berpindah antara Sampul, Lirik, dan Antrian sebagai satu elemen yang meluncur kontinu mengecil dan membesar, menggantikan sampul besar dan thumbnail header terpisah yang gerakannya kadang loncat. Isi halaman, kontrol, geser tutup, Mode Performa, dan perbaikan sentuhan beta.14 tidak berubah.

### v1.9.0-beta.14 (Build 246)

- Memperbaiki sentuhan tak terlihat setelah pemutar musik ditutup: selama animasi keluar, overlay yang sudah memudar tidak lagi menerima sentuhan, sehingga ketukan di bekas posisi bar progres tidak menggeser posisi lagu. Seek dan kontrol normal saat pemutar terbuka tidak berubah.

### v1.9.0-beta.13 (Build 245)

- Animasi perpindahan Sampul, Lirik, dan Antrian dikembalikan ke fondasi beta.9 yang terbukti lebih halus di perangkat: satu halaman dengan fade sederhana, tanpa transisi ganda yang membuat gerakan patah-patah.
- Mode Performa di Pengaturan tetap dipertahankan, begitu juga thumbnail sampul Antrian, geser tutup, dan panel penuh.

### v1.9.0-beta.12 (Build 244)

- Perpindahan Sampul, Lirik, dan Antrian kini memakai transisi halaman sungguhan: sampul besar dan thumbnail header selalu terpasangkan, sehingga sampul mengecil dan membesar halus secara konsisten, tidak lagi kadang loncat. Halaman lama memudar cepat dan halaman baru memudar masuk; kontrol, geser tutup, dan terbang sampul dari mini player tidak berubah.

### v1.9.0-beta.11 (Build 243)

- Animasi perpindahan Sampul, Lirik, dan Antrian kini konsisten: setiap halaman memudar masuk dari frame pertama dan selalu mulai dari awal, termasuk setelah buka-tutup cepat, di mode biasa maupun Mode Performa.

### v1.9.0-beta.10 (Build 242)

- Mode Performa baru di Pengaturan → Tampilan Liquid Glass (mati secara bawaan): saat aktif, efek kaca, shimmer Senja Cyan, dan animasi orb Beranda diringankan serta thumbnail diperkecil agar lebih enteng di perangkat lemah. Saat mati, tampilan penuh seperti sebelumnya. Hanya visual; backup dan data tidak berubah.

### v1.9.0-beta.9 (Build 241)

- Perpindahan Sampul, Lirik, dan Antrian kembali ke fondasi beta.5 yang terbukti stabil: satu halaman, fade sederhana, sampul besar di Sampul dan thumbnail di header Lirik/Antrian. Memperbaiki isi halaman yang hilang pada beta.8.
- Geser tutup, thumbnail sampul Antrian, dan panel Lirik/Antrian yang mengisi penuh tetap dipertahankan.

### v1.9.0-beta.8 (Build 240)

- Memperbaiki halaman Lirik dan Antrian yang tidak bisa dibuka pada beta.7.
- Perpindahan Sampul, Lirik, dan Antrian tetap satu gerakan sinkron: sampul dan halaman bergerak bersama dan selesai bersamaan.

### v1.9.0-beta.7 (Build 239)

- Perpindahan Sampul, Lirik, dan Antrian kini satu gerakan sinkron: sampul berpindah bersama halaman yang memudar di bawahnya dan selesai bersamaan, tanpa sampul tertinggal, sampul dobel, atau judul dobel.
- Panel Lirik dan Antrian mengisi penuh ruang yang tersedia; kontrol melayang di atasnya sehingga tidak ada ruang kosong besar saat kontrol tersembunyi otomatis.

### v1.9.0-beta.6 (Build 238)

- Antrian kini menampilkan thumbnail sampul tiap lagu; lagu tanpa sampul tetap memakai ikon musik.
- Perpindahan Sampul, Lirik, dan Antrian: sampul mengecil dan membesar kontinu ke header sementara halaman memudar di bawahnya, tanpa bayangan sampul besar dan tanpa judul dobel.
- Geser ke bawah untuk menutup pemutar lebih menyatu: judul dan latar memudar seirama gerakan, mini player menyambut lebih awal.

### v1.9.0-beta.5 (Build 236)

- Preview lirik di sampul kini tersapu per kata dengan timing yang sama persis seperti halaman lirik.
- Geser ke bawah untuk menutup pemutar menjadi satu gerakan kontinu tanpa jeda dan tanpa bayangan sampul tertinggal.
- Perpindahan Sampul, Lirik, dan Antrian lebih ringan; warna turunan sampul berubah dengan satu timing yang seragam.

### v1.9.0-beta.4 (Build 234)

- Equalizer: slider berubah langsung saat digeser, rentang ±12 dB langkah 0,5 dB, preset lebih lembut termasuk Hipdut, dan Penguat Suara −10 sampai +10 dB di Pengaturan.
- Preview lirik di sampul sinkron dengan sapuan, geser tutup tidak lagi nyangkut, perpindahan Lirik dan Antrian lebih halus.


### v1.9.0-beta.3 (Build 232)

- Sampul kecil di header lirik tidak lagi terpotong.
- Tombol Lirik selalu bisa dibuka; lagu tanpa lirik menampilkan penjelasan yang jelas.


### v1.9.0-beta.2 (Build 231)

- Geser ke bawah untuk menutup pemutar mengikuti kecepatan jari dan menyatu dengan animasi tutup biasa.
- Preview lirik di sampul depan kini tersapu karaoke dan menampilkan terjemahan bila aktif.
- Perpindahan Sampul, Lirik, dan Antrian beranimasi halus.
- Antrian langsung menampilkan lagu yang diputar dan urutan acak sebenarnya saat shuffle menyala.


### v1.9.0-beta.1 (Build 230)

- **Pemutar musik baru:** tampilan bersih dengan sampul persegi besar, glow kaca mengikuti warna sampul lagu, tombol Lirik dan Antrian, preview lirik satu baris, halaman lirik dan panel antrian.
- Geser ke bawah untuk menutup pemutar mengikuti jari, animasi buka-tutup lebih mulus.


### v1.8.3 (Build 228)

- **Notifikasi pembaruan:** Keepbox kini memeriksa versi resmi baru di latar belakang setiap 12 jam dan menampilkan notifikasi sekali untuk setiap versi baru. Ketuk notifikasi untuk membuka popup pembaruan. Dapat dimatikan di Pengaturan → Pembaruan.
- **Tombol Cek Pembaruan:** di Pengaturan → Pembaruan, periksa versi resmi terbaru kapan saja. Popup pembaruan tampil bila ada versi baru, atau keterangan sudah versi terbaru.

### v1.8.2 (Build 225)

- **Tema Senja Cyan:** tema dua warna baru cyan dan oranye senja, menjadi bawaan pemasangan baru. Pengguna lama tetap memakai tema pilihannya, dan enam tema sebelumnya tetap tersedia.
- Kilau cahaya berjalan pelan menyusuri tepi kaca pada kartu utama, tombol, dan navigasi bawah. Lebih hidup saat backup berjalan, tenang saat siaga.


### v1.8.1 (Build 221)

- **Hapus File Perangkat Diperbaiki:** Hapus Permanen dan Hapus di HP Saja kini benar-benar menghapus file dari perangkat melalui dialog persetujuan sistem Android, termasuk file dari folder pantauan SAF. Membatalkan dialog membatalkan seluruh penghapusan, dan pesan hasil kini jujur.
- **Indeks Lengkap:** ekspor indeks JSON kini membawa folder, Love, seluruh pengaturan dan tampilan, serta arsip file terhapus. Opsi menyertakan API key dan token bot tersedia dengan peringatan, keduanya mati secara bawaan dan tidak pernah masuk snapshot otomatis.
- **Pulihkan Persis:** mode impor baru membuat katalog, folder, Love, dan tampilan perangkat tujuan sama seperti saat indeks dibuat, dengan ringkasan konfirmasi sebelum berjalan. Opsi pertahankan konfigurasi sekarang menjaga pengaturan perangkat tujuan.
- **File Terhapus Tidak Hidup Lagi:** file yang dihapus permanen dicatat di arsip, sehingga indeks lama tidak bisa memunculkannya kembali. File terhapus bisa dihidupkan kembali dari Pengaturan bila masih tersedia di Telegram.
- **Pembaruan Langsung di Aplikasi:** popup pembaruan baru dengan unduhan APK langsung di dalam Keepbox, progres garis tipis, bisa dilanjutkan bila terputus, terverifikasi SHA-256, lalu langsung memasang. Ikon kaca di pojok kanan atas Beranda muncul hanya saat pembaruan tersedia atau sedang diunduh.


### v1.8.1-beta.4 (Build 220)

- **Pembaruan Langsung di Aplikasi:** popup pembaruan baru dengan unduhan APK langsung di dalam Keepbox, progres garis tipis, bisa dilanjutkan bila terputus, terverifikasi SHA-256, lalu langsung memasang. Ikon kaca di pojok kanan atas Beranda muncul hanya saat pembaruan tersedia atau sedang diunduh.
- Daftar File Terhapus kini menampilkan 20 teratas dengan tombol Lihat Semua agar halaman tetap ringan.


### v1.8.1-beta.3 (Build 219)

- **Indeks Lengkap:** ekspor indeks JSON kini membawa folder, Love, seluruh pengaturan dan tampilan, serta arsip file terhapus. Opsi menyertakan API key dan token bot tersedia dengan peringatan, keduanya mati secara bawaan dan tidak pernah masuk snapshot otomatis.
- **Pulihkan Persis:** mode impor baru membuat katalog, folder, Love, dan tampilan perangkat tujuan sama seperti saat indeks dibuat, dengan ringkasan konfirmasi sebelum berjalan. Opsi pertahankan konfigurasi sekarang menjaga pengaturan perangkat tujuan.
- **File Terhapus Tidak Hidup Lagi:** file yang dihapus permanen dicatat di arsip, sehingga indeks lama tidak bisa memunculkannya kembali.
- **Hidupkan File Lama:** file terhapus bisa dihidupkan kembali dari Pengaturan bila masih tersedia di Telegram, dengan verifikasi sebelum dipulihkan.


### v1.8.1-beta.2 (Build 218)

- **Dialog Hapus Sistem Kini Muncul untuk File SAF:** file yang tercatat lewat folder pantauan SAF atau alamat file kini dicarikan padanan galerinya, sehingga dialog persetujuan hapus dari sistem benar-benar muncul. Sebelumnya file seperti itu tersaring diam-diam dan penghapusan gagal tanpa dialog.
- Kegagalan membuat dialog hapus kini dicatat ke log diagnostik dan dilaporkan jujur. Izin folder pantauan yang hanya baca kini disebut spesifik sebagai penyebab, bukan pesan generik.


### v1.8.1-beta.1 (Build 217)

- **Hapus File Perangkat Diperbaiki:** Hapus Permanen dan Hapus di HP Saja kini benar-benar menghapus file dari perangkat melalui dialog persetujuan sistem Android. Sebelumnya penghapusan lokal gagal diam-diam di Android 11 ke atas, file tetap ada di galeri, dan foto yang dihapus permanen bisa ter-backup ulang.
- Membatalkan dialog sistem membatalkan seluruh penghapusan tanpa mengubah apa pun. Pesan hasil kini jujur: sukses hanya ditampilkan bila file benar-benar hilang.


### v1.8.0 (Build 215)

Update besar tampilan Keepbox. Empat halaman utama dirombak lebih minimalis dengan material Liquid Glass yang tetap hidup, dan semua warna mengikuti tema yang dipilih.

- **Beranda Baru:** Bola kaca Siaga bergerak di tengah dengan aura, ring cahaya, dan partikel lembut. Angka total backup tampil besar, status dua bot dalam satu kapsul, tombol Backup Sekarang, dan dua aksi cepat Foto/Video serta Pilih File. Username dan ID bot tidak lagi ditampilkan di Beranda.
- **Koleksi Lebih Lega:** Header hanya judul, jumlah item, dan ikon pencarian. Kategori menjadi tab teks dengan garis bawah, menu status backup tetap lengkap sebagai teks kecil bertitik warna, dan grid bersih tanpa nama file serta ukuran di tiap thumbnail.
- **Aktivitas Lebih Ringkas:** Tab Aktivitas, Log, dan Diagnostik menjadi tab teks ringan, filter transfer tetap lengkap, dan Diagnostik memakai bahasa yang lebih mudah dipahami dengan detail teknis tersembunyi di balik tombol. Pemeriksaan ulang kosong yang dibatalkan tidak lagi ditampilkan sebagai kegagalan merah.
- **Pengaturan Lebih Bersih:** Daftar Pengaturan ramping satu baris per menu dengan nilai penting di sisi kanan, tanpa teks penjelasan panjang. Status bot ditampilkan sebagai titik hijau dan tulisan Terhubung.
- **Atur Menu Atas Koleksi:** Di Pengaturan bagian Tampilan ada saklar untuk menampilkan atau menyembunyikan menu atas Koleksi, terpisah dalam grup Kategori, Status Backup, dan Lainnya, dengan tombol Tampilkan Semua untuk mengembalikan semuanya.
- Cara kerja backup otomatis, latar belakang, dan semua data tidak berubah.


### v1.8.0-beta.4 (Build 214)

- **Pengaturan Lebih Bersih:** Daftar Pengaturan kini ramping satu baris per menu dengan nilai penting di sisi kanan, tanpa teks penjelasan panjang. Status bot ditampilkan sebagai titik hijau dan tulisan Terhubung.
- **Atur Menu Atas Koleksi:** Di Pengaturan bagian Tampilan kini ada saklar untuk menampilkan atau menyembunyikan menu atas Koleksi, terpisah dalam grup Kategori, Status Backup, dan Lainnya. Menu Semua selalu tampil sebagai pengaman, dan ada tombol Tampilkan Semua untuk mengembalikan semuanya.
- Semua fungsi pengaturan dan backup tetap sama.


### v1.8.0-beta.3 (Build 213)

- **Aktivitas Lebih Ringkas:** Header Aktivitas kini hanya judul dan satu baris status. Tab Aktivitas, Log, dan Diagnostik menjadi tab teks ringan, filter transfer tetap lengkap sebagai teks kecil bertitik warna, dan Diagnostik memakai bahasa yang lebih mudah dipahami dengan detail teknis tersembunyi di balik tombol.
- Pemeriksaan ulang kosong yang dibatalkan tidak lagi ditampilkan sebagai kegagalan merah. Semua fungsi transfer, log, dan diagnostik tetap sama, dan cara kerja backup otomatis tidak berubah.


### v1.8.0-beta.2 (Build 212)

- **Koleksi Lebih Lega:** Bagian atas Koleksi dirombak ringkas. Header hanya judul, jumlah item, dan ikon pencarian. Kategori menjadi tab teks dengan garis bawah, menu status backup tetap lengkap sebagai teks kecil bertitik warna, dan grid bersih tanpa nama file serta ukuran di tiap thumbnail.
- Semua fungsi tetap sama: pencarian, sortir, tampilan grid/daftar, Love, Folder, pilih banyak, restore, download, dan hapus. Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.8.0-beta.1 (Build 211)

- **Beranda Baru:** Tampilan Beranda dirombak lebih minimalis dengan bola kaca Siaga bergerak di tengah, aura dan ring cahaya lembut yang mengikuti warna tema, angka total backup besar, status dua bot dalam satu kapsul, tombol Backup Sekarang, dan dua aksi cepat Foto/Video serta Pilih File. Username dan ID bot tidak lagi ditampilkan di Beranda.
- Peringatan izin, progres transfer, saklar Auto Backup, Pindai Lama, dan pintasan tetap tersedia. Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4 (Build 210)

- **Navigasi Bawah Cair:** Bilah navigasi bawah kini bisa ditekan dan digeser. Kapsul indikator meluncur mengikuti jari dengan gerakan pegas yang halus, memanjang saat berpindah, dan menempel manis di tujuan tanpa memantul. Halaman berpindah hanya saat jari dilepas, sehingga geseran tidak membuat aplikasi terasa berat.
- **Ketukan Cepat Tetap Halus:** Menekan tab bergantian dengan cepat membuat kapsul meluncur dari posisi terakhirnya tanpa menghilang atau bergetar, dan geseran cepat tidak lagi memantul.
- **Ikon dan Warna Bertahap:** Ikon serta label tab berubah warna secara bertahap mengikuti kapsul, dengan getaran halus saat melewati tab lain.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.9 (Build 209)

- **Navigasi Kembali ke Beta.4:** Tampilan kapsul navigasi bawah dikembalikan persis seperti beta.4 yang sudah disukai, tanpa morph bentuk dan crossfade ikon.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.8 (Build 208)

- **Kapsul Navigasi Bersih:** Garis tepi kapsul indikator dihapus total dan isian cyan-nya diperdalam, sehingga tidak ada lagi putih-putih di sekeliling kapsul saat ditekan atau digeser.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.7 (Build 207)

- **Perbaikan Morph Navigasi:** Kilau putih kapsul indikator dihapus dan garis tepinya dilembutkan serta memudar saat kapsul memanjang, sehingga tidak ada bayangan putih besar atau segi empat tajam saat navigasi ditekan dan digeser.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.5 (Build 205)

- **Morph Kapsul Navigasi:** Sudut kapsul indikator navigasi bawah kini berubah bentuk cair mengikuti arah dan kecepatan perjalanan, lalu rapi kembali saat tiba. Ikon tab berganti antara outline dan filled secara bertahap.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.4 (Build 204)

- **Animasi Navigasi Cair:** Kapsul indikator navigasi bawah kini meluncur mengejar tujuan dengan pegas halus, memanjang cair di tengah perjalanan, dan tidak lagi mental saat digeser cepat atau ditekan berulang. Ikon tab aktif membesar halus dan warnanya berubah bertahap.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.3 (Build 203)

- **Polesan Animasi Navigasi:** Warna ikon dan label navigasi bawah kini berubah bertahap mengikuti kapsul indikator, kapsul sedikit memanjang lentur saat digeser, dan menempel ke tab tujuan dengan pegas halus.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.2 (Build 202)

- **Perbaikan Navigasi Geser:** Kapsul indikator navigasi bawah kini setinggi bar navigasi, tidak lagi memanjang memenuhi layar.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.4-beta.1 (Build 201)

- **Navigasi Bawah Bisa Digeser:** Kapsul navigasi bawah kini dapat ditekan lalu digeser mengikuti jari, dengan ikon tab yang dilewati menyala dan getaran halus. Halaman tidak berpindah selama jari masih menempel agar tetap ringan; halaman berpindah sekali saat jari dilepas dan kapsul menempel ke tab tujuan. Ketukan biasa tetap bekerja seperti sebelumnya.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.3 (Build 200)

- **Terjemahan Lirik Pakai AI (Opsional):** Di Pengaturan bagian Bahasa/Lirik kini ada pilihan sumber terjemahan. MyMemory tetap bawaan gratis tanpa kunci. Bila memilih AI, pengguna dapat memakai kunci API miliknya sendiri dari Gemini, layanan OpenAI-compatible, atau endpoint custom, dengan model dan temperatur yang bebas diatur (bawaan 0,3). Seluruh lirik diterjemahkan sekali jalan agar AI memahami konteks lagu, dengan jumlah baris yang divalidasi persis sama sehingga sapuan karaoke tetap sinkron.
- **Kunci API Aman:** Kunci disimpan terenkripsi per provider di vault yang sama dengan token bot, hanya dikirim lewat header ke provider pilihan pengguna, dan tidak pernah muncul di log. Ada tombol Tes Koneksi dan Hapus Kunci.
- **Jatuh Balik Otomatis:** Bila AI gagal, kuota habis, atau hasil tidak valid, terjemahan otomatis memakai MyMemory seperti sebelumnya. Hasil terjemahan tetap disimpan di cache.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.3-beta.1 (Build 199)

- **Terjemahan Lirik Pakai AI (Opsional):** Di Pengaturan, halaman Bahasa/Lirik, sumber terjemahan kini bisa dipilih antara MyMemory (gratis tanpa kunci, tetap bawaan) dan AI dengan kunci API milik sendiri: Gemini, OpenAI-compatible, atau Custom. Temperatur bebas diatur, ada tombol Tes Koneksi, dan kunci API disimpan terenkripsi di perangkat. Hasil AI lebih natural mengikuti rasa lirik; bila AI gagal atau kuota habis, otomatis memakai MyMemory. Lirik dikirim ke provider pilihan saat terjemahan dimuat.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.2 (Build 198)

- **Pratinjau Foto dan Vidio Stabil:** Membuka foto dan vidio kini memakai lapisan penuh di dalam aplikasi. Layar tidak lagi mantul atau bergeser saat vidio cloud dimuat, halaman di belakang tidak tembus di tepi bawah, dan bar aksi selalu utuh di atas area sistem, baik di perangkat dengan tombol navigasi maupun gestur navigasi.
- **Vidio Cloud Memutar Progresif:** Vidio yang hanya ada di cloud langsung memutar dari bagian yang sudah terunduh sambil unduhan berlanjut, tanpa menunggu unduhan selesai. Persen buffering mengikuti progres unduhan sebenarnya.
- **Join Telegram:** Tombol baru di bagian bawah Pengaturan untuk bergabung ke channel Telegram resmi Keepbox.
- Cara kerja backup otomatis dan latar belakang tidak berubah.


### v1.7.2-beta.3 (Build 197)

- **Vidio Cloud Kembali Muter Progresif:** Memutar vidio yang hanya ada di cloud kembali langsung berjalan dari bagian yang sudah terunduh sambil unduhan berlanjut, tidak lagi tertahan buffering sampai unduhan selesai penuh. Persentase buffering kini mencerminkan progres unduhan sebenarnya. Layar pratinjau tetap diam tanpa mantul seperti beta.2, dan cara kerja backup otomatis serta latar belakang tidak berubah.

### v1.7.2-beta.2 (Build 196)

- **Pratinjau Vidio Benar-Benar Diam:** Layar pratinjau foto dan vidio kini dibuka sebagai lapisan penuh di dalam aplikasi, bukan jendela terpisah yang di sebagian perangkat bergeser sendiri saat buffering vidio cloud dimulai. Posisi header, area vidio, kontrol, dan bar aksi tetap sama sejak frame pertama sampai vidio memutar, halaman di belakang tidak lagi tembus di tepi bawah, dan tampilan menyesuaikan tombol navigasi maupun gestur navigasi.
- Cara kerja backup otomatis dan latar belakang tidak berubah.

### v1.7.2-beta.1 (Build 195)

- **Pratinjau Vidio Stabil:** Membuka vidio yang hanya ada di cloud tidak lagi membuat layar mantul naik-turun selama menunggu buffering. Tampilan kini menyesuaikan diri dengan tombol navigasi maupun gestur navigasi, bar aksi bawah selalu utuh di atas area sistem, dan halaman di belakang pratinjau tidak lagi tembus terlihat di tepi layar.
- **Join Telegram:** Tombol baru Join Telegram di bagian bawah Pengaturan untuk bergabung ke kanal resmi Keepbox.
- Cara kerja backup otomatis dan latar belakang tidak berubah.

### v1.7.1 (Build 194)

- **Lirik Lebih Mudah Ditemukan:** Pembaca lirik kini mengenali lebih banyak varian nama tag dari berbagai sumber, termasuk sufiks bahasa, membaca lirik FLAC yang ditempeli tag ID3, tidak lagi melewati blok tag besar atau cover hi-res sebelum lirik, dan menerima file pendamping .LRC tanpa peka huruf kapital. Bila tersedia, lirik tersinkron didahulukan dari lirik polos.
- **Transisi Pemutar Lebih Bersih:** Membuka dan menutup pemutar penuh, termasuk dalam mode lirik, tidak lagi menampilkan halaman belakang, judul, kontrol, atau lirik secara dobel menembus animasi. Daftar lirik langsung tampil di baris aktif tanpa meluncur saat masuk, dan sapuan karaoke serta terjemahan tetap berjalan selama transisi.
- **Tap Cepat Lebih Andal:** Menekan +10/-10 detik beruntun di pemutar musik dan video kini terakumulasi dengan benar, lagu tidak lagi berhenti sendiri saat seek mendekati ujung, dan sentuhan selama animasi menutup pemutar tidak lagi menekan tombol apa pun di belakangnya.
- **Bar Aksi Foto dan Video Utuh:** Tombol Cadangkan/Unduh Asli, App Lain, rincian, dan hapus tidak lagi tenggelam atau terpotong di tepi bawah layar pada penampil foto dan pemutar video.
- **Mini Player dan Navigasi Lebih Pekat:** Permukaan mini player dan navigasi bawah dibuat 85% pekat agar tulisan di belakangnya tidak terbaca menembus, dengan kesan kaca yang tetap terasa.
- **Popup Pembaruan Lebih Sigap:** Pembaruan resmi diperiksa setiap aplikasi dibuka dan langsung ditawarkan, versi beta tidak pernah dimunculkan. Tombol Nanti menampilkan popup lagi pada pembukaan berikutnya, dan centang "Jangan munculkan hari ini" menyembunyikannya sampai besok.
- Cara kerja backup otomatis dan latar belakang tidak berubah.

### v1.7.1-beta.6 (Build 193)

- **Tap Cepat Lebih Andal:** Menekan +10/-10 detik beruntun di pemutar musik dan video kini terakumulasi dengan benar, lagu tidak lagi berhenti sendiri saat seek mendekati ujung, dan sentuhan selama animasi menutup pemutar tidak lagi menekan tombol apa pun di belakangnya.
- **Bar Aksi Foto dan Video Utuh:** Tombol Cadangkan/Unduh Asli, App Lain, rincian, dan hapus tidak lagi tenggelam atau terpotong di tepi bawah layar pada penampil foto dan pemutar video.
- **Transisi Pemutar Lebih Bersih:** Membuka dan menutup pemutar penuh tidak lagi menampilkan halaman belakang, judul, dan kontrol secara dobel menembus animasi.
- **Mini Player dan Navigasi Lebih Pekat:** Permukaan mini player dan navigasi bawah dibuat 85% pekat agar tulisan di belakangnya tidak terbaca menembus, dengan kesan kaca yang tetap terasa.
- **Popup Pembaruan Lebih Sigap:** Pembaruan resmi diperiksa setiap aplikasi dibuka dan langsung ditawarkan, versi beta tidak pernah dimunculkan. Tombol Nanti menampilkan popup lagi pada pembukaan berikutnya, dan centang "Jangan munculkan hari ini" menyembunyikannya sampai besok.

### v1.7.1-beta.5 (Build 192)

- **Tap Cepat Lebih Andal:** Menekan +10/-10 detik beruntun kini terakumulasi dengan benar dan tidak lagi membuat lagu berhenti sendiri di ujung, dan sentuhan nyasar selama animasi menutup pemutar tidak lagi menekan tombol Hentikan atau seek. Buka-tutup pemutar dan animasi tidak berubah.

### v1.7.1-beta.4 (Build 191)

- **Tap Cepat Lebih Andal:** Menekan +10/-10 detik beruntun kini terakumulasi dengan benar dan tidak lagi membuat lagu berhenti sendiri di ujung, dan sentuhan nyasar selama animasi menutup pemutar tidak lagi menekan tombol Hentikan atau seek. Buka-tutup pemutar dan animasi tidak berubah.

### v1.7.1-beta.3 (Build 190)

- **Tap Cepat Lebih Andal:** Menekan +10/-10 detik beruntun kini terakumulasi dengan benar dan tidak lagi membuat lagu berhenti sendiri di ujung, dan sentuhan nyasar selama animasi menutup pemutar tidak lagi menekan tombol Hentikan atau seek. Buka-tutup pemutar dan animasi tidak berubah.

### v1.7.1-beta.2 (Build 189)

- **Lirik Lebih Mudah Ditemukan:** Pembaca lirik kini mengenali lebih banyak varian nama tag dari berbagai sumber, termasuk sufiks bahasa, membaca lirik FLAC yang ditempeli tag ID3, tidak lagi melewati blok tag besar atau cover hi-res sebelum lirik, dan menerima file pendamping .LRC tanpa peka huruf kapital. Bila tersedia, lirik tersinkron didahulukan dari lirik polos.

### v1.7.1-beta.1 (Build 188)

- **Transisi Lirik Lebih Bersih:** Membuka dan menutup pemutar penuh dalam mode lirik kini memudar lebih cepat dan daftar lirik langsung tampil di baris aktif, tanpa lirik tembus melayang di atas halaman belakang dan tanpa daftar meluncur saat masuk. Sapuan karaoke dan terjemahan tetap berjalan selama transisi, mode sampul tidak berubah.

### v1.7.0 (Build 187)

**Tampilan Liquid Glass**

- **Frosted Glass di Seluruh Aplikasi:** Kartu, chip, menu, dialog, panel Pengaturan, kontrol pemutar, mini player, dan navigasi bawah kini memakai material kaca buram yang sama, tembus pandang dengan highlight tepi dan bayangan lembut. Tata letak, urutan menu, dan fungsi tidak berubah, dan efeknya dibuat tanpa blur realtime agar tetap ringan di perangkat Android lama.
- **Bar Bawah Melayang:** Mini player dan navigasi bawah berbentuk pill kaca melayang dengan sudut membulat besar, dan konten halaman berjalan di belakangnya. Item terakhir tetap dapat dijangkau dengan menggulir sampai bawah.
- **Splash Screen:** Membuka Keepbox kini menampilkan logo K sunset dan nama Keepbox di latar gelap selama app dimuat, menggantikan layar abu-abu polos, tanpa menambah waktu tunggu.

**Pemutar Musik**

- **Tap Lagu Cukup Mini Player:** Mengetuk lagu di Koleksi langsung memutar musik dan menampilkan mini player meluncur naik dari bawah, tanpa masuk ke pemutar penuh. Pemutar penuh dibuka dengan mengetuk mini player atau lagu yang sedang aktif. Menu "Putar Musik" berperilaku sama, khusus file musik; foto dan vidio tidak berubah.
- **Mini Player Lebih Rapi dan Hidup:** Bilah progres pindah ke bagian bawah di dalam pill, sampul lagu lebih besar hampir setinggi pill, judul dan nama artis tetap jelas terbaca, dan mini player meluncur naik-turun dengan gerakan yang benar-benar terlihat saat lagu dimulai dan dihentikan.
- **Sampul Terbang:** Membuka pemutar penuh membesarkan sampul lagu terbang dari mini player, dan menutupnya mengecilkan sampul kembali mendarat di mini player, dengan latar yang digelapkan rapi tanpa tampilan dobel.
- **Toggle Lirik Beranimasi:** Beralih antara sampul besar dan panel lirik bermorfosis halus tanpa lompatan tampilan, dan mengetuk area bawah saat lirik tertutup tidak lagi menggeser posisi lagu.
- **Mode Lirik dan Terjemahan Diingat:** Status mode lirik dan terjemahan tetap diingat selama sesi musik yang sama, jadi menutup dan membuka lagi pemutar atau berganti lagu tidak mengharuskan menekan tombol Terjemahkan ulang.

**Perbaikan**

- **Status Folder SAF Lebih Jujur:** Provider dokumen yang sesaat tidak menjawab tidak lagi dilaporkan sebagai izin hilang. Izin folder pantauan diperiksa langsung ke Android, folder yang izinnya benar-benar hilang ditandai di Pengaturan dengan aksi Pilih Ulang, dan catatan diagnostik yang sama tidak lagi berulang menenggelamkan kegagalan lain.
- Cara kerja backup otomatis dan latar belakang tidak berubah.

### v1.7.0-beta.11 (Build 186)

- **Splash Screen:** Membuka Keepbox kini menampilkan logo K sunset dan nama Keepbox di latar gelap selama app dimuat, menggantikan layar abu-abu polos. Splash hilang begitu tampilan pertama siap, tanpa menambah waktu tunggu.

### v1.7.0-beta.10 (Build 185)

- **Animasi Mini Player Terlihat:** Mini player kini meluncur naik dan turun dengan gerakan yang benar-benar terlihat saat lagu ditekan dan saat pemutaran dihentikan, tidak lagi muncul dan hilang seketika. Animasi buka-tutup pemutar penuh dan cara kerja pemutaran tidak berubah.

### v1.7.0-beta.9 (Build 184)

- **Animasi Kembali Bersih:** Animasi mini player, buka-tutup pemutar penuh, dan toggle lirik dikembalikan ke perilaku beta.7 yang bersih tanpa tampilan dobel, dengan kemunculan mini player yang lebih halus saat lagu ditekan. Mengetuk area bawah saat lirik tertutup tidak lagi menggeser posisi lagu.
- **Terjemahan Lirik Diingat:** Status terjemahan dan mode lirik tetap diingat selama sesi musik yang sama, jadi menutup dan membuka lagi pemutar atau berganti lagu tidak mengharuskan menekan tombol Terjemahkan ulang.

### v1.7.0-beta.8 (Build 183)

- **Animasi Lebih Halus:** Mini player, buka-tutup pemutar penuh, dan toggle lirik kini bergerak sebagai permukaan utuh tanpa ukur-ulang tampilan tiap frame, judul lagu tidak lagi bertumpuk saat berganti, dan halaman di belakang pemutar berhenti digambar selama pemutar terbuka. Tata letak akhir dan cara kerja pemutaran tidak berubah.
- **Terjemahan Lirik Diingat:** Status terjemahan dan mode lirik kini diingat selama sesi musik yang sama, jadi menutup dan membuka lagi pemutar atau berganti lagu tidak lagi mengharuskan menekan tombol Terjemahkan ulang.

### v1.7.0-beta.7 (Build 182)

- **Mini Player Lebih Hidup:** Mengetuk lagu kini memunculkan mini player meluncur naik halus dari bawah, dan ganti lagu menghaluskan pergantian sampul serta judulnya. Membuka dan menutup pemutar penuh tetap sama mulusnya, dengan beban awal yang lebih ringan.
- **Toggle Lirik Beranimasi:** Beralih antara sampul besar dan panel lirik kini bermorfosis halus, sampul menyusut dan panel lirik memudar masuk tanpa lompatan tampilan.
- **Status Folder SAF Lebih Jujur:** Provider dokumen yang sesaat tidak menjawab tidak lagi dilaporkan sebagai izin hilang. Izin folder pantauan diperiksa langsung ke Android, folder yang izinnya benar-benar hilang ditandai di Pengaturan dengan aksi Pilih Ulang, dan catatan diagnostik yang sama tidak lagi berulang menenggelamkan kegagalan lain. Cara kerja backup otomatis dan latar belakang tidak berubah.

### v1.7.0-beta.6 (Build 181)

- **Tap Musik Cukup Mini Player:** Mengetuk lagu di Koleksi kini langsung memutar musik dan menampilkan mini player di bawah, tanpa masuk ke tampilan pemutar penuh dan tanpa layar peralihan. Pemutar penuh dibuka dengan mengetuk mini player, atau mengetuk lagu yang sedang aktif, dengan animasi sampul terbang yang sama mulusnya. Menu "Putar Musik" berperilaku sama, khusus file musik; foto dan vidio tidak berubah, dan cara kerja pemutaran serta backup otomatis tetap sama.

### v1.7.0-beta.5 (Build 180)

- **Transisi Pemutar dari Koleksi Dihaluskan:** Mengetuk lagu di Koleksi kini membuka pemutar dengan latar pekat yang langsung menutup halaman belakang dan isi pemutar yang memudar masuk sambil naik sedikit, tanpa geseran satu layar penuh yang patah-patah di perangkat lama. Sampul lagu memakai cache yang sama dengan Koleksi dan mini player sehingga langsung tampil sejak frame pertama, tidak hilang sesaat. Animasi sampul terbang dari mini player tetap sama, dan cara kerja pemutaran serta backup otomatis tidak berubah.

### v1.7.0-beta.4 (Build 179)

- **Transisi Pemutar dari Koleksi Lebih Ringan:** Mengetuk lagu langsung di Koleksi kini membuka pemutar dengan gerakan naik yang bersih dan latar pekat, tanpa bayangan halaman di belakang dan tanpa patah-patah saat lagu, sampul, dan lirik dimuat bersamaan. Lirik tampil menyusul sesaat setelah pemutar terbuka, musik tetap langsung berjalan, dan animasi sampul terbang dari mini player tetap sama. Cara kerja pemutaran dan backup otomatis tidak berubah.

### v1.7.0-beta.3 (Build 178)

- **Animasi Sampul Pemutar:** Pemutar musik kini terbuka sebagai lapisan penuh di dalam aplikasi. Sampul lagu membesar terbang dari mini player menjadi sampul pemutar, dan saat ditutup kembali mengecil mendarat di mini player, dengan latar yang digelapkan rapi tanpa bayangan tumpang tindih. Cara kerja pemutaran, lirik, dan backup otomatis tidak berubah.

### v1.7.0-beta.2 (Build 177)

- **Mini Player Lebih Rapi:** Bilah progres mini player pindah ke bagian bawah di dalam pill dengan inset mengikuti lengkungan, sampul lagu lebih besar hampir setinggi pill, dan ukuran judul serta nama artis disesuaikan agar seimbang dan tetap jelas terbaca.
- **Animasi Buka-Tutup Pemutar:** Membuka pemutar musik dari mini player kini bergerak mulus membesar dari area mini player, dan menutupnya kembali mengecil ke tempat semula. Cara kerja pemutaran, lirik, dan backup otomatis tidak berubah.

### v1.7.0-beta.1 (Build 176)

- **Tampilan Frosted Glass:** Seluruh permukaan aplikasi kini memakai material kaca buram yang sama: kartu, chip, menu, dialog, panel Pengaturan, kontrol pemutar, mini player, dan navigasi bawah terasa tembus pandang dengan highlight tepi atas dan bayangan lembut. Tata letak, urutan menu, dan fungsi tidak berubah.
- **Bar Bawah Melayang:** Mini player dan navigasi bawah kini berbentuk pill kaca melayang, dan konten halaman berjalan di belakangnya. Item terakhir tetap dapat dijangkau dengan menggulir sampai bawah.
- **Ringan di Perangkat Lama:** Efek kaca dibuat tanpa blur realtime dan tanpa pustaka tambahan, sehingga tetap ringan di perangkat Android lama. Cara kerja backup otomatis dan latar belakang tidak berubah.

### v1.6.0 (Build 175)

- **Logo di Notifikasi:** Notifikasi siaga dan selesai kini menampilkan logo Keepbox sebagai ikon besar, sehingga di perangkat yang menampilkan ikon aplikasi pada notifikasi tidak lagi muncul ikon awan lama.
- **Folder Berbentuk Album:** Halaman Folder di Koleksi kini berbentuk kotak-kotak dengan sampul besar, nama folder, dan jumlah isi di bawahnya. Sampul mengikuti item teratas yang memiliki sampul dan dapat diganti manual melalui menu folder. Angka jumlah isi tidak lagi terpotong.
- **Tombol Opsi Koleksi:** Tombol titik tiga di Koleksi dan Folder kini kecil dan proporsional, berupa kaca tembus pandang dengan ikon terang dan border putih, tetap terlihat di sampul apa pun dan tidak lagi lingkaran hitam pekat berukuran besar.
- **Koleksi Tidak Lagi Tampak Kosong Saat Memuat:** Selama katalog dimuat, Koleksi menampilkan indikator memuat, bukan pesan belum ada file. Pesan kosong hanya muncul bila koleksi benar-benar kosong.
- **Chip Koleksi Tidak Terpotong:** Chip status dan tombol lihat/putar pada kartu Koleksi mode daftar kini menyesuaikan lebar kartu dan tidak lagi terpotong di tepi kanan.
- **Equalizer Musik:** Pengaturan baru Equalizer Musik di Pengaturan, berisi saklar aktif/nonaktif, preset yang wajar dan tidak terlalu tajam, lima band frekuensi, serta Bass Boost dan Treble Boost yang berdiri sendiri: menggeser Boost tidak mengubah band atau preset Equalizer, dan mengubah Equalizer tidak mengubah nilai Boost. Pemutar musik tidak berubah tampilannya.
- **Terjemahan Lirik:** Tombol Terjemahkan pada panel lirik menampilkan terjemahan di bawah baris asli, dengan efek sapuan yang mengikuti lirik per kata secara sinkron dan berurutan dari baris pertama ke baris berikutnya. Terjemahan diambil dari internet dan hanya disimpan di cache.
- **Bahasa Terjemahan Lirik:** Target bahasa terjemahan lirik dapat dipilih di Pengaturan dari banyak bahasa, termasuk opsi Mati untuk menyembunyikan tombol Terjemahkan sepenuhnya dari pemutar.
- **Bahasa Indonesia & Inggris:** Pilihan bahasa aplikasi di Pengaturan. Terjemahan Inggris merata di tampilan, dialog, pesan, dan notifikasi, langsung berubah tanpa kehilangan data.
- **Donasi USDT BEP20:** Label alamat donasi USDT diperbarui menjadi jaringan BEP20, alamatnya tetap sama.
- **Perbaikan Seek Lirik:** Memutar balik lagu dengan mengetuk baris lirik saat lagu hampir habis tidak lagi membuat lagu berganti sendiri beberapa saat kemudian; deteksi akhir lagu kini dimulai ulang setiap kali posisi dipindah.

### v1.6.0-beta.3 (Build 174)

- **Preset Equalizer Lebih Normal:** Preset Equalizer dibuat lebih wajar dan tidak lagi terlalu tajam, tetap terasa tanpa menusuk telinga.
- **Bass & Treble Boost Mandiri:** Bass Boost kini ditemani Treble Boost. Keduanya berdiri sendiri: menggeser Boost tidak mengubah band atau preset Equalizer, dan mengubah Equalizer tidak mengubah nilai Boost.
- **Tombol Opsi Koleksi:** Tombol titik tiga di Koleksi dan Folder kini berupa kaca tembus pandang dengan ikon terang, tetap terlihat di sampul apa pun dan tidak lagi lingkaran hitam pekat.
- **Koleksi Tidak Lagi Tampak Kosong Saat Memuat:** Selama katalog dimuat, Koleksi menampilkan indikator memuat, bukan pesan belum ada file. Pesan kosong hanya muncul bila koleksi benar-benar kosong.
- **Sapuan Terjemahan Berurutan:** Efek sapuan terjemahan lirik yang membungkus dua baris kini berjalan berurutan dari baris pertama ke baris berikutnya, tidak lagi menyapu baris bawah sebelum waktunya.

### v1.6.0-beta.2 (Build 173)

- **Sapuan Terjemahan Lirik:** Baris terjemahan kini mengikuti efek sapuan lirik asli secara sinkron, tidak lagi tampil diam.
- **Jumlah Isi Folder:** Angka jumlah file pada sampul Folder tidak lagi terpotong.
- **Equalizer Lebih Terasa:** Rentang band dan preset Equalizer diperkuat agar perubahan suara jelas terdengar, tetap dengan saklar aktif/nonaktif di Pengaturan.
- **Bahasa Inggris Merata:** Terjemahan Inggris kini merata di tampilan, dialog, pesan, dan notifikasi.

### v1.6.0-beta.1 (Build 172)

- **Logo di Notifikasi:** Notifikasi siaga dan selesai kini menampilkan logo Keepbox sebagai ikon besar, sehingga di perangkat yang menampilkan ikon aplikasi pada notifikasi tidak lagi muncul ikon awan lama.
- **Folder Berbentuk Album:** Halaman Folder di Koleksi kini berbentuk kotak-kotak dengan sampul besar, nama folder, dan jumlah isi di bawahnya. Sampul mengikuti item teratas yang memiliki sampul dan dapat diganti manual melalui menu folder.
- **Donasi USDT BEP20:** Label alamat donasi USDT diperbarui menjadi jaringan BEP20, alamatnya tetap sama.
- **Chip Koleksi Tidak Terpotong:** Chip status dan tombol lihat/putar pada kartu Koleksi mode daftar kini menyesuaikan lebar kartu dan tidak lagi terpotong di tepi kanan.
- **Equalizer Musik:** Pengaturan baru Equalizer Musik di Pengaturan, berisi saklar aktif, preset, dan lima band frekuensi. Pemutar musik tidak berubah tampilannya.
- **Bahasa Indonesia & Inggris:** Pilihan bahasa aplikasi di Pengaturan, tampilan utama diterjemahkan dan langsung berubah tanpa kehilangan data.
- **Bahasa Terjemahan Lirik:** Target bahasa terjemahan lirik dapat dipilih di Pengaturan dari banyak bahasa, termasuk opsi Mati untuk menyembunyikan tombol Terjemahkan.
- **Terjemahan Lirik:** Tombol Terjemahkan pada panel lirik menampilkan terjemahan di bawah baris asli. Terjemahan diambil dari internet dan hanya disimpan di cache, sapuan lirik per kata tetap berjalan seperti sebelumnya.


### v1.5.3 (Build 171)

- **Logo di Notifikasi:** Ikon notifikasi siaga dan selesai kini memakai huruf K logo Keepbox, menggantikan ikon lama, agar selaras dengan ikon aplikasi baru. Data dan pengaturan tetap utuh setelah update.

### v1.5.2 (Build 170)

- **Logo Baru Keepbox:** Ikon aplikasi kini memakai logo K kaca dua potongan melayang gradien cyan-oranye senja, menggantikan ikon lama. Data, pengaturan bot, katalog, Love, dan Folder Custom tetap utuh setelah update.

### v1.5.1 (Build 169)

- **Nama Baru: Keepbox:** Aplikasi yang sebelumnya bernama Telegram Auto Backup kini berganti nama menjadi Keepbox. Nama baru tampil di ikon/launcher, halaman Beranda, notifikasi siaga, serta judul pesan log, snapshot katalog, dan laporan diagnostik yang dikirim ke bot.
- **Data dan Pengaturan Tetap Sama:** Ini hanya perubahan nama tampilan. Akun bot, token, chat tujuan, katalog, antrean, Love, Folder Custom, dan seluruh pengaturan lama tetap utuh dan langsung terpakai setelah update, tanpa perlu mengatur ulang apa pun. Cara kerja backup otomatis ke Bot Telegram pribadi juga tidak berubah.

### v1.5.0 (Build 168)

- **Love di Koleksi:** Tombol love di dekat tombol tutup penampil foto, video, dan musik untuk menandai file favorit. Tab Love baru di Koleksi mengumpulkan semua file bertanda love agar cepat ditemukan.
- **Folder Custom (Album & Playlist):** Tab Folder baru untuk membuat folder dengan nama bebas, mengganti nama, dan menghapus folder saja tanpa menghapus file di dalamnya. Folder hanya pengelompokan di dalam aplikasi; file asli dan backup Telegram tidak dipindah atau diubah, dan satu file boleh masuk ke banyak folder.
- **Isi Folder dari Pilih Banyak:** Saat memilih banyak file, ikon folder di bar atas memasukkan semua file terpilih ke folder yang dipilih atau ke folder baru yang dibuat langsung dari situ. Menu tiap file juga bisa memasukkan file ke folder, menandai Love, dan mengeluarkan file dari folder yang sedang dibuka.
- **Putar Musik dari Folder:** Memutar musik dari dalam folder atau tab Love hanya mengantre musik di kelompok itu. Tab kategori Koleksi dapat digeser kanan-kiri bila tidak muat di layar.
- **Antrean Hantu Diperbaiki:** Hitungan antrean tidak lagi menampilkan file yang sebenarnya sudah gagal dan menunggu pemulihan, atau duplikat basi dari file yang sudah selesai ter-backup. File yang sumbernya ditolak izin folder kini berhenti dengan status gagal yang jelas dan bisa diulang manual setelah izin diperbaiki, bukan nyangkut di antrean tanpa akhir. Bila salinan file yang sama terbaca dari lokasi lain, backup dilanjutkan dari salinan itu.
- **Antrean Menunggu Kini Terlihat:** File yang menunggu giliran pemrosesan ulang kini benar-benar tampil di tab Antrean Menunggu di Aktivitas beserta alasannya, lengkap dengan tombol ulangi, jeda, dan batalkan. Sebelumnya file seperti itu terhitung sebagai antrean di Beranda dan status pemantauan, tetapi tersembunyi di kategori Gagal sehingga terlihat seperti antrean hantu. Hitungan antrean kini konsisten di Beranda, badge Aktivitas, dan status pemantauan.
- **Folder WhatsApp di Dalam DCIM:** Subfolder pantauan SAF yang ditolak izin baca (misalnya DCIM/WhatsApp) kini hanya dilewati, bukan menggagalkan seluruh pemindaian folder dan memunculkan error berulang. File yang tidak terbaca tidak lagi dimasukkan ke antrean, dan akan ditemukan lagi otomatis setelah izinnya beres.
- **Penanda Baris Chip Bisa Digeser:** Baris chip di Beranda, Aktivitas, dan Koleksi yang isinya melebihi lebar layar kini memudar halus di tepi yang masih punya isi, berupa kabut abu-abu lembut yang melarut perlahan tanpa garis potong, agar jelas baris itu bisa digeser kanan-kiri dan bukan kepotong. Tepi yang sudah mentok tidak menampilkan gradasi, dan chip di tepi tetap bisa diketuk.
- **Pengaturan Ringkas Berkelompok:** Halaman Pengaturan kini berupa daftar menu ringkas berkelompok (Bot Telegram; Backup & Jaringan; Penyimpanan & Tampilan) dengan ikon, nama, status singkat, dan panah. Ketuk kategori untuk membuka isinya; semua pengaturan lama tetap sama persis di dalam kategorinya, tombol kembali dan tombol Back Android kembali ke daftar menu, dan tombol Donasi tetap di bawah.

### v1.5.0-beta.3 (Build 167)

- **Antrean Menunggu Kini Terlihat:** File yang menunggu giliran pemrosesan ulang kini benar-benar tampil di tab Antrean Menunggu di Aktivitas beserta alasannya, lengkap dengan tombol ulangi, jeda, dan batalkan. Sebelumnya file seperti itu terhitung sebagai antrean di Beranda dan status pemantauan, tetapi tersembunyi di kategori Gagal sehingga terlihat seperti antrean hantu. Hitungan antrean kini konsisten di Beranda, badge Aktivitas, dan status pemantauan.
- **Gradasi Tepi Chip Lebih Lembut:** Penanda baris chip yang bisa digeser kini berupa kabut abu-abu halus yang melarut perlahan, bukan pita gelap bergaris potong lurus. Transisinya mulus di kedua ujung dan chip di tepi tetap bisa diketuk.

### v1.5.0-beta.2 (Build 166)

- **Antrean Hantu Diperbaiki:** Hitungan antrean tidak lagi menampilkan file yang sebenarnya sudah gagal dan menunggu pemulihan, atau duplikat basi dari file yang sudah selesai ter-backup. File yang sumbernya ditolak izin folder kini berhenti dengan status gagal yang jelas dan bisa diulang manual setelah izin diperbaiki, bukan nyangkut di antrean tanpa akhir. Bila salinan file yang sama terbaca dari lokasi lain, backup dilanjutkan dari salinan itu.
- **Folder WhatsApp di Dalam DCIM:** Subfolder pantauan SAF yang ditolak izin baca (misalnya DCIM/WhatsApp) kini hanya dilewati, bukan menggagalkan seluruh pemindaian folder dan memunculkan error berulang. File yang tidak terbaca tidak lagi dimasukkan ke antrean, dan akan ditemukan lagi otomatis setelah izinnya beres.
- **Penanda Baris Chip Bisa Digeser:** Baris chip di Beranda, Aktivitas, dan Koleksi yang isinya melebihi lebar layar kini memudar halus di tepi yang masih punya isi, agar jelas baris itu bisa digeser kanan-kiri dan bukan kepotong. Tepi yang sudah mentok tidak menampilkan gradasi, dan chip di tepi tetap bisa diketuk.
- **Pengaturan Ringkas Berkelompok:** Halaman Pengaturan kini berupa daftar menu ringkas berkelompok (Bot Telegram; Backup & Jaringan; Penyimpanan & Tampilan) dengan ikon, nama, status singkat, dan panah. Ketuk kategori untuk membuka isinya; semua pengaturan lama tetap sama persis di dalam kategorinya, tombol kembali dan tombol Back Android kembali ke daftar menu, dan tombol Donasi tetap di bawah.

### v1.5.0-beta.1 (Build 165)

- **Love di Koleksi:** Tombol love di dekat tombol tutup penampil foto, video, dan musik untuk menandai file favorit. Tab Love baru di Koleksi mengumpulkan semua file bertanda love agar cepat ditemukan.
- **Folder Custom (Album & Playlist):** Tab Folder baru untuk membuat folder dengan nama bebas, mengganti nama, dan menghapus folder saja tanpa menghapus file di dalamnya. Folder hanya pengelompokan di dalam aplikasi; file asli dan backup Telegram tidak dipindah atau diubah, dan satu file boleh masuk ke banyak folder.
- **Isi Folder dari Pilih Banyak:** Saat memilih banyak file, ikon folder di bar atas memasukkan semua file terpilih ke folder yang dipilih atau ke folder baru yang dibuat langsung dari situ. Menu tiap file juga bisa memasukkan file ke folder, menandai Love, dan mengeluarkan file dari folder yang sedang dibuka.
- **Putar Musik dari Folder:** Memutar musik dari dalam folder atau tab Love hanya mengantre musik di kelompok itu. Tab kategori Koleksi dapat digeser kanan-kiri bila tidak muat di layar.

### v1.4.3 (Build 164)

- **Scroll Catatan Popup Pembaruan:** Catatan rilis pada popup pembaruan kini tampil lengkap dan benar-benar dapat di-scroll sampai akhir di dalam area catatan bertinggi terbatas, dengan petunjuk geser bila masih ada isi di bawah. Sebelumnya catatan dipotong menjadi cuplikan pendek sehingga tidak ada yang dapat di-scroll dan sisa catatan tidak terbaca. Tombol Nanti dan Unduh tetap diam di bawah area catatan.

### v1.4.2 (Build 163)

- **Aplikasi Sistem di Teruskan Notifikasi:** Saklar "Tampilkan aplikasi sistem" kini benar-benar menampilkan aplikasi sistem, termasuk yang tidak memiliki ikon peluncur seperti SystemUI, telepon, dan SMS bawaan, dan status saklarnya tersimpan setelah keluar-masuk pengaturan.
- **Progress Bar Pemutar Mini:** Bilah progres pemutar musik mini di Beranda kini selalu terlihat dan bergerak mengikuti posisi lagu selama pemutaran.
- **Notifikasi Pemutar Musik:** Notifikasi kontrol musik kini dipulihkan otomatis bila sempat hilang, tetap tampil saat jeda, dan tombol lagu sebelumnya, putar/jeda, lagu berikutnya, serta hentikan dapat digunakan dari notifikasi.
- **Popup Pembaruan:** Catatan rilis pada popup pembaruan kini dapat di-scroll dan ditampilkan bersih tanpa tanda markdown mentah.
- **Donasi:** Bagian bawah Pengaturan kini memiliki tombol donasi minimalis di tengah (Sociabuzz dan kripto berlabel jaringan) dengan tulisan kecil © 2026 gfar dan by_gfar · dibuat dengan ❤️ di bawahnya.
- **MP3 Lawas/Rusak Ditoleransi:** File audio lawas yang header-nya mengklaim durasi jauh lebih panjang dari isi sebenarnya tidak lagi berhenti dalam diam. Durasi seekbar dibatasi estimasi yang masuk akal, error decoder/extractor di tengah lagu membuat pemutar lanjut ke lagu berikutnya, dan posisi yang terus maju melewati data terbuffer terakhir tanpa suara dikenali sebagai lagu selesai sehingga antrean lanjut sendiri. Intro pelan, jeda, dan streaming yang buffernya sedang mengejar tidak terpengaruh.

### v1.4.2-beta.4 (Build 162)

- **MP3 Lawas Tidak Lagi Jalan dalam Diam:** Pada file lawas yang isinya sudah habis tetapi header-nya mengklaim durasi lebih panjang, pemutar kini mengenali posisi yang terus maju melewati data terbuffer terakhir tanpa suara, lalu menganggap lagu selesai dan lanjut ke lagu berikutnya. Intro pelan, jeda, dan streaming yang buffernya sedang mengejar tidak terpengaruh.

### v1.4.2-beta.3 (Build 161)

- **MP3 Rusak/Terpotong Tidak Lagi Bisu:** File audio lawas yang header-nya mengklaim durasi jauh lebih panjang dari isi sebenarnya kini ditoleransi. Durasi seekbar dibatasi estimasi ukuran berkas dan bitrate, error decoder/extractor di tengah lagu membuat pemutar lanjut ke lagu berikutnya, dan akhir file prematur atau posisi membeku terdeteksi sehingga pemutaran tidak berhenti dalam diam.

### v1.4.2-beta.2 (Build 160)

- **Progress Bar Pemutar Mini:** Perbaikan akar masalah bilah progres pemutar musik mini di Beranda yang tidak bergerak; posisi lagu kini diperbarui berkala dengan benar selama pemutaran.
- **Notifikasi Pemutar Musik:** Notifikasi kontrol musik kini dipulihkan otomatis bila sempat hilang, tetap tampil saat jeda, dan tombol lagu sebelumnya, putar/jeda, lagu berikutnya, serta hentikan kembali dapat digunakan dari notifikasi.

### v1.4.2-beta.1 (Build 159)

- **Aplikasi Sistem di Teruskan Notifikasi:** Saklar "Tampilkan aplikasi sistem" kini benar-benar menampilkan aplikasi sistem, termasuk yang tidak memiliki ikon peluncur seperti SystemUI, telepon, dan SMS bawaan, dan status saklarnya tersimpan setelah keluar-masuk pengaturan.
- **Progress Bar Pemutar Mini:** Bilah progres pemutar musik mini di Beranda kini selalu terlihat dan bergerak mengikuti lagu.
- **Popup Pembaruan:** Catatan rilis pada popup pembaruan kini dapat di-scroll dan ditampilkan bersih tanpa tanda markdown mentah.
- **Donasi:** Bagian bawah Pengaturan kini memiliki tombol donasi minimalis (Sociabuzz dan kripto berlabel jaringan) dengan tulisan © 2026 gfar · by_gfar.

### v1.4.1 (Build 158)

- **Antrean Notifikasi Terkuras Sendiri:** Notifikasi dari aplikasi terpilih kini diteruskan langsung saat masuk, dengan worker expedited dan pemeriksaan berkala 15 menit sebagai jaring pengaman, sehingga antrean tidak lagi menunggu aplikasi dibuka atau diverifikasi manual.
- **Error Sementara Tidak Mengunci Bot:** Batas kirim Telegram (429), gangguan jaringan, dan error server tidak lagi menyetel Bot Notifikasi menjadi GAGAL atau menghentikan pengiriman. Hanya token atau tujuan yang benar-benar bermasalah yang menyetel status GAGAL.
- **Jeda Kirim dan Percobaan Ulang Terjadwal:** Pengiriman ke grup diberi jeda 3,1 detik dan ke chat pribadi 1,1 detik antar pesan. Saat kena batas kirim, seluruh antrean ditunda sesuai waktu tunggu Telegram tanpa menghabiskan jatah percobaan ulang; item yang gagal sementara dijadwalkan ulang dengan backoff tersimpan, dan log diagnostik mencatat jalannya pengurasan antrean.
- **Popup Pembaruan:** Aplikasi kini memeriksa rilis resmi terbaru maksimal sekali sehari saat dibuka dan menampilkan popup ringkas bila tersedia versi stabil yang lebih baru, lengkap dengan catatan rilis yang dapat di-scroll serta tombol Nanti dan Unduh. Versi beta tidak memicu popup, versi yang ditolak tidak ditawarkan lagi, dan tanpa pembaruan tidak ada popup.

### v1.4.1-beta.2 (Build 157)

- **Popup Pembaruan:** Aplikasi kini memeriksa rilis resmi terbaru maksimal sekali sehari saat dibuka dan menampilkan popup bila tersedia versi stabil yang lebih baru, lengkap dengan catatan rilis yang dapat di-scroll serta tombol Nanti dan Unduh. Versi beta tidak memicu popup, dan versi yang ditolak tidak ditawarkan lagi.
- **Antrean Notifikasi Terkuras Sendiri:** Notifikasi terpilih diteruskan langsung saat masuk, dengan worker expedited dan pemeriksaan berkala 15 menit sebagai jaring pengaman, sehingga antrean tidak lagi menunggu aplikasi dibuka.
- **Error Sementara Tidak Mengunci Bot:** Batas kirim Telegram (429), gangguan jaringan, dan error server tidak lagi menyetel Bot Notifikasi menjadi GAGAL. Pengiriman diberi jeda sesuai batas Telegram, dan item yang gagal sementara dijadwalkan ulang dengan backoff tersimpan.

### v1.4.1-beta.1 (Build 156)

- **Antrean Notifikasi Terkuras Sendiri:** Notifikasi terpilih kini diteruskan langsung saat masuk, dengan worker expedited dan pemeriksaan berkala 15 menit sebagai jaring pengaman, sehingga antrean tidak lagi menunggu aplikasi dibuka.
- **Error Sementara Tidak Mengunci Bot:** Batas kirim Telegram (429), gangguan jaringan, dan error server tidak lagi menyetel Bot Notifikasi menjadi GAGAL atau menghentikan pengiriman sampai verifikasi manual. Hanya token/tujuan yang benar-benar bermasalah yang menyetel status GAGAL.
- **Jeda Kirim Sesuai Batas Telegram:** Pengiriman ke grup diberi jeda 3,1 detik dan ke chat pribadi 1,1 detik antar pesan. Saat kena batas kirim, seluruh antrean ditunda sesuai waktu tunggu Telegram tanpa menghabiskan jatah percobaan ulang.
- **Percobaan Ulang Terjadwal:** Item yang gagal sementara dijadwalkan ulang dengan backoff tersimpan di database (migrasi database v5), dan log diagnostik kini mencatat mulai, selesai, tertunda, dan terhalangnya pengurasan antrean notifikasi.

### v1.4.0 (Build 155)

**Recovery Latar Belakang**
Backup otomatis tetap berjalan tanpa membuka aplikasi, termasuk setelah perangkat restart. Pemulihan kini memakai pemicu berlapis: media baru, pengisian daya, layar menyala, buka kunci, perubahan jaringan, dan notifikasi, dengan mode diam agar tidak boros baterai.

**Teruskan Notifikasi ke Telegram**
Fitur opsional baru untuk meneruskan notifikasi aplikasi terpilih ke Bot Notifikasi Telegram Anda sendiri, terpisah dari bot backup dan log. Isi notifikasi hanya dibaca untuk aplikasi yang Anda pilih, dan fitur ini mati secara bawaan.

**Deteksi Foto Cepat**
Foto kamera baru terdeteksi dan ter-backup dalam hitungan detik, dengan perlindungan agar file yang masih ditulis kamera tidak gagal diunggah.

**Scan Lebih Ringan**
Scan koleksi, folder terpantau, dan database dibuat jauh lebih ringan. Folder terpantau diperiksa berkala tanpa membebani latar belakang, dan file lama yang sudah ter-backup tidak dikirim ulang.

**Notifikasi Transfer**
Notifikasi transfer kini bersih setelah selesai, tombol jeda dan batal berfungsi, dan notifikasi siaga tidak lagi menumpuk.

**Stabilitas**
Perbaikan migrasi database, pengaman ANR saat aplikasi dibuka, log diagnostik latar belakang, dan pengurangan penggunaan memori.

### v1.3.11-beta.16 (Build 154)

- **Perbaikan Migrasi Database:** Indeks runtime lama kini dibuang sebelum validasi migrasi Room dan dibuat ulang setelah database terbuka, sehingga upgrade dari versi sebelumnya tidak lagi mengunci aplikasi saat dibuka.
- **Startup UI Terlebih Dahulu:** Mesin latar belakang dan pemindaian galeri ditunda sampai tampilan utama sempat muncul, pengawas ANR hanya aktif saat startup atau aplikasi di foreground, dan receiver serta pemicu bangun tidak lagi bekerja di utas utama.
- **Log Aktivitas Ringan:** Pembacaan ringkasan log dan ekspor log diagnostik kini berjalan di latar belakang agar membuka halaman Aktivitas tidak membebani tampilan.

### v1.3.11-beta.15 (Build 153)

- **Pengaman ANR:** Beban saat aplikasi dibuka kini ditunda dan diurutkan ulang: scan galeri penuh tidak lagi dipaksa pada resume pertama, kerja berat mesin latar belakang berjalan setelah tampilan muncul, log proses ditulis asinkron, dan aplikasi selalu mulai dari Beranda agar tidak memulihkan layar berat.
- **Deteksi Macet:** Pengawas utas utama mencatat ke log diagnostik bila tampilan macet lebih dari tiga detik beserta penanda waktu startup, sehingga penyebab ANR berikutnya dapat dibuktikan dari log.
- **Pemicu Screenshot:** Notifikasi screenshot dari sistem kini ikut memicu pemindaian backup tanpa dibaca isinya, dan alasan notifikasi yang dilewati dicatat di log.

### v1.3.11-beta.14 (Build 152)

- **Teruskan Notifikasi ke Telegram:** Fitur opsional baru meneruskan notifikasi hanya dari aplikasi yang dipilih pengguna ke Bot Notifikasi ketiga yang terpisah dari Backup Bot dan Logging Bot, dengan filter kata kunci, anti-duplikat, dan antrean yang dicoba ulang otomatis.
- **Pemicu dari Notifikasi:** Layanan akses notifikasi yang dijaga sistem ikut membangunkan pemindaian dan antrean backup saat notifikasi masuk, tanpa membaca isi notifikasi dari aplikasi yang tidak dipilih.
- **Privasi:** Fitur mati secara bawaan dengan daftar aplikasi kosong, isi notifikasi hanya dikirim ke bot Telegram pengguna sendiri, dan tersedia berhenti darurat serta penghapusan antrean.

### v1.3.11-beta.13 (Build 151)

- **Pemicu Mengisi Daya:** Colok charger kini benar-benar membangunkan aplikasi untuk memindai file baru dan melanjutkan antrean backup walau proses sedang mati, melalui job charging resmi sistem dan pendamping WorkManager; pengaturan "Hanya Saat Mengisi Daya" tetap menjadi gerbang upload saja.
- **Pemicu Layar dan Jaringan:** Layar menyala, perangkat dibuka kuncinya, dan jaringan yang kembali tersedia kini ikut memicu pemindaian dan antrean backup, melengkapi pemicu media dan buka kunci yang sudah ada.
- **Dedup Pemicu:** Semua pemicu bangun berbagi satu gerbang waktu agar pemicu yang datang berdekatan tidak mengulang pemindaian berat yang sama, sementara mode diam dan deteksi foto instan tetap dipertahankan.

### v1.3.11-beta.12 (Build 150)

- **Scan Koleksi Ringan:** Pemindaian Koleksi saat aplikasi dibuka kini dibatasi jumlah kandidatnya dan tidak lagi memeriksa ribuan file dari semua kategori sekaligus, sementara item terbaru tetap muncul melalui refresh targeted.
- **Memori Scan:** Ringkasan status backup kini dibaca per halaman dan dilepas setelah pemindaian selesai, sehingga proses siaga tidak lagi membawa seluruh tabel backup di RAM.
- **Cache Gambar:** Batas cache sampul dan konkurensi thumbnail diturunkan dan cache dibersihkan saat aplikasi ke latar belakang, agar memori proses siaga tetap kecil.

### v1.3.11-beta.11 (Build 149)

- **Mode Diam:** Jalur bangun latar belakang kini tunggal dan jauh lebih jarang, sehingga aplikasi tidak lagi membangunkan dirinya setiap lima belas menit dan memicu penghentian oleh penghemat baterai.
- **Notifikasi Siaga:** Kebangkitan tanpa file baru tidak lagi memposting ulang notifikasi atau menjalankan pemindaian berat; notifikasi hanya diperbarui bila hilang atau ada transfer.
- **Scan Ringan:** Pemindaian berkala dari semua jalur kini berbagi satu gerbang waktu dan pemindaian galeri penuh saat aplikasi dibuka dibatasi, sementara deteksi foto baru tetap instan.

### v1.3.11-beta.10 (Build 148)

- **Foto Kamera:** Foto baru kini ditunggu sampai ukurannya stabil sebelum masuk antrean dan ukuran file dicek ulang sebelum upload, sehingga foto kamera tidak lagi gagal karena file masih ditulis ulang saat terdeteksi.
- **Notifikasi Transfer:** Notifikasi upload dan unduh kini dibersihkan begitu proses selesai dan tombol Jeda/Batal kembali berfungsi, termasuk untuk unduhan pratinjau.
- **Keandalan Antrean:** File yang ukurannya berubah saat dibaca kini dijadwalkan ulang dengan ukuran terbaru tanpa menghabiskan batas percobaan.

### v1.3.11-beta.9 (Build 147)

- **Folder SAF:** Pemeriksaan folder terpantau di latar belakang kini paling sering sepuluh menit sekali dan pemindaian penuh paling sering sejam sekali, sehingga aplikasi tidak lagi memeriksa ribuan file setiap menit.
- **Efisiensi Latar Belakang:** Loop siaga kini bangun jauh lebih jarang, scan dan flush log tidak lagi berputar tanpa hasil, dan notifikasi yang isinya sama tidak lagi diposting ulang, sehingga aplikasi benar-benar diam saat tidak ada file baru.
- **Deteksi Media:** Foto, video, dan musik dari galeri tetap terdeteksi instan seperti sebelumnya, terpisah dari jadwal pemeriksaan folder SAF.

### v1.3.11-beta.8 (Build 146)

- **Dedup File Lama:** File lama yang sudah terbackup tidak lagi terkirim berulang; pengecekan isi file kini selalu berjalan untuk file kecil dan dedup mengenali konten identik dari hash-nya.
- **Status Backup:** Status selesai kini menetap permanen setelah file terkirim ke Telegram, sehingga aplikasi tidak lagi membaca file yang sama sebagai belum terbackup.
- **Scan Delta:** Checkpoint pemindaian kini maju per kategori, sehingga satu kategori besar tidak lagi menahan pemindaian kategori lain dan file lama tidak dipindai ulang terus-menerus.

### v1.3.11-beta.7 (Build 145)

- **Deteksi Foto Cepat:** Foto dan screenshot baru kini langsung masuk antrean melalui jalur targeted per file, tanpa scan penuh, sehingga backup mulai jauh lebih cepat dan beban latar belakang berkurang.
- **Scan Lebih Ringan:** Pemindaian berulang dari banyak pemicu digabungkan, query database dibatasi pada file yang berubah, dan pendaftaran jadwal tidak lagi berulang tanpa perlu.
- **Koleksi Responsif:** Screenshot baru dan perubahan status tampil lebih cepat melalui refresh targeted, dengan pemindaian penuh berjalan berkala di belakang.

### v1.3.11-beta.6 (Build 144)

- **Notifikasi Siaga:** Tabrakan ID notifikasi antara layanan siaga dan worker diperbaiki, sehingga notifikasi siaga tidak lagi hilang sendiri.
- **Pemulihan Latar Belakang:** Pemicu foto dan folder terpantau kini terpasang bergantian sebagai jalur bangun cadangan, watchdog dipersingkat menjadi 15 menit, dan jadwal diperbaiki ulang setiap rilis.
- **Log Diagnostik:** Aktivitas latar belakang kini terekam dalam log persisten yang dapat dibagikan dari tab Diagnostik untuk menelusuri penyebab backup diam.

### v1.3.11-beta.5 (Build 143)

- **Recovery Latar Belakang:** Job pemulihan native dan pemicu media kembali aktif sebagai jalur independen dari WorkManager, dan Mode Siaga 24/7 kini menyala kembali setelah perangkat restart tanpa membuka aplikasi.
- **Pemicu Foto Berulang:** Pemicu media kini terpasang kembali setelah setiap foto, sehingga backup berikutnya tidak tertunda.
- **Keandalan Antrean:** Foto berbeda bernama sama tidak lagi terhapus dari antrean, dan upload yang gagal dicoba kembali secara berkala.

### v1.3.11-beta.4 (Build 142)

- **Recovery Latar Belakang:** Penanganan pemulihan native diperbarui agar jadwal recovery tidak bertabrakan dan backup otomatis tetap berjalan tanpa membuka aplikasi.
- **Efisiensi Sumber Daya:** Aliran data antarmuka dioptimalkan agar aplikasi lebih ringan saat berjalan di latar belakang.

### v1.3.11-beta.3 (Build 141)

- **Mode Siaga 24/7:** Layanan latar belakang kini dapat menjaga pemantauan file baru tetap aktif secara berkelanjutan dengan notifikasi siaga, agar backup otomatis tidak berhenti saat aplikasi tidak dibuka.
- **Optimasi Baterai:** Penanganan pengecualian optimasi baterai diperbaiki dan dilengkapi pengingat di aplikasi, sehingga sistem lebih jarang membekukan proses backup.

### v1.3.11-beta.2 (Build 140)

- **Notifikasi Backup & Auto-Recovery Latar Belakang:** Memisahkan saluran notifikasi selesai (`IMPORTANCE_DEFAULT`) agar status "Transfer Selesai" tidak tersembunyi di laci senyap atau terhapus otomatis saat membuka aplikasi, serta membuat notifikasi Auto-Recovery dan catch-up latar belakang tetap tampil sampai ditindaklanjuti pengguna (bukan hilang senyap dalam 8 detik).
- **Unggahan Langsung Pemicu Kamera & Progres Real-Time:** `MediaContentTriggerWorker` kini mengunggah foto/video baru secara langsung saat kondisi jaringan mengizinkan tanpa menunda ke worker kedua, memperluas pemantauan ulang penulisan lambat `IS_PENDING=1` kamera hingga ~109 detik, serta menyiarkan progres transfer langsung dari worker latar belakang.
- **Deteksi Izin Notifikasi Android 13+:** Menampilkan peringatan & tombol izin cepat di Beranda apabila izin `POST_NOTIFICATIONS` belum diberikan, serta menjaga jadwal `WORK_MEDIA_EVENT` dan pemulihan saat proses mati atau perangkat terkunci (`Direct Boot`).

### v1.3.11-beta.1 (Build 139)

Beta: pemulihan perilaku recovery latar belakang berdasarkan source lama, agar backup otomatis aktif kembali setelah perangkat restart tanpa membuka aplikasi.

### v1.3.10 (Build 138)

Perbaikan recovery latar belakang yang berhenti setelah aplikasi dihentikan sistem, sehingga backup otomatis tetap berjalan tanpa membuka aplikasi.

### v1.3.9 (Build 137)

pengoptimalan kerja latar belakang aja.
sitem recovery nya di perbaiki.
sama media detektor ny

### v1.3.8 (Build 136)

Ringkasan Penyebab Akar Masalah
- Unduhan penuh yang boros kuota & batas ukuran/part.
- Pemblokiran oleh upload latar belakang.
- Ekstraksi metadata & artwork musik/EXIF tidak lengkap.
- Tidak ada pembatalan bersih saat scroll & proteksi retry.

- **Sinkronisasi Bar Progres Abu-abu (Buffer):** Kalibrasi progres buffer kini memakai interpolasi waktu antar keyframe (tanpa memotong mundur 256 KiB secara artifisial), menulis potongan unduhan bertahap setiap 32 KiB langsung ke disk agar bar naik mulus, serta menyatukan posisi buffer ExoPlayer dan posisi putar aktif sehingga bar abu-abu tidak lagi berada di belakang titik pemutaran saat video atau musik sedang diputar.
- **Mengurangi Lag/Patah-patah di Awal Streaming:** Ambang batas buffer awal dan rebuffer ExoPlayer dinaikkan (2,5 detik untuk video, 1,5 detik untuk musik) dan jumlah koneksi unduhan paralel dibatasi agar unduhan awal tidak berebut bandwidth pada koneksi seluler sebelum buffer siap.
- **Pratinjau Foto, Video & Musik (InAppMediaPreviewDialog):** Dialog pemutar kini menggambar latar belakang penuh hingga ke tepi layar (edge-to-edge) dengan bilah sistem transparan dan kontras ikon otomatis sesuai tema, sementara seluruh tombol aksi bawah (Unduh Asli, App Lain, detail, dan hapus) memakai WindowInsets.safeDrawing sehingga tidak lagi terpotong atau tertutup oleh bilah navigasi 3 tombol.
- **Daftar & Navigasi Utama:** Tinggi bilah navigasi bawah, mini-player musik, scrollbar koleksi, dan jarak bawah seluruh daftar pada tab Beranda, Koleksi, Aktivitas, dan Pengaturan kini mengikuti innerPadding serta WindowInsets aktual perangkat agar bagian paling bawah layar tetap bersih dan mudah dijangkau di perangkat navigasi tombol maupun gestur.

### v1.3.7 (Build 135)
- **Streaming Pratinjau Vidio Instan:** Mengambil chunk ujung berkas secara paralel agar atom `moov` MP4 terbaca lebih cepat sebelum unduhan penuh, mendukung prioritas seek byte-range, serta menampilkan progres buffering asli (`%` & MB) menggantikan angka detik simulasi.
- **Pembeda Buffering Awal vs Pemutaran Berjalan:** Kartu status buffering hanya tampil saat pemutaran belum dimulai; jika vidio macet di tengah akibat koneksi lambat, hanya tampil *spinner* polos.
- **Deteksi Cepat *Hanya Cloud* di Koleksi:** Memuat cache status lokal saat startup dan memverifikasi status file lokal secara massal tanpa tertahan pemindaian galeri, dengan warna badge biru-cyan agar kontras dari centang hijau.

### v1.3.6 (Build 134)
- **Perbaikan Audio `.m4a` (ALAC & AAC):** Menambahkan decoder audio perangkat lunak FFmpeg (`FfmpegAudioRenderer`) di atas decoder MediaCodec untuk memastikan audio `.m4a`, `.flac`, `.mp3`, `.opus`, dan `.vorbis` ter-decode bersih ke PCM 16-bit tanpa distorsi atau noise keras.
- **Kestabilan Pemutar & Video:** Pemutaran video tetap menggunakan decoder hardware (`MediaCodecVideoRenderer`), pemutar musik latar belakang dan kartu SD (MicroSD) tetap berjalan normal.

### v1.3.5 (Build 133)
- **Dukungan Kartu SD (MicroSD):** File lokal dari kartu SD yang berstatus Lokal + Cloud kini langsung diputar dari penyimpanan lokal tanpa mengunduh ulang.
- **Optimasi Performa Navigasi:** Perpindahan antar tab utama (`Beranda`, `Koleksi`, `Aktivitas`, `Pengaturan`) dibuat instan tanpa blocking di main thread.
- **Penyempurnaan UI Pemutar Musik:** Penyesuaian warna adaptif cover album di tema terang & gelap, tombol lirik yang lebih proporsional, serta label tombol unduh yang utuh.
