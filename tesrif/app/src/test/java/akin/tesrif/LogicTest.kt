package akin.tesrif

import akin.tesrif.data.AppJson
import akin.tesrif.data.Backup
import akin.tesrif.logic.*
import akin.tesrif.model.*
import akin.tesrif.ui.screens.endStamp
import akin.tesrif.ui.screens.money
import akin.tesrif.ui.screens.sortKey
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.junit.Assert.*
import org.junit.Test

class LogicTest {
  @Test fun `kodlar benzersiz, istenen uzunlukta ve karışan harf içermez`() {
    val all = (1..2000).map { newCode(10) }
    assertEquals(2000, all.toSet().size); assertTrue(all.all { it.length == 10 && it.none { c -> c in "0O1lI" } && it.all { c -> c.isLetterOrDigit() } })
    assertEquals(20, newCode(20).length); assertEquals(56, all.joinToString("").toSet().size)
  }
  @Test fun `telefon numarası WhatsApp biçimine döner`() {
    assertEquals("905320000000", waNumber("0532 000 00 00")); assertEquals("905320000000", waNumber("532 000 00 00")); assertEquals("905320000000", waNumber("+90 (532) 000-00-00"))
    assertEquals("4915112345678", waNumber("0049 151 12345678")); assertNull(waNumber("123")); assertNull(waNumber(""))
  }
  @Test fun `yapıştırılan liste ayrıştırılır`() {
    assertEquals(listOf("Ayşe Yılmaz" to "0532 000 00 00", "Mehmet Demir" to "", "Ali Can" to "+49 151 12345678", "Zeynep Ak" to "05551112233"),
      parseGuests("1. Ayşe Yılmaz 0532 000 00 00\nMehmet Demir\n\n- Ali Can; +49 151 12345678\nZeynep Ak,05551112233\n0532 111 22 33\nMehmet Demir"))
  }
  @Test fun `IBAN denetimi`() { assertTrue(ibanValid("TR33 0006 1005 1978 6457 8413 26")); assertFalse(ibanValid("TR33 0006 1005 1978 6457 8413 27")); assertFalse(ibanValid("TR33")); assertTrue(ibanValid("DE89370400440532013000")) }
  @Test fun `sayım son yanıtı ve çocukları hesaba katar`() {
    fun r(id: String, g: String?, yes: Boolean, n: Int, k: Int, at: Long) = Reply(id, "x", mapOf("d" to yes), n, k, "", g, at)
    val e = Event("A", Invite(), listOf(Guest("t1", "A"), Guest("t2", "B", manual = mapOf("d" to true), adults = 3), Guest("t3", "C"), Guest("t4", "D", rid = "r9")), listOf(r("r1", "t1", false, 0, 0, 1), r("r2", "t1", true, 2, 1, 5), r("r3", null, true, 1, 0, 3), r("r4", "silinmiş", false, 0, 0, 4), r("r9", null, true, 1, 0, 2)))
    val p = people(e); assertEquals(6, p.size); assertEquals(2, p.count { it.guest == null })
    assertEquals(Tally(8, 7, 1, 1, 1), tally(p, "d"))
  }
  @Test fun `bitiş saati gece yarısını geçerse ertesi güne yazılır`() { val d = LocalDate(2027, 6, 12); assertEquals("2027-06-13T01:00", endStamp(d, LocalTime(19, 0), LocalTime(1, 0))); assertEquals("2027-06-12T23:00", endStamp(d, LocalTime(19, 0), LocalTime(23, 0))) }
  @Test fun `tarih iki dilde yazılır`() { assertEquals("12 Haziran 2027 Cumartesi, 19.30", whenText("2027-06-12T19:30", false)); assertEquals("Saturday, 12 June 2027, 19:30", whenText("2027-06-12T19:30", true)); assertEquals("", whenText("", false)) }
  @Test fun `tutar ve alfabe sırası`() { assertEquals("1.250.000 ₺", money(1_250_000, "₺", false)); assertEquals("-1,500 $", money(-1500, "$", true)); assertEquals(listOf("Can", "Çağla", "Deniz", "Işıl", "İpek", "Oya", "Ömer", "Selin", "Şule"), listOf("Şule", "Ömer", "İpek", "Çağla", "Can", "Oya", "Deniz", "Selin", "Işıl").sortedBy(::sortKey)) }
  @Test fun `CSV Türkçe harfleri korur, formülü etkisizleştirir`() { val t = csv(listOf(listOf("Ayşe \"A\"", "=1+1", "+90 532"))); assertEquals("\uFEFF\"Ayşe \"\"A\"\"\";\"'=1+1\";\"+90 532\"", t) }
  @Test fun `PDF geçerli bir çapraz tablo taşır`() {
    val b = jpegPdf(ByteArray(500) { it.toByte() }, 1080, 1920); val s = b.toString(Charsets.ISO_8859_1); val x = Regex("startxref\\n(\\d+)").find(s)!!.groupValues[1].toInt()
    assertTrue(s.startsWith("%PDF")); assertTrue(s.substring(x).startsWith("xref")); Regex("(\\d{10}) 00000 n").findAll(s).forEachIndexed { i, m -> assertTrue(s.substring(m.groupValues[1].toInt()).startsWith("${i + 1} 0 obj")) }
  }
  @Test fun `yedek gidip gelir, son değişen kalır, bozuk dosya reddedilir`() {
    val e = sample(); val b = Backup.read(Backup.export(listOf(e), mapOf(e.code to "abc")))!!; assertEquals(e, b.events.single()); assertEquals("abc", b.covers[e.code])
    assertEquals("yeni", Backup.merge(listOf(e), listOf(e.copy(changedAt = e.changedAt + 1, owner = "yeni"))).single().owner)
    assertNull(Backup.read("{}")); assertNull(Backup.read("çöp"))
  }
  @Test fun `her türün tasarımı, metni ve en az üç tasarım seçeneği var`() = EVENT_TYPES.forEach { t ->
    assertTrue(t.id, DESIGNS.any { it.id == t.design && t.id in it.types }); assertTrue(t.id, DESIGNS.count { t.id in it.types } >= 5); assertTrue(starterTodos(t.id, false).isNotEmpty())
    listOf(true, false).forEach { en -> assertTrue(t.name(en).isNotBlank() && t.lead(en).isNotBlank() && t.messages(en).all { it.isNotBlank() }) }
  }
  @Test fun `eski kayıtta olmayan alanlar varsayılanla dolar`() { val u = AppJson.decodeFromString(UserState.serializer(), """{"events":[{"code":"AAAAAAAAAA","invite":{"a":"X"},"bilinmeyen":1}]}"""); assertEquals("X", u.events[0].invite.a); assertTrue(u.events[0].invite.rsvp) }
  @Test fun `yayımlama eksikleri ve yayındaki değişiklik bulunur`() {
    val app = appState(user = liveUser()); val e = app.events.single(); assertEquals(Status.LIVE, app.status(e))
    app.invite(e.code) { it.copy(a = "Derin") }; assertEquals(Status.CHANGED, app.status(app.events.single())); app.invite(e.code) { it.copy(a = "Defne ") }; assertEquals(Status.LIVE, app.status(app.events.single()))
    val bad = Invite(cers = listOf(Ceremony("a", "Düğün", "")), iban = Iban("TR1"), album = "http://x.com", contact = Contact("a", "12"))
    assertEquals(listOf(Section.NAMES, Section.PLACE, Section.GIFT, Section.ALBUM, Section.CONTACT), app.missing(bad).map { it.first }); assertTrue(app.missing(e.invite).isEmpty())
  }
  @Test fun `çevrimdışı yayımlama hata verir, davet taslak kalır`() { val app = appState(user = UserState(events = listOf(sample()))); app.publish(sample().code); while (app.busy) Thread.sleep(5); assertEquals(Status.DRAFT, app.status(app.events.single())); assertTrue(app.message!!.contains("Sunucuya ulaşılamadı")); assertFalse(app.busy) }
}
