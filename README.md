# Keepbox

<p align="center">
  <img src="screenshots/banner-keepbox.jpg" width="100%" alt="Keepbox — backup file ke bot Telegram kamu sendiri" />
</p>

halo, aku Far. ini Keepbox, app buat backup file aku sendiri ke bot telegram punyaku sendiri.

100% free, data di tangan sendiri. tidak ada server, tidak ada langganan, tidak ada akun yang harus dibuat di tempatku. file kamu dikirim ke bot telegram kamu, ke chat kamu sendiri. aku nggak pegang data siapa-siapa.

awalnya app ini kubuat karena aku pengen backup foto & file jalan sendiri di latar belakang, kayak cloud drive, tapi tanpa bayar langganan. lama-lama fiturnya nambah sendiri wkwk.

## download

ambil versi resmi terbaru di sini (sekarang **v2.1.5** ya). website-nya juga ada di https://keepbox-gfar.vercel.app/ kalau mau lihat-lihat dulu:

**[download Keepbox (releases)](https://github.com/gfarrr/keepbox/releases/latest)**

install apk-nya seperti biasa. habis install atau update, buka app-nya sekali dulu ya, biar backup latar belakangnya bisa jalan sendiri setelahnya.

## yang baru di v2.1.5

- **PIN dan kode telegram jadi kotak kaca** — kotaknya ngikutin panjang PIN kamu (4/5/6), kode telegram selalu 6 kotak. digit masuk ada pop-nya, kotak aktif nyala warna tema, lengkap langsung diperiksa: benar melebur jadi centang hijau, salah goyang merah terus kosong lagi. keamanannya tetap sama persis, cuma ganti pakaian.
- **tombol terasa hidup** — tombol utama, chip, tab segmen, dan kartu menyusut dikit + glow warna tema pas ditekan, baliknya spring halus. knob switch meregang pas meluncur, hati Love pop, play/pause morph. mode performa tetap ringan tanpa glow.
- **pilih per tanggal di Koleksi** — di mode Pilih Banyak tiap tanggal ada bulatan kecil di samping jumlah item: sekali ketuk semua file tanggal itu kepilih, ketuk lagi batal, tanggal lain nggak ikut.
- **sembunyikan banyak file sekali jalan** — tombol Pilih Semua diganti mata tertutup buat masukin semua yang kepilih ke File Tersembunyi, termasuk yang belum ter-backup, lengkap sama tombol Urungkan. lagu yang lagi diputar/antre nggak ikut kesembunyi.
- unduh asli pintar, widget, apk 41,4 MB, dan kawan-kawannya dari v2.1.2 di bawah ini tetap ada.

## yang baru di v2.1.2

- **unduh asli nggak ngulang dari nol lagi** — foto/video/lagu cloud yang sudah kamu buka sampai utuh langsung disimpan dari cache pratinjau, sudah diverifikasi hash-nya, tanpa unduh ulang dari telegram. baru nonton sebagian? bagian yang sudah keunduh jadi modal, persennya mulai dari situ, sisanya dibagi pratinjau dari depan dan unduhan dari belakang sampai ketemu di tengah.
- **tombol unduh asli ada responnya** — ditekan langsung berubah jadi persen unduhan dan nggak bisa ditekan berulang selama jalan. file yang sudah ada di perangkat nggak diunduh ulang dan nggak melahirkan salinan (1), (2) lagi.
- **status lokal/cloud nggak lelet lagi** — habis download, labelnya langsung Lokal + Cloud. file lokal dihapus lewat keepbox, labelnya balik Hanya di Cloud, tombolnya balik Unduh Asli, dan salinan di folder Download ikut terhapus beneran.
- widget responsif, apk 41,3 MB, dan kawan-kawannya dari v2.1.1 di bawah ini tetap ada.

## yang baru di v2.1.1

- **apk jauh lebih kecil** — sekarang cuma bawa library HP ARM (32-bit lama + 64-bit baru dalam satu apk yang sama), library emulator Intel dibuang. ukurannya turun dari 71,9 MB jadi 41,3 MB, fitur di HP nggak ada yang hilang. emulator intel aja yang nggak bisa install lagi.
- **tombol widget responsif** — play/pause/next di widget sekarang jalurnya sama kayak tombol notifikasi, langsung jalan nggak pakai nunggu beberapa detik, ikonnya langsung berubah. widget juga lebih hemat pas backup massal.
- **next + antrian lebih ringan** — lagu berikutnya di mode Lokal/Cloud disiapkan duluan, sesi musik pulih cuma ngambil lagu antreannya, dan buka Antrian sambil pencet acak nggak berat lagi walau lagunya ratusan.
- **file tersembunyi lebih cepat kebuka** — PIN/kode telegram yang benar nggak nunggu lama lagi, ada tulisan "Memeriksa…", dan thumbnail brankas nggak abu-abu lama pas scroll.
- widget layar utama dan kawan-kawannya dari v2.1.0 di bawah ini tetap ada.

## yang baru di v2.1.0

- **widget layar utama** — widget 4x2 ada status Siaga, jumlah & ukuran file aman, plus mini player musik (play/pause/next) yang warnanya ngikutin cover lagu; nggak ada lagu, warnanya ngikutin tema app. widget 2x2 status aja tanpa musik, warnanya ngikutin tema app. teks tetap kebaca walau cover-nya terang. nggak ada tombol backup, kan backup-nya jalan sendiri wkwk.
- **mini player sesi terakhir langsung normal** — buka app, mini player lagu terakhir langsung ada cover, warna, judul/artisnya. ketuk langsung kebuka player-nya dalam keadaan pause, play lanjut dari posisi terakhir.
- instruksi tambahan terjemahan AI dan kawan-kawannya dari v2.0.2 di bawah ini tetap ada.

## yang baru di v2.0.2

- **instruksi tambahan terjemahan AI** — sekarang kamu bisa nulis sendiri gaya terjemahan liriknya, misal puitis dan alami jangan harfiah kata per kata. kosongin aja kalau mau bawaan seperti sebelumnya.
- **setelan terjemahan nggak berubah diam-diam lagi** — provider, model, temperatur, instruksi, dan kunci API cuma tersimpan kalau tombol Simpan ditekan. keluar tanpa simpan ya balik ke awal.
- **kunci API tampil ••••** — biar kelihatan ada isinya, ada tombol mata buat lihat/sembunyiin.
- **hapus cache pisah-pisah** — cache terjemahan lirik sendiri, cache sampul & thumbnail (sampul musik, thumbnail foto & video) sendiri. hapus terjemahan nggak bikin thumbnail koleksi loading ulang lagi.
- **terjemahan di player ikut segar** — ganti instruksi/setelan atau hapus cache terjemahan, hasil lama yang lagi tampil langsung diganti, nggak perlu ganti lagu dulu. halaman lirik juga nunjukin sumber terjemahannya jujur-jujuran: AI, MyMemory, atau AI gagal lalu pakai MyMemory.
- tema Abu dari v2.0.1 dan semua yang baru di v2.0.0 di bawah ini tetap ada.

## yang baru di v2.0.1

- **tema Abu** — pilihan warna baru abu-abu netral tenang dengan aksen perak-putih, ada mode gelap dan terang di pengaturan. tema lama dan tema bawaan nggak berubah.
- semua yang baru di v2.0.0 di bawah ini tetap ada.

## yang baru di v2.0.0

- **antrian musik beneran bisa diatur** — tiap lagu di antrian ada nomornya, yang sudah diputar redup ada centangnya, geser kiri buat ngeluarin lagu dari antrian (ada tombol Urungkan), dan pegangan di kanan buat seret pindah nomor. seretnya ngikutin jari, tahan di tepi atas/bawah daftarnya jalan sendiri, termasuk pas mode acak nyala.
- **previous nggak nyasar lagi** — habis nekan lagu lain manual, tombol previous balik ke lagu yang barusan kamu dengar, bukan ke urutan koleksi. nyala/matiin acak juga nggak ngapus riwayat lagi.
- **4 mode ulang** — Antrian, Ulangi Antrian, Ulangi Lagu, dan Satu Lagu. tekan tombol ulang buat gilir, tahan buat milih langsung. tombol acak tetap satu tugas: nyala atau mati wkwk.
- **pilih sumber putar** — chip Sumber di player buat milih Lokal Saja, Cloud Saja, atau Keduanya. cloud saja beneran cuma lagu yang statusnya cloud murni, lokal mencakup yang lokal+cloud. jaringan hilang? otomatis pindah lokal dulu, jaringan balik ya balik ke pilihan awalmu.
- **sesi antrian selamat** — antrian, lagu aktif, mode, sumber, dan posisi tersimpan. proses app dibunuh sistem atau hp restart, buka lagi antriannya balik dalam keadaan jeda, tinggal tekan play lanjut dari posisi terakhir.
- **file tersembunyi lebih rapi** — sekarang ada tab Foto / Video / Musik / File, nggak campur aduk lagi. PIN dan kode pemulihan telegram dari sebelumnya tetap sama.
- download latar belakang + lanjut dari bagian terakhir dari v1.9.6 tetap ada, nggak berubah.

## screenshot

<p align="center">
  <img src="screenshots/promo-beranda.jpg" width="30%" alt="Beranda Keepbox tema Senja Cyan" />
  <img src="screenshots/promo-koleksi.jpg" width="30%" alt="Koleksi dan folder Keepbox" />
  <img src="screenshots/promo-player-sampul.jpg" width="30%" alt="Pemutar musik Keepbox halaman Sampul" />
</p>

<p align="center">
  <img src="screenshots/promo-player-lirik.jpg" width="30%" alt="Lirik tersinkron dan terjemahan Keepbox" />
  <img src="screenshots/promo-player-antrian.jpg" width="30%" alt="Antrian pemutar musik Keepbox" />
  <img src="screenshots/promo-aktivitas.jpg" width="30%" alt="Aktivitas transfer Keepbox" />
</p>

<p align="center">
  <img src="screenshots/promo-pengaturan.jpg" width="30%" alt="Pengaturan dan bot Keepbox" />
  <img src="screenshots/promo-katalog.jpg" width="30%" alt="Katalog dan File Terhapus Keepbox" />
  <img src="screenshots/promo-widget.jpg" width="30%" alt="Widget Keepbox di layar utama" />
</p>

## fitur

- **backup otomatis ke bot telegram sendiri** — foto, video, dan musik dari galeri ke-backup sendiri di latar belakang, tanpa perlu buka app-nya. dokumen & file lain bisa lewat pilih file atau folder pantauan (SAF) yang kamu tentukan sendiri.
- **jalan sendiri habis restart** — ini yang paling lama kuperjuangkan. habis hp restart, tanpa dibuka pun app-nya bangun sendiri, standby, lalu backup file baru. ada beberapa pemicu berlapis (file baru, ngecas, layar nyala/unlock, jaringan balik, notifikasi) jadi kalau satu jalur dimatikan sistem, jalur lain yang bangunin.
- **koleksi** — semua file yang sudah ke-backup bisa dilihat lagi dari dalam app, dikelompokkan foto / video / file / musik. ada tab **Love** buat file favorit, dan **Folder** custom kayak album/playlist: satu file boleh masuk banyak folder, folder cuma pengelompokan di app, file asli & backup-nya nggak dipindah.
- **file tersembunyi** — lagu yang nggak kamu suka, atau file apa pun yang bikin koleksi berantakan, bisa disembunyikan dari menu titik tiga. aksesnya cuma lewat Pengaturan dengan tab Foto / Video / Musik / File biar rapi, bisa dikunci PIN opsional, dan kalau lupa PIN ada kode pemulihan yang dikirim bot kamu sendiri ke telegram. jujur ya: ini sembunyi dari tampilan app, **bukan enkripsi** — file-nya tetap kelihatan di galeri hp dan chat telegram, dan backup-nya tetap jalan. tujuannya biar dengerin musik enak, bukan jadi brankas rahasia wkwk.
- **pemutar musik** — musik di koleksi bisa langsung diputar dari app, lengkap dengan notifikasi kontrolnya. tampilannya didesain ulang: cover besar dengan glow ngikutin warna lagu, lirik tersinkron yang bisa diterjemahkan, antrian bernomor dengan thumbnail yang bisa digeser-hapus dan diseret pindah urutan, 4 mode ulang, pilihan sumber Lokal/Cloud/Keduanya, sesi antrian yang balik habis proses dibunuh, geser ke bawah buat nutup. muter dari dalam folder atau tab Love, antreannya cuma isi kelompok itu.
- **equalizer & terjemahan lirik** — equalizer live dengan preset (termasuk Hipdut), Bass Boost dan Treble Boost yang berdiri sendiri, Penguat Suara -10 sampai +10 dB, plus lirik yang bisa diterjemahkan langsung di pemutar. bahasa app-nya juga bisa diganti indonesia/inggris.
- **teruskan notifikasi (opsional, mati secara bawaan)** — kalau kamu mau, notifikasi dari aplikasi yang kamu pilih sendiri bisa diteruskan ke bot telegram ketiga yang terpisah. cuma aplikasi pilihanmu yang dibaca, sisanya nggak disentuh. nggak mau pakai? biarin aja mati, nggak ngaruh ke backup.
- **bot log terpisah (opsional)** — log aktivitas bisa dikirim ke bot/group lain biar chat backup tetap bersih.
- **file besar aman** — file gede dipecah jadi potongan-potongan, ada verifikasi SHA-256 biar ketahuan kalau ada yang rusak di jalan.
- **token bot terenkripsi** — token disimpan terenkripsi AES-256-GCM pakai Android Keystore, dan nggak pernah muncul di log.
- **tampilan liquid glass gelap** — karena aku suka yang gelap, minimalis, transparan. pengaturan juga sudah kubuat ringkas berkelompok biar nggak panjang banget scroll-nya.
- **widget layar utama** — status Siaga dan jumlah file aman langsung kelihatan dari home screen; yang 4x2 sekalian ada mini player musiknya.
- **popup pembaruan** — kalau ada versi resmi baru, app-nya ngasih tahu sendiri pas dibuka. versi beta nggak akan ganggu.

izin yang diminta cuma akses media (foto/video/audio). app ini nggak minta akses semua file. folder di luar galeri cuma bisa diakses kalau kamu sendiri yang milih foldernya.

## cara pakai

kamu butuh bot telegram punyamu sendiri. tenang, gratis dan sebentar doang:

1. buka telegram, chat **@BotFather**, kirim `/newbot`, ikuti langkahnya sampai dapat **token bot**.
2. chat bot barumu itu sekali (klik start), biar dia bisa kirim pesan ke kamu. kalau mau backup masuk ke grup privat, masukkan bot-nya ke grup itu.
3. siapkan **chat id** tujuanmu (chat pribadi kamu atau grup privat tadi).
4. buka Keepbox → **Pengaturan → Bot Telegram → A. Backup Bot**, tempel token + chat id, lalu **tes koneksi** dan **verifikasi tujuan**.
5. kasih izin media pas diminta. selesai, sisanya biar app-nya yang kerja di latar belakang.

bot log (B) dan bot notifikasi (C) itu opsional, boleh dikosongkan. kalau mau pakai, bikin bot terpisah lagi di BotFather biar nggak campur sama bot backup.

sedikit catatan jujur dari aku:

- habis install/update, buka app-nya sekali. itu aturan android, nggak bisa kulawan.
- kalau app-nya kamu force-stop manual dari pengaturan android, dia nggak akan bangun sendiri sampai kamu buka lagi. itu juga aturan android.
- beberapa hp (punyaku vivo) agresif banget matiin app latar belakang. Keepbox kubuat supaya bisa bangun & lanjut backup sendiri tanpa dibuka, dan itu yang kutest tiap hari di hp-ku. tapi aku nggak akan bilang "nggak akan pernah mati", karena sistem hp yang pegang kendali terakhir.

## kenapa gratis

karena aku sendiri nggak suka app yang dikit-dikit langganan. Keepbox free, fiturnya lengkap, datamu di bot kamu sendiri. titik.

kalau app ini ngebantu kamu dan mau traktir aku jajan, boleh banget lewat sini, tapi nggak wajib sama sekali:

**[sociabuzz.com/gfarrr](https://sociabuzz.com/gfarrr)**

di dalam app juga ada tombol donasi di bawah Pengaturan.

## kontak

ada bug, saran, atau cuma mau cerita? hubungi aku di:

**helpbyzi@gmail.com**

makasih sudah mampir. semoga file-file kamu aman di kotakmu sendiri.

— Far · by_gfar · dibuat dengan ❤️
