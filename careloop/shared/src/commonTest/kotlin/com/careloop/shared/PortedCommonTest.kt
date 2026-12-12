package com.careloop.shared

import com.careloop.shared.compat.JSONArray
import com.careloop.shared.compat.JSONObject
import com.careloop.shared.compat.format
import com.careloop.shared.security.Crypto
import com.careloop.shared.ui.extractReminderTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PortedCommonTest {
    @Test
    fun sha256KnownVectors() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Crypto.hex(Crypto.sha256(ByteArray(0))))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Crypto.hex(Crypto.sha256("abc".encodeToByteArray())))
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            Crypto.hex(Crypto.sha256("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()))
        )
    }

    @Test
    fun hmacAndPbkdf2KnownVectors() {
        // RFC 4231 test case 2
        assertEquals(
            "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            Crypto.hex(Crypto.hmacSha256("Jefe".encodeToByteArray(), "what do ya want for nothing?".encodeToByteArray()))
        )
        // RFC 7914 §11 PBKDF2-HMAC-SHA256 ("passwd", "salt", c=1, dkLen=64)
        assertEquals(
            "55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc49ca9cccf179b645991664b39d77ef317c71b845b1e30bd509112041d3a19783",
            Crypto.hex(Crypto.pbkdf2Sha256("passwd".encodeToByteArray(), "salt".encodeToByteArray(), 1, 64))
        )
    }

    @Test
    fun stringFormatSubset() {
        assertEquals("08:05", "%02d:%02d".format(8, 5))
        assertEquals("36.6", "%.1f".format(36.55))
        assertEquals("-1.25", "%.2f".format(-1.25))
        assertEquals("7 mg 100%", "%d %s 100%%".format(7, "mg"))
        assertEquals("3", String.format(Unit, "%.0f", 2.6))
    }

    @Test
    fun jsonShimProducesValidJson() {
        val o = JSONObject().put("a", 1).put("b", JSONArray(listOf("x", 2))).put("n", JSONObject.NULL)
        assertEquals("""{"a":1,"b":["x",2],"n":null}""", o.toString())
    }

    @Test
    fun deepLinkParsing() {
        val r = extractReminderTarget("careloop://reminder?medId=m1&patientId=p1&time=08:00")
        assertEquals("m1", r?.medId); assertEquals("p1", r?.patientId); assertEquals("08:00", r?.timeStr)
        assertEquals(true, extractReminderTarget("careloop://appointment?patientId=p2")?.openAppointmentsTab)
        assertNull(extractReminderTarget("https://example.com/reminder?medId=x"))
        assertNull(extractReminderTarget("careloop://invite?code=ABCDEFGH"))
    }
}
