package akin.buka.game

import akin.buka.model.Level
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

enum class Phase { TRACE, COLOR, DONE }
enum class GameEvent { STROKE_END, TRACE_DONE, REGION_DONE, LEVEL_DONE }

/** Tek seviyenin oynanışı. Kaybetme, puan ve süre yok; her hareket ileri götürür. Koordinatlar resim birimindedir. */
class Session(val level: Level, private val onEvent: (GameEvent) -> Unit = {}, private val onPaint: (region: Int, color: String, a: Offset, b: Offset) -> Unit = { _, _, _, _ -> }) {
  val traces = level.traces.map { name -> TraceGuide(level.shapes.first { it.ad == name }.d) }
  val grid = PaintGrid(level)
  val regionIds = level.shapes.indices.filter { level.shapes[it].isRegion }

  var phase by mutableStateOf(if (traces.isEmpty()) Phase.COLOR else Phase.TRACE); private set
  var traceIndex by mutableIntStateOf(0); private set
  var color by mutableStateOf(level.palette.first()); private set
  /** Biten bölgeler ve son renkleri. */
  val finished = mutableStateMapOf<Int, String>()
  /** Biten bölgede dalganın başladığı yer. */
  val floodFrom = HashMap<Int, Offset>()
  /** Çizim değişince artar; Canvas bunu okuyarak yenilenir. */
  var tick by mutableIntStateOf(0); private set
  var pen by mutableStateOf<Offset?>(null); private set
  var lastTouch by mutableIntStateOf(0); private set
  /** Gerçekten çizildikçe artar: parmak oynuyor ve bir çizginin ya da parçanın üstünde. Çizim sesi buna bağlıdır. */
  var strokes by mutableIntStateOf(0); private set

  private class Finger(var at: Offset, val region: Int?)
  private val fingers = HashMap<Long, Finger>()

  fun pick(c: String) { color = c; lastTouch++ }

  fun down(id: Long, p: Offset) {
    if (phase == Phase.DONE) return
    fingers[id] = Finger(p, if (phase == Phase.COLOR) grid.regionAt(p, finished.filterValues { it == color }.keys) else null)
    move(id, p)
  }

  fun move(id: Long, p: Offset) {
    val f = fingers[id] ?: return
    val a = f.at; f.at = p; pen = p; lastTouch++; tick++
    if (a != p && (phase == Phase.TRACE || f.region != null)) strokes++
    when (phase) {
      Phase.TRACE -> { val t = traces[traceIndex]; t.sweep(a, p); if (t.done) traceDone() }
      Phase.COLOR -> f.region?.let { r ->
        onPaint(r, color, a, p)
        grid.sweep(r, a, p, BRUSH)
        if (r !in finished && grid.isDone(r)) {
          floodFrom[r] = p; finished[r] = color
          onEvent(GameEvent.REGION_DONE)
          if (finished.size == regionIds.size) { phase = Phase.DONE; release(); onEvent(GameEvent.LEVEL_DONE) }
        } else if (r in finished) finished[r] = color
      }
      Phase.DONE -> {}
    }
  }

  fun up(id: Long) { if (fingers.remove(id) != null && fingers.isEmpty()) release() }
  fun release() { fingers.clear(); pen = null; tick++; lastTouch++; onEvent(GameEvent.STROKE_END) }

  private fun traceDone() {
    traces[traceIndex].covered.fill(true)
    release() // parmak kaldırılmadan sıradaki çizgiye geçilmesin
    onEvent(GameEvent.TRACE_DONE)
    if (traceIndex + 1 < traces.size) traceIndex++ else phase = Phase.COLOR
  }

  /** Henüz boyanmamış ilk bölge; ipucu bunu ve asıl rengini gösterir. */
  fun suggestion(): Int? = regionIds.firstOrNull { it !in finished && level.shapes[it].renk == color } ?: regionIds.firstOrNull { it !in finished }

  companion object { const val BRUSH = 50f }
}
