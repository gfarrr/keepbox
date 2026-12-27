package com.example.backup

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.util.Size
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class AudioLyricSegment(
    val startMs: Long,
    val endMs: Long?,
    val text: String
)

data class AudioLyricLine(
    val timestampMs: Long?,
    val text: String,
    val segments: List<AudioLyricSegment> = emptyList(),
    val explicitEndMs: Long? = null
)

/**
 * Utilitas ringan untuk:
 * 1. Ekstraksi frame thumbnail video multi-strategi, thumbnail foto (loadThumbnail/ImageDecoder/EXIF),
 *    serta artwork album musik (MediaMetadataRetriever + FLAC PICTURE / ID3v2 APIC).
 * 2. Ekstraksi lirik lagu tersemat (ID3v2 USLT/SYLT/ULT, MP4/M4A ©lyr, FLAC/OGG Vorbis LYRICS) & file pendamping .lrc/.txt
 *    serta parser LRC standar maupun Enhanced LRC per kata/suku kata (`<mm:ss.xxx>`).
 */
object BackupMediaMetadataHelper {

    private const val MAX_METADATA_SCAN_BYTES = 2 * 1024 * 1024 // Maks 2 MiB header metadata
    private const val MAX_LYRICS_PAYLOAD_BYTES = 256 * 1024 // Maks 256 KiB teks lirik
    private const val MAX_ARTWORK_PAYLOAD_BYTES = 4 * 1024 * 1024 // Maks 4 MiB cover art tersemat

    private val LRC_TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val LRC_INLINE_TAG_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val LRC_OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val LRC_META_TAG_REGEX = Regex("""^\[[a-zA-Z0-9_ -]+:.*]$""")

    // Cache hasil parse lirik terbatas: parse LRC per kata memakai regex
    // per baris dan sebelumnya berjalan di main thread tepat saat player
    // penuh dibuka. Mini player menghangatkan cache ini di latar, jadi
    // frame pertama transisi sampul terbang tinggal mengambil hasilnya.
    private const val MAX_CACHED_LYRICS = 6
    private val parsedLyricsCache =
        object : LinkedHashMap<String, List<AudioLyricLine>>(MAX_CACHED_LYRICS, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, List<AudioLyricLine>>?
            ): Boolean = size > MAX_CACHED_LYRICS
        }

    // =========================================================================
    // 1. EKSTRAKSI THUMBNAIL VIDEO MULTI-STRATEGI
    // =========================================================================

    fun extractVideoThumbnailBitmap(
        context: Context,
        sourceUri: Uri?,
        localFile: File?,
        maxDim: Int = 280
    ): Bitmap? {
        val targetDim = maxDim.coerceIn(96, 720)
        val validLocalFile = localFile?.takeIf { it.exists() && it.isFile && it.length() > 0L }
            ?: sourceUri?.takeIf { it.scheme.equals("file", ignoreCase = true) }?.path?.let { File(it) }
                ?.takeIf { it.exists() && it.isFile && it.length() > 0L }

        val candidateUris = buildCandidateVideoUris(sourceUri)

        // Strategi A: Android Q+ ContentResolver.loadThumbnail (tercepat karena memakai cache thumbnail sistem)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (uri in candidateUris) {
                if (!uri.scheme.equals("content", ignoreCase = true)) continue
                val thumb = runCatching {
                    context.contentResolver.loadThumbnail(uri, Size(targetDim, targetDim), null)
                }.getOrNull()
                if (thumb != null && thumb.width > 0 && thumb.height > 0) {
                    return scaleDownAndConvertForThumbnail(thumb, targetDim)
                }
            }
        }

        // Strategi B: MediaMetadataRetriever via file path, Uri, atau FileDescriptor (menangani SAF & Vivo/Funtouch scoped URI)
        val retriever = MediaMetadataRetriever()
        try {
            var dataSourceReady = false
            if (validLocalFile != null) {
                dataSourceReady = runCatching {
                    retriever.setDataSource(validLocalFile.absolutePath)
                    true
                }.getOrDefault(false)
            }
            if (!dataSourceReady) {
                for (uri in candidateUris) {
                    if (uri.scheme.equals("file", ignoreCase = true) && uri.path != null) {
                        dataSourceReady = runCatching {
                            retriever.setDataSource(uri.path)
                            true
                        }.getOrDefault(false)
                    } else {
                        dataSourceReady = runCatching {
                            retriever.setDataSource(context, uri)
                            true
                        }.getOrDefault(false)
                        if (!dataSourceReady && uri.scheme.equals("content", ignoreCase = true)) {
                            dataSourceReady = runCatching {
                                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                    retriever.setDataSource(pfd.fileDescriptor)
                                    true
                                } ?: false
                            }.getOrDefault(false)
                        }
                    }
                    if (dataSourceReady) break
                }
            }

            if (dataSourceReady) {
                val frame = extractBestVideoFrame(retriever, targetDim)
                if (frame != null && frame.width > 0 && frame.height > 0) {
                    return scaleDownAndConvertForThumbnail(frame, targetDim)
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        // Strategi C: ThumbnailUtils dari file lokal atau path _data MediaStore
        val resolvedDiskFile = validLocalFile ?: resolveLocalFilePathFromMediaStore(context, sourceUri)
        if (resolvedDiskFile != null && resolvedDiskFile.exists() && resolvedDiskFile.length() > 0L) {
            val utilThumb = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ThumbnailUtils.createVideoThumbnail(resolvedDiskFile, Size(targetDim, targetDim), null)
                } else {
                    @Suppress("DEPRECATION")
                    ThumbnailUtils.createVideoThumbnail(
                        resolvedDiskFile.absolutePath,
                        MediaStore.Video.Thumbnails.MINI_KIND
                    )
                }
            }.getOrNull()
            if (utilThumb != null && utilThumb.width > 0 && utilThumb.height > 0) {
                return scaleDownAndConvertForThumbnail(utilThumb, targetDim)
            }
        }

        // Strategi D: Legacy MediaStore.Video.Thumbnails fallback
        val mediaId = extractNumericMediaStoreId(sourceUri)
        if (mediaId != null) {
            @Suppress("DEPRECATION")
            val legacyThumb = runCatching {
                MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver,
                    mediaId,
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    null
                )
            }.getOrNull()
            if (legacyThumb != null && legacyThumb.width > 0 && legacyThumb.height > 0) {
                return scaleDownAndConvertForThumbnail(legacyThumb, targetDim)
            }
        }

        return null
    }

    private fun extractBestVideoFrame(retriever: MediaMetadataRetriever, targetDim: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val scaled = runCatching {
                retriever.getScaledFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetDim, targetDim)
                    ?: retriever.getScaledFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetDim, targetDim)
                    ?: retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetDim, targetDim)
                    ?: retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_NEXT_SYNC, targetDim, targetDim)
                    ?: retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST, targetDim, targetDim)
            }.getOrNull()
            if (scaled != null && scaled.width > 0 && scaled.height > 0) return scaled
        }
        return runCatching {
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_NEXT_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.frameAtTime
        }.getOrNull()
    }

    private fun resolveMediaStoreVolumeHint(sourceUri: Uri): String? {
        val seg = sourceUri.pathSegments.firstOrNull()?.trim()?.lowercase()
        if (seg.isNullOrBlank() || seg == "picker" || seg == "picker_get_content") return null
        return seg
    }

    private fun buildCandidateVideoUris(sourceUri: Uri?): List<Uri> {
        if (sourceUri == null) return emptyList()
        val list = LinkedHashSet<Uri>(4)
        list.add(sourceUri)
        val uriStr = sourceUri.toString()
        if (uriStr.contains("/file/", ignoreCase = true) && sourceUri.authority == MediaStore.AUTHORITY) {
            val id = extractNumericMediaStoreId(sourceUri)
            if (id != null) {
                resolveMediaStoreVolumeHint(sourceUri)?.let { vol ->
                    list.add(ContentUris.withAppendedId(MediaStore.Video.Media.getContentUri(vol), id))
                }
                list.add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id))
            }
        }
        return list.toList()
    }

    private fun buildCandidateImageUris(sourceUri: Uri?): List<Uri> {
        if (sourceUri == null) return emptyList()
        val list = LinkedHashSet<Uri>(4)
        list.add(sourceUri)
        val uriStr = sourceUri.toString()
        if (uriStr.contains("/file/", ignoreCase = true) && sourceUri.authority == MediaStore.AUTHORITY) {
            val id = extractNumericMediaStoreId(sourceUri)
            if (id != null) {
                resolveMediaStoreVolumeHint(sourceUri)?.let { vol ->
                    list.add(ContentUris.withAppendedId(MediaStore.Images.Media.getContentUri(vol), id))
                }
                list.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id))
            }
        }
        return list.toList()
    }

    private fun buildCandidateAudioUris(sourceUri: Uri?): List<Uri> {
        if (sourceUri == null) return emptyList()
        val list = LinkedHashSet<Uri>(4)
        list.add(sourceUri)
        val uriStr = sourceUri.toString()
        if (uriStr.contains("/file/", ignoreCase = true) && sourceUri.authority == MediaStore.AUTHORITY) {
            val id = extractNumericMediaStoreId(sourceUri)
            if (id != null) {
                resolveMediaStoreVolumeHint(sourceUri)?.let { vol ->
                    list.add(ContentUris.withAppendedId(MediaStore.Audio.Media.getContentUri(vol), id))
                }
                list.add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id))
            }
        }
        return list.toList()
    }

    /**
     * Ekstraksi thumbnail foto multi-strategi (MediaStore Q+ loadThumbnail, ImageDecoder P+,
     * BitmapFactory 2-pass + rotasi EXIF) agar foto berformat HEIC/RAW/SAF/MediaStore.Files tetap punya sampul.
     */
    fun extractImageThumbnailBitmap(
        context: Context,
        sourceUri: Uri?,
        localFile: File?,
        maxDim: Int = 360
    ): Bitmap? {
        val targetDim = maxDim.coerceIn(96, 720)
        val validLocalFile = localFile?.takeIf { it.exists() && it.isFile && it.length() > 0L }
            ?: sourceUri?.takeIf { it.scheme.equals("file", ignoreCase = true) }?.path?.let { File(it) }
                ?.takeIf { it.exists() && it.isFile && it.length() > 0L }
        val candidateUris = buildCandidateImageUris(sourceUri)

        // Strategi A: Android Q+ ContentResolver.loadThumbnail (menangani HEIC/RAW/rotasi otomatis)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (uri in candidateUris) {
                if (!uri.scheme.equals("content", ignoreCase = true)) continue
                val thumb = runCatching {
                    context.contentResolver.loadThumbnail(uri, Size(targetDim, targetDim), null)
                }.getOrNull()
                if (thumb != null && thumb.width > 0 && thumb.height > 0) {
                    return scaleDownAndConvertForThumbnail(thumb, targetDim)
                }
            }
        }

        // Strategi B: Android P+ ImageDecoder (mendukung HEIF/HEIC/WebP modern + EXIF otomatis)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val imageDecoderBmp = runCatching {
                val src = when {
                    validLocalFile != null -> ImageDecoder.createSource(validLocalFile)
                    candidateUris.isNotEmpty() -> {
                        val firstContent = candidateUris.firstOrNull { it.scheme.equals("content", ignoreCase = true) }
                        if (firstContent != null) ImageDecoder.createSource(context.contentResolver, firstContent) else null
                    }
                    else -> null
                }
                src?.let { source ->
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val maxSide = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                        val ratio = (maxSide.toFloat() / targetDim.toFloat()).coerceAtLeast(1f)
                        val outW = (info.size.width / ratio).toInt().coerceAtLeast(1)
                        val outH = (info.size.height / ratio).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(outW, outH)
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }
            }.getOrNull()
            if (imageDecoderBmp != null && imageDecoderBmp.width > 0 && imageDecoderBmp.height > 0) {
                return scaleDownAndConvertForThumbnail(imageDecoderBmp, targetDim)
            }
        }

        // Strategi C: BitmapFactory 2-pass hemat RAM + EXIF rotation
        val decoded = runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (validLocalFile != null) {
                BitmapFactory.decodeFile(validLocalFile.absolutePath, boundsOpts)
            } else {
                for (uri in candidateUris) {
                    IntegrityChecker.openOriginalInputStream(context, uri)?.use { s ->
                        BitmapFactory.decodeStream(s, null, boundsOpts)
                    }
                    if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) break
                }
            }
            val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            if (maxSide <= 0) return@runCatching null
            var sampleSize = 1
            while (maxSide / (sampleSize * 2) >= targetDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            if (validLocalFile != null) {
                BitmapFactory.decodeFile(validLocalFile.absolutePath, decodeOpts)
            } else {
                var resultBmp: Bitmap? = null
                for (uri in candidateUris) {
                    resultBmp = IntegrityChecker.openOriginalInputStream(context, uri)?.use { s ->
                        BitmapFactory.decodeStream(s, null, decodeOpts)
                    }
                    if (resultBmp != null) break
                }
                resultBmp
            }
        }.getOrNull()

        if (decoded != null && decoded.width > 0 && decoded.height > 0) {
            val rotated = applyExifOrientationIfNeeded(context, decoded, validLocalFile, candidateUris.firstOrNull())
            return scaleDownAndConvertForThumbnail(rotated, targetDim)
        }
        return null
    }

    /**
     * Mengekstrak thumbnail EXIF tertanam langsung dari header JPEG (atau berkas gambar lokal/irisan awal)
     * tanpa perlu mengunduh seluruh file foto resolusi penuh.
     */
    fun extractExifThumbnailBitmap(
        file: File,
        maxDim: Int = 320
    ): Bitmap? {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        val targetDim = maxDim.coerceIn(96, 720)
        val thumbBytes = runCatching {
            ExifInterface(file.absolutePath).thumbnailBytes
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val decoded = decodeSampledByteArray(thumbBytes, targetDim) ?: return null
        val rotated = applyExifOrientationIfNeeded(
            context = null,
            bitmap = decoded,
            localFile = file,
            uri = null
        )
        return scaleDownAndConvertForThumbnail(rotated, targetDim)
    }

    private fun applyExifOrientationIfNeeded(
        context: Context?,
        bitmap: Bitmap,
        localFile: File?,
        uri: Uri?
    ): Bitmap {
        val orientation = runCatching {
            when {
                localFile != null -> ExifInterface(localFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
                uri != null && context != null -> IntegrityChecker.openOriginalInputStream(context, uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
                else -> ExifInterface.ORIENTATION_NORMAL
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                if (it !== bitmap && !bitmap.isRecycled) runCatching { bitmap.recycle() }
            }
        }.getOrDefault(bitmap)
    }

    /**
     * Ekstraksi sampul album musik (embedded cover art) multi-strategi:
     * MediaMetadataRetriever + mapping MediaStore.Audio + parser ringan header FLAC PICTURE / ID3v2 APIC.
     */
    fun extractAudioArtworkBitmap(
        context: Context,
        sourceUri: Uri?,
        localFile: File?,
        maxDim: Int = 480
    ): Bitmap? {
        val targetDim = maxDim.coerceIn(96, 720)
        val validLocalFile = localFile?.takeIf { it.exists() && it.isFile && it.length() > 0L }
            ?: sourceUri?.takeIf { it.scheme.equals("file", ignoreCase = true) }?.path?.let { File(it) }
                ?.takeIf { it.exists() && it.isFile && it.length() > 0L }
        val candidateUris = buildCandidateAudioUris(sourceUri)

        val retriever = MediaMetadataRetriever()
        try {
            var sourceReady = false
            if (validLocalFile != null) {
                sourceReady = runCatching {
                    retriever.setDataSource(validLocalFile.absolutePath)
                    true
                }.getOrDefault(false)
            }
            if (!sourceReady) {
                for (uri in candidateUris) {
                    if (uri.scheme.equals("file", ignoreCase = true) && uri.path != null) {
                        sourceReady = runCatching {
                            retriever.setDataSource(uri.path)
                            true
                        }.getOrDefault(false)
                    } else {
                        sourceReady = runCatching {
                            retriever.setDataSource(context, uri)
                            true
                        }.getOrDefault(false)
                        if (!sourceReady && uri.scheme.equals("content", ignoreCase = true)) {
                            sourceReady = runCatching {
                                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                    retriever.setDataSource(pfd.fileDescriptor)
                                    true
                                } ?: false
                            }.getOrDefault(false)
                        }
                    }
                    if (sourceReady) break
                }
            }
            if (sourceReady) {
                val embeddedBytes = runCatching { retriever.embeddedPicture }.getOrNull()
                if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
                    decodeSampledByteArray(embeddedBytes, targetDim)?.let { bmp ->
                        return scaleDownAndConvertForThumbnail(bmp, targetDim)
                    }
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        // Fallback Android Q+ Audio Album Thumbnail via MediaStore
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (uri in candidateUris) {
                if (!uri.scheme.equals("content", ignoreCase = true)) continue
                val thumb = runCatching {
                    context.contentResolver.loadThumbnail(uri, Size(targetDim, targetDim), null)
                }.getOrNull()
                if (thumb != null && thumb.width > 0 && thumb.height > 0) {
                    return scaleDownAndConvertForThumbnail(thumb, targetDim)
                }
            }
        }

        // Fallback parser ringan header FLAC METADATA_BLOCK_PICTURE / ID3v2 APIC (hemat RAM)
        val headerArtworkBytes = if (validLocalFile != null) {
            runCatching {
                BufferedInputStream(FileInputStream(validLocalFile), 32 * 1024).use { input ->
                    extractEmbeddedArtworkFromAudioStream(input)
                }
            }.getOrNull()
        } else {
            var found: ByteArray? = null
            for (uri in candidateUris) {
                found = runCatching {
                    IntegrityChecker.openOriginalInputStream(context, uri)?.use { raw ->
                        BufferedInputStream(raw, 32 * 1024).use { input ->
                            extractEmbeddedArtworkFromAudioStream(input)
                        }
                    }
                }.getOrNull()
                if (found != null) break
            }
            found
        }
        if (headerArtworkBytes != null && headerArtworkBytes.isNotEmpty()) {
            decodeSampledByteArray(headerArtworkBytes, targetDim)?.let { bmp ->
                return scaleDownAndConvertForThumbnail(bmp, targetDim)
            }
        }

        return null
    }

    private fun decodeSampledByteArray(data: ByteArray, maxDim: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxSide <= 0) return@runCatching null
            var sampleSize = 1
            while (maxSide / (sampleSize * 2) >= maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(data, 0, data.size, opts)
        }.getOrNull()
    }

    private fun extractEmbeddedArtworkFromAudioStream(input: BufferedInputStream): ByteArray? {
        input.mark(16)
        val magic = ByteArray(12)
        val read = readFullyAtMost(input, magic, 0, 12)
        input.reset()
        if (read < 4) return null
        return when {
            magic[0] == 'f'.code.toByte() && magic[1] == 'L'.code.toByte() &&
                magic[2] == 'a'.code.toByte() && magic[3] == 'C'.code.toByte() -> parseFlacPictureBlock(input)
            magic[0] == 'I'.code.toByte() && magic[1] == 'D'.code.toByte() && magic[2] == '3'.code.toByte() ->
                parseId3ApicArtwork(input)
            magic[0] == 'O'.code.toByte() && magic[1] == 'g'.code.toByte() &&
                magic[2] == 'g'.code.toByte() && magic[3] == 'S'.code.toByte() ->
                parseOggPictureArtwork(input)
            read >= 8 && magic[4] == 'f'.code.toByte() && magic[5] == 't'.code.toByte() &&
                magic[6] == 'y'.code.toByte() && magic[7] == 'p'.code.toByte() ->
                parseMp4CovrArtwork(input)
            else -> null
        }
    }

    /**
     * Mengukur perkiraan panjang blok header metadata audio (misal ID3v2) dari byte awal
     * agar pemuatan sampul musik dapat mengambil lanjutan range secukupnya jika cover art > 512 KiB.
     */
    fun estimateAudioMetadataHeaderSpan(prefix: ByteArray): Long? {
        if (prefix.size < 10) return null
        if (prefix[0] == 'I'.code.toByte() && prefix[1] == 'D'.code.toByte() && prefix[2] == '3'.code.toByte()) {
            val tagSize = decodeSynchsafeInt(prefix, 6).toLong()
            if (tagSize > 0L) {
                return 10L + tagSize
            }
        }
        return null
    }

    private fun extractFlacPictureData(buf: ByteArray): ByteArray? {
        // Struktur METADATA_BLOCK_PICTURE (FLAC RFC):
        // 4B pictureType + 4B mimeLen + mime + 4B descLen + desc + 16B dims/depth/colors + 4B dataLen + data
        var pos = 4
        if (pos + 4 > buf.size) return null
        val mimeLen = readIntBE(buf, pos)
        pos += 4
        if (mimeLen < 0 || pos + mimeLen + 4 > buf.size) return null
        val mimeStr = String(buf, pos, mimeLen, StandardCharsets.US_ASCII)
        if (mimeStr == "-->") return null
        pos += mimeLen
        val descLen = readIntBE(buf, pos)
        pos += 4
        if (descLen < 0 || pos + descLen + 20 > buf.size) return null
        pos += descLen + 16
        val picLen = readIntBE(buf, pos)
        pos += 4
        return if (picLen > 0 && pos + picLen <= buf.size) {
            buf.copyOfRange(pos, pos + picLen)
        } else {
            null
        }
    }

    private fun parseFlacPictureBlock(input: InputStream): ByteArray? {
        val sig = ByteArray(4)
        if (!readExact(input, sig)) return null
        val blockHdr = ByteArray(4)
        var scanned = 0
        while (scanned < MAX_METADATA_SCAN_BYTES + MAX_ARTWORK_PAYLOAD_BYTES) {
            if (!readExact(input, blockHdr)) break
            val isLast = (blockHdr[0].toInt() and 0x80) != 0
            val blockType = blockHdr[0].toInt() and 0x7F
            val len = ((blockHdr[1].toInt() and 0xFF) shl 16) or
                ((blockHdr[2].toInt() and 0xFF) shl 8) or
                (blockHdr[3].toInt() and 0xFF)
            if (len < 0) break
            scanned += 4 + len
            if (blockType == 6 && len in 32..MAX_ARTWORK_PAYLOAD_BYTES) {
                val buf = ByteArray(len)
                if (!readExact(input, buf)) return null
                extractFlacPictureData(buf)?.let { return it }
            } else {
                skipFully(input, len.toLong())
            }
            if (isLast) break
        }
        return null
    }

    private fun parseOggPictureArtwork(input: InputStream): ByteArray? {
        val maxOggScanBytes = 2 * 1024 * 1024
        val buffer = ByteArrayOutputStream()
        val pageHdr = ByteArray(27)
        var pages = 0
        while (pages < 48 && buffer.size() < maxOggScanBytes) {
            if (!readExact(input, pageHdr)) break
            if (pageHdr[0] != 'O'.code.toByte() || pageHdr[1] != 'g'.code.toByte() ||
                pageHdr[2] != 'g'.code.toByte() || pageHdr[3] != 'S'.code.toByte()
            ) break
            val segCount = pageHdr[26].toInt() and 0xFF
            val segTable = ByteArray(segCount)
            if (!readExact(input, segTable)) break
            var bodyLen = 0
            for (s in segTable) bodyLen += (s.toInt() and 0xFF)
            if (bodyLen > 0) {
                val cap = (maxOggScanBytes - buffer.size()).coerceAtLeast(0)
                val readLen = bodyLen.coerceAtMost(cap)
                if (readLen > 0) {
                    val body = ByteArray(readLen)
                    if (!readExact(input, body)) break
                    buffer.write(body)
                }
                if (bodyLen > readLen) skipFully(input, (bodyLen - readLen).toLong())
            }
            pages++
        }
        val bytes = buffer.toByteArray()
        val vorbisMagic = "\u0003vorbis".toByteArray(StandardCharsets.ISO_8859_1)
        val opusMagic = "OpusTags".toByteArray(StandardCharsets.US_ASCII)
        val vIdx = indexOfBytes(bytes, vorbisMagic)
        val startOffset = when {
            vIdx >= 0 -> vIdx + vorbisMagic.size
            else -> {
                val oIdx = indexOfBytes(bytes, opusMagic)
                if (oIdx >= 0) oIdx + opusMagic.size else return null
            }
        }
        var pos = startOffset
        if (pos + 4 > bytes.size) return null
        val vendorLen = readIntLE(bytes, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > bytes.size) return null
        pos += vendorLen
        val listLen = readIntLE(bytes, pos)
        pos += 4
        for (i in 0 until listLen.coerceIn(0, 512)) {
            if (pos + 4 > bytes.size) break
            val itemLen = readIntLE(bytes, pos)
            pos += 4
            if (itemLen < 0 || pos + itemLen > bytes.size) break
            if (itemLen <= MAX_ARTWORK_PAYLOAD_BYTES * 2) {
                val prefixLen = minOf(itemLen, 32)
                val prefix = String(bytes, pos, prefixLen, StandardCharsets.US_ASCII)
                val eqIdx = prefix.indexOf('=')
                if (eqIdx > 0 && prefix.substring(0, eqIdx).trim().equals("METADATA_BLOCK_PICTURE", ignoreCase = true)) {
                    val b64Start = pos + eqIdx + 1
                    val b64Len = itemLen - (eqIdx + 1)
                    if (b64Len > 16) {
                        val b64Str = String(bytes, b64Start, b64Len, StandardCharsets.US_ASCII)
                        val decodedBlock = runCatching { Base64.decode(b64Str, Base64.DEFAULT) }.getOrNull()
                        if (decodedBlock != null && decodedBlock.size > 32) {
                            extractFlacPictureData(decodedBlock)?.let { return it }
                        }
                    }
                }
            }
            pos += itemLen
        }
        return null
    }

    private fun parseMp4CovrArtwork(input: InputStream): ByteArray? {
        return scanMp4BoxesForCovr(input, maxDepthBytes = 64L * 1024L * 1024L, depth = 0)
    }

    private fun scanMp4BoxesForCovr(input: InputStream, maxDepthBytes: Long, depth: Int): ByteArray? {
        if (depth > 8) return null
        var consumed = 0L
        val hdr = ByteArray(8)
        while (consumed + 8 <= maxDepthBytes) {
            if (!readExact(input, hdr)) break
            val size32 = (readIntBE(hdr, 0).toLong() and 0xFFFFFFFFL)
            val boxType = String(hdr, 4, 4, StandardCharsets.ISO_8859_1)
            var headerBytes = 8L
            val boxSize: Long = when (size32) {
                0L -> break
                1L -> {
                    val ext = ByteArray(8)
                    if (!readExact(input, ext)) break
                    headerBytes = 16L
                    readLongBE(ext, 0)
                }
                else -> size32
            }
            if (boxSize < headerBytes || consumed + boxSize > maxDepthBytes) break
            val payloadSize = boxSize - headerBytes

            when (boxType) {
                "moov", "udta", "ilst" -> {
                    val found = scanMp4BoxesForCovr(input, payloadSize, depth + 1)
                    if (found != null) return found
                }
                "meta" -> {
                    if (payloadSize >= 4) {
                        skipFully(input, 4L)
                        val found = scanMp4BoxesForCovr(input, payloadSize - 4L, depth + 1)
                        if (found != null) return found
                    } else {
                        skipFully(input, payloadSize)
                    }
                }
                "covr" -> {
                    if (payloadSize in 16L..MAX_ARTWORK_PAYLOAD_BYTES.toLong()) {
                        val raw = ByteArray(payloadSize.toInt())
                        if (readExact(input, raw)) {
                            extractMp4CovrDataBytes(raw)?.let { return it }
                        }
                    } else {
                        skipFully(input, payloadSize)
                    }
                }
                else -> skipFully(input, payloadSize)
            }
            consumed += boxSize
        }
        return null
    }

    private fun extractMp4CovrDataBytes(boxBytes: ByteArray): ByteArray? {
        var pos = 0
        while (pos + 8 <= boxBytes.size) {
            val subSize = readIntBE(boxBytes, pos)
            val subType = String(boxBytes, pos + 4, 4, StandardCharsets.ISO_8859_1)
            if (subSize < 8 || pos + subSize > boxBytes.size) break
            if (subType == "data" && subSize > 16) {
                return boxBytes.copyOfRange(pos + 16, pos + subSize)
            }
            pos += subSize
        }
        return null
    }

    private fun parseId3ApicArtwork(input: InputStream): ByteArray? {
        val header = ByteArray(10)
        if (!readExact(input, header)) return null
        val majorVersion = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = decodeSynchsafeInt(header, 6)
        if (tagSize <= 0) return null

        var remaining = tagSize
        val hasExt = (flags and 0x40) != 0 && majorVersion >= 3
        if (hasExt && remaining >= 4) {
            val extBuf = ByteArray(4)
            if (!readExact(input, extBuf)) return null
            remaining -= 4
            val extRaw = if (majorVersion == 4) decodeSynchsafeInt(extBuf, 0) else readIntBE(extBuf, 0)
            val skipBytes = if (majorVersion == 4) (extRaw - 4).coerceAtLeast(0) else extRaw.coerceAtLeast(0)
            if (skipBytes > 0 && skipBytes <= remaining) {
                skipFully(input, skipBytes.toLong())
                remaining -= skipBytes
            }
        }

        val frameHeaderSize = if (majorVersion == 2) 6 else 10
        var scanned = 0
        while (remaining >= frameHeaderSize && scanned < MAX_METADATA_SCAN_BYTES + MAX_ARTWORK_PAYLOAD_BYTES) {
            val fh = ByteArray(frameHeaderSize)
            if (!readExact(input, fh)) break
            remaining -= frameHeaderSize
            scanned += frameHeaderSize
            if (fh[0].toInt() == 0) break

            val frameId: String
            val frameSize: Int
            if (majorVersion == 2) {
                frameId = String(fh, 0, 3, StandardCharsets.US_ASCII)
                frameSize = ((fh[3].toInt() and 0xFF) shl 16) or
                    ((fh[4].toInt() and 0xFF) shl 8) or
                    (fh[5].toInt() and 0xFF)
            } else {
                frameId = String(fh, 0, 4, StandardCharsets.US_ASCII)
                frameSize = if (majorVersion == 4) decodeSynchsafeInt(fh, 4) else readIntBE(fh, 4)
            }
            if (frameSize <= 0 || frameSize > remaining) break

            if ((frameId == "APIC" || frameId == "PIC") && frameSize <= MAX_ARTWORK_PAYLOAD_BYTES) {
                val payload = ByteArray(frameSize)
                if (!readExact(input, payload)) break
                var pos = 0
                val encoding = payload[pos++].toInt() and 0xFF
                if (frameId == "PIC") {
                    pos += 3 // image format 3 byte
                } else {
                    pos = skipNullTerminatedString(payload, pos, 0)
                }
                if (pos < payload.size) {
                    pos++ // picture type
                    val picStart = skipNullTerminatedString(payload, pos, encoding)
                    if (picStart < payload.size) {
                        return payload.copyOfRange(picStart, payload.size)
                    }
                }
                remaining -= frameSize
                scanned += frameSize
            } else {
                skipFully(input, frameSize.toLong())
                remaining -= frameSize
                scanned += frameSize
            }
        }
        return null
    }

    private fun extractNumericMediaStoreId(uri: Uri?): Long? {
        if (uri == null || !uri.scheme.equals("content", ignoreCase = true)) return null
        if (uri.authority != MediaStore.AUTHORITY) return null
        return uri.lastPathSegment?.toLongOrNull()?.takeIf { it > 0L }
    }

    @Suppress("DEPRECATION")
    private fun resolveLocalFilePathFromMediaStore(context: Context, uri: Uri?): File? {
        if (uri == null || !uri.scheme.equals("content", ignoreCase = true)) return null
        if (uri.authority != MediaStore.AUTHORITY) return null
        return runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx >= 0) {
                        val path = c.getString(idx)
                        if (!path.isNullOrBlank()) File(path) else null
                    } else null
                } else null
            }
        }.getOrNull()
    }

    private fun scaleDownAndConvertForThumbnail(source: Bitmap, maxDimension: Int): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val needScale = w > maxDimension || h > maxDimension
        val scaled = if (needScale) {
            val ratio = w.toFloat() / h.toFloat()
            val (targetW, targetH) = if (w >= h) {
                maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
            } else {
                (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
            }
            runCatching {
                Bitmap.createScaledBitmap(source, targetW, targetH, true).also {
                    if (it !== source && !source.isRecycled) runCatching { source.recycle() }
                }
            }.getOrDefault(source)
        } else {
            source
        }
        if (scaled.config != Bitmap.Config.RGB_565 && !scaled.hasAlpha()) {
            val rgb565 = runCatching { scaled.copy(Bitmap.Config.RGB_565, false) }.getOrNull()
            if (rgb565 != null) {
                if (rgb565 !== scaled && !scaled.isRecycled) runCatching { scaled.recycle() }
                return rgb565
            }
        }
        return scaled
    }

    // =========================================================================
    // 2. EKSTRAKSI LIRIK LAGU (SIDECAR .LRC/.TXT + ID3v2 + MP4 ©lyr + VORBIS)
    // =========================================================================

    fun extractAudioLyrics(
        context: Context,
        localFile: File?,
        mediaUri: Uri?,
        displayName: String = ""
    ): String? {
        val diskFile = localFile?.takeIf { it.exists() && it.isFile && it.length() > 0L }
            ?: mediaUri?.takeIf { it.scheme.equals("file", ignoreCase = true) }?.path?.let { File(it) }
                ?.takeIf { it.exists() && it.isFile && it.length() > 0L }
            ?: resolveLocalFilePathFromMediaStore(context, mediaUri)?.takeIf { it.exists() && it.isFile && it.length() > 0L }

        // 1. Cek file lirik pendamping (.lrc atau .txt) di folder yang sama
        if (diskFile != null) {
            findSidecarLyricsFile(diskFile, displayName)?.let { sidecar ->
                val text = readBoundedTextFile(sidecar)
                if (!text.isNullOrBlank()) return text
            }
        }

        // 2. Ekstrak lirik tersemat dari header container audio (hanya membaca header metadata)
        val embedded = if (diskFile != null) {
            runCatching {
                BufferedInputStream(FileInputStream(diskFile), 32 * 1024).use { input ->
                    extractEmbeddedLyricsFromStream(input)
                }
            }.getOrNull()
        } else if (mediaUri != null) {
            runCatching {
                IntegrityChecker.openOriginalInputStream(context, mediaUri)?.use { raw ->
                    BufferedInputStream(raw, 32 * 1024).use { input ->
                        extractEmbeddedLyricsFromStream(input)
                    }
                }
            }.getOrNull()
        } else {
            null
        }

        return embedded?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun findSidecarLyricsFile(audioFile: File, displayName: String): File? {
        val parent = audioFile.parentFile ?: return null
        val candidateStems = linkedSetOf(
            audioFile.nameWithoutExtension,
            displayName.substringBeforeLast('.')
        ).filter { it.isNotBlank() }

        for (stem in candidateStems) {
            val lrc = File(parent, "$stem.lrc")
            if (lrc.exists() && lrc.isFile && lrc.length() in 1L..MAX_LYRICS_PAYLOAD_BYTES) return lrc
            val txt = File(parent, "$stem.txt")
            if (txt.exists() && txt.isFile && txt.length() in 1L..MAX_LYRICS_PAYLOAD_BYTES) return txt
        }
        // Fallback case-insensitive: sumber lirik beragam, ekstensi .LRC dan
        // perbedaan kapital nama file tetap dikenali. .lrc didahulukan dari .txt.
        val siblings = runCatching { parent.listFiles() }.getOrNull() ?: return null
        for (ext in listOf("lrc", "txt")) {
            for (stem in candidateStems) {
                val match = siblings.firstOrNull { f ->
                    f.isFile && f.length() in 1L..MAX_LYRICS_PAYLOAD_BYTES &&
                        f.extension.equals(ext, ignoreCase = true) &&
                        f.nameWithoutExtension.equals(stem, ignoreCase = true)
                }
                if (match != null) return match
            }
        }
        return null
    }

    private fun readBoundedTextFile(file: File): String? = runCatching {
        val maxRead = file.length().coerceAtMost(MAX_LYRICS_PAYLOAD_BYTES.toLong()).toInt()
        if (maxRead <= 0) return null
        val bytes = ByteArray(maxRead)
        var offset = 0
        FileInputStream(file).use { input ->
            while (offset < maxRead) {
                val n = input.read(bytes, offset, maxRead - offset)
                if (n <= 0) break
                offset += n
            }
        }
        decodeTextWithBomFallback(bytes, offset)
    }.getOrNull()

    fun extractEmbeddedLyricsFromStream(input: BufferedInputStream): String? {
        input.mark(16)
        val magic = ByteArray(12)
        val read = readFullyAtMost(input, magic, 0, 12)
        input.reset()
        if (read < 4) return null

        return when {
            magic[0] == 'I'.code.toByte() && magic[1] == 'D'.code.toByte() && magic[2] == '3'.code.toByte() ->
                // FLAC nonstandar kadang ditempeli tag ID3v2 di depan: bila ID3
                // tidak punya lirik, lanjut cari header fLaC dan baca Vorbis-nya.
                parseId3v2Lyrics(input) ?: scanForFlacVorbisLyrics(input)
            magic[0] == 'f'.code.toByte() && magic[1] == 'L'.code.toByte() &&
                magic[2] == 'a'.code.toByte() && magic[3] == 'C'.code.toByte() ->
                parseFlacVorbisLyrics(input)
            magic[0] == 'O'.code.toByte() && magic[1] == 'g'.code.toByte() &&
                magic[2] == 'g'.code.toByte() && magic[3] == 'S'.code.toByte() ->
                parseOggVorbisLyrics(input)
            read >= 8 && magic[4] == 'f'.code.toByte() && magic[5] == 't'.code.toByte() &&
                magic[6] == 'y'.code.toByte() && magic[7] == 'p'.code.toByte() ->
                parseMp4Lyrics(input)
            else -> null
        }
    }

    // --- ID3v2 (MP3/WAV) USLT / SYLT / ULT ---

    private fun parseId3v2Lyrics(input: InputStream): String? {
        val header = ByteArray(10)
        if (!readExact(input, header)) return null
        if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
            return null
        }
        val majorVersion = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = decodeSynchsafeInt(header, 6)
        if (tagSize <= 0) return null

        var remaining = tagSize
        val hasExtendedHeader = (flags and 0x40) != 0 && majorVersion >= 3
        val globalUnsync = (flags and 0x80) != 0

        if (hasExtendedHeader && remaining >= 4) {
            val extSizeBuf = ByteArray(4)
            if (!readExact(input, extSizeBuf)) return null
            remaining -= 4
            val extRaw = if (majorVersion == 4) decodeSynchsafeInt(extSizeBuf, 0) else readIntBE(extSizeBuf, 0)
            val skipBytes = if (majorVersion == 4) (extRaw - 4).coerceAtLeast(0) else extRaw.coerceAtLeast(0)
            if (skipBytes > 0 && skipBytes <= remaining) {
                skipFully(input, skipBytes.toLong())
                remaining -= skipBytes
            }
        }

        var scannedBytes = 0
        var fallbackSylt: String? = null
        val frameHeaderSize = if (majorVersion == 2) 6 else 10

        while (remaining >= frameHeaderSize && scannedBytes < MAX_METADATA_SCAN_BYTES) {
            val fh = ByteArray(frameHeaderSize)
            if (!readExact(input, fh)) break
            remaining -= frameHeaderSize
            scannedBytes += frameHeaderSize

            if (fh[0].toInt() == 0) break // Padding ID3

            val frameId: String
            val frameSize: Int
            var frameFlags = 0
            if (majorVersion == 2) {
                frameId = String(fh, 0, 3, StandardCharsets.US_ASCII)
                frameSize = ((fh[3].toInt() and 0xFF) shl 16) or
                    ((fh[4].toInt() and 0xFF) shl 8) or
                    (fh[5].toInt() and 0xFF)
            } else {
                frameId = String(fh, 0, 4, StandardCharsets.US_ASCII)
                frameSize = if (majorVersion == 4) decodeSynchsafeInt(fh, 4) else readIntBE(fh, 4)
                frameFlags = ((fh[8].toInt() and 0xFF) shl 8) or (fh[9].toInt() and 0xFF)
            }

            if (frameSize <= 0 || frameSize > remaining) break

            val isLyricsFrame = frameId == "USLT" || frameId == "ULT" || frameId == "SYLT" || frameId == "SLT"
            if (isLyricsFrame && frameSize <= MAX_LYRICS_PAYLOAD_BYTES) {
                val payload = ByteArray(frameSize)
                if (!readExact(input, payload)) break
                remaining -= frameSize
                scannedBytes += frameSize

                val hasUnsync = globalUnsync || (majorVersion == 4 && (frameFlags and 0x0002) != 0)
                val cleanPayload = if (hasUnsync) removeId3Unsynchronisation(payload) else payload

                if (frameId == "USLT" || frameId == "ULT") {
                    val decoded = decodeId3UsltFrame(cleanPayload)
                    if (!decoded.isNullOrBlank()) return decoded
                } else {
                    val decodedSylt = decodeId3SyltFrame(cleanPayload)
                    if (!decodedSylt.isNullOrBlank() && fallbackSylt == null) {
                        fallbackSylt = decodedSylt
                    }
                }
            } else {
                skipFully(input, frameSize.toLong())
                remaining -= frameSize
                scannedBytes += frameSize
            }
        }
        return fallbackSylt
    }

    private fun decodeId3UsltFrame(data: ByteArray): String? {
        if (data.size < 5) return null
        val encoding = data[0].toInt() and 0xFF
        // byte 1..3: language code (e.g. "eng", "ind"), byte 4+: content descriptor + null terminator + lyrics
        val textStart = skipNullTerminatedString(data, start = 4, encoding = encoding)
        if (textStart >= data.size) return null
        return decodeId3String(data, textStart, data.size - textStart, encoding)
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun decodeId3SyltFrame(data: ByteArray): String? {
        if (data.size < 7) return null
        val encoding = data[0].toInt() and 0xFF
        val timeFormat = data[4].toInt() and 0xFF // 2 = milliseconds
        // byte 5 = content type, byte 6+ = content descriptor + null terminator
        var pos = skipNullTerminatedString(data, start = 6, encoding = encoding)
        if (pos >= data.size) return null

        val sb = StringBuilder()
        val currentLine = StringBuilder()
        var currentLineStartMs: Long? = null
        val termSize = if (encoding == 1 || encoding == 2) 2 else 1

        while (pos < data.size) {
            val nullPos = findId3NullTerminator(data, pos, encoding)
            val piece = decodeId3String(data, pos, nullPos - pos, encoding)
            pos = (nullPos + termSize).coerceAtMost(data.size)
            if (pos + 4 > data.size) {
                currentLine.append(piece)
                break
            }
            val stamp = readIntBE(data, pos).toLong() and 0xFFFFFFFFL
            pos += 4

            if (currentLineStartMs == null) {
                currentLineStartMs = if (timeFormat == 2) stamp else null
            }
            currentLine.append(piece)
            if (piece.contains('\n') || piece.contains('\r')) {
                val cleanText = currentLine.toString().replace("\r", "").trim()
                if (cleanText.isNotBlank()) {
                    if (currentLineStartMs != null) {
                        sb.append(formatLrcTimestamp(currentLineStartMs)).append(' ')
                    }
                    sb.appendLine(cleanText)
                }
                currentLine.setLength(0)
                currentLineStartMs = null
            }
        }
        val tail = currentLine.toString().replace("\r", "").trim()
        if (tail.isNotBlank()) {
            if (currentLineStartMs != null) {
                sb.append(formatLrcTimestamp(currentLineStartMs)).append(' ')
            }
            sb.append(tail)
        }
        return sb.toString().trim().takeIf { it.isNotBlank() }
    }

    private fun formatLrcTimestamp(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val centis = ((ms.coerceAtLeast(0L)) % 1000L) / 10L
        return String.format(java.util.Locale.US, "[%02d:%02d.%02d]", mins, secs, centis)
    }

    // --- MP4 / M4A (moov -> udta -> meta -> ilst -> ©lyr -> data) ---

    private fun parseMp4Lyrics(input: InputStream): String? {
        return scanMp4BoxesForLyrics(input, maxDepthBytes = 256L * 1024L * 1024L, depth = 0)
    }

    private fun scanMp4BoxesForLyrics(input: InputStream, maxDepthBytes: Long, depth: Int): String? {
        if (depth > 8) return null
        var consumed = 0L
        val hdr = ByteArray(8)
        while (consumed + 8 <= maxDepthBytes) {
            if (!readExact(input, hdr)) break
            val size32 = (readIntBE(hdr, 0).toLong() and 0xFFFFFFFFL)
            val boxType = String(hdr, 4, 4, StandardCharsets.ISO_8859_1)
            var headerBytes = 8L
            val boxSize: Long = when (size32) {
                0L -> break
                1L -> {
                    val ext = ByteArray(8)
                    if (!readExact(input, ext)) break
                    headerBytes = 16L
                    readLongBE(ext, 0)
                }
                else -> size32
            }
            if (boxSize < headerBytes || consumed + boxSize > maxDepthBytes) break
            val payloadSize = boxSize - headerBytes

            when (boxType) {
                "moov", "udta", "ilst" -> {
                    val found = scanMp4BoxesForLyrics(input, payloadSize, depth + 1)
                    if (!found.isNullOrBlank()) return found
                }
                "meta" -> {
                    if (payloadSize >= 4) {
                        skipFully(input, 4L) // version + flags pada FullBox meta
                        val found = scanMp4BoxesForLyrics(input, payloadSize - 4L, depth + 1)
                        if (!found.isNullOrBlank()) return found
                    } else {
                        skipFully(input, payloadSize)
                    }
                }
                "\u00A9lyr" -> {
                    if (payloadSize in 1L..MAX_LYRICS_PAYLOAD_BYTES.toLong()) {
                        val raw = ByteArray(payloadSize.toInt())
                        if (readExact(input, raw)) {
                            extractMp4IlstDataText(raw)?.let { return it }
                        }
                    } else {
                        skipFully(input, payloadSize)
                    }
                }
                else -> {
                    // Jangan pernah membaca mdat ke RAM — lewati saja
                    skipFully(input, payloadSize)
                }
            }
            consumed += boxSize
        }
        return null
    }

    private fun extractMp4IlstDataText(boxBytes: ByteArray): String? {
        var pos = 0
        while (pos + 8 <= boxBytes.size) {
            val subSize = readIntBE(boxBytes, pos)
            val subType = String(boxBytes, pos + 4, 4, StandardCharsets.ISO_8859_1)
            if (subSize < 8 || pos + subSize > boxBytes.size) break
            if (subType == "data" && subSize > 16) {
                // 8 byte header + 4 byte type/flags + 4 byte locale + teks UTF-8
                return String(boxBytes, pos + 16, subSize - 16, StandardCharsets.UTF_8)
                    .trim()
                    .takeIf { it.isNotBlank() }
            }
            pos += subSize
        }
        return null
    }

    // --- FLAC & OGG Vorbis Comments ---

    private fun parseFlacVorbisLyrics(input: InputStream): String? {
        val sig = ByteArray(4)
        if (!readExact(input, sig)) return null
        if (String(sig, StandardCharsets.US_ASCII) != "fLaC") return null
        return parseFlacMetadataBlocks(input)
    }

    // Blok non-comment (PICTURE/PADDING besar) dilewati dengan skip tanpa
    // dimuat ke RAM dan tanpa menghabiskan jatah pindaian, jadi comment yang
    // letaknya setelah cover hi-res tetap tercapai. Blok comment dibaca
    // streaming per entri dengan batas per nilai lirik.
    private fun parseFlacMetadataBlocks(input: InputStream): String? {
        val blockHdr = ByteArray(4)
        var blocks = 0
        while (blocks < 64) {
            if (!readExact(input, blockHdr)) break
            blocks++
            val isLast = (blockHdr[0].toInt() and 0x80) != 0
            val blockType = blockHdr[0].toInt() and 0x7F
            val len = ((blockHdr[1].toInt() and 0xFF) shl 16) or
                ((blockHdr[2].toInt() and 0xFF) shl 8) or
                (blockHdr[3].toInt() and 0xFF)
            if (len < 0) break

            if (blockType == 4 && len >= 8) {
                parseVorbisCommentStream(input, len)?.let { return it }
            } else {
                skipFully(input, len.toLong())
            }
            if (isLast) break
        }
        return null
    }

    // Cari header fLaC setelah tag ID3 (maks jatah pindaian metadata).
    // Kandidat hanya diterima bila blok pertamanya STREAMINFO 34 byte,
    // agar urutan byte "fLaC" acak di data audio tidak salah dikenali.
    private fun scanForFlacVorbisLyrics(input: BufferedInputStream): String? {
        val target = byteArrayOf('f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte())
        var matched = 0
        var scanned = 0
        while (scanned < MAX_METADATA_SCAN_BYTES) {
            val b = input.read()
            if (b < 0) return null
            scanned++
            matched = if (b.toByte() == target[matched]) matched + 1 else if (b.toByte() == target[0]) 1 else 0
            if (matched == target.size) {
                input.mark(8)
                val hdr = ByteArray(4)
                val plausible = readExact(input, hdr) &&
                    (hdr[0].toInt() and 0x7F) == 0 &&
                    (((hdr[1].toInt() and 0xFF) shl 16) or ((hdr[2].toInt() and 0xFF) shl 8) or
                        (hdr[3].toInt() and 0xFF)) == 34
                input.reset()
                if (plausible) return parseFlacMetadataBlocks(input)
                matched = 0
            }
        }
        return null
    }

    // Baca blok Vorbis Comment secara streaming: entri non-lirik atau yang
    // melebihi batas nilai dilewati dengan skip, tidak dimuat ke RAM.
    private fun parseVorbisCommentStream(input: InputStream, blockLen: Int): String? {
        var remaining = blockLen
        fun readLeInt(): Int? {
            if (remaining < 4) return null
            val buf = ByteArray(4)
            if (!readExact(input, buf)) return null
            remaining -= 4
            return readIntLE(buf, 0)
        }
        fun skip(n: Int): Boolean {
            if (n < 0 || n > remaining) return false
            if (n > 0) skipFully(input, n.toLong())
            remaining -= n
            return true
        }

        fun bail(): String? {
            if (remaining > 0) runCatching { skipFully(input, remaining.toLong()) }
            return null
        }
        val vendorLen = readLeInt() ?: return bail()
        if (!skip(vendorLen)) return bail()
        val listLen = readLeInt() ?: return bail()
        if (listLen < 0) return bail()

        val candidates = ArrayList<Pair<String, String>>()
        for (i in 0 until listLen.coerceAtMost(4096)) {
            val itemLen = readLeInt() ?: break
            if (itemLen < 0 || itemLen > remaining) break
            if (itemLen <= MAX_LYRICS_PAYLOAD_BYTES + 1024) {
                val buf = ByteArray(itemLen)
                if (!readExact(input, buf)) break
                remaining -= itemLen
                val entry = String(buf, StandardCharsets.UTF_8)
                val eqIdx = entry.indexOf('=')
                if (eqIdx > 0) {
                    val key = entry.substring(0, eqIdx).trim().uppercase()
                    val value = entry.substring(eqIdx + 1).trim()
                    if (value.isNotBlank() && isVorbisLyricsKey(key)) {
                        candidates.add(key to value)
                    }
                }
            } else {
                if (!skip(itemLen)) break
            }
        }
        if (remaining > 0) skipFully(input, remaining.toLong())
        return selectVorbisLyricsCandidate(candidates)
    }

    private fun parseOggVorbisLyrics(input: InputStream): String? {
        // Baca beberapa halaman Ogg awal saja (maks 256 KB) untuk menemukan header Vorbis/Opus comment
        val buffer = ByteArrayOutputStream()
        val pageHdr = ByteArray(27)
        var pages = 0
        while (pages < 12 && buffer.size() < 256 * 1024) {
            if (!readExact(input, pageHdr)) break
            if (pageHdr[0] != 'O'.code.toByte() || pageHdr[1] != 'g'.code.toByte() ||
                pageHdr[2] != 'g'.code.toByte() || pageHdr[3] != 'S'.code.toByte()
            ) break
            val segCount = pageHdr[26].toInt() and 0xFF
            val segTable = ByteArray(segCount)
            if (!readExact(input, segTable)) break
            var bodyLen = 0
            for (s in segTable) bodyLen += (s.toInt() and 0xFF)
            if (bodyLen > 0) {
                val body = ByteArray(bodyLen.coerceAtMost(MAX_LYRICS_PAYLOAD_BYTES))
                if (!readExact(input, body)) break
                buffer.write(body)
                if (bodyLen > body.size) skipFully(input, (bodyLen - body.size).toLong())
            }
            pages++
        }
        val bytes = buffer.toByteArray()
        val vorbisMagic = "\u0003vorbis".toByteArray(StandardCharsets.ISO_8859_1)
        val opusMagic = "OpusTags".toByteArray(StandardCharsets.US_ASCII)
        val vIdx = indexOfBytes(bytes, vorbisMagic)
        if (vIdx >= 0) {
            return parseVorbisCommentBlock(bytes, vIdx + vorbisMagic.size)
        }
        val oIdx = indexOfBytes(bytes, opusMagic)
        if (oIdx >= 0) {
            return parseVorbisCommentBlock(bytes, oIdx + opusMagic.size)
        }
        return null
    }

    private fun parseVorbisCommentBlock(data: ByteArray, offset: Int): String? {
        var pos = offset
        if (pos + 4 > data.size) return null
        val vendorLen = readIntLE(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > data.size) return null
        pos += vendorLen
        val listLen = readIntLE(data, pos)
        pos += 4
        val candidates = ArrayList<Pair<String, String>>()
        for (i in 0 until listLen.coerceIn(0, 4096)) {
            if (pos + 4 > data.size) break
            val itemLen = readIntLE(data, pos)
            pos += 4
            if (itemLen < 0 || pos + itemLen > data.size) break
            if (itemLen <= MAX_LYRICS_PAYLOAD_BYTES + 1024) {
                val entry = String(data, pos, itemLen, StandardCharsets.UTF_8)
                val eqIdx = entry.indexOf('=')
                if (eqIdx > 0) {
                    val key = entry.substring(0, eqIdx).trim().uppercase()
                    val value = entry.substring(eqIdx + 1).trim()
                    if (value.isNotBlank() && isVorbisLyricsKey(key)) {
                        candidates.add(key to value)
                    }
                }
            }
            pos += itemLen
        }
        return selectVorbisLyricsCandidate(candidates)
    }

    // Nama kunci lirik dari berbagai sumber/tagger: LYRICS (termasuk sufiks
    // bahasa LYRICS:eng), LYRIC, UNSYNCEDLYRICS, USLT, SYNCEDLYRICS, SYLT.
    private fun isVorbisLyricsKey(key: String): Boolean =
        key == "LYRIC" || key == "USLT" || key == "SYLT" ||
            key == "UNSYNCEDLYRICS" || key == "UNSYNCED LYRICS" ||
            key == "SYNCEDLYRICS" || key == "LYRICS" || key.startsWith("LYRICS:")

    private fun isSyncedVorbisLyricsKey(key: String): Boolean =
        key == "SYNCEDLYRICS" || key == "SYLT"

    // Utamakan isi yang terlihat tersinkron (punya timestamp LRC), lalu kunci
    // sinkron, terakhir lirik polos pertama. Nilai biner (mengandung NUL)
    // dilewati agar SYLT biner tidak tampil sebagai teks rusak.
    private fun selectVorbisLyricsCandidate(candidates: List<Pair<String, String>>): String? {
        val usable = candidates.filter { (_, value) -> !value.contains('\u0000') }
        if (usable.isEmpty()) return null
        usable.firstOrNull { (key, value) ->
            isSyncedVorbisLyricsKey(key) && LRC_TIMESTAMP_REGEX.containsMatchIn(value)
        }?.let { return it.second }
        usable.firstOrNull { (_, value) -> LRC_TIMESTAMP_REGEX.containsMatchIn(value) }
            ?.let { return it.second }
        usable.firstOrNull { (key, _) -> isSyncedVorbisLyricsKey(key) }?.let { return it.second }
        return usable.first().second
    }

    // =========================================================================
    // 3. PARSER LIRIK (.LRC STANDAR, ENHANCED LRC <mm:ss.xxx> PER KATA, & TEKS)
    // =========================================================================

    private fun parseTagMillis(match: MatchResult, offsetMs: Long): Long {
        val min = match.groupValues[1].toLongOrNull() ?: 0L
        val sec = match.groupValues[2].toLongOrNull() ?: 0L
        val fracStr = match.groupValues[3]
        val subMs = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> (fracStr.take(3).toLongOrNull() ?: 0L)
        }
        return ((min * 60_000L) + (sec * 1_000L) + subMs - offsetMs).coerceAtLeast(0L)
    }

    private fun parseInlineWordSegments(
        rawLineContent: String,
        fallbackStartMs: Long,
        offsetMs: Long
    ): Pair<String, List<AudioLyricSegment>> {
        val inlineMatches = LRC_INLINE_TAG_REGEX.findAll(rawLineContent).toList()
        if (inlineMatches.isEmpty()) {
            val cleaned = rawLineContent.trim()
            return cleaned to emptyList()
        }

        val rawSegments = ArrayList<AudioLyricSegment>(inlineMatches.size + 1)

        // Teks sebelum tag inline pertama (jika ada) mengikuti timestamp awal baris
        val firstStart = inlineMatches.first().range.first
        if (firstStart > 0) {
            val prefix = rawLineContent.substring(0, firstStart)
            if (prefix.isNotEmpty()) {
                val firstTagMs = parseTagMillis(inlineMatches.first(), offsetMs)
                rawSegments.add(
                    AudioLyricSegment(
                        startMs = fallbackStartMs,
                        endMs = firstTagMs.coerceAtLeast(fallbackStartMs),
                        text = prefix
                    )
                )
            }
        }

        for (i in inlineMatches.indices) {
            val tagMatch = inlineMatches[i]
            val segStartMs = parseTagMillis(tagMatch, offsetMs)
            val sliceStart = tagMatch.range.last + 1
            val sliceEnd = if (i + 1 < inlineMatches.size) inlineMatches[i + 1].range.first else rawLineContent.length
            val nextTagMs = if (i + 1 < inlineMatches.size) parseTagMillis(inlineMatches[i + 1], offsetMs) else null
            if (sliceEnd > sliceStart) {
                val sliceText = rawLineContent.substring(sliceStart, sliceEnd)
                if (sliceText.isNotEmpty()) {
                    rawSegments.add(
                        AudioLyricSegment(
                            startMs = segStartMs,
                            endMs = nextTagMs?.coerceAtLeast(segStartMs),
                            text = sliceText
                        )
                    )
                }
            }
        }

        // Trim spasi terluar agar line.text == segments.joinToString("") { it.text } persis sama
        while (rawSegments.isNotEmpty() && rawSegments.first().text.isBlank()) {
            rawSegments.removeAt(0)
        }
        while (rawSegments.isNotEmpty() && rawSegments.last().text.isBlank()) {
            rawSegments.removeAt(rawSegments.lastIndex)
        }
        if (rawSegments.isEmpty()) {
            return "" to emptyList()
        }
        rawSegments[0] = rawSegments[0].copy(text = rawSegments[0].text.trimStart())
        val lastIdx = rawSegments.lastIndex
        rawSegments[lastIdx] = rawSegments[lastIdx].copy(text = rawSegments[lastIdx].text.trimEnd())

        val cleanText = rawSegments.joinToString(separator = "") { it.text }.trim()
        return cleanText to rawSegments
    }

    fun clearParsedLyricsCache() {
        synchronized(parsedLyricsCache) { parsedLyricsCache.clear() }
    }

    fun parseLyricsLinesCached(rawLyrics: String?): List<AudioLyricLine> {
        if (rawLyrics.isNullOrBlank()) return emptyList()
        synchronized(parsedLyricsCache) {
            parsedLyricsCache[rawLyrics]?.let { return it }
        }
        val parsed = parseLyricsLines(rawLyrics)
        synchronized(parsedLyricsCache) {
            parsedLyricsCache[rawLyrics] = parsed
        }
        return parsed
    }

    fun parseLyricsLines(rawLyrics: String?): List<AudioLyricLine> {
        if (rawLyrics.isNullOrBlank()) return emptyList()
        val offsetMs = LRC_OFFSET_REGEX.find(rawLyrics)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val timedLines = ArrayList<AudioLyricLine>()
        val emptyEndMarkers = ArrayList<Long>()
        val plainLines = ArrayList<AudioLyricLine>()

        rawLyrics.replace("\r\n", "\n").replace('\r', '\n').lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val bracketMatches = LRC_TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (bracketMatches.isNotEmpty()) {
                val rawContent = LRC_TIMESTAMP_REGEX.replace(trimmed, "")
                val firstBracketMs = parseTagMillis(bracketMatches.first(), offsetMs)
                val (cleanText, baseSegments) = parseInlineWordSegments(
                    rawLineContent = rawContent,
                    fallbackStartMs = firstBracketMs,
                    offsetMs = offsetMs
                )
                if (cleanText.isNotEmpty()) {
                    for ((idx, m) in bracketMatches.withIndex()) {
                        val lineMs = parseTagMillis(m, offsetMs)
                        val shiftedSegments = if (idx == 0 || baseSegments.isEmpty()) {
                            baseSegments
                        } else {
                            val delta = lineMs - firstBracketMs
                            baseSegments.map { seg ->
                                seg.copy(
                                    startMs = (seg.startMs + delta).coerceAtLeast(0L),
                                    endMs = seg.endMs?.let { (it + delta).coerceAtLeast(0L) }
                                )
                            }
                        }
                        timedLines.add(
                            AudioLyricLine(
                                timestampMs = lineMs,
                                text = cleanText,
                                segments = shiftedSegments
                            )
                        )
                    }
                } else {
                    for (m in bracketMatches) {
                        emptyEndMarkers.add(parseTagMillis(m, offsetMs))
                    }
                }
            } else {
                val inlineMatches = LRC_INLINE_TAG_REGEX.findAll(trimmed).toList()
                if (inlineMatches.isNotEmpty()) {
                    val firstInlineMs = parseTagMillis(inlineMatches.first(), offsetMs)
                    val (cleanText, segments) = parseInlineWordSegments(
                        rawLineContent = trimmed,
                        fallbackStartMs = firstInlineMs,
                        offsetMs = offsetMs
                    )
                    if (cleanText.isNotEmpty()) {
                        val effectiveStartMs = segments.firstOrNull()?.startMs ?: firstInlineMs
                        timedLines.add(
                            AudioLyricLine(
                                timestampMs = effectiveStartMs,
                                text = cleanText,
                                segments = segments
                            )
                        )
                    } else {
                        emptyEndMarkers.add(firstInlineMs)
                    }
                } else if (!LRC_META_TAG_REGEX.matches(trimmed)) {
                    plainLines.add(AudioLyricLine(timestampMs = null, text = trimmed))
                }
            }
        }

        return if (timedLines.isNotEmpty()) {
            timedLines.sortBy { it.timestampMs ?: 0L }
            if (emptyEndMarkers.isNotEmpty()) {
                emptyEndMarkers.sort()
                for (i in timedLines.indices) {
                    val line = timedLines[i]
                    val startMs = line.timestampMs ?: continue
                    val nextStartMs = timedLines.getOrNull(i + 1)?.timestampMs ?: Long.MAX_VALUE
                    val markerAfterLine = emptyEndMarkers.firstOrNull { marker ->
                        marker > startMs && marker < nextStartMs
                    }
                    if (markerAfterLine != null) {
                        timedLines[i] = line.copy(explicitEndMs = markerAfterLine)
                    }
                }
            }
            timedLines
        } else {
            plainLines
        }
    }

    // =========================================================================
    // HELPER BYTE / BINARY STREAM AMAN
    // =========================================================================

    private fun decodeSynchsafeInt(b: ByteArray, off: Int): Int {
        return ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)
    }

    private fun readIntBE(b: ByteArray, off: Int): Int {
        return ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)
    }

    private fun readLongBE(b: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 0 until 8) {
            v = (v shl 8) or (b[off + i].toLong() and 0xFFL)
        }
        return v
    }

    private fun readIntLE(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
    }

    private fun removeId3Unsynchronisation(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(input.size)
        var i = 0
        while (i < input.size) {
            val cur = input[i]
            out.write(cur.toInt())
            if ((cur.toInt() and 0xFF) == 0xFF && i + 1 < input.size && input[i + 1].toInt() == 0x00) {
                i += 2
            } else {
                i++
            }
        }
        return out.toByteArray()
    }

    private fun skipNullTerminatedString(data: ByteArray, start: Int, encoding: Int): Int {
        val end = findId3NullTerminator(data, start, encoding)
        val termSize = if (encoding == 1 || encoding == 2) 2 else 1
        return (end + termSize).coerceAtMost(data.size)
    }

    private fun findId3NullTerminator(data: ByteArray, start: Int, encoding: Int): Int {
        if (encoding == 1 || encoding == 2) {
            var i = start
            while (i + 1 < data.size) {
                if (data[i].toInt() == 0 && data[i + 1].toInt() == 0) return i
                i += 2
            }
            return data.size
        }
        var i = start
        while (i < data.size) {
            if (data[i].toInt() == 0) return i
            i++
        }
        return data.size
    }

    private fun decodeId3String(data: ByteArray, offset: Int, length: Int, encoding: Int): String {
        if (length <= 0 || offset >= data.size) return ""
        val safeLen = length.coerceAtMost(data.size - offset)
        val charset: Charset = when (encoding) {
            0 -> StandardCharsets.ISO_8859_1
            1 -> StandardCharsets.UTF_16
            2 -> StandardCharsets.UTF_16BE
            else -> StandardCharsets.UTF_8
        }
        return String(data, offset, safeLen, charset).replace("\u0000", "")
    }

    private fun decodeTextWithBomFallback(bytes: ByteArray, len: Int): String {
        if (len >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, len - 2, StandardCharsets.UTF_16LE)
        }
        if (len >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, len - 2, StandardCharsets.UTF_16BE)
        }
        if (len >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, len - 3, StandardCharsets.UTF_8)
        }
        return String(bytes, 0, len, StandardCharsets.UTF_8)
    }

    private fun readFullyAtMost(input: InputStream, buf: ByteArray, off: Int, len: Int): Int {
        var total = 0
        while (total < len) {
            val r = input.read(buf, off + total, len - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    private fun readExact(input: InputStream, buf: ByteArray): Boolean {
        return readFullyAtMost(input, buf, 0, buf.size) == buf.size
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val b = input.read()
                if (b < 0) throw EOFException("Unexpected EOF while skipping $remaining bytes")
                remaining--
            }
        }
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
