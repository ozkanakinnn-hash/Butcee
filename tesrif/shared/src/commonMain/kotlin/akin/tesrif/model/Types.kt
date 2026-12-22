package akin.tesrif.model

/** Etkinlik türü: ad, üst satır, tören adı, hazır metinler ve başlangıç tasarımı. Her metin Türkçe + İngilizce. */
class EventType(
  val id: String, private val name: Pair<String, String>, private val lead: Pair<String, String>, private val ceremony: Pair<String, String>, val design: String,
  /** İki isim (gelin ve damat gibi) mi, tek isim mi */ val pair: Boolean, private val messages: List<Pair<String, String>>, val hour: Int = 19,
) {
  fun name(en: Boolean) = pick(name, en)
  fun lead(en: Boolean) = pick(lead, en)
  fun ceremony(en: Boolean) = pick(ceremony, en)
  fun messages(en: Boolean) = messages.map { pick(it, en) }
  private fun pick(p: Pair<String, String>, en: Boolean) = if (en) p.second else p.first
}

val EVENT_TYPES = listOf(
  EventType("dugun", "Düğün" to "Wedding", "Düğünümüze davetlisiniz" to "Together with our families", "Düğün" to "Wedding", "kemer-gul", true, listOf(
    "Birlikte çıktığımız bu yolun ilk gününde sizi de aramızda görmekten mutluluk duyarız." to "We would be delighted to have you with us on the first day of our life together.",
    "Bir ömür sürecek mutluluğumuza şahitlik etmeniz dileğiyle." to "Please join us as we begin a lifetime of happiness.",
    "Sevgimizi sevdiklerimizle taçlandırıyoruz. Varlığınız bize güç verecek." to "We are celebrating our love with the people we love most.")),
  EventType("nisan", "Nişan" to "Engagement", "Nişanlanıyoruz" to "We are getting engaged", "Nişan" to "Engagement party", "sakayik", true, listOf(
    "Mutluluğa ilk adımımızı atarken sizi de yanımızda görmek isteriz." to "Join us as we take our first step towards forever.",
    "Yüzüklerimiz takılırken yanımızda olursanız çok mutlu oluruz." to "We would love you to be there as we exchange rings.")),
  EventType("soz", "Söz" to "Promise ceremony", "Sözleniyoruz" to "We are making our promise", "Söz" to "Promise ceremony", "katmer", true, listOf(
    "Ailelerimizin huzurunda birbirimize söz veriyoruz. Aramızda olmanızı dileriz." to "We are making our promise in front of our families and hope you will join us.")),
  EventType("nikah", "Nikâh" to "Civil ceremony", "Evleniyoruz" to "We are getting married", "Nikâh" to "Civil ceremony", "zeytin", true, listOf(
    "Nikâh törenimizde sizi de aramızda görmekten mutluluk duyarız." to "We would be honoured to have you at our wedding ceremony.",
    "“Evet” dediğimiz anı sizinle paylaşmak isteriz." to "We would love to share the moment we say “I do” with you."), 14),
  EventType("kina", "Kına gecesi" to "Henna night", "Kına geceme davetlisiniz" to "Please join my henna night", "Kına gecesi" to "Henna night", "kina", false, listOf(
    "Kınamız yakılırken, türküler söylenirken yanımda olmanızı dilerim." to "Come and sing with us as the henna is applied.",
    "Baba evinden ayrılmadan önce son kez hep birlikte gülüp eğlenelim." to "One last night of laughter before I leave my family home.")),
  EventType("sunnet", "Sünnet düğünü" to "Circumcision feast", "Sünnet düğünümüze davetlisiniz" to "Please join our celebration", "Sünnet düğünü" to "Circumcision feast", "sunnet", false, listOf(
    "Oğlumuzun bu mutlu gününde sizleri de aramızda görmekten onur duyarız." to "We would be honoured to have you with us on our son’s special day.",
    "Erkekliğe ilk adımımı atıyorum. Sevincimi paylaşmaya bekliyorum." to "I am taking a big step. Come and share my joy.")),
  EventType("mevlit", "Mevlit" to "Mevlid gathering", "Mevlidimize davetlisiniz" to "Please join our Mevlid", "Mevlit" to "Mevlid", "zambak", false, listOf(
    "Okutacağımız Mevlid-i Şerif’e teşriflerinizi ve dualarınızı bekleriz." to "We kindly invite you to join us in prayer at our Mevlid gathering."), 14),
  EventType("iftar", "İftar" to "Iftar dinner", "İftar soframıza davetlisiniz" to "Please join our iftar table", "İftar" to "Iftar", "fener", false, listOf(
    "Ramazan’ın bereketini aynı sofrada paylaşmak dileğiyle." to "Let us share the blessings of Ramadan at the same table.")),
  EventType("bebek", "Bebek mevlidi ve partisi" to "Baby celebration", "Hoş geldin bebek" to "Welcome, little one", "Hoş geldin bebek" to "Welcome party", "bebek", false, listOf(
    "Ailemizin en yeni üyesiyle tanışmaya bekliyoruz." to "Come and meet the newest member of our family.",
    "Minik ayakların sesi evimizi doldurdu. Sevincimize ortak olun." to "Tiny feet have filled our home. Come share our joy."), 14),
  EventType("cinsiyet", "Cinsiyet partisi" to "Gender reveal", "Kız mı, erkek mi?" to "Boy or girl?", "Cinsiyet partisi" to "Gender reveal", "patik", true, listOf(
    "Bebeğimizin cinsiyetini sizinle birlikte öğreneceğiz." to "We will find out together with you."), 15),
  EventType("disbugdayi", "Diş buğdayı" to "First tooth party", "Diş buğdayıma davetlisiniz" to "You are invited to my first tooth party", "Diş buğdayı" to "First tooth party", "basak", false, listOf(
    "İlk dişim çıktı! Buğdaylar pişti, sizi bekliyorum." to "My first tooth is here! Come celebrate with me."), 14),
  EventType("dogumgunu", "Doğum günü" to "Birthday", "Doğum günüme davetlisiniz" to "You are invited to my birthday", "Doğum günü partisi" to "Birthday party", "mum", false, listOf(
    "Yeni yaşıma sevdiklerimle girmek istiyorum." to "I want to start my new year with the people I love.",
    "Pasta hazır, müzik hazır. Bir sen eksiksin!" to "Cake is ready, music is ready. All we need is you!")),
  EventType("cocuk", "Çocuk doğum günü" to "Kids’ birthday", "Doğum günüme davetlisin" to "You are invited to my birthday", "Doğum günü partisi" to "Birthday party", "puantiye", false, listOf(
    "Pasta, oyun ve balonlar hazır. Bir sen eksiksin!" to "Cake, games and balloons are ready. All we need is you!"), 14),
  EventType("mezuniyet", "Mezuniyet" to "Graduation", "Mezun oluyorum" to "I am graduating", "Mezuniyet" to "Graduation", "kep", false, listOf(
    "Emeklerimin karşılığını aldığım bu günü sizinle kutlamak istiyorum." to "I would love to celebrate this milestone with you.")),
  EventType("yildonumu", "Yıl dönümü" to "Anniversary", "Yıl dönümümüze davetlisiniz" to "Join us for our anniversary", "Yıl dönümü" to "Anniversary", "kadeh", true, listOf(
    "Birlikte geçen yıllarımızı sevdiklerimizle kutluyoruz." to "We are celebrating our years together with the people we love.")),
  EventType("veda", "Bekârlığa veda" to "Bachelor(ette) party", "Bekârlığa veda" to "One last night out", "Bekârlığa veda" to "Bachelor(ette) party", "disko", false, listOf(
    "Son bekâr gecem, en iyi ekip. Orada görüşürüz!" to "Last single night, best crew. See you there!"), 21),
  EventType("acilis", "Açılış" to "Grand opening", "Açılışımıza davetlisiniz" to "Join us for our opening", "Açılış" to "Grand opening", "ahsap", false, listOf(
    "Yeni yerimizin açılışında sizi aramızda görmekten mutluluk duyarız." to "We would be delighted to welcome you at the opening of our new place."), 14),
  EventType("kurumsal", "Kurumsal davet" to "Corporate event", "Davetlisiniz" to "You are invited", "Davet" to "Event", "salon", false, listOf(
    "Etkinliğimize katılımınızdan onur duyarız." to "We would be honoured by your presence at our event.")),
  EventType("asker", "Asker eğlencesi" to "Army send-off", "Asker eğlenceme davetlisiniz" to "Join my send-off", "Asker eğlencesi" to "Send-off party", "cizgi", false, listOf(
    "Vatani görevime uğurlanırken sizi de yanımda görmek isterim." to "I would love to have you there as I leave for my military service.")),
  EventType("diger", "Başka bir davet" to "Something else", "Davetlisiniz" to "You are invited", "Davet" to "Event", "foto-krem", false, listOf(
    "Bu güzel günde sizi de aramızda görmek isteriz." to "We would love to have you with us on this lovely day.")),
)
fun eventType(id: String): EventType = EVENT_TYPES.find { it.id == id } ?: EVENT_TYPES.last()

/** Hazır yapılacaklar: metin ve ana törenden kaç gün önce. */
fun starterTodos(type: String, en: Boolean): List<Pair<String, Int>> {
  val wedding = listOf(180 to ("Salon ya da mekânı ayırt" to "Book the venue"), 150 to ("Nikâh başvurusu için belgeleri öğren" to "Check the paperwork for the ceremony"), 120 to ("Fotoğrafçıyla anlaş" to "Book a photographer"), 120 to ("Gelinlik ve damatlık seç" to "Choose the outfits"),
    90 to ("Müzik ve orkestra" to "Book the music"), 60 to ("Davetli listesini tamamla" to "Finish the guest list"), 45 to ("Davetiyeleri gönder" to "Send the invitations"), 30 to ("Nikâh şekeri ve hediyelikler" to "Order the favours"), 21 to ("Gelin arabası" to "Arrange the wedding car"), 10 to ("Masa düzenini yap" to "Plan the tables"), 7 to ("Kişi sayısını mekâna bildir" to "Give the venue the final count"))
  val small = listOf(30 to ("Mekânı ayarla" to "Arrange the venue"), 21 to ("Davetli listesini tamamla" to "Finish the guest list"), 14 to ("Davetiyeleri gönder" to "Send the invitations"), 7 to ("Pasta ve ikramları sipariş et" to "Order the cake and food"), 3 to ("Kişi sayısını kesinleştir" to "Confirm the final count"), 1 to ("Süsleme ve alışveriş" to "Decorations and shopping"))
  val henna = listOf(30 to ("Bindallı ve kıyafet" to "Choose the outfits"), 14 to ("Kına, mum ve tepsi" to "Henna, candles and tray"))
  val list = when (type) { "dugun", "nikah" -> wedding; "kina" -> (henna + small).sortedByDescending { it.first }; else -> small }
  return list.map { (d, p) -> (if (en) p.second else p.first) to d }
}
