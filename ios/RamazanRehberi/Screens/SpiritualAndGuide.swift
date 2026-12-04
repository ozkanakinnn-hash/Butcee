import SwiftUI

// MARK: - Ayet & Dua sekmesi

struct SpiritualView: View {
  @Environment(\.palette) var p
  let item = AppContent.shared.spiritualToday()

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        HStack(spacing: 10) {
          Image(systemName: "book").font(.system(size: 22)).foregroundStyle(Midnight.light)
          Text(t("Günün Ayet & Hadisi")).font(.system(size: 26, weight: .bold))
        }
        Text(t("Gününüzü aydınlatacak ayet-i kerime, hadis-i şerif ve dua.")).font(.system(size: 14)).foregroundStyle(p.onSurfaceVariant)
        VStack(spacing: 8) {
          Image("ic_quran_rahle").resizable().scaledToFit().frame(height: 60)
          Text(t("Mübarek Kur'an İklimi")).font(AppFont.playfair(20))
          Text(t("“Kur'an okuyunuz; zira o, kıyamet gününde okuyanlarına şefaatçi olarak gelecektir.”"))
            .font(.system(size: 13)).italic().multilineTextAlignment(.center).foregroundStyle(p.onSurfaceVariant)
          Text("— Müslim, Müsâfirîn 252").font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity).padding(18).card()
        block(t("📖 GÜNÜN AYETİ"), arabic: item.verseArabic, text: item.verseTurkish, source: item.verseSource)
        block(t("💬 GÜNÜN HADİSİ"), arabic: nil, text: item.hadithTurkish, source: item.hadithSource)
        block(t("🤲 GÜNÜN DUASI"), arabic: nil, text: item.prayerTurkish, source: item.prayerSource)
        VStack(spacing: 6) {
          Text(L10n.isEnglish ? "✨ DIVINE NAME OF THE DAY" : "✨ GÜNÜN ESMASI").font(.system(size: 12, weight: .bold)).tracking(1).foregroundStyle(Midnight.light)
          Text(item.esmaArabic).font(AppFont.amiri(30, bold: true)).foregroundStyle(Midnight.light)
          Text(item.esmaTurkish).font(.system(size: 17, weight: .bold))
          Text(item.esmaMeaning).font(.system(size: 14)).multilineTextAlignment(.center).foregroundStyle(p.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity).padding(18).card()
        HStack(spacing: 10) {
          Button { ShareHelper.share(items: [shareText]) } label: {
            Label(t("Paylaş"), systemImage: "square.and.arrow.up").frame(maxWidth: .infinity).padding(14)
              .foregroundStyle(p.onPrimary).background(RoundedRectangle(cornerRadius: 14).fill(p.primary))
          }
          Button { UIPasteboard.general.string = shareText } label: {
            Label(t("Kopyala"), systemImage: "doc.on.doc").frame(maxWidth: .infinity).padding(14).card(radius: 14)
          }
        }.buttonStyle(.plain)
        AdBanner()
      }
      .padding(16)
    }
    .screen()
    .toolbar(.hidden, for: .navigationBar)
  }

  private func block(_ title: String, arabic: String?, text: String, source: String) -> some View {
    VStack(spacing: 10) {
      Text(title).font(.system(size: 12, weight: .bold)).tracking(1).foregroundStyle(Midnight.light)
      if let a = arabic, !a.isEmpty { Text(a).font(AppFont.amiri(24)).foregroundStyle(Midnight.light).multilineTextAlignment(.center) }
      Text("“\(text)”").font(.system(size: 16)).italic().multilineTextAlignment(.center)
      Text("— \(source)").font(.system(size: 12, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
    }
    .frame(maxWidth: .infinity).padding(18).card()
  }

  var shareText: String {
    "📖 \(item.verseTurkish)\n— \(item.verseSource)\n\n💬 \(item.hadithTurkish)\n— \(item.hadithSource)\n\n🤲 \(item.prayerTurkish)\n— \(item.prayerSource)\n\n" + "Ezan & Vakit"
  }
}

// MARK: - Ramazan Rehberi

struct RamadanGuideView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var prayers: PrayerService
  @State private var tab = 0

  var body: some View {
    let ramadanDay = RamadanCalendar.dayOfRamadan()
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        DailyProgressCard(times: prayers.today, now: AppClock.now(), ramadanDay: ramadanDay)
        NavigationLink(value: Route.ramadanCalendar) {
          HStack(spacing: 12) {
            Image(systemName: "calendar").font(.system(size: 20, weight: .semibold)).foregroundStyle(.white)
              .frame(width: 44, height: 44).background(Circle().fill(Midnight.selectedFill))
            VStack(alignment: .leading, spacing: 2) {
              Text(L10n.isEnglish ? "30-Day Ramadan Calendar" : "30 Günlük Ramazan Takvimi").font(.system(size: 16, weight: .bold)).foregroundStyle(p.onBackground)
              Text(L10n.isEnglish ? "Daily progress, menus, notes and statistics" : "Günlük ilerleme, menü, not ve istatistikler")
                .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
            }
            Spacer()
            Image(systemName: "chevron.right").font(.system(size: 12, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
          }
          .padding(14).card(radius: 20)
        }
        .buttonStyle(.plain)
        if let d = ramadanDay {
          VStack(alignment: .leading, spacing: 6) {
            Text(L10n.isEnglish ? "🌙 Today's Tip" : "🌙 Günün Bilgisi").font(.system(size: 13, weight: .bold)).foregroundStyle(Midnight.light)
            Text(AppContent.shared.tipForDay(d).text).font(.system(size: 15))
          }.padding(16).frame(maxWidth: .infinity, alignment: .leading).card()
        }
        Text(t("Orucun Faydaları")).font(.system(size: 20, weight: .bold))
        PillTabs(items: [t("Dinî Faydalar"), t("Tıbbi Faydalar")], selection: $tab)
        ForEach(Array((tab == 0 ? AppContent.shared.religiousBenefits : AppContent.shared.medicalBenefits).enumerated()), id: \.offset) { _, b in
          VStack(alignment: .leading, spacing: 6) {
            Text(b.title.text).font(.system(size: 15, weight: .bold)).foregroundStyle(Midnight.light)
            Text(b.body.text).font(.system(size: 14))
            if !b.source.isEmpty { Text("— \(b.source)").font(.system(size: 11, weight: .semibold)).foregroundStyle(p.onSurfaceVariant) }
          }.padding(14).frame(maxWidth: .infinity, alignment: .leading).card(radius: 16)
        }
        if tab == 1 {
          Text("⚕️ " + AppContent.shared.medicalNote.text).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
            .padding(12).background(RoundedRectangle(cornerRadius: 12).fill(Midnight.well))
        }
        tips(t("İftar Önerileri"), "🍽️", AppContent.shared.iftarTips)
        tips(t("Sahur Önerileri"), "🌙", AppContent.shared.sahurTips)
        IftarMenuCard(ramadanDay: ramadanDay).padding(.horizontal, -16)
        NavigationLink(value: Route.recipes) {
          HStack(spacing: 12) {
            RecipeIcon(course: .main, tags: [.et])
            VStack(alignment: .leading, spacing: 2) {
              Text(L10n.isEnglish ? "Iftar Recipes" : "İftar Tarifleri").font(.system(size: 16, weight: .bold)).foregroundStyle(p.onBackground)
              Text(L10n.isEnglish ? "\(RecipeBook.all.count) recipes • servings, favorites, diet" : "\(RecipeBook.all.count) tarif • porsiyon, favori, beslenme tercihi")
                .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
            }
            Spacer()
            Image(systemName: "chevron.right").font(.system(size: 12, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
          }
          .padding(14).card(radius: 20)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("open_recipes")
        NavigationLink(value: Route.family) {
          HStack(spacing: 12) {
            Image(systemName: "figure.2.and.child.holdinghands").font(.system(size: 20, weight: .semibold)).foregroundStyle(.white)
              .frame(width: 44, height: 44).background(Circle().fill(Midnight.selectedFill))
            VStack(alignment: .leading, spacing: 2) {
              Text(L10n.isEnglish ? "Family & Kids" : "Aile & Çocuk").font(.system(size: 16, weight: .bold)).foregroundStyle(p.onBackground)
              Text(L10n.isEnglish ? "Family goals, kids' activities and stars" : "Aile hedefleri, çocuk etkinlikleri ve yıldızlar")
                .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
            }
            Spacer()
            Image(systemName: "chevron.right").font(.system(size: 12, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
          }
          .padding(14).card(radius: 20)
        }
        .buttonStyle(.plain)
        SahurMenuCard(ramadanDay: ramadanDay, imsak: prayers.today.imsak).padding(.horizontal, -16)
        AdBanner()
        PrivacyFooter()
      }
      .padding(16)
    }
    .screen()
    .navigationTitle(t("Ramazan Rehberi"))
  }

  private func tips(_ title: String, _ emoji: String, _ list: [Bi]) -> some View {
    VStack(alignment: .leading, spacing: 10) {
      Text("\(emoji) \(title)").font(.system(size: 18, weight: .bold))
      ForEach(Array(list.enumerated()), id: \.offset) { i, tip in
        HStack(alignment: .top, spacing: 10) {
          Text("\(i + 1)").font(.system(size: 12, weight: .bold)).foregroundStyle(p.onPrimary)
            .frame(width: 22, height: 22).background(Circle().fill(p.primary))
          Text(tip.text).font(.system(size: 14))
        }
      }
    }
    .padding(16).frame(maxWidth: .infinity, alignment: .leading).card()
  }
}

// MARK: - Dahası

struct MoreHubView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData

  struct Item: Identifiable { let id = UUID(); let route: Route; let icon: String; let title: String; let sub: String; var sf = false }

  var items: [Item] {
    let en = L10n.isEnglish
    return [
      Item(route: .qibla, icon: "ic_hub_qibla", title: t("Kıble Bulucu"), sub: en ? "Compass\nKaaba direction" : "Pusula Sensörü\nKâbe İstikameti"),
      Item(route: .ramadanGuide, icon: "ic_hub_ramadan", title: t("Ramazan Rehberi"), sub: en ? "Benefits of fasting\nIftar & Suhoor" : "Orucun Faydaları\nİftar & Sahur"),
      Item(route: .recipes, icon: "fork.knife", title: en ? "Recipes" : "Tarifler", sub: en ? "Iftar recipes\nMenu & favorites" : "İftar tarifleri\nMenü & favoriler", sf: true),
      Item(route: .family, icon: "figure.2.and.child.holdinghands", title: en ? "Family & Kids" : "Aile & Çocuk", sub: en ? "Family goals\nKids' stars" : "Aile hedefleri\nÇocuk yıldızları", sf: true),
      Item(route: .kaza, icon: "ic_hub_kaza", title: t("Kaza Namazı"), sub: en ? "Count your debt\nMark as you pray" : "Borç hesapla\nKıldıkça işaretle"),
      Item(route: .calendar, icon: "ic_hub_kandil", title: t("Takvim"), sub: en ? "Fasting calendar\nReligious days" : "Oruç takvimi\nDini günler"),
      Item(route: .spiritual, icon: "ic_hub_notes", title: t("Ayet & Dua"), sub: en ? "Verse, hadith\nand prayer of the day" : "Günün ayeti\nhadisi ve duası"),
      Item(route: .hatim, icon: "ic_hub_hatim", title: t("Hatim Takibi"), sub: en ? "Juz & Surah\nProgress" : "Cüz & Sure\nİlerleme"),
      Item(route: .notificationWizard, icon: "ic_hub_bell", title: t("Bildirim Sihirbazı"), sub: en ? "No adhan?\nSet up & test" : "Ezan gelmiyor mu?\nAyarla & test et"),
      Item(route: .quranList(tab: 0), icon: "ic_hub_quran", title: t("Kur'an-ı Kerim"), sub: en ? "114 Surahs\nPage by page" : "114 Sure\nSayfa sayfa"),
      Item(route: .zikirmatik, icon: "ic_hub_tasbih", title: t("Zikirmatik"), sub: en ? "Free • 33 • 99\nTasbihat" : "Serbest • 33 • 99\nTesbihat"),
      Item(route: .widgets, icon: "ic_hub_widget", title: t("Ana Ekran Widget'ları"), sub: en ? "Prayer times\non home screen" : "Namaz vakitleri\nana ekranda"),
      Item(route: .notes, icon: "ic_hub_notes", title: en ? "Spiritual Notes" : "Manevi Notlar", sub: en ? "Your Ramadan\njournal" : "Ramazan\ngünlüğünüz"),
      Item(route: .settings, icon: "ic_hub_settings", title: t("Ayarlar"), sub: en ? "Theme, language\nNotifications" : "Tema, dil\nBildirimler"),
    ]
  }

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 12) {
        ScreenHeader(title: t("Dahası & Faydalı Araçlar"), subtitle: t("Kur'an-ı Kerim, kıble, kaza, hatim ve takvim"))
        let cols = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]
        LazyVGrid(columns: cols, spacing: 10) {
          ForEach(items.prefix(2)) { hubCard($0) }
        }
        if PremiumManager.enabled && !store.isPremium {
          NavigationLink(value: Route.premium) {
            HStack(spacing: 14) {
              Text("⭐").font(.system(size: 30))
              VStack(alignment: .leading, spacing: 4) {
                Text(t("Reklamsız Premium'a geç")).font(.system(size: 17, weight: .bold))
                Text(t("Reklamları kaldır, uygulamaya destek ol")).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
              }
              Spacer()
              Image(systemName: "chevron.right").foregroundStyle(Midnight.light)
            }
            .padding(16)
            .background(RoundedRectangle(cornerRadius: 22).fill(p.surface))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(p.primary.opacity(0.7), lineWidth: 1.2))
          }.buttonStyle(.plain)
        }
        LazyVGrid(columns: cols, spacing: 10) {
          ForEach(items.dropFirst(2)) { hubCard($0) }
        }
        AdBanner()
      }
      .padding(16)
    }
    .screen()
    .toolbar(.hidden, for: .navigationBar)
  }

  private func hubCard(_ it: Item) -> some View {
    NavigationLink(value: it.route) {
      VStack(spacing: 10) {
        ZStack {
          EightPointStar(inner: 0.82).stroke(p.primary.opacity(0.8), lineWidth: 1).frame(width: 64, height: 64)
          if it.sf {
            Image(systemName: it.icon).font(.system(size: 24, weight: .semibold)).foregroundStyle(Midnight.light)
          } else {
            Image(it.icon).resizable().renderingMode(.template).scaledToFit().foregroundStyle(Midnight.light).frame(width: 28, height: 28)
          }
        }
        Text(it.title).font(.system(size: 16, weight: .bold)).multilineTextAlignment(.center).lineLimit(2)
        Text(it.sub).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant).multilineTextAlignment(.center).lineLimit(2)
      }
      .frame(maxWidth: .infinity, minHeight: 170).padding(12).card()
    }.buttonStyle(.plain)
  }
}

// MARK: - Manevi notlar

struct NotesView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @State private var draft = ""

  var body: some View {
    List {
      Group {
      Section {
        TextField(L10n.isEnglish ? "Write a note, dua or intention…" : "Bir not, dua veya niyet yazın…", text: $draft, axis: .vertical)
        Button(t("Kaydet")) {
          let n = draft.trimmingCharacters(in: .whitespacesAndNewlines)
          guard !n.isEmpty else { return }
          store.notes.insert(DateUtil.trDate(Date()) + " • " + n, at: 0); draft = ""
        }
      }
      Section {
        ForEach(store.notes.indices, id: \.self) { i in Text(store.notes[i]) }
          .onDelete { store.notes.remove(atOffsets: $0) }
      }
      }
      .midnightRows()
    }
    .scrollContentBackground(.hidden)
    .background(MidnightBackdrop())
    .navigationTitle(L10n.isEnglish ? "Spiritual Notes" : "Manevi Notlar")
  }
}

// MARK: - Widget bilgi ekranı

struct WidgetsInfoView: View {
  @Environment(\.palette) var p
  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 14) {
        Text(L10n.isEnglish
             ? "Add widgets to your home screen:\n1. Touch and hold an empty area on the home screen.\n2. Tap “+” (or “Edit” → “Add Widget”).\n3. Search for “Ezan & Vakit”.\n4. Choose: Next Prayer, Today's Prayer Times, Verse of the Day, Fast & Iftar or Prayed (one-tap marking, iOS 17+)."
             : "Widget'ları ana ekranınıza ekleyin:\n1. Ana ekranda boş bir alana basılı tutun.\n2. “+” düğmesine (veya “Düzenle” → “Widget Ekle”) dokunun.\n3. “Ezan & Vakit”i arayın.\n4. Seçin: Sıradaki Namaz, Günün Vakitleri, Günün Manevi İklimi, Oruç & İftar veya Kıldım (tek dokunuşla işaretleme, iOS 17+).")
          .font(.system(size: 15)).padding(16).card()
        Text(L10n.isEnglish ? "Widgets also work on the lock screen (iOS 16+)." : "Widget'lar kilit ekranında da çalışır (iOS 16+).")
          .font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
      }.padding(16)
    }
    .screen()
    .navigationTitle(t("Ana Ekran Widget'ları"))
  }
}
