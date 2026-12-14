package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.GreetingMessage
import com.example.data.GreetingOccasion
import com.example.data.quote
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Özel gün tebrik kartı (Cuma, kandil, Ramazan, bayram...).
 * Her güne özel, kodla çizilen telifsiz sahne (GreetingCardArt: gece göğü, mihrap kemeri, hilal,
 * kandil/fener/cami silueti) üzerine Arapça hat (Amiri), başlık (Playfair Display),
 * mesaj ve uygulama adı (Inter) çizilir. 1080x1920 (9:16, hikâye boyutu).
 */
object GreetingCardRenderer {

  const val W = 1080
  const val H = 1920
  /** Tasarım ölçeği 540x960; çizimde 2 ile çarpılır. */
  private const val K = 2f

  private var fonts: Array<Typeface>? = null

  /** [Amiri, Playfair, Inter Regular, Inter ExtraBold] — bulunamazsa sistem fontları. */
  private fun fonts(context: Context): Array<Typeface> = fonts ?: run {
    fun load(id: Int, fallback: Typeface) = try { ResourcesCompat.getFont(context, id) ?: fallback } catch (_: Exception) { fallback }
    arrayOf(
      load(R.font.amiri_bold, Typeface.create(Typeface.SERIF, Typeface.BOLD)),
      load(R.font.playfair_display_bold, Typeface.create(Typeface.SERIF, Typeface.BOLD)),
      load(R.font.inter_regular, Typeface.SANS_SERIF),
      load(R.font.inter_extrabold, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
      load(R.font.playfair_display_italic, Typeface.create(Typeface.SERIF, Typeface.ITALIC))
    ).also { fonts = it }
  }

  /** Kartı [scale] çarpanıyla bitmap olarak üretir (önizleme için 0.45, paylaşım için 1). */
  fun render(context: Context, occasion: GreetingOccasion, message: GreetingMessage, scale: Float = 1f): Bitmap {
    val bmp = Bitmap.createBitmap((W * scale).toInt(), (H * scale).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.scale(scale, scale)
    draw(context, canvas, occasion, message, scale)
    return bmp
  }

  // Yerleşim (540x960 tasarım ölçeği): kemerli fotoğraf görselde; metin 500'den, ayet paneli 728'den başlar
  private const val CARD_GOLD = 0xFFE9C46A.toInt()
  /** Görsellerdeki yazı alanı (540x960 ölçeğinde üst/alt sınır); tools/kart_arkaplan.py üretir. */
  private val ZONES = mapOf(
    GreetingOccasion.ASURE to (332 to 878), GreetingOccasion.BERAT to (340 to 875), GreetingOccasion.REGAIB to (340 to 875),
    GreetingOccasion.CUMA to (339 to 875), GreetingOccasion.HICRI_YILBASI to (346 to 876), GreetingOccasion.KADIR to (328 to 878),
    GreetingOccasion.KURBAN_BAYRAMI to (366 to 878), GreetingOccasion.MEVLID to (356 to 875), GreetingOccasion.MIRAC to (364 to 875),
    GreetingOccasion.RAMAZAN to (316 to 876), GreetingOccasion.RAMAZAN_BAYRAMI to (360 to 878)
  )
  private const val SIDE = 60f
  private val GOLD = 0xFFA8762A.toInt()
  private val GOLD_LIGHT = 0xFFF5D98F.toInt()

  private fun draw(context: Context, canvas: Canvas, occasion: GreetingOccasion, message: GreetingMessage, scale: Float) {
    // Tüm kartlar gece mavisi sahne üzerinde: açık renk yazı, altın vurgu
    val st = com.example.data.CardStyle(0xFFF4F8FF, 0xFFC9D8F0, 0xFFF5DFA0, 0xB3061430, true)
    val f = fonts(context)
    val playfair = f[1]; val inter = f[2]; val interBold = f[3]; val playfairItalic = f[4]
    val accent = GOLD_LIGHT

    // 1. Arka plan: kullanıcının tasarladığı kart görseli (yazısız; metinler aşağıda uygulamadan çizilir)
    val bg = decode(context, occasion.bgRes, scale)
    if (bg != null) {
      canvas.drawBitmap(bg, null, RectF(0f, 0f, W.toFloat(), H.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
      bg.recycle()
    } else canvas.drawColor(0xFF0B0F33.toInt())
    val (zoneTop, zoneBottom) = ZONES[occasion] ?: (340 to 876)

    // 2-3. Başlık (altın) + mesaj + ayet/hadis paneli; blok, yazı alanında dikey olarak ortalanır
    val width = (W - 2 * SIDE * K).toInt()
    val headPaint = TextPaint().apply {
      isAntiAlias = true; typeface = playfair; textSize = 42 * K
      setShadowLayer(8 * K, 0f, 2 * K, 0x99000000.toInt())
    }
    val bodyPaint = TextPaint().apply {
      isAntiAlias = true; typeface = inter; color = 0xFFF1F4FF.toInt(); textSize = 19f * K
      setShadowLayer(4 * K, 0f, 1 * K, 0x88000000.toInt())
    }
    val q = occasion.quote
    val pLeft = 50 * K; val pRight = W - 50 * K
    val inner = (pRight - pLeft - 44 * K).toInt()
    val quotePaint = TextPaint().apply { isAntiAlias = true; typeface = playfairItalic; color = st.ink.toInt(); textSize = 18 * K }
    val srcPaint = TextPaint().apply { isAntiAlias = true; typeface = interBold; color = accent; textSize = 12f * K; letterSpacing = 0.19f }
    val availTop = (zoneTop + 12) * K
    val availBottom = (zoneBottom - 30) * K
    var hd: StaticLayout; var bd: StaticLayout; var ql: StaticLayout; var sl: StaticLayout
    val gap1 = 16 * K; val gap2 = 44 * K
    while (true) {
      hd = layout(message.headline.text, headPaint, width, 1.05f)
      bd = layout(message.body.text, bodyPaint, width - (30 * K).toInt(), 1.4f)
      ql = layout("“" + q.text.text + "”", quotePaint, inner, 1.35f)
      sl = layout(q.source.uppercase(Locale.forLanguageTag("tr")), srcPaint, inner, 1f)
      val total = hd.height + gap1 + bd.height + gap2 + 24 * K + ql.height + 10 * K + sl.height + 18 * K
      if (total <= availBottom - availTop || headPaint.textSize < 24 * K) break
      headPaint.textSize *= 0.95f; bodyPaint.textSize *= 0.96f; quotePaint.textSize *= 0.96f
    }
    val panelH = 24 * K + ql.height + 10 * K + sl.height + 18 * K
    val total = hd.height + gap1 + bd.height + gap2 + panelH
    val top = availTop + maxOf(0f, (availBottom - availTop - total) * 0.42f)
    headPaint.shader = android.graphics.LinearGradient(0f, top, 0f, top + hd.height,
      intArrayOf(0xFFFFF0C2.toInt(), 0xFFF2CF79.toInt(), 0xFFD9A441.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
    hd = layout(message.headline.text, headPaint, width, 1.05f)
    var y = top
    canvas.save(); canvas.translate(SIDE * K, y); hd.draw(canvas); canvas.restore()
    y += hd.height + gap1
    canvas.save(); canvas.translate(SIDE * K + 15 * K, y); bd.draw(canvas); canvas.restore()
    y += bd.height + gap2

    val rect = RectF(pLeft, y, pRight, y + panelH)
    canvas.drawRoundRect(rect, 16 * K, 16 * K, Paint().apply { isAntiAlias = true; color = 0xA6080C2E.toInt() })
    canvas.drawRoundRect(rect, 16 * K, 16 * K, Paint().apply { isAntiAlias = true; style = Paint.Style.STROKE; strokeWidth = 1.3f * K; color = CARD_GOLD })
    // Panelin üstünde sekiz köşeli yıldız rozeti
    val badge = StoryImageGenerator.eightPointStarPath(W / 2f, y, 13 * K)
    canvas.drawPath(badge, Paint().apply { isAntiAlias = true; color = 0xFF0B0F33.toInt() })
    canvas.drawPath(badge, Paint().apply { isAntiAlias = true; style = Paint.Style.STROKE; strokeWidth = 1.6f * K; color = CARD_GOLD })
    var py = y + 24 * K
    canvas.save(); canvas.translate(pLeft + 22 * K, py); ql.draw(canvas); canvas.restore()
    py += ql.height + 10 * K
    canvas.save(); canvas.translate(pLeft + 22 * K, py); sl.draw(canvas); canvas.restore()

    // 4. Alt bilgi
    // Alt köşede nesne olan kartlarda (rahle, kâse) ad yazılmaz; amblem görselde zaten var
    if (occasion != GreetingOccasion.CUMA && occasion != GreetingOccasion.ASURE) {
    val name = context.getString(R.string.app_name).uppercase(Locale.forLanguageTag("tr"))
    canvas.drawText(" $name", W / 2f, (zoneBottom - 6) * K, Paint().apply {
      isAntiAlias = true; typeface = interBold; color = accent
      textSize = 11 * K; textAlign = Paint.Align.CENTER; letterSpacing = 0.36f
    })
    }
  }

  private fun layout(text: String, paint: TextPaint, width: Int, mult: Float): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
      .setAlignment(Layout.Alignment.ALIGN_CENTER)
      .setLineSpacing(0f, mult)
      .setIncludePad(false)
      .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
      .build()

  private fun decode(context: Context, resId: Int, scale: Float): Bitmap? = try {
    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = if (scale <= 0.5f) 2 else 1; inScaled = false }
    android.graphics.BitmapFactory.decodeResource(context.resources, resId, opts)
  } catch (_: Throwable) { null }

  private fun saveUri(context: Context, occasion: GreetingOccasion, message: GreetingMessage): Uri {
    val bmp = render(context, occasion, message, 1f)
    val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
    val file = File(dir, "ozel_gun_karti.png")
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  /** Android paylaşım menüsü (WhatsApp, Telegram, vb.). */
  fun share(context: Context, occasion: GreetingOccasion, message: GreetingMessage) {
    try {
      val uri = saveUri(context, occasion, message)
      val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, message.headline.text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(send, message.headline.text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
      Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_LONG).show()
    }
  }

  /** Instagram hikâyesi olarak paylaş; Instagram yoksa genel paylaşıma düşer. */
  fun shareToInstagram(context: Context, occasion: GreetingOccasion, message: GreetingMessage) {
    val pkg = "com.instagram.android"
    val uri = try { saveUri(context, occasion, message) } catch (e: Exception) {
      Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_LONG).show(); return
    }
    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val appId = context.getString(R.string.facebook_app_id).trim()
    if (appId.isNotEmpty()) {
      try {
        context.startActivity(Intent("com.instagram.share.ADD_TO_STORY").apply {
          setPackage(pkg)
          putExtra("source_application", appId)
          setDataAndType(uri, "image/png")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        return
      } catch (_: ActivityNotFoundException) { }
    }
    try {
      context.startActivity(Intent(Intent.ACTION_SEND).apply {
        setPackage(pkg)
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      })
    } catch (_: ActivityNotFoundException) {
      share(context, occasion, message)
    }
  }
}
