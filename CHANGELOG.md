## Catatan Rilis

### v1.3.8 (Build 136)
- **Perbaikan Sampul *Hanya Cloud* (Foto, Vidio, & Musik):** Memuat sampul secara lazy via irisan byte kecil (*HTTP Range*) saat terlihat di layar dengan batas konkurensi 3, tanpa terblokir oleh upload latar belakang dan langsung dibatalkan saat item digulir keluar layar.
- **Dukungan Video > 15 MB & Sampul Audio Lengkap:** Menambahkan pengambilan irisan header+tail MP4 untuk thumbnail video berukuran besar/multi-part serta ekstraksi cover art ID3/FLAC/OGG/OPUS/M4A dari header.
- **Penyimpanan Sampul Terpisah & Cache Kegagalan:** Sampul tersimpan permanen di `filesDir/collection_covers` sehingga tetap aman saat cache pratinjau dihapus, serta mencatat item tanpa thumbnail agar tidak mengulang unduhan dan memboroskan kuota.
- **Bar Buffer Lebih Akurat:** Progres buffer abu-abu kini sinkron dengan posisi pemutaran, tidak lagi tertinggal di belakang titik putar saat video atau musik diputar.
- **Streaming Awal Lebih Mulus:** Lag dan patah-patah di awal pemutaran dikurangi dengan ambang buffer yang lebih siap dan koneksi unduhan paralel yang dibatasi agar tidak berebut bandwidth seluler.
- **Pratinjau Media Edge-to-Edge:** Dialog pemutar foto, video, dan musik tampil penuh sampai tepi layar dan tombol aksinya tidak lagi terpotong bilah navigasi.
- **Navigasi Bawah Lebih Rapi:** Bilah navigasi, mini-player, dan jarak bawah daftar di semua tab menyesuaikan perangkat, bersih di navigasi tombol maupun gestur.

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
