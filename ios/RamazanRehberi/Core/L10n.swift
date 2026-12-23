import Foundation

/// Uygulama dili (tr / en). Metinler Türkçe yazılır; İngilizce seçiliyse sözlükten çevrilir.
enum L10n {
  static var current: String = UserDefaults.standard.string(forKey: "key_language") ?? "tr"
  static var isEnglish: Bool { current == "en" }
  private static let prayerWords = ["İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı"]

  /// Türkçede %91, İngilizcede 91%.
  static func percent(_ n: Int) -> String { isEnglish ? "\(n)%" : "%\(n)" }

  static func t(_ tr: String) -> String {
    guard isEnglish else { return tr }
    if let v = AppContent.shared.dictionary[tr] ?? extra[tr] { return v }
    if tr.hasSuffix(" Vaktine Kalan") {
      return "Time until " + t(String(tr.dropLast(" Vaktine Kalan".count)))
    }
    for w in prayerWords where tr.hasPrefix(w + " ") {
      return t(w) + tr.dropFirst(w.count)
    }
    return tr
  }

  /// iOS sürümüne özgü ek metinler (Android sözlüğünde olmayanlar).
  static let extra: [String: String] = [
    "Başlayalım": "Let's start",
    "Devam": "Continue",
    "Daha sonra": "Later",
    "Size nasıl hitap edelim?": "What should we call you?",
    "Namaz vakitleri için konumunuzu seçin": "Choose your location for prayer times",
    "İmsaktan önce": "Before imsak",
    "İftardan önce": "Before iftar",
    "İftar hatırlatıcısı": "Iftar reminder",
    "Sahur hatırlatıcısı": "Suhoor reminder",
    "Orucunuzu hurma veya suyla açın • Afiyet olsun": "Break your fast with dates or water • Enjoy",
    "İftar vakti! Allah kabul etsin 🤲": "Iftar time! May Allah accept your fast 🤲",
    "Bildirim Sihirbazı • Ezan gelmiyor mu?": "Notification wizard • No adhan?",
    "İznik Çinisi": "Iznik Tile",
    "Zümrüt": "Emerald",
    "Saray": "Palace",
    "🔒 Planınız, takviminiz ve kayıtlarınız cihazınızda kalır. Hesap, reklam ve izleme yok.": "🔒 Your plan, calendar and records stay on your device. No account, no ads, no tracking.",
    // Midnight Blue tasarımı
    "Kıldım": "Prayed",
    "Kılındı": "Prayed",
    "Sağlıklı, huzurlu ve bereketli bir gün geçirmeniz dileğiyle…": "Wishing you a healthy, peaceful and blessed day…",
    "Diyanet İşleri Başkanlığı": "Presidency of Religious Affairs (Diyanet)",
    "Gece mavisi tema tüm ekranlarda kullanılır": "The midnight blue theme is used on every screen",
    "Takip": "Tracking",
    "kılındı": "prayed",
    "gün seri": "day streak",
    "Kıldıkça işaretleyin": "Mark as you pray",
    "Kaçırılan vakitler otomatik eklenir": "Missed prayers are added automatically",
    "kalan": "remaining",
    "Kalan": "Remaining",
    "Kıldığınız vakte dokunun": "Tap a prayer once you have prayed it",
    "Kur'an-ı Kerim, kıble, kaza, hatim ve takvim": "Quran, qibla, missed prayers, khatm and calendar",
    "Yaklaşık vakit: Diyanet tablosu indirilemedi, internete bağlanınca düzelir": "Approximate times: the official Diyanet table could not be downloaded; it updates once you are online",
    "Ana Sayfa": "Home",
    "Kur'an-ı Kerim": "Holy Quran",
    "Ramazan Rehberi": "Ramadan Guide",
    "Takvim": "Calendar",
    "Ayet & Dua": "Verse & Dua",
    "Dahası": "More",
    "Merhaba": "Hello",
    "Hayırlı Sabahlar": "Good Morning", "Hayırlı Günler": "Good Day",
    "Hayırlı Akşamlar": "Good Evening", "Hayırlı Geceler": "Good Night",
    "Değerli Kardeşimiz": "Dear Friend",

    "Zikirmatik": "Tasbih Counter",
    "Toplam": "Total",
    "Sonra": "Next",
    "İmsak": "Imsak", "Güneş": "Sunrise", "Öğle": "Dhuhr", "İkindi": "Asr", "Akşam": "Maghrib", "Yatsı": "Isha",
    "İmsaka Kalan Vakit": "Time until Imsak",
    "İftara Kalan Vakit": "Time until Iftar",
    "Teravihe Kalan Vakit": "Time until Tarawih",
    "İmsak (Sahur)": "Imsak (Suhoor)",
    "Akşam (İftar)": "Maghrib (Iftar)",
    "Yatsı (Teravih)": "Isha (Tarawih)",



    "Hadis": "Hadith",
    "Ayet": "Verse",
    "Dua": "Dua",


    "Kaza Namazı": "Qada Prayers",
    "Hatim Takibi": "Khatm Tracker",
    "Bildirim Sihirbazı": "Notification Wizard",
    "Kıble Bulucu": "Qibla Finder",
    "Orucun Faydaları": "Benefits of Fasting",
    "Dinî Faydalar": "Spiritual Benefits",
    "Tıbbi Faydalar": "Health Benefits",
    "İftar Önerileri": "Iftar Tips",
    "Sahur Önerileri": "Suhoor Tips",
    "Günün İftar Menüsü": "Today's Iftar Menu",
    "Günün Sahur Menüsü": "Today's Suhoor Menu",
    "Çorba": "Soup", "Ana Yemek": "Main Course", "Yardımcı Lezzet": "Side", "Tatlı": "Dessert",
    "SICAK BAŞLANGIÇ": "WARM START", "PROTEİN": "PROTEIN", "TAM TAHIL & SEBZE": "WHOLE GRAIN & VEG", "İÇECEK & MEYVE": "DRINK & FRUIT",
    "Günün": "Today's", "Sahur": "Suhoor", "Menü Önerisi": "Menu Suggestion",
    "İmsaktan önce bitirin": "Finish before imsak",
    "Bol su için, tuzludan kaçının": "Drink plenty of water, avoid salty food",
    "Sureler": "Surahs",
    "Sure adı, cüz no veya anlam ara": "Search surah, juz or meaning",
    "Arapça": "Arabic", "Okunuş": "Transliteration", "Meal": "Translation",
    "Sayfa": "Page", "Cüz": "Juz",
    "Bugün": "Today",
    "Oruç tutacağım": "I will fast",
    "Oruç planını kaldır": "Remove fast plan",
    "Oruç Planla": "Plan a Fast",
    "Bu Yıl Toplam": "This Year",
    "Ramazan": "Ramadan",
    "Kaza Borcu": "Qada Debt",
    "Sıfırla": "Reset",
    "Zikri sıfırlamak istiyor musunuz?": "Reset the counter?",
    "Vazgeç": "Cancel",
    "Ayarlar": "Settings",
    "Dil": "Language",
    "Tema": "Theme",
    "Bildirimi Test Et": "Test Notification",
    "Bildirim izni ver": "Allow notifications",
    "Orucun tamamlanan kısmı": "Fast completed",
    "İftara": "Until iftar",
    "Konum Seç": "Choose Location",
    "Ülke": "Country", "İl": "Province", "İlçe": "District",
    "Gizlilik Politikası": "Privacy Policy",
    "Ana Ekran Widget'ları": "Home Screen Widgets",
    "Kıble": "Qibla",
    "📖 Sureler": "📖 Surahs",
    "🏆 Hatim Takibi": "🏆 Khatm Tracker",
    "Oku": "Read",
    "📍 Konumu otomatik takip et (GPS)": "📍 Follow my location automatically (GPS)",
    "Başka şehre gidince namaz vakitleri kendiliğinden güncellenir": "Prayer times update by themselves when you travel",
    "(GPS koordinatına göre)": "(by GPS coordinates)",
    "📍 Konumumu otomatik bul (GPS)": "📍 Find my location automatically (GPS)",
    "Vakit hesaplama": "Prayer time calculation",
    "Vakit hesaplama yöntemi": "Calculation method",
    "İkindi vakti": "Asr time",
    "Standart (Şafii, Mâlikî, Hanbelî)": "Standard (Shafi'i, Maliki, Hanbali)",
    "Hanefi": "Hanafi",
    "Türkiye'de Diyanet'in resmi vakitleri kullanılır. Yurt dışında bulunduğunuz yerdeki caminin kullandığı yöntemi seçebilirsiniz.": "In Türkiye the official Diyanet times are used. Abroad, choose the method your local mosque follows.",
    "ISNA (Kuzey Amerika)": "ISNA (North America)",
    "Ümmü'l-Kurâ (Mekke)": "Umm al-Qura (Makkah)",
    "Mısır Genel Araştırma": "Egyptian General Authority",
    "UOIF (Fransa)": "UOIF (France)",
  ]
}

/// Kısayol: Kotlin'deki t() ile aynı.
@inline(__always) func t(_ tr: String) -> String { L10n.t(tr) }
