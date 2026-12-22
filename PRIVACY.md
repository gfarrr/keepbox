# Kebijakan Privasi Keepbox

**Terakhir diperbarui:** 22 Desember 2026
**Berlaku sejak:** 22 Desember 2026
**Pengembang:** gfarrr (pengembang independen)
**Kontak:** [GitHub Issues](https://github.com/gfarrr/keepbox/issues) · [Kanal Telegram Resmi](https://t.me/keepbox_official) · [Website](https://gfarrr.github.io/keepbox-website/)

---

## 1. Pendahuluan

Selamat datang di Keepbox. Kebijakan Privasi ini menjelaskan bagaimana aplikasi Keepbox ("Aplikasi", "kami") memproses informasi ketika Anda menggunakan Aplikasi untuk mencadangkan foto, video, musik, dan file ke bot Telegram milik Anda sendiri.

Keepbox dirancang dengan prinsip **privasi sejak awal (privacy by design)**: Aplikasi tidak memiliki server sendiri, tidak mengharuskan pembuatan akun, tidak menampilkan iklan, dan tidak menggunakan pelacak (tracker) atau layanan analitik pihak ketiga. Data Anda berpindah langsung dari perangkat Anda ke layanan yang Anda pilih sendiri, terutama Telegram.

Dengan menggunakan Keepbox, Anda menyetujui pemrosesan informasi sebagaimana dijelaskan dalam Kebijakan Privasi ini. Jika Anda tidak menyetujui, mohon untuk tidak menggunakan Aplikasi.

## 2. Definisi

- **"Anda" / "Pengguna"** adalah individu yang menginstal dan menggunakan Keepbox.
- **"Bot Telegram"** adalah bot yang Anda buat dan kelola sendiri melalui BotFather, beserta chat atau grup tujuan yang Anda tentukan.
- **"Data Pengguna"** adalah file, media, token, pengaturan, dan informasi lain yang diproses Aplikasi di perangkat Anda.
- **"Layanan Pihak Ketiga"** adalah layanan eksternal yang berinteraksi dengan Aplikasi atas pilihan Anda, termasuk Telegram, GitHub, MyMemory, dan penyedia AI yang Anda atur sendiri.

## 3. Informasi yang Kami Proses

### 3.1 File dan media yang Anda cadangkan
Keepbox membaca foto, video, dan musik dari penyimpanan perangkat Anda berdasarkan izin yang Anda berikan, serta file atau folder lain yang secara eksplisit Anda pilih melalui pemilih file sistem atau Storage Access Framework (SAF). File tersebut dikirim melalui API resmi Telegram ke bot dan chat tujuan yang Anda tentukan.

**Penting:** isi file tidak dienkripsi tambahan oleh Keepbox sebelum dikirim ke Telegram. Keamanan file Anda bergantung pada keamanan akun Telegram Anda dan sifat chat tujuan. Kami sangat menyarankan penggunaan chat pribadi atau grup privat yang hanya dapat diakses oleh Anda.

### 3.2 Token bot dan kredensial
Token bot Telegram Anda, serta kunci API penyedia AI apabila Anda mengisinya untuk fitur terjemahan lirik, disimpan secara lokal di perangkat Anda dalam keadaan terenkripsi menggunakan AES-256-GCM dengan Android Keystore. Kredensial tersebut:
- tidak pernah dikirim kepada pengembang;
- hanya digunakan untuk berkomunikasi dengan API Telegram atau penyedia AI pilihan Anda;
- untuk kunci API, hanya dikirim melalui header permintaan ke alamat penyedia yang Anda atur.

### 3.3 Pengaturan dan data lokal
Pengaturan aplikasi, indeks file yang telah dicadangkan, riwayat transfer, log aktivitas, dan diagnostik disimpan secara lokal di perangkat Anda. Data ini digunakan agar Aplikasi dapat bekerja, misalnya menghindari pencadangan ulang file yang sama dan menampilkan status backup. Anda dapat menghapus data lokal ini dengan menghapus data aplikasi atau meng-uninstall Aplikasi.

### 3.4 Notifikasi (opsional)
Fitur penerusan notifikasi bersifat **opsional dan nonaktif secara bawaan**. Fitur ini hanya bekerja apabila Anda mengaktifkannya secara sadar, memberikan akses notifikasi Android, dan memilih aplikasi tertentu. Dalam keadaan aktif, hanya notifikasi dari aplikasi yang Anda pilih yang diteruskan ke bot Telegram ketiga yang Anda tentukan. Apabila fitur ini nonaktif, Keepbox tidak membaca isi notifikasi Anda.

### 3.5 Terjemahan lirik (opsional)
Apabila Anda menggunakan fitur terjemahan lirik, teks lirik yang Anda pilih akan dikirim ke layanan penerjemah untuk diproses:
- **MyMemory** sebagai layanan bawaan gratis; atau
- **penyedia AI pilihan Anda sendiri** (misalnya Google Gemini atau layanan kompatibel OpenAI) apabila Anda mengaturnya dengan kunci API Anda sendiri.

Hasil terjemahan dapat disimpan dalam cache lokal di perangkat Anda. Mohon jangan menerjemahkan teks yang bersifat rahasia atau sensitif.

### 3.6 Pemeriksaan pembaruan
Keepbox dapat memeriksa ketersediaan versi terbaru melalui GitHub ketika Aplikasi dibuka. Permintaan ini hanya mengambil informasi rilis publik. Seperti permintaan internet pada umumnya, GitHub dapat menerima alamat IP dan informasi teknis koneksi Anda sesuai kebijakan privasi GitHub.

### 3.7 Informasi yang tidak kami kumpulkan
Kami tidak mengumpulkan nama, alamat email, nomor telepon, lokasi, kontak, pengenal iklan, atau data analitik penggunaan. Kami tidak membuat profil pengguna dan tidak menjual data pengguna kepada pihak mana pun.

## 4. Dasar dan Tujuan Pemrosesan

Informasi diproses hanya untuk tujuan berikut:
1. menjalankan fungsi pencadangan dan pemulihan file yang Anda minta;
2. menjaga keamanan kredensial Anda di perangkat;
3. menampilkan status, riwayat, dan diagnostik backup;
4. meneruskan notifikasi apabila Anda mengaktifkan fiturnya;
5. menerjemahkan lirik apabila Anda menggunakan fiturnya;
6. memeriksa dan menyediakan pembaruan Aplikasi.

## 5. Izin Aplikasi

Keepbox dapat meminta izin Android berikut, sesuai fitur yang Anda gunakan:
- **Media (foto, video, audio):** untuk menemukan dan mencadangkan media Anda.
- **Penyimpanan / folder pilihan (SAF):** hanya untuk folder yang Anda izinkan secara eksplisit.
- **Internet dan status jaringan:** untuk mengirim file ke Telegram dan memeriksa pembaruan.
- **Notifikasi dan layanan latar belakang (foreground service):** agar backup otomatis tetap berjalan dan statusnya terlihat.
- **Akses notifikasi:** hanya apabila Anda mengaktifkan penerusan notifikasi.
- **Mulai saat perangkat menyala (boot):** agar pemantauan backup dapat pulih setelah restart, sesuai batasan Android.

Anda dapat mencabut izin kapan saja melalui pengaturan Android. Pencabutan izin dapat membuat sebagian fitur berhenti bekerja.

## 6. Berbagi Informasi dengan Pihak Ketiga

Kami tidak membagikan Data Pengguna kepada pihak ketiga untuk tujuan pemasaran. Data Anda hanya berinteraksi dengan Layanan Pihak Ketiga berikut atas pilihan dan pengaturan Anda sendiri:

| Layanan | Tujuan | Data yang terlibat |
|---|---|---|
| Telegram | Pencadangan file dan penerusan notifikasi | File yang Anda cadangkan, isi notifikasi dari aplikasi pilihan Anda |
| GitHub | Pemeriksaan pembaruan dan unduhan APK | Permintaan jaringan standar |
| MyMemory | Terjemahan lirik bawaan | Teks lirik yang Anda terjemahkan |
| Penyedia AI pilihan Anda | Terjemahan lirik AI | Teks lirik dan kunci API Anda |

Penggunaan layanan tersebut tunduk pada kebijakan privasi masing-masing penyedia. Kami menyarankan Anda membaca kebijakan tersebut.

## 7. Penyimpanan dan Retensi Data

- Data lokal (pengaturan, indeks, riwayat, cache) tersimpan di perangkat Anda sampai Anda menghapusnya atau meng-uninstall Aplikasi.
- File yang telah terkirim ke Telegram tersimpan sesuai kebijakan dan pengaturan akun Telegram Anda. Pengembang tidak memiliki akses untuk menghapusnya.
- Cache terjemahan lirik tersimpan lokal dan dapat terhapus ketika cache Aplikasi dibersihkan.

## 8. Keamanan

Kami menerapkan langkah keamanan yang wajar, antara lain enkripsi kredensial dengan Android Keystore, komunikasi melalui koneksi terenkripsi (HTTPS) ke API Telegram dan layanan lain, serta prinsip izin seminimal mungkin. Namun, tidak ada metode penyimpanan atau transmisi elektronik yang sepenuhnya aman. Anda bertanggung jawab menjaga keamanan perangkat, akun Telegram, token bot, dan kunci API Anda. Jangan membagikan token bot kepada siapa pun.

## 9. Hak Anda

Karena data Anda berada di perangkat dan akun Anda sendiri, Anda memiliki kendali penuh untuk:
- mengakses dan mengubah pengaturan serta kredensial di dalam Aplikasi;
- menghentikan backup otomatis kapan saja;
- mencabut izin Android;
- menghapus data lokal Aplikasi;
- menghapus file dari chat Telegram Anda;
- meng-uninstall Aplikasi.

Apabila Anda memiliki pertanyaan mengenai hak privasi Anda, silakan hubungi kami melalui kontak di bagian akhir dokumen ini.

## 10. Privasi Anak

Keepbox tidak ditujukan untuk anak berusia di bawah 13 tahun. Kami tidak dengan sengaja mengumpulkan informasi pribadi dari anak. Apabila Anda adalah orang tua atau wali dan mengetahui anak Anda menggunakan Aplikasi dengan cara yang mengkhawatirkan, silakan hubungi kami.

## 11. Transfer Data Internasional

Telegram, GitHub, MyMemory, dan penyedia AI dapat memproses data di server yang berada di berbagai negara. Dengan menggunakan fitur terkait, Anda memahami bahwa data Anda dapat ditransfer dan diproses di luar negara tempat tinggal Anda sesuai kebijakan penyedia layanan tersebut.

## 12. Tautan ke Situs Lain

Website dan Aplikasi dapat memuat tautan ke situs pihak ketiga. Kami tidak bertanggung jawab atas isi maupun praktik privasi situs tersebut.

## 13. Perubahan Kebijakan Privasi

Kami dapat memperbarui Kebijakan Privasi ini dari waktu ke waktu, misalnya ketika fitur baru ditambahkan. Versi terbaru akan selalu diterbitkan di repositori GitHub dan website Keepbox dengan tanggal pembaruan yang jelas. Penggunaan Aplikasi secara berkelanjutan setelah perubahan diterbitkan dianggap sebagai persetujuan Anda terhadap kebijakan yang diperbarui.

## 14. Hubungi Kami

Pertanyaan, masukan, atau permintaan terkait privasi dapat disampaikan melalui:
- GitHub Issues: https://github.com/gfarrr/keepbox/issues
- Kanal Telegram resmi: https://t.me/keepbox_official
- Website: https://gfarrr.github.io/keepbox-website/

---

# Ketentuan Penggunaan (Terms of Service)

**Terakhir diperbarui:** 22 Desember 2026

## 1. Penerimaan Ketentuan

Dengan mengunduh, menginstal, atau menggunakan Keepbox, Anda menyetujui Ketentuan Penggunaan ini beserta Kebijakan Privasi di atas. Apabila Anda tidak menyetujui, mohon untuk tidak menggunakan Aplikasi.

## 2. Lisensi Penggunaan

Keepbox adalah perangkat lunak gratis dan open source. Anda diberikan hak untuk menggunakan Aplikasi untuk keperluan pribadi maupun komersial yang sah, sesuai lisensi kode sumber yang tercantum di repositori GitHub Keepbox. Ketentuan lisensi tersebut berlaku atas kode sumber Aplikasi.

## 3. Tanggung Jawab Pengguna

Anda bertanggung jawab penuh atas:
1. bot Telegram, chat tujuan, dan kredensial yang Anda gunakan;
2. file yang Anda cadangkan, termasuk memastikan Anda berhak mencadangkan dan menyimpannya;
3. keamanan perangkat dan akun Telegram Anda;
4. kepatuhan terhadap hukum yang berlaku serta ketentuan layanan Telegram dan layanan pihak ketiga lain yang Anda gunakan.

Anda dilarang menggunakan Keepbox untuk aktivitas melanggar hukum, melanggar hak pihak lain, menyebarkan malware, atau membebani layanan pihak ketiga secara tidak wajar.

## 4. Ketersediaan dan Perubahan Layanan

Aplikasi disediakan secara gratis oleh pengembang independen. Kami dapat mengubah, menambah, atau menghentikan fitur kapan saja tanpa pemberitahuan sebelumnya. Fungsi Aplikasi juga bergantung pada layanan pihak ketiga seperti Telegram dan GitHub, yang ketersediaannya berada di luar kendali kami.

## 5. Penafian Jaminan (Disclaimer)

APLIKASI DISEDIAKAN "SEBAGAIMANA ADANYA" ("AS IS") DAN "SEBAGAIMANA TERSEDIA" ("AS AVAILABLE"), TANPA JAMINAN APA PUN, BAIK TERSURAT MAUPUN TERSIRAT, TERMASUK JAMINAN KESESUAIAN UNTUK TUJUAN TERTENTU, KEANDALAN BACKUP, MAUPUN BEBAS DARI KESALAHAN. Kami tidak menjamin bahwa setiap file akan selalu berhasil dicadangkan atau dipulihkan.

**Saran penting:** jangan jadikan Keepbox satu-satunya salinan file penting Anda. Simpan pula salinan cadangan lain yang aman.

## 6. Batasan Tanggung Jawab

Sejauh diizinkan oleh hukum yang berlaku, pengembang tidak bertanggung jawab atas kerugian langsung maupun tidak langsung yang timbul dari penggunaan atau ketidakmampuan menggunakan Aplikasi, termasuk kehilangan data, kegagalan backup, kebocoran kredensial akibat kelalaian pengguna, gangguan layanan pihak ketiga, atau kerusakan perangkat.

## 7. Kekayaan Intelektual

Nama "Keepbox", logo, dan materi visual Aplikasi adalah milik pengembang, kecuali dinyatakan lain. Telegram adalah merek dagang dari pemiliknya masing-masing; Keepbox adalah aplikasi independen dan tidak berafiliasi, didukung, atau disponsori oleh Telegram.

## 8. Penghentian

Anda dapat berhenti menggunakan Aplikasi kapan saja dengan meng-uninstall-nya. Ketentuan mengenai penafian jaminan, batasan tanggung jawab, dan kekayaan intelektual tetap berlaku setelah penghentian.

## 9. Hukum yang Berlaku

Ketentuan ini diatur oleh dan ditafsirkan sesuai hukum Republik Indonesia. Sengketa yang timbul akan diupayakan diselesaikan secara musyawarah terlebih dahulu.

## 10. Perubahan Ketentuan

Kami dapat memperbarui Ketentuan Penggunaan ini dari waktu ke waktu. Versi terbaru diterbitkan di repositori GitHub dan website Keepbox. Penggunaan Aplikasi secara berkelanjutan setelah perubahan dianggap sebagai persetujuan Anda.

## 11. Kontak

Pertanyaan mengenai ketentuan ini dapat disampaikan melalui GitHub Issues atau kanal Telegram resmi Keepbox sebagaimana tercantum pada bagian kontak Kebijakan Privasi.
