# Keepbox

<p align="center">
  <img src="screenshots/banner-keepbox.jpg" width="100%" alt="Keepbox — backup file ke bot Telegram kamu sendiri" />
</p>

halo, aku Far. ini Keepbox, app buat backup file aku sendiri ke bot telegram punyaku sendiri.

100% free, data di tangan sendiri. tidak ada server, tidak ada langganan, tidak ada akun yang harus dibuat di tempatku. file kamu dikirim ke bot telegram kamu, ke chat kamu sendiri. aku nggak pegang data siapa-siapa.

awalnya app ini kubuat karena aku pengen backup foto & file jalan sendiri di latar belakang, kayak cloud drive, tapi tanpa bayar langganan. lama-lama fiturnya nambah sendiri wkwk.

## download

ambil versi resmi terbaru di sini (sekarang **v1.9.5** ya). website-nya juga ada di https://gfarrr.github.io/keepbox-website/ kalau mau lihat-lihat dulu:

**[download Keepbox (releases)](https://github.com/gfarrr/keepbox/releases/latest)**

install apk-nya seperti biasa. habis install atau update, buka app-nya sekali dulu ya, biar backup latar belakangnya bisa jalan sendiri setelahnya.

## yang baru di v1.9.5

- **file tersembunyi** — lagu yang nggak kamu suka, atau file apa pun yang bikin koleksi berantakan, bisa disembunyikan dari menu titik tiga di Koleksi. aksesnya cuma lewat Pengaturan → File Tersembunyi, tampilannya grid cover 3 kolom kayak Koleksi. tujuannya biar dengerin musik enak, bukan jadi brankas rahasia wkwk.
- **PIN opsional** — brankasnya bisa dikunci PIN 4-6 digit kalau kamu mau. PIN nggak pernah disimpan teks biasa, cuma hash-nya di vault terenkripsi, dan nggak pernah ikut diekspor. salah PIN berkali-kali ada jeda tunggunya, dan keluar dari halaman/Pengaturan langsung ngunci lagi.
- **lupa PIN?** — bot backup kamu sendiri yang kirim kode pemulihan sekali pakai ke chat tujuan terverifikasi. masukin kodenya di app, terus pilih bikin PIN baru atau matikan PIN sekalian. layar kodenya dibikin beda jelas dari layar PIN, dan pindah ke Telegram buat lihat kode nggak ngereset apa-apa.
- jujur ya: ini sembunyi dari tampilan app, **bukan enkripsi**. file-nya tetap kelihatan di galeri hp dan chat telegram tujuan, dan auto-backup-nya tetap jalan seperti biasa. kalau chat tujuanmu grup, semua anggota grup bisa baca kode pemulihannya, jadi pakai chat privat ya.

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
</p>

## fitur

- **backup otomatis ke bot telegram sendiri** — foto, video, dan musik dari galeri ke-backup sendiri di latar belakang, tanpa perlu buka app-nya. dokumen & file lain bisa lewat pilih file atau folder pantauan (SAF) yang kamu tentukan sendiri.
- **jalan sendiri habis restart** — ini yang paling lama kuperjuangkan. habis hp restart, tanpa dibuka pun app-nya bangun sendiri, standby, lalu backup file baru. ada beberapa pemicu berlapis (file baru, ngecas, layar nyala/unlock, jaringan balik, notifikasi) jadi kalau satu jalur dimatikan sistem, jalur lain yang bangunin.
- **koleksi** — semua file yang sudah ke-backup bisa dilihat lagi dari dalam app, dikelompokkan foto / video / file / musik. ada tab **Love** buat file favorit, dan **Folder** custom kayak album/playlist: satu file boleh masuk banyak folder, folder cuma pengelompokan di app, file asli & backup-nya nggak dipindah.
- **file tersembunyi** — lagu yang nggak kamu suka, atau file apa pun yang bikin koleksi berantakan, bisa disembunyikan dari menu titik tiga. aksesnya cuma lewat Pengaturan, bisa dikunci PIN opsional, dan kalau lupa PIN ada kode pemulihan yang dikirim bot kamu sendiri ke telegram. jujur ya: ini sembunyi dari tampilan app, **bukan enkripsi** — file-nya tetap kelihatan di galeri hp dan chat telegram, dan backup-nya tetap jalan. tujuannya biar dengerin musik enak, bukan jadi brankas rahasia wkwk.
- **pemutar musik** — musik di koleksi bisa langsung diputar dari app, lengkap dengan notifikasi kontrolnya. tampilannya didesain ulang: cover besar dengan glow ngikutin warna lagu, lirik tersinkron yang bisa diterjemahkan, antrian dengan thumbnail, geser ke bawah buat nutup. muter dari dalam folder atau tab Love, antreannya cuma isi kelompok itu.
- **equalizer & terjemahan lirik** — equalizer live dengan preset (termasuk Hipdut), Bass Boost dan Treble Boost yang berdiri sendiri, Penguat Suara -10 sampai +10 dB, plus lirik yang bisa diterjemahkan langsung di pemutar. bahasa app-nya juga bisa diganti indonesia/inggris.
- **teruskan notifikasi (opsional, mati secara bawaan)** — kalau kamu mau, notifikasi dari aplikasi yang kamu pilih sendiri bisa diteruskan ke bot telegram ketiga yang terpisah. cuma aplikasi pilihanmu yang dibaca, sisanya nggak disentuh. nggak mau pakai? biarin aja mati, nggak ngaruh ke backup.
- **bot log terpisah (opsional)** — log aktivitas bisa dikirim ke bot/group lain biar chat backup tetap bersih.
- **file besar aman** — file gede dipecah jadi potongan-potongan, ada verifikasi SHA-256 biar ketahuan kalau ada yang rusak di jalan.
- **token bot terenkripsi** — token disimpan terenkripsi AES-256-GCM pakai Android Keystore, dan nggak pernah muncul di log.
- **tampilan liquid glass gelap** — karena aku suka yang gelap, minimalis, transparan. pengaturan juga sudah kubuat ringkas berkelompok biar nggak panjang banget scroll-nya.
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
