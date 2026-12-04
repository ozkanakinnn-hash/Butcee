import SwiftUI

struct HomeView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @EnvironmentObject var prayers: PrayerService
  @StateObject private var ticker = Ticker()
  var selectTab: (Int) -> Void = { _ in }
  @State private var showLocation = false
  @ObservedObject private var locator = AutoLocator.shared

  var body: some View {
    let now = ticker.now
    let todayKey = DateUtil.dateKey(now)
    let ramadanDay = RamadanCalendar.dayOfRamadan(now)
    let countdown = PrayerTimeUtils.countdown(prayers.today, fastingDates: store.fastingDates, now: now)
    let fastingToday = store.isFastingDay(todayKey)
    let name = store.userName.isEmpty ? t("Değerli Kardeşimiz") : store.userName

    ScrollView {
      VStack(spacing: 16) {
        if ramadanDay != nil { RamadanLanternGarland().padding(.horizontal, -16) }
        else if Festival.today(now) != nil { RamadanLanternGarland(colors: FestiveColors.bayram).padding(.horizontal, -16) }
        header(name: name)
        if let d = ramadanDay {
          VStack(spacing: 8) { RamadanDayBadge(day: d); RamadanMahyaBar(day: d) }
        }
        if let f = Festival.today(now) { FestiveGreetingCard(festival: f, name: name) }
        // Bugün halkası (kılınan vakitler + seri) ve geri sayım tek kartta
        PrayerHeroCard(times: prayers.today, now: now, countdown: countdown,
                       ramadanWatermark: ramadanDay != nil, openTracking: { selectTab(2) })
        QuickActionsRow(times: prayers.today, now: now)
        if ramadanDay != nil { DailyProgressCard(times: prayers.today, now: now, ramadanDay: ramadanDay) }
        if fastingToday { FastingProgressCard(times: prayers.today, now: now) }
        PrayerTimesCard(times: prayers.today, now: now)
        KazaSummaryCard()
        DailySpiritualCard()
        HolidayCountdownCard(now: now)
        if fastingToday {
          NavigationLink(value: ramadanDay.map { Route.ramadanDay(key: DateUtil.dateKey(now), day: $0) } ?? Route.recipes) {
            IftarMenuCard(ramadanDay: ramadanDay)
          }
          .buttonStyle(.plain)
          .padding(.horizontal, -16)
        }
        NameSuggestionsCard()
        AdBanner()
        PrivacyFooter()
      }
      .padding(.horizontal, 16)
      .padding(.bottom, 20)
    }
    .background(alignment: .top) { HomeHeroBackdrop() }
    .background(MidnightBackdrop())
    .foregroundStyle(p.onBackground)
    .toolbar(.hidden, for: .navigationBar)
    .sheet(isPresented: $showLocation) { LocationPickerView() }
    .refreshable { AutoLocator.shared.refreshIfEnabled(); prayers.reload() }
    .overlay(alignment: .top) {
      if let m = locator.lastMessage {
        Label(m, systemImage: "location.fill").font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onPrimary)
          .padding(.horizontal, 14).padding(.vertical, 9).background(Capsule().fill(p.primary)).padding(.top, 6)
          .transition(.move(edge: .top).combined(with: .opacity))
      }
    }
    .animation(.easeInOut, value: locator.lastMessage)
  }

  static func timeGreeting(_ date: Date = Date()) -> String {
    var hour = Calendar.current.component(.hour, from: date)
    #if DEBUG
    if UserDefaults.standard.object(forKey: "debug_hour") != nil { hour = UserDefaults.standard.integer(forKey: "debug_hour") }  // mağaza görüntüleri
    #endif
    switch hour {
    case 5..<11: return t("Hayırlı Sabahlar")
    case 11..<17: return t("Hayırlı Günler")
    case 17..<22: return t("Hayırlı Akşamlar")
    default: return t("Hayırlı Geceler")
    }
  }

  private func header(name: String) -> some View {
    VStack(alignment: .leading, spacing: 14) {
      HStack(spacing: 10) {
        // Konum: dokununca konum seçici açılır
        Button { showLocation = true } label: {
          HStack(spacing: 10) {
            Image(systemName: "person.fill").font(.system(size: 17)).foregroundStyle(Midnight.light)
              .frame(width: 40, height: 40)
              .background(Circle().fill(Midnight.card.opacity(0.75)))
              .overlay(Circle().stroke(Midnight.border, lineWidth: 1))
            Text(store.locationLabel).font(.system(size: 16, weight: .semibold)).foregroundStyle(p.onBackground).lineLimit(1).minimumScaleFactor(0.8)
            Image(systemName: "chevron.down").font(.system(size: 12, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
          }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text("\(store.locationLabel), \(t("Konum Seç"))"))
        Spacer(minLength: 4)
        NavigationLink(value: Route.notificationWizard) { headerIcon("bell") }
          .accessibilityLabel(Text(t("Bildirim Sihirbazı")))
        NavigationLink(value: Route.settings) { headerIcon("gearshape") }
          .accessibilityLabel(Text(t("Ayarlar")))
      }
      VStack(alignment: .leading, spacing: 6) {
        // İsim girilmemişse günün saatine göre selamlama (ör. "Hayırlı Akşamlar")
        Text(store.userName.isEmpty ? Self.timeGreeting() : "\(t("Merhaba")), \(name) 👋")
          .font(.system(size: 30, weight: .bold)).lineLimit(1).minimumScaleFactor(0.6)
          .shadow(color: .black.opacity(0.35), radius: 6, y: 2)
        Text(t("Sağlıklı, huzurlu ve bereketli bir gün geçirmeniz dileğiyle…"))
          .font(AppFont.playfairItalic(16)).foregroundStyle(Midnight.text.opacity(0.88))
          .fixedSize(horizontal: false, vertical: true)
          .frame(maxWidth: 240, alignment: .leading)
        Capsule().fill(LinearGradient(colors: [Midnight.accent, .clear], startPoint: .leading, endPoint: .trailing))
          .frame(width: 140, height: 2).padding(.top, 6)
      }
      .padding(.bottom, 14)
    }
    .padding(.top, 8)
  }

  private func headerIcon(_ name: String) -> some View {
    Image(systemName: name).font(.system(size: 20, weight: .medium)).foregroundStyle(Midnight.light)
      .frame(width: 40, height: 40)
      .background(Circle().fill(Midnight.card.opacity(0.55)))
      .overlay(Circle().stroke(Midnight.border.opacity(0.7), lineWidth: 1))
  }
}

/// Ana sayfa üst bölümü: gece mavisi cami görseli referanstaki gibi sağ üstte (ekran genişliğinin ~%62'si),
/// hilal zil/ayarlar hizasında, cami tabanı ana kartın hemen üstünde. Sol, üst ve alt kenarlar zemine yumuşakça karışır.
struct HomeHeroBackdrop: View {
  @Environment(\.colorScheme) private var scheme
  var body: some View {
    // Açık modda soldan geçiş daha uzun: koyu yazı gece görselinin üstüne binmesin
    let fadeEnd = scheme == .light ? 0.55 : 0.3
    GeometryReader { g in
      let w = g.size.width * 0.62
      let h = w / 1.145   // görselin en-boy oranı (900×786)
      BundleImage.image("home_mosque_night").resizable().aspectRatio(contentMode: .fill)
        .frame(width: w, height: h)
        .clipped()
        .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: fadeEnd)],
                             startPoint: .leading, endPoint: .trailing))
        .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.1),
                                     .init(color: .black, location: 0.75), .init(color: .clear, location: 1)],
                             startPoint: .top, endPoint: .bottom))
        .frame(maxWidth: .infinity, alignment: .topTrailing)
    }
    .frame(height: 280)
    .allowsHitTesting(false)
    .accessibilityHidden(true)
  }
}
