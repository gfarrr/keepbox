# Kebijakan Privasi Keepbox

Terakhir diperbarui: 25 Desember 2026

Keepbox adalah aplikasi Android gratis dan open source untuk mencadangkan foto, video, musik, dan file ke bot Telegram milik pengguna sendiri. Aplikasi ini dibuat oleh pengembang independen (gfarrr).

## Ringkasan singkat

- Keepbox **tidak punya server sendiri**. Pengembang tidak menerima, menyimpan, atau melihat file, foto, video, musik, maupun isi chat kamu.
- File yang kamu cadangkan dikirim langsung dari HP kamu ke **bot dan chat Telegram yang kamu atur sendiri**.
- Tidak ada akun Keepbox, tidak ada iklan, tidak ada pelacak (tracker), dan tidak ada analitik pihak ketiga di dalam aplikasi.

## Data yang diproses aplikasi

### File dan media
Keepbox membaca foto, video, dan musik dari galeri HP kamu (dengan izin yang kamu berikan) untuk dicadangkan. File lain hanya dicadangkan jika kamu memilihnya sendiri lewat pemilih file atau folder yang kamu izinkan (SAF). File dikirim ke Telegram melalui API resmi Telegram, ke chat yang kamu tentukan. Isi file tidak dienkripsi tambahan oleh Keepbox sebelum dikirim, jadi perlakukan chat tujuan seperti tempat penyimpanan pribadimu: gunakan chat pribadi atau grup privat yang hanya kamu yang bisa mengaksesnya.

### Token bot dan pengaturan
Token bot Telegram dan kunci API (jika kamu mengisi untuk terjemahan lirik AI) disimpan **terenkripsi di HP kamu** (AES-256-GCM dengan Android Keystore) dan tidak pernah dikirim ke pengembang. Token hanya dipakai untuk berkomunikasi dengan API Telegram. Kunci API hanya dikirim ke penyedia AI yang kamu pilih sendiri, melalui header permintaan.

### File Tersembunyi dan PIN (opsional)
Fitur File Tersembunyi hanya menyembunyikan file dari tampilan Koleksi, pencarian, dan hitungan di dalam Keepbox. Ini **bukan enkripsi** dan bukan brankas file: file tetap terlihat di galeri HP kamu dan di chat Telegram tujuan backup, dan auto-backup file tersebut tetap berjalan seperti biasa. Nama file tersembunyi diganti nama generik pada notifikasi transfer dan log baru, tetapi log lama sebelum file disembunyikan tidak dapat ditarik kembali.

PIN File Tersembunyi bersifat opsional. PIN tidak pernah disimpan dalam bentuk teks biasa: yang disimpan hanya hasil hash PBKDF2-HmacSHA256 dengan salt acak, di dalam vault terenkripsi yang sama dengan token bot (AES-256-GCM, Android Keystore). PIN tidak pernah diekspor — tidak masuk file indeks JSON, snapshot otomatis, maupun log — sehingga perangkat hasil pemulihan selalu mulai tanpa PIN sampai kamu membuat PIN baru di sana.

Jika kamu lupa PIN, aplikasi membuat kode pemulihan acak 6 digit yang berlaku 10 menit dan hanya bisa dipakai sekali, lalu mengirimnya lewat bot backup kamu ke chat tujuan yang sudah terverifikasi. Kode asli tidak disimpan di aplikasi, hanya hash-nya. **Peringatan:** jika chat tujuan backup kamu adalah grup, semua anggota grup dapat membaca kode pemulihan itu. Gunakan chat pribadi atau grup yang benar-benar hanya kamu yang mengaksesnya.

File indeks JSON (ekspor manual maupun snapshot otomatis) memuat daftar file tersembunyi beserta nama filenya, agar status tersembunyi ikut terbawa saat pemulihan. Jangan bagikan file indeks ekspor kepada orang lain jika kamu tidak ingin nama file tersembunyi terbaca.

### Notifikasi (opsional, mati secara bawaan)
Fitur penerusan notifikasi hanya aktif jika kamu menyalakannya sendiri dan memilih aplikasi tertentu. Hanya notifikasi dari aplikasi yang kamu pilih yang diteruskan ke bot Telegram ketigamu. Jika fitur ini mati, Keepbox tidak membaca isi notifikasi apa pun.

### Terjemahan lirik (opsional)
Jika kamu memakai terjemahan lirik, teks lirik dikirim ke layanan penerjemah: MyMemory (bawaan, gratis) atau penyedia AI pilihanmu sendiri jika kamu mengaturnya. Jangan gunakan fitur ini untuk teks yang bersifat rahasia.

### Pemeriksaan pembaruan
Keepbox memeriksa versi terbaru ke GitHub saat aplikasi dibuka. Permintaan ini hanya mengambil informasi rilis publik dan tidak mengirim data pribadi.

## Izin aplikasi

Keepbox meminta izin seperlunya, antara lain: akses media (foto/video/audio), notifikasi, internet, dan menjalankan layanan latar belakang agar backup otomatis tetap berjalan. Semua izin bisa kamu cabut kapan saja lewat pengaturan Android, meskipun sebagian fitur akan berhenti bekerja.

## Pihak ketiga

Data kamu hanya berhubungan dengan layanan yang kamu pilih sendiri:
- **Telegram** — tujuan backup, penerusan notifikasi, dan pengiriman kode pemulihan PIN, tunduk pada kebijakan privasi Telegram.
- **MyMemory / penyedia AI pilihanmu** — hanya untuk teks lirik yang kamu terjemahkan.
- **GitHub** — pemeriksaan pembaruan dan unduhan APK.

Pengembang tidak menjual atau membagikan data pengguna ke pihak mana pun, karena pengembang memang tidak menerima data tersebut.

## Anak-anak

Keepbox tidak ditujukan untuk anak di bawah 13 tahun dan tidak mengumpulkan data anak secara sengaja.

## Perubahan kebijakan

Jika kebijakan ini berubah, versi terbaru akan diterbitkan di repositori GitHub dan website Keepbox dengan tanggal pembaruan yang baru.

## Kontak

Pertanyaan soal privasi bisa disampaikan lewat [GitHub Issues](https://github.com/gfarrr/keepbox/issues) atau kanal Telegram resmi [Keepbox Official](https://t.me/keepbox_official).

---

# Ketentuan Penggunaan (Terms)

- Keepbox disediakan **apa adanya** ("as is"), gratis, tanpa jaminan apa pun. Gunakan dengan risiko sendiri.
- Kamu bertanggung jawab atas bot, chat tujuan, dan file yang kamu cadangkan, termasuk memastikan chat tujuan aman dan hanya kamu yang mengaksesnya.
- Pengembang tidak bertanggung jawab atas kehilangan data, kegagalan backup, atau penyalahgunaan token oleh pihak lain.
- Tetap cadangkan file pentingmu di tempat lain juga. Keepbox membantu, tapi bukan satu-satunya salinan yang bijak.
- Kode sumber Keepbox tersedia di GitHub dan tunduk pada lisensi yang tercantum di repositori.
