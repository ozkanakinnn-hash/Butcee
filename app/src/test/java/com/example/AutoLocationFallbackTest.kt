package com.example

import com.example.util.AutoLocation
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bir konum kaynağı boş dönünce öbürleri denenmeli (Aralık 2026: ağ konumu boşken GPS'e hiç geçilmiyordu). */
class AutoLocationFallbackTest {
  @Test fun emptyNetwork_fallsBackToGps() = runBlocking {
    assertEquals("gps", AutoLocation.firstFound(listOf("network", "gps")) { if (it == "gps") { delay(50); "gps" } else null })
  }
  @Test fun silentSource_doesNotBlockTheOther() = runBlocking {
    assertEquals("gps", withTimeoutOrNull(5000) { AutoLocation.firstFound(listOf("network", "gps")) { if (it == "gps") "gps" else awaitCancellation() } })
  }
  @Test fun nothingFound_isNull() = runBlocking {
    assertNull(AutoLocation.firstFound(listOf("network", "gps")) { null as String? })
    assertNull(AutoLocation.firstFound(emptyList<String>()) { it })
  }
}
