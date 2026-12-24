package akin.buka.game

import akin.buka.model.ART
import akin.buka.model.Level
import akin.buka.model.PathData
import akin.buka.model.contains
import akin.buka.model.resample
import androidx.compose.ui.geometry.Offset
import kotlin.math.ceil

/** Çizgi izi: çocuk istediği yerden, istediği yönde geçebilir. */
class TraceGuide(d: String) {
  val points: List<Offset> = PathData(d).flatten().first().resample(GAP)
  val covered = BooleanArray(points.size)
  val fraction get() = covered.count { it } / covered.size.toFloat()
  val done get() = fraction >= ENOUGH

  /** Parmağın [a]→[b] hareketi; yeni bir parça çizildiyse true. */
  fun sweep(a: Offset, b: Offset): Boolean {
    var changed = false
    for (i in points.indices) if (!covered[i] && distanceToSegment(points[i], a, b) <= REACH) { covered[i] = true; changed = true }
    return changed
  }

  /** İpucu parmağının gezeceği ilk boş aralık. */
  fun nextGap(): IntRange {
    val s = covered.indexOfFirst { !it }; if (s < 0) return points.indices
    var e = s; while (e + 1 < covered.size && !covered[e + 1]) e++
    return s..e
  }

  companion object { const val GAP = 12f; const val REACH = 62f; const val ENOUGH = .93f }
}

fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
  val ab = b - a; val l2 = ab.getDistanceSquared()
  if (l2 == 0f) return (p - a).getDistance()
  val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / l2).coerceIn(0f, 1f)
  return (p - (a + ab * t)).getDistance()
}

/** Boyanan yerlerin hesabı: hangi nokta hangi bölgeye ait, bölge ne kadar doldu. Yalnızca görünen kısım sayılır. */
class PaintGrid(level: Level) {
  private val owner = IntArray(N * N) { -1 } // şekil sırası; üstte kalan şekil alttakini örter
  private val need = BooleanArray(N * N)
  private val painted = BooleanArray(N * N)
  private val total = IntArray(level.shapes.size)
  private val got = IntArray(level.shapes.size)
  private val region = BooleanArray(level.shapes.size) { level.shapes[it].isRegion }

  init {
    level.shapes.forEachIndexed { i, s -> if (s.isFill) {
      val poly = PathData(s.d).flatten()
      for (y in 0 until N) for (x in 0 until N) if (poly.contains((x + .5f) * CELL, (y + .5f) * CELL)) owner[y * N + x] = i
    } }
    for (i in region.indices) if (region[i]) {
      var cells = owner.indices.filter { owner[it] == i && inner(it) }
      if (cells.size < 6) cells = owner.indices.filter { owner[it] == i } // küçük parçalarda kenar payı yok
      cells.forEach { need[it] = true }
      total[i] = cells.size
    }
  }

  private fun inner(c: Int): Boolean {
    val x = c % N; val y = c / N
    return x > 0 && y > 0 && x < N - 1 && y < N - 1 && owner[c - 1] == owner[c] && owner[c + 1] == owner[c] && owner[c - N] == owner[c] && owner[c + N] == owner[c]
  }

  fun fraction(i: Int) = if (total[i] == 0) 1f else got[i] / total[i].toFloat()
  fun isDone(i: Int) = fraction(i) >= ENOUGH
  fun reset() { painted.fill(false); got.fill(0) }

  /** Dokunulan bölge. Küçük parmak kaymasını hoş görür: çizgiye ya da hemen dışına basılırsa en yakın, tercihen bitmemiş bölge. */
  fun regionAt(p: Offset, finished: Set<Int> = emptySet()): Int? {
    val direct = cell(p)?.let { owner[it] }?.takeIf { it >= 0 && region[it] }
    if (direct != null && direct !in finished) return direct
    val r = ceil(NEAR / CELL).toInt(); val cx = (p.x / CELL).toInt(); val cy = (p.y / CELL).toInt()
    var best: Int? = null; var bestD = if (direct != null) ON_LINE else NEAR
    for (y in cy - r..cy + r) for (x in cx - r..cx + r) if (x in 0 until N && y in 0 until N) {
      val o = owner[y * N + x]
      if (o < 0 || !region[o] || (o in finished && direct != null)) continue
      val d = (Offset((x + .5f) * CELL, (y + .5f) * CELL) - p).getDistance()
      if (d < bestD) { bestD = d; best = o }
    }
    return best ?: direct
  }
  private fun cell(p: Offset): Int? { val x = (p.x / CELL).toInt(); val y = (p.y / CELL).toInt(); return if (p.x >= 0 && p.y >= 0 && x < N && y < N) y * N + x else null }

  fun sweep(i: Int, a: Offset, b: Offset, radius: Float) {
    val x0 = ((minOf(a.x, b.x) - radius) / CELL).toInt().coerceIn(0, N - 1); val x1 = ((maxOf(a.x, b.x) + radius) / CELL).toInt().coerceIn(0, N - 1)
    val y0 = ((minOf(a.y, b.y) - radius) / CELL).toInt().coerceIn(0, N - 1); val y1 = ((maxOf(a.y, b.y) + radius) / CELL).toInt().coerceIn(0, N - 1)
    for (y in y0..y1) for (x in x0..x1) { val c = y * N + x
      if (owner[c] == i && !painted[c] && distanceToSegment(Offset((x + .5f) * CELL, (y + .5f) * CELL), a, b) <= radius) { painted[c] = true; if (need[c]) got[i]++ }
    }
  }

  /** İpucunun göstereceği yer: ağırlık merkezine yakın, ama kenara değil bölgenin içine düşen hücre. */
  fun center(i: Int): Offset {
    val own = owner.indices.filter { owner[it] == i }
    if (own.isEmpty()) return Offset(ART / 2, ART / 2)
    val mx = own.sumOf { it % N } / own.size.toFloat(); val my = own.sumOf { it / N } / own.size.toFloat()
    // Kenardan içeri doğru soyarak derinlik bulunur
    var layer = own.toSet(); var deep = layer
    while (true) { val next = layer.filterTo(HashSet()) { c -> c % N in 1..N - 2 && c - 1 in layer && c + 1 in layer && c - N in layer && c + N in layer }; if (next.isEmpty()) break; deep = layer; layer = next }
    val c = (if (layer.size >= 3) layer else deep).minBy { val dx = it % N - mx; val dy = it / N - my; dx * dx + dy * dy }
    return Offset((c % N + .5f) * CELL, (c / N + .5f) * CELL)
  }

  companion object { const val N = 72; const val CELL = ART / N; const val ENOUGH = .84f; const val NEAR = 64f
    /** Biten bölgeye yeniden dokununca komşu boyanmasın; yalnızca tam çizginin üstü komşuya sayılır. */
    const val ON_LINE = 16f }
}
