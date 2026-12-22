package akin.tesrif.logic

/** Tek JPEG'i sayfayı kaplayan tek sayfalık PDF'e koyar (9:16 davetiye). */
fun jpegPdf(jpeg: ByteArray, width: Int, height: Int): ByteArray {
  val w = 425; val h = w * height / width // 15 cm genişlik (72 nokta = 1 inç)
  val draw = "q $w 0 0 $h 0 0 cm /I Do Q"
  val parts = ArrayList<ByteArray>(); val offsets = ArrayList<Int>(); var at = 0
  fun put(b: ByteArray) { parts += b; at += b.size }
  fun obj(n: Int, body: String) { offsets += at; put("$n 0 obj\n$body\nendobj\n".encodeToByteArray()) }
  put("%PDF-1.4\n".encodeToByteArray())
  obj(1, "<</Type/Catalog/Pages 2 0 R>>")
  obj(2, "<</Type/Pages/Kids[3 0 R]/Count 1>>")
  obj(3, "<</Type/Page/Parent 2 0 R/MediaBox[0 0 $w $h]/Resources<</XObject<</I 4 0 R>>>>/Contents 5 0 R>>")
  offsets += at
  put("4 0 obj\n<</Type/XObject/Subtype/Image/Width $width/Height $height/ColorSpace/DeviceRGB/BitsPerComponent 8/Filter/DCTDecode/Length ${jpeg.size}>>\nstream\n".encodeToByteArray()); put(jpeg); put("\nendstream\nendobj\n".encodeToByteArray())
  obj(5, "<</Length ${draw.length}>>\nstream\n$draw\nendstream")
  val xref = at
  put(("xref\n0 6\n0000000000 65535 f \n" + offsets.joinToString("") { it.toString().padStart(10, '0') + " 00000 n \n" } + "trailer\n<</Size 6/Root 1 0 R>>\nstartxref\n$xref\n%%EOF\n").encodeToByteArray())
  val out = ByteArray(at); var i = 0
  for (p in parts) { p.copyInto(out, i); i += p.size }
  return out
}
