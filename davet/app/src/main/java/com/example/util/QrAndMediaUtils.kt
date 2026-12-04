package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.model.DavetimEvent
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object QrAndMediaUtils {

    fun buildEventGuestUrl(shareToken: String): String =
        "https://davetim.app/ani/$shareToken"

    fun buildInvitationUrl(shareToken: String): String =
        "https://davetim.app/davet/$shareToken"

    fun buildGuestInvitationUrl(shareToken: String, guestId: String): String =
        "https://davetim.app/davet/$shareToken?g=${Uri.encode(guestId)}"

    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val darkColor = Color.parseColor("#38261D")
        val lightColor = Color.parseColor("#FFFDF9")
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (matrix[x, y]) darkColor else lightColor)
            }
        }
        drawCenterHeartEmblem(bitmap)
        return bitmap
    }

    private fun drawCenterHeartEmblem(bitmap: Bitmap) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val badgeRadius = w * 0.11f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFDF9")
            style = Paint.Style.FILL
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C4964C")
            style = Paint.Style.STROKE
            strokeWidth = w * 0.012f
        }
        canvas.drawCircle(cx, cy, badgeRadius, bgPaint)
        canvas.drawCircle(cx, cy, badgeRadius - w * 0.008f, ringPaint)

        val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C4964C")
            style = Paint.Style.STROKE
            strokeWidth = w * 0.014f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val scale = w * 0.0022f
        val leftHeart = createHeartPath(cx - 5f * scale, cy + 1f * scale, scale)
        val rightHeart = createHeartPath(cx + 5f * scale, cy + 3f * scale, scale)
        canvas.drawPath(leftHeart, heartPaint)
        canvas.drawPath(rightHeart, heartPaint)
    }

    private fun createHeartPath(cx: Float, cy: Float, s: Float): Path {
        return Path().apply {
            moveTo(cx, cy + 9f * s)
            cubicTo(cx - 11f * s, cy + 1f * s, cx - 12f * s, cy - 8f * s, cx - 5f * s, cy - 10f * s)
            cubicTo(cx - 1.5f * s, cy - 11f * s, cx, cy - 7.5f * s, cx, cy - 6f * s)
            cubicTo(cx, cy - 7.5f * s, cx + 1.5f * s, cy - 11f * s, cx + 5f * s, cy - 10f * s)
            cubicTo(cx + 12f * s, cy - 8f * s, cx + 11f * s, cy + 1f * s, cx, cy + 9f * s)
            close()
        }
    }

    fun generatePrintableQrCard(event: DavetimEvent): Bitmap {
        val width = 1080
        val height = 1480
        val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)

        // Cream background
        canvas.drawColor(Color.parseColor("#FBF7F2"))

        // Double gold frame
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C4964C")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(RectF(42f, 42f, width - 42f, height - 42f), 36f, 36f, borderPaint)
        borderPaint.strokeWidth = 2f
        canvas.drawRoundRect(RectF(62f, 62f, width - 62f, height - 62f), 28f, 28f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38261D")
            textAlign = Paint.Align.CENTER
            textSize = 68f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9C712E")
            textAlign = Paint.Align.CENTER
            textSize = 36f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5C4338")
            textAlign = Paint.Align.CENTER
            textSize = 32f
        }

        canvas.drawText("DAVETİM", width / 2f, 150f, subtitlePaint)
        canvas.drawText(event.hostNames.take(28), width / 2f, 240f, titlePaint)
        canvas.drawText("${event.eventType} • ${event.eventDate}", width / 2f, 305f, bodyPaint)

        val qrBmp = generateQrBitmap(buildEventGuestUrl(event.shareToken), 680)
        canvas.drawBitmap(qrBmp, (width - 680) / 2f, 370f, null)

        titlePaint.textSize = 44f
        canvas.drawText("Anını Bizimle Paylaş", width / 2f, 1140f, titlePaint)
        canvas.drawText("Kameranızı okutun, fotoğraf ve videoları", width / 2f, 1210f, bodyPaint)
        canvas.drawText("uygulama indirmeden albüme yükleyin.", width / 2f, 1258f, bodyPaint)

        subtitlePaint.textSize = 26f
        canvas.drawText(buildEventGuestUrl(event.shareToken), width / 2f, 1365f, subtitlePaint)
        return card
    }

    fun generatePrintableGuestQrCard(event: DavetimEvent, guest: Guest): Bitmap {
        val width = 1080
        val height = 1480
        val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)

        canvas.drawColor(Color.parseColor("#FBF7F2"))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C4964C")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(RectF(42f, 42f, width - 42f, height - 42f), 36f, 36f, borderPaint)
        borderPaint.strokeWidth = 2f
        canvas.drawRoundRect(RectF(62f, 62f, width - 62f, height - 62f), 28f, 28f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38261D")
            textAlign = Paint.Align.CENTER
            textSize = 60f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9C712E")
            textAlign = Paint.Align.CENTER
            textSize = 34f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5C4338")
            textAlign = Paint.Align.CENTER
            textSize = 30f
        }

        val guestUrl = buildGuestInvitationUrl(event.shareToken, guest.id)
        canvas.drawText("KİŞİYE ÖZEL DAVETİYE", width / 2f, 140f, subtitlePaint)
        canvas.drawText(event.hostNames.take(28), width / 2f, 222f, titlePaint)
        canvas.drawText("${event.eventType} • ${event.eventDate}", width / 2f, 282f, bodyPaint)

        titlePaint.textSize = 46f
        canvas.drawText("Sayın ${guest.fullName.take(26)}", width / 2f, 360f, titlePaint)

        val qrBmp = generateQrBitmap(guestUrl, 640)
        canvas.drawBitmap(qrBmp, (width - 640) / 2f, 405f, null)

        val seatMeta = listOfNotNull(
            "${guest.partySize} Kişilik Davet",
            guest.tableNumber?.takeIf { it.isNotBlank() }?.let { "Masa $it" }
        ).joinToString(" • ")
        canvas.drawText(seatMeta, width / 2f, 1130f, subtitlePaint)
        canvas.drawText("Kişisel davetiyenizi görüntülemek ve", width / 2f, 1200f, bodyPaint)
        canvas.drawText("anılarınızı yüklemek için QR kodu okutun.", width / 2f, 1246f, bodyPaint)

        subtitlePaint.textSize = 22f
        canvas.drawText(guestUrl.take(54), width / 2f, 1365f, subtitlePaint)
        return card
    }

    fun saveAndShareBitmap(context: Context, bitmap: Bitmap, fileName: String, shareTitle: String): Uri? {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, shareTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, shareTitle))
            uri
        } catch (_: Exception) {
            null
        }
    }

    fun copyPickedMediaToAppStorage(
        context: Context,
        sourceUri: Uri,
        eventId: String
    ): Triple<String, String, Triple<Long, String, String>>? {
        return try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(sourceUri) ?: "image/jpeg"
            val mediaType = if (mimeType.startsWith("video/")) "VIDEO" else "PHOTO"

            var displayName = "ani_${System.currentTimeMillis()}"
            resolver.query(sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val raw = c.getString(idx)
                        if (!raw.isNullOrBlank()) displayName = raw.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
                    }
                }
            }
            val dir = File(context.filesDir, "memories/$eventId").apply { mkdirs() }
            val safeFileName = "${System.currentTimeMillis()}_$displayName"
            val destFile = File(dir, safeFileName)
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L

            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalBytes += read
                    }
                }
            } ?: return null

            val hashHex = digest.digest().joinToString("") { "%02x".format(it) }
            val localUri = Uri.fromFile(destFile).toString()
            Triple(localUri, safeFileName, Triple(totalBytes, mediaType, hashHex))
        } catch (_: Exception) {
            null
        }
    }

    fun decodeScaledBitmapForAi(localFileUri: String, maxDim: Int = 768): Bitmap? {
        return try {
            val path = Uri.parse(localFileUri).path ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, options)
            var sampleSize = 1
            while (options.outWidth / sampleSize > maxDim || options.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, decodeOpts)
        } catch (_: Exception) {
            null
        }
    }

    fun clampAspectRatio(width: Int, height: Int): Float {
        if (width <= 0 || height <= 0) return 0.85f
        val raw = width.toFloat() / height.toFloat()
        return raw.coerceIn(0.65f, 1.65f)
    }

    fun resolveMediaAspectRatio(
        context: Context,
        localFileUri: String,
        mediaType: String
    ): Float {
        if (mediaType == "VIDEO") return 16f / 9f
        return try {
            val parsed = Uri.parse(localFileUri)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (parsed.scheme == "file" || parsed.scheme == null) {
                val path = parsed.path ?: return 0.85f
                BitmapFactory.decodeFile(path, opts)
            } else {
                context.contentResolver.openInputStream(parsed)?.use { input ->
                    BitmapFactory.decodeStream(input, null, opts)
                }
            }
            clampAspectRatio(opts.outWidth, opts.outHeight)
        } catch (_: Exception) {
            0.85f
        }
    }

    fun decodeBitmapFromUriOrPreset(context: Context, uriString: String, maxDim: Int = 1024): Bitmap? {
        return try {
            val presetRes = when (uriString) {
                "preset://floral" -> com.example.R.drawable.img_cover_floral
                "preset://gold" -> com.example.R.drawable.img_cover_gold
                "preset://garden" -> com.example.R.drawable.img_cover_garden
                "preset://birthday" -> com.example.R.drawable.img_theme_birthday
                "preset://kina" -> com.example.R.drawable.img_theme_kina
                "preset://graduation" -> com.example.R.drawable.img_theme_graduation
                "preset://baby_shower" -> com.example.R.drawable.img_theme_baby_shower
                "preset://bachelorette" -> com.example.R.drawable.img_theme_bachelorette
                "preset://proposal" -> com.example.R.drawable.img_theme_proposal
                "preset://corporate" -> com.example.R.drawable.img_theme_corporate
                else -> null
            }
            if (presetRes != null) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, presetRes, opts)
                var sample = 1
                while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                    sample *= 2
                }
                return BitmapFactory.decodeResource(
                    context.resources,
                    presetRes,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                )
            }
            val parsed = Uri.parse(uriString)
            if (parsed.scheme == "file" || parsed.scheme == null) {
                return decodeScaledBitmapForAi(uriString, maxDim)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                val source = android.graphics.ImageDecoder.createSource(context.contentResolver, parsed)
                val decoded = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val srcW = info.size.width
                    val srcH = info.size.height
                    if (srcW > maxDim || srcH > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(srcW, srcH).toFloat()
                        decoder.setTargetSize(
                            (srcW * scale).toInt().coerceAtLeast(1),
                            (srcH * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
                return if (decoded.config != Bitmap.Config.ARGB_8888) {
                    decoded.copy(Bitmap.Config.ARGB_8888, true)
                } else {
                    decoded
                }
            }
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(parsed)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(parsed)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun saveAiBitmapToEventStorage(
        context: Context,
        bitmap: Bitmap,
        eventId: String,
        prefix: String = "ai_studio"
    ): Triple<String, String, Triple<Long, String, String>>? {
        return try {
            val dir = File(context.filesDir, "memories/$eventId").apply { mkdirs() }
            val safeFileName = "${prefix}_${System.currentTimeMillis()}.png"
            val destFile = File(dir, safeFileName)
            FileOutputStream(destFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            destFile.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                    totalBytes += read
                }
            }
            val hashHex = digest.digest().joinToString("") { "%02x".format(it) }
            val localUri = Uri.fromFile(destFile).toString()
            Triple(localUri, safeFileName, Triple(totalBytes, "PHOTO", hashHex))
        } catch (_: Exception) {
            null
        }
    }

    fun copyGeneratedVideoToEventStorage(
        context: Context,
        sourceFile: File,
        eventId: String,
        prefix: String = "ai_video"
    ): Triple<String, String, Triple<Long, String, String>>? {
        return try {
            if (!sourceFile.exists() || sourceFile.length() <= 0L) return null
            val dir = File(context.filesDir, "memories/$eventId").apply { mkdirs() }
            val safeFileName = "${prefix}_${System.currentTimeMillis()}.mp4"
            val destFile = File(dir, safeFileName)
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            sourceFile.inputStream().use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalBytes += read
                    }
                }
            }
            val hashHex = digest.digest().joinToString("") { "%02x".format(it) }
            val localUri = Uri.fromFile(destFile).toString()
            Triple(localUri, safeFileName, Triple(totalBytes, "VIDEO", hashHex))
        } catch (_: Exception) {
            null
        }
    }

    fun parseCoordinatesFromMapsUrl(mapsUrl: String?): Pair<Double, Double>? {
        if (mapsUrl.isNullOrBlank()) return null
        val coordRegex = Regex("([-+]?\\d{1,2}\\.\\d{3,}),\\s*([-+]?\\d{1,3}\\.\\d{3,})")
        val match = coordRegex.find(mapsUrl) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lng = match.groupValues[2].toDoubleOrNull() ?: return null
        return if (lat in -90.0..90.0 && lng in -180.0..180.0) lat to lng else null
    }

    @Suppress("DEPRECATION")
    fun geocodeAddress(context: Context, query: String): Pair<Double, Double>? {
        if (query.isBlank() || !android.location.Geocoder.isPresent()) return null
        return try {
            val geocoder = android.location.Geocoder(context, java.util.Locale("tr", "TR"))
            val results = geocoder.getFromLocationName(query, 1)
            val first = results?.firstOrNull() ?: return null
            first.latitude to first.longitude
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    fun reverseGeocode(context: Context, lat: Double, lng: Double): String? {
        if (!android.location.Geocoder.isPresent()) return null
        return try {
            val geocoder = android.location.Geocoder(context, java.util.Locale("tr", "TR"))
            val results = geocoder.getFromLocation(lat, lng, 1)
            val addr = results?.firstOrNull() ?: return null
            (0..addr.maxAddressLineIndex)
                .mapNotNull { addr.getAddressLine(it)?.takeIf { line -> line.isNotBlank() } }
                .joinToString(", ")
                .ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    fun createAndShareZip(
        context: Context,
        event: DavetimEvent,
        items: List<MemoryItem>
    ): Result<File> {
        return try {
            if (items.isEmpty()) return Result.failure(IllegalStateException("İndirilecek anı seçilmedi."))
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val cleanTitle = event.hostNames.replace(Regex("[^a-zA-Z0-9]"), "_").take(24)
            val zipFile = File(exportDir, "davetim_${cleanTitle}_album.zip")
            var addedCount = 0

            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                items.forEachIndexed { index, item ->
                    val srcPath = Uri.parse(item.localFileUri).path ?: return@forEachIndexed
                    val srcFile = File(srcPath)
                    if (srcFile.exists()) {
                        val entryName = "${index + 1}_${item.fileName}"
                        zos.putNextEntry(ZipEntry(entryName))
                        srcFile.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                        addedCount++
                    }
                }
            }
            if (addedCount == 0) {
                return Result.failure(IllegalStateException("Cihazda arşivlenecek dosya bulunamadı."))
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${event.hostNames} - DAVETİM Anı Albümü ($addedCount dosya)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "ZIP Albümü Kaydet veya Paylaş"))
            Result.success(zipFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareInvitationText(context: Context, event: DavetimEvent, targetPackage: String? = null) {
        val url = buildInvitationUrl(event.shareToken)
        val guestAlbumUrl = buildEventGuestUrl(event.shareToken)
        val text = buildString {
            appendLine("✨ *${event.hostNames}* - ${event.eventType} Davetiyesi ✨")
            appendLine()
            if (!event.invitationMessage.isNullOrBlank()) {
                appendLine(event.invitationMessage)
                appendLine()
            }
            appendLine("📅 Tarih: ${event.eventDate} • Saat: ${event.startTime}")
            appendLine("📍 Mekân: ${event.venueName}")
            if (!event.address.isNullOrBlank()) {
                appendLine("🗺️ Adres: ${event.address}")
            }
            if (!event.mapsUrl.isNullOrBlank()) {
                appendLine("🚗 Yol Tarifi: ${event.mapsUrl}")
            }
            appendLine()
            appendLine("💌 Dijital Davetiye & LCV: $url")
            appendLine("📸 Fotoğraf & Video Yükleme: $guestAlbumUrl")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
        try {
            if (!targetPackage.isNullOrBlank()) {
                context.startActivity(intent)
            } else {
                context.startActivity(Intent.createChooser(intent, "Davetiyeyi Paylaş"))
            }
        } catch (_: Exception) {
            // Fallback to general share chooser if WhatsApp/Telegram isn't installed
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(fallback, "Davetiyeyi Paylaş"))
        }
    }

    fun openGoogleMapsDirections(context: Context, event: DavetimEvent) {
        val targetUri = if (!event.mapsUrl.isNullOrBlank() && event.mapsUrl.startsWith("http")) {
            Uri.parse(event.mapsUrl)
        } else {
            val query = listOfNotNull(event.venueName, event.address).joinToString(", ")
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        val mapIntent = Intent(Intent.ACTION_VIEW, targetUri)
        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val webMap = Uri.parse("https://maps.google.com/?q=${Uri.encode(event.venueName)}")
            context.startActivity(Intent(Intent.ACTION_VIEW, webMap))
        }
    }

    fun shareTextReport(context: Context, title: String, content: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun normalizeTurkishPhoneForWhatsApp(rawPhone: String?): String? {
        if (rawPhone.isNullOrBlank()) return null
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 10) return null
        return when {
            digits.startsWith("90") && digits.length == 12 -> digits
            digits.startsWith("0") && digits.length == 11 -> "9$digits"
            digits.length == 10 && digits.startsWith("5") -> "90$digits"
            else -> digits
        }
    }

    fun openWhatsAppReminder(context: Context, phone: String?, message: String): Boolean {
        val cleanMsg = message.trim()
        if (cleanMsg.isEmpty()) return false
        val waDigits = normalizeTurkishPhoneForWhatsApp(phone)
        if (waDigits != null) {
            val uri = Uri.parse("https://wa.me/$waDigits?text=${Uri.encode(cleanMsg)}")
            val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
            }
            try {
                context.startActivity(viewIntent)
                return true
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    return true
                } catch (_: Exception) {
                    // fall through to share chooser
                }
            }
        }
        val waSend = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanMsg)
            setPackage("com.whatsapp")
        }
        return try {
            context.startActivity(waSend)
            true
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, cleanMsg)
            }
            try {
                context.startActivity(Intent.createChooser(fallback, "Hatırlatma Mesajını Paylaş"))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun openSmsReminder(context: Context, phone: String?, message: String): Boolean {
        val cleanMsg = message.trim()
        if (cleanMsg.isEmpty()) return false
        val targetPhone = phone?.filter { it.isDigit() || it == '+' }.orEmpty()
        val smsUri = Uri.parse("smsto:$targetPhone")
        val smsIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            putExtra("sms_body", cleanMsg)
        }
        return try {
            context.startActivity(smsIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
