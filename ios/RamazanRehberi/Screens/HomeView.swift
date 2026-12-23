import SwiftUI

struct HomeView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @EnvironmentObject var prayers: PrayerService
  @StateObject private var ticker = Ticker()
  @StateObject private var planModel = PlanModel()
  var selectTab: (Int) -> Void = { _ in }
  @State private var showLocation = false
  @ObservedObject private var locator = AutoLocator.shared

  var body: some View {
    let now = ticker.now
    let todayKey = DateUtil.dateKey(now)
    let ramadanDay = RamadanCalendar.dayOfRamadan(now)
    let countdown = PrayerTimeUtils.countdown(prayers.today, fastingDates: store.fastingDates, now: now)
    let fastingToday = store.isFastingDay(todayKey)
    let _ = store.planVersion
    let setUp = PlanStore.isSetUp
    let name = store.userName.isEmpty ? t("Değerli Kardeşimiz") : store.userName

    ScrollViewReader { proxy in
    ScrollView {
      VStack(spacing: 16) {
        if ramadanDay != nil { RamadanLanternGarland().padding(.horizontal, -16) }
        else if Festival.today(now) != nil { RamadanLanternGarland(colors: FestiveColors.bayram).padding(.horizontal, -16) }
        header(name: name)
        if let d = ramadanDay {
          VStack(spacing: 8) { RamadanDayBadge(day: d); RamadanMahyaBar(day: d) }
        }
        if let f = Festival.today(now) { FestiveGreetingCard(festival: f, name: name) }
        // Uygulamanın merkezi: sıradaki namazın günün içindeki yeri, sonra bütün günün planı
        PlanNowCard(model: planModel)
        if !setUp { PlanSetupCard() }
        PlanTimelineCard(plan: planModel.plan, day: planModel.day, prayed: planModel.prayed, now: planModel.minute,
                         title: L10n.isEnglish ? "Today's plan" : "Bugünün planı")
          .id("timeline")
        if store.kazaTotalRemaining > 0 { QadaPlanCard(openKaza: true) }
        // Bugün halkası (kılınan vakitler + seri) ve geri sayım tek kartta
        PrayerHeroCard(times: prayers.today, now: now, countdown: countdown,
                       ramadanWatermark: ramadanDay != nil, openTracking: { selectTab(RootView.trackingTab) })
        if ramadanDay != nil { DailyProgressCard(times: prayers.today, now: now, ramadanDay: ramadanDay) }
        if fastingToday { FastingProgressCard(times: prayers.today, now: now) }
        PrayerTimesCard(times: prayers.today, now: now)
        if fastingToday {
          NavigationLink(value: ramadanDay.map { Route.ramadanDay(key: DateUtil.dateKey(now), day: $0) } ?? Route.recipes) {
            IftarMenuCard(ramadanDay: ramadanDay)
          }
          .buttonStyle(.plain)
          .padding(.horizontal, -16)
        }
        PrivacyFooter()
      }
      .padding(.horizontal, 16)
      .padding(.bottom, 20)
    }
    .debugScroll(proxy)
    }
    // Ocak: kar kartların arkasında yağar (ayet ve vakit yazılarının üstüne binmez)
    .background { if SnowSeason.active(now) { SnowfallOverlay() } }
    .background(alignment: .top) { HomeHeroBackdrop(imageName: HeroTime.imageName(prayers.today, now: Self.minuteOfDay(now))) }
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
    .onAppear { planModel.refresh() }
    .onChange(of: DayPlanner.minute(now, on: now)) { _ in planModel.refresh() }
    .onChange(of: store.planVersion) { _ in planModel.refresh() }
    .onChange(of: store.prayerLogVersion) { _ in planModel.refresh() }
    .onChange(of: prayers.today) { _ in planModel.refresh() }
  }

  /// Gün içindeki dakika (mağaza görüntüleri için DEBUG'da `debug_hour` ile sabitlenebilir).
  static func minuteOfDay(_ date: Date = Date()) -> Int {
    #if DEBUG
    if UserDefaults.standard.object(forKey: "debug_hour") != nil { return UserDefaults.standard.integer(forKey: "debug_hour") * 60 }
    #endif
    return HeroTime.nowMinutes(date)
  }

  /// Selamlama namaz vakitlerine göre: imsak–öğle sabah, öğle–akşam gün, akşam–yatsı akşam, sonrası gece.
  static func timeGreeting(_ times: PrayerTimes?, _ date: Date = Date()) -> String {
    HeroTime.greeting(times, now: minuteOfDay(date))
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
        Text(store.userName.isEmpty ? Self.timeGreeting(prayers.today, ticker.now) : "\(t("Merhaba")), \(name) 👋")
          .font(.system(size: 30, weight: .bold)).lineLimit(1).minimumScaleFactor(0.6)
          .shadow(color: .black.opacity(0.35), radius: 6, y: 2)
        Text(planLine)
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

  /// Selamın altındaki satır: günün planı tek cümlede.
  private var planLine: String {
    let en = L10n.isEnglish
    let left = planModel.plan.slots.filter { !planModel.prayed.contains($0.vakit) && $0.state != .passed }
    if left.isEmpty { return en ? "Today's prayers are done." : "Bugünün vakitleri tamam." }
    let breaks = left.filter { $0.state == .conflict }
    if breaks.isEmpty { return en ? "There is room in your day for \(left.count) more \(left.count == 1 ? "prayer" : "prayers")." : "Gününde kalan \(left.count) vakit için yer var." }
    let names = breaks.map { PlanText.name($0) }.joined(separator: ", ")
    return en ? "\(names): you need a short break today." : "\(names) için bugün kısa bir ara gerekiyor."
  }

  private func headerIcon(_ name: String) -> some View {
    Image(systemName: name).font(.system(size: 20, weight: .medium)).foregroundStyle(Midnight.light)
      .frame(width: 40, height: 40)
      .background(Circle().fill(Midnight.card.opacity(0.55)))
      .overlay(Circle().stroke(Midnight.border.opacity(0.7), lineWidth: 1))
  }
}

/// Ana sayfa üst bölümü: namaz vakitlerine göre gün boyu değişen 12 vakit görselinden biri, sağ üstte
/// (ekran genişliğinin %64'ü). Sol, üst ve alt kenarlar zemine yumuşakça karışır (Android `HomeHeroBackdrop`).
struct HomeHeroBackdrop: View {
  @Environment(\.colorScheme) private var scheme
  let imageName: String
  var body: some View {
    // Açık modda soldan geçiş daha uzun: koyu yazı görselin üstüne binmesin
    let fadeEnd = scheme == .light ? 0.55 : 0.3
    GeometryReader { g in
      let w = g.size.width * 0.64
      let h = w / 1.34   // görselin en-boy oranı (828×618)
      ZStack {
        BundleImage.image(imageName).resizable().aspectRatio(contentMode: .fill)
          .frame(width: w, height: h)
          .clipped()
          .id(imageName)
          .transition(.opacity)
      }
      .animation(.easeInOut(duration: 1.2), value: imageName)
      .frame(width: w, height: h)
      .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: fadeEnd)],
                           startPoint: .leading, endPoint: .trailing))
      .mask(LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.12),
                                   .init(color: .black, location: 0.72), .init(color: .clear, location: 1)],
                           startPoint: .top, endPoint: .bottom))
      .frame(maxWidth: .infinity, alignment: .topTrailing)
    }
    .frame(height: 300)
    .allowsHitTesting(false)
    .accessibilityHidden(true)
  }
}
