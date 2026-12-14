package com.example.util

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.GreetingOccasion
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tebrik kartı sahneleri — fotoğraf/ hazır görsel yok, her şey kodla çizilir (telif sorunu yok).
 * Uygulamanın Midnight (gece mavisi) temasında: gece göğü, geometrik desen, altın çerçeveli mihrap kemeri,
 * kemerin içinde hilal ve güne özel motif (cami silueti, kandil lambaları, Ramazan fenerleri, ışık huzmesi...).
 * İnsan veya canlı tasviri yoktur. Tasarım ölçeği 540x960, [k] ile büyütülür.
 */
internal object GreetingCardArt {

  const val GOLD = 0xFFE9C46A.toInt()
  const val GOLD_SOFT = 0xFFF5DFA0.toInt()

  /** Her gün için gök renkleri (üst, orta, alt) ve kemer içi parıltı rengi. */
  private data class Sky(val top: Int, val mid: Int, val bottom: Int, val glow: Int)

  private fun sky(o: GreetingOccasion): Sky = when (o) {
    GreetingOccasion.CUMA -> Sky(0xFF041029.toInt(), 0xFF0A2A5E.toInt(), 0xFF06152F.toInt(), 0x6655C8FF)
    GreetingOccasion.RAMAZAN -> Sky(0xFF07112E.toInt(), 0xFF173A7A.toInt(), 0xFF06152F.toInt(), 0x66F3C969)
    GreetingOccasion.KADIR -> Sky(0xFF020617.toInt(), 0xFF101E52.toInt(), 0xFF050B22.toInt(), 0x88FFF1C4.toInt())
    GreetingOccasion.REGAIB, GreetingOccasion.BERAT -> Sky(0xFF0B0A26.toInt(), 0xFF23205A.toInt(), 0xFF0A0F2C.toInt(), 0x66F3C969)
    GreetingOccasion.MIRAC -> Sky(0xFF050A2A.toInt(), 0xFF1D2A6E.toInt(), 0xFF081236.toInt(), 0x88BFE3FF.toInt())
    GreetingOccasion.MEVLID -> Sky(0xFF120A26.toInt(), 0xFF3A1F55.toInt(), 0xFF0E0B26.toInt(), 0x66FFC7D9)
    GreetingOccasion.RAMAZAN_BAYRAMI -> Sky(0xFF03161F.toInt(), 0xFF0B4A55.toInt(), 0xFF041A24.toInt(), 0x6680F0D8)
    GreetingOccasion.KURBAN_BAYRAMI -> Sky(0xFF0A1433.toInt(), 0xFF2B3F7A.toInt(), 0xFF0A1433.toInt(), 0x77FFC98A)
    GreetingOccasion.HICRI_YILBASI -> Sky(0xFF041029.toInt(), 0xFF123E73.toInt(), 0xFF071A3A.toInt(), 0x77FFD9A0)
    GreetingOccasion.ASURE -> Sky(0xFF0D0F2A.toInt(), 0xFF2E2C63.toInt(), 0xFF0B1030.toInt(), 0x66FFD9A0)
  }

  // Kemerin konumu (540x960 tasarım ölçeği)
  private const val AL = 92f
  private const val AR = 448f
  private const val AT = 64f
  private const val AB = 466f

  fun draw(c: Canvas, o: GreetingOccasion, k: Float) {
    val w = 540 * k; val h = 960 * k
    val s = sky(o)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)

    // 1. Zemin
    p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(s.top, s.mid, s.bottom), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w, h, p); p.shader = null

    // 2. Geometrik desen (soluk sekiz köşeli yıldızlar)
    p.style = Paint.Style.STROKE; p.strokeWidth = 1f * k; p.color = 0x0EFFFFFF
    val step = 54 * k
    var row = 0; var y = step / 2
    while (y < h + step) {
      var x = if (row % 2 == 0) step / 2 else step
      while (x < w + step) { c.drawPath(star8(x, y, step * 0.34f), p); x += step }
      y += step * 0.866f; row++
    }
    p.style = Paint.Style.FILL

    // 3. Yıldızlar (tüm kart, sabit tohum)
    val rnd = java.util.Random(o.ordinal * 31L + 5)
    repeat(70) {
      p.color = argb((40 + rnd.nextInt(170)), 0xFFFFFF)
      c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.95f, (0.5f + rnd.nextFloat() * 1.3f) * k, p)
    }

    // 4. Mihrap kemeri: içi daha aydınlık gök + motif
    val arch = archPath(AL * k, AT * k, AR * k, AB * k)
    c.save(); c.clipPath(arch)
    p.shader = LinearGradient(0f, AT * k, 0f, AB * k, intArrayOf(s.mid, lighten(s.mid, 0.18f), s.top), null, Shader.TileMode.CLAMP)
    c.drawRect(AL * k, AT * k, AR * k, AB * k, p); p.shader = null
    p.shader = RadialGradient(270 * k, 300 * k, 230 * k, s.glow, 0x00000000, Shader.TileMode.CLAMP)
    c.drawRect(AL * k, AT * k, AR * k, AB * k, p); p.shader = null
    repeat(40) {
      p.color = argb(90 + rnd.nextInt(160), 0xFFFFFF)
      c.drawCircle((AL + rnd.nextFloat() * (AR - AL)) * k, (AT + rnd.nextFloat() * 260) * k, (0.6f + rnd.nextFloat() * 1.2f) * k, p)
    }
    motif(c, o, k, p)
    c.restore()

    // Kemer çerçevesi: çift altın çizgi + tepe alemi
    p.style = Paint.Style.STROKE; p.color = GOLD; p.strokeWidth = 2.2f * k
    c.drawPath(arch, p)
    p.strokeWidth = 1f * k; p.color = argb(150, GOLD and 0xFFFFFF)
    c.drawPath(archPath((AL - 9) * k, (AT - 14) * k, (AR + 9) * k, (AB + 6) * k), p)
    p.style = Paint.Style.FILL; p.color = GOLD
    c.drawPath(star8(270 * k, (AT - 26) * k, 9 * k), p)

    // 5. Kart çerçevesi ve köşe süsleri
    p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * k; p.color = argb(170, GOLD and 0xFFFFFF)
    c.drawRoundRect(RectF(18 * k, 18 * k, w - 18 * k, h - 18 * k), 18 * k, 18 * k, p)
    p.strokeWidth = 0.8f * k; p.color = argb(90, GOLD and 0xFFFFFF)
    c.drawRoundRect(RectF(25 * k, 25 * k, w - 25 * k, h - 25 * k), 14 * k, 14 * k, p)
    p.style = Paint.Style.FILL; p.color = GOLD
    for ((cx, cy) in listOf(18f to 18f, 522f to 18f, 18f to 942f, 522f to 942f)) c.drawPath(star8(cx * k, cy * k, 7 * k), p)

    // 6. Metin bölgesinin okunurluğu için alt kısım hafif koyulaşır
    p.shader = LinearGradient(0f, 470 * k, 0f, h, intArrayOf(0x00000000, 0x55000814), null, Shader.TileMode.CLAMP)
    c.drawRect(0f, 470 * k, w, h, p); p.shader = null
  }

  /** Güne özel motif (kemer içinde, kırpılmış). */
  private fun motif(c: Canvas, o: GreetingOccasion, k: Float, p: Paint) {
    when (o) {
      GreetingOccasion.CUMA, GreetingOccasion.HICRI_YILBASI -> {
        crescent(c, 350f, 150f, 30f, k, p)
        mosque(c, k, p, big = true)
      }
      GreetingOccasion.RAMAZAN -> {
        crescent(c, 270f, 150f, 34f, k, p)
        lantern(c, 168f, 64f, 110f, 1f, k, p); lantern(c, 372f, 64f, 80f, 0.85f, k, p); lantern(c, 230f, 64f, 52f, 0.7f, k, p)
        mosque(c, k, p, big = false)
      }
      GreetingOccasion.REGAIB, GreetingOccasion.BERAT, GreetingOccasion.MEVLID -> {
        crescent(c, 340f, 140f, 26f, k, p)
        oilLamp(c, 270f, 64f, 150f, 1.15f, k, p); oilLamp(c, 175f, 64f, 100f, 0.8f, k, p); oilLamp(c, 365f, 64f, 100f, 0.8f, k, p)
        mosque(c, k, p, big = false)
      }
      GreetingOccasion.MIRAC, GreetingOccasion.KADIR -> {
        // Gökten inen ışık huzmesi
        p.shader = LinearGradient(270 * k, 64 * k, 270 * k, 420 * k, intArrayOf(0x99FFF4D6.toInt(), 0x00FFF4D6), null, Shader.TileMode.CLAMP)
        val beam = Path().apply { moveTo(250 * k, 64 * k); lineTo(290 * k, 64 * k); lineTo(360 * k, 430 * k); lineTo(180 * k, 430 * k); close() }
        c.drawPath(beam, p); p.shader = null
        val rnd = java.util.Random(99)
        repeat(if (o == GreetingOccasion.KADIR) 60 else 30) {
          p.color = argb(150 + rnd.nextInt(100), 0xFFF4D6)
          c.drawPath(star8((150 + rnd.nextFloat() * 240) * k, (80 + rnd.nextFloat() * 220) * k, (1.5f + rnd.nextFloat() * 2.5f) * k), p)
        }
        crescent(c, 365f, 130f, 22f, k, p)
        mosque(c, k, p, big = true)
      }
      GreetingOccasion.RAMAZAN_BAYRAMI, GreetingOccasion.KURBAN_BAYRAMI -> {
        crescent(c, 270f, 140f, 32f, k, p)
        // Bayram: kemer içinde asılı yıldız süsleri
        for ((x, len) in listOf(150f to 60f, 200f to 95f, 340f to 95f, 390f to 60f)) {
          p.color = argb(160, GOLD and 0xFFFFFF); p.strokeWidth = 0.8f * k
          c.drawLine(x * k, 64 * k, x * k, (64 + len) * k, p)
          p.color = GOLD_SOFT; c.drawPath(star8(x * k, (64 + len + 8) * k, 8 * k), p)
        }
        mosque(c, k, p, big = true)
      }
      GreetingOccasion.ASURE -> {
        crescent(c, 270f, 150f, 30f, k, p)
        mosque(c, k, p, big = true)
      }
    }
  }

  private fun crescent(c: Canvas, x: Float, y: Float, r: Float, k: Float, p: Paint) {
    p.shader = RadialGradient(x * k, y * k, r * 3 * k, 0x55F5DFA0, 0x00F5DFA0, Shader.TileMode.CLAMP)
    c.drawCircle(x * k, y * k, r * 3 * k, p); p.shader = null
    val moon = Path().apply { addCircle(x * k, y * k, r * k, Path.Direction.CW) }
    val cut = Path().apply { addCircle((x + r * 0.42f) * k, (y - r * 0.22f) * k, r * 0.88f * k, Path.Direction.CW) }
    moon.op(cut, Path.Op.DIFFERENCE)
    p.color = GOLD_SOFT; c.drawPath(moon, p)
  }

  /** Ramazan feneri: ip, kubbeli üst, ışıyan gövde. */
  private fun lantern(c: Canvas, x: Float, top: Float, len: Float, sc: Float, k: Float, p: Paint) {
    p.color = argb(170, GOLD and 0xFFFFFF); p.strokeWidth = 0.8f * k
    c.drawLine(x * k, top * k, x * k, (top + len) * k, p)
    val y = top + len
    val bw = 16f * sc; val bh = 30f * sc
    p.shader = RadialGradient(x * k, (y + bh / 2 + 6 * sc) * k, 34 * sc * k, 0x88FFD27A.toInt(), 0x00FFD27A, Shader.TileMode.CLAMP)
    c.drawCircle(x * k, (y + bh / 2 + 6 * sc) * k, 34 * sc * k, p); p.shader = null
    p.color = GOLD
    c.drawPath(Path().apply { moveTo((x - bw * 0.7f) * k, (y + 6 * sc) * k); lineTo(x * k, (y - 4 * sc) * k); lineTo((x + bw * 0.7f) * k, (y + 6 * sc) * k); close() }, p)
    p.color = 0xFFFFE3A3.toInt()
    c.drawRoundRect(RectF((x - bw / 2) * k, (y + 6 * sc) * k, (x + bw / 2) * k, (y + 6 * sc + bh) * k), 5 * sc * k, 5 * sc * k, p)
    p.style = Paint.Style.STROKE; p.color = GOLD; p.strokeWidth = 1.4f * k
    c.drawRoundRect(RectF((x - bw / 2) * k, (y + 6 * sc) * k, (x + bw / 2) * k, (y + 6 * sc + bh) * k), 5 * sc * k, 5 * sc * k, p)
    c.drawLine(x * k, (y + 6 * sc) * k, x * k, (y + 6 * sc + bh) * k, p)
    p.style = Paint.Style.FILL; p.color = GOLD
    c.drawRect((x - bw * 0.35f) * k, (y + 6 * sc + bh) * k, (x + bw * 0.35f) * k, (y + 9 * sc + bh) * k, p)
  }

  /** Kandil (yağ kandili): zincirle asılı kâse ve alev. */
  private fun oilLamp(c: Canvas, x: Float, top: Float, len: Float, sc: Float, k: Float, p: Paint) {
    p.color = argb(170, GOLD and 0xFFFFFF); p.strokeWidth = 0.8f * k
    val y = top + len
    c.drawLine(x * k, top * k, x * k, (y - 10 * sc) * k, p)
    c.drawLine(x * k, (y - 10 * sc) * k, (x - 14 * sc) * k, y * k, p)
    c.drawLine(x * k, (y - 10 * sc) * k, (x + 14 * sc) * k, y * k, p)
    p.shader = RadialGradient(x * k, (y - 2 * sc) * k, 40 * sc * k, 0x99FFD27A.toInt(), 0x00FFD27A, Shader.TileMode.CLAMP)
    c.drawCircle(x * k, (y - 2 * sc) * k, 40 * sc * k, p); p.shader = null
    p.color = 0xFFFFE9B0.toInt()
    c.drawPath(Path().apply {
      moveTo(x * k, (y - 16 * sc) * k)
      quadTo((x + 5 * sc) * k, (y - 6 * sc) * k, x * k, (y - 1 * sc) * k)
      quadTo((x - 5 * sc) * k, (y - 6 * sc) * k, x * k, (y - 16 * sc) * k); close()
    }, p)
    p.color = GOLD
    c.drawPath(Path().apply {
      moveTo((x - 18 * sc) * k, y * k); lineTo((x + 18 * sc) * k, y * k)
      quadTo((x + 14 * sc) * k, (y + 16 * sc) * k, x * k, (y + 17 * sc) * k)
      quadTo((x - 14 * sc) * k, (y + 16 * sc) * k, (x - 18 * sc) * k, y * k); close()
    }, p)
    c.drawPath(star8(x * k, (y + 22 * sc) * k, 3.5f * sc * k), p)
  }

  /** Kemerin tabanında cami silueti: büyük kubbe, yarım kubbeler, minareler. */
  private fun mosque(c: Canvas, k: Float, p: Paint, big: Boolean) {
    val base = AB
    val cx = 270f
    val sc = if (big) 1f else 0.82f
    val path = Path()
    fun rect(l: Float, t: Float, r: Float, b: Float) = path.addRect(l * k, t * k, r * k, b * k, Path.Direction.CW)
    fun oval(l: Float, t: Float, r: Float, b: Float) = path.addOval(RectF(l * k, t * k, r * k, b * k), Path.Direction.CW)
    rect(AL, base - 22, AR, base)
    val bw = 170f * sc; val bodyTop = base - 62 * sc
    rect(cx - bw / 2, bodyTop, cx + bw / 2, base)
    val dr = 52f * sc
    oval(cx - dr, bodyTop - dr * 0.95f, cx + dr, bodyTop + dr * 0.95f)
    rect(cx - 1.6f, bodyTop - dr * 0.95f - 16 * sc, cx + 1.6f, bodyTop - dr * 0.95f)
    for (sgn in listOf(-1f, 1f)) {
      val sx = cx + sgn * bw * 0.36f; val sr = 26f * sc
      oval(sx - sr, bodyTop - sr * 0.8f, sx + sr, bodyTop + sr * 0.8f)
    }
    for ((dx, tall) in listOf(-0.66f to 150f, -0.9f to 118f, 0.66f to 150f, 0.9f to 118f)) {
      val mx = cx + dx * bw; val t = tall * sc; val mw = 4.6f * sc
      rect(mx - mw, base - t, mx + mw, base)
      path.moveTo((mx - mw * 1.3f) * k, (base - t) * k); path.lineTo(mx * k, (base - t - 22 * sc) * k); path.lineTo((mx + mw * 1.3f) * k, (base - t) * k); path.close()
      rect(mx - mw * 1.8f, base - t * 0.72f, mx + mw * 1.8f, base - t * 0.72f + 3.5f)
    }
    p.color = 0xE6030B1E.toInt()
    c.drawPath(path, p)
    // Pencerelerde sıcak ışık
    p.color = 0xCCFFD27A.toInt()
    var wx = cx - bw / 2 + 16 * sc
    while (wx < cx + bw / 2 - 12 * sc) {
      c.drawRoundRect(RectF(wx * k, (bodyTop + 18 * sc) * k, (wx + 7 * sc) * k, (bodyTop + 34 * sc) * k), 3.5f * k, 3.5f * k, p)
      wx += 20 * sc
    }
  }

  /** Sivri kemer (mihrap) yolu. */
  private fun archPath(l: Float, t: Float, r: Float, b: Float): Path = Path().apply {
    val mid = (l + r) / 2; val shoulder = t + (r - l) * 0.55f
    moveTo(l, b); lineTo(l, shoulder)
    cubicTo(l, t + (shoulder - t) * 0.35f, mid - (r - l) * 0.12f, t + (shoulder - t) * 0.08f, mid, t)
    cubicTo(mid + (r - l) * 0.12f, t + (shoulder - t) * 0.08f, r, t + (shoulder - t) * 0.35f, r, shoulder)
    lineTo(r, b); close()
  }

  private fun star8(cx: Float, cy: Float, r: Float): Path = Path().apply {
    for (i in 0 until 16) {
      val a = Math.PI / 8 * i - Math.PI / 2
      val rr = if (i % 2 == 0) r else r * 0.6f
      val x = cx + rr * cos(a).toFloat(); val y = cy + rr * sin(a).toFloat()
      if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
  }

  private fun argb(a: Int, rgb: Int): Int = (a.coerceIn(0, 255) shl 24) or (rgb and 0xFFFFFF)

  private fun lighten(c: Int, f: Float): Int {
    fun ch(v: Int) = (v + (255 - v) * f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ch((c shr 16) and 0xFF) shl 16) or (ch((c shr 8) and 0xFF) shl 8) or ch(c and 0xFF)
  }
}
