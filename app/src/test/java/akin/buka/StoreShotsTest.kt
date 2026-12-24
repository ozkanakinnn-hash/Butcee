package akin.buka

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * App Store görsellerinin ham ekranları (iPhone 6,9" 1320x2868, iPad 13" 2064x2752). Yalnızca istenince çalışır:
 *   MAGAZA=1 SHOTS=/tmp/magaza ./gradlew :app:testDebugUnitTest --rerun --tests '*Store*Test' ; python3 tools/magaza_gorsel.py /tmp/magaza ÇIKTI
 */
abstract class StoreShots(private val dil: String) : PlayBase() {
  override val lang get() = dil
  private fun cek(cihaz: String) {
    assumeTrue(System.getenv("MAGAZA") != null)
    val dolu = art.book.levels.joinToString(",") { l -> "\"${l.id}\":{" + l.shapes.withIndex().filter { it.value.isRegion }.joinToString(",") { "\"${it.index}\":\"${it.value.renk}\"" } + "}" }
    platform.files["ilerleme.json"] = """{"full":true,"done":{$dolu}}"""
    start(full = false); pass(900); shot("$cihaz-$dil-ana")
    rule.runOnUiThread { game.screen = Screen.Album }; pass(900); rule.onNodeWithTag("album_list").performScrollToIndex(68); pass(400); shot("$cihaz-$dil-album")
    for (id in listOf("ejderha", "tekboynuz", "sato", "okyanus")) { rule.runOnUiThread { game.screen = Screen.Play(game.levels.indexOfFirst { it.id == id }) }; pass(900); play(id, "$cihaz-$dil-$id") }
  }
  @Config(qualifiers = "w440dp-h956dp-xxhdpi") @Test fun `iPhone`() = cek("iphone")
  @Config(qualifiers = "w1032dp-h1376dp-xhdpi") @Test fun `iPad`() = cek("ipad")
}
class StoreTrTest : StoreShots("tr")
class StoreEnTest : StoreShots("en")
