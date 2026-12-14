import SwiftUI

// MARK: - Ana kart: Bugün halkası (kılınan vakitler + seri) | Geri sayım

/// Referans tasarımdaki büyük kart. Sol: bugün kılınan farz vakitler (PrayerLog) ve seri.
/// Sağ: sıradaki vakte gerçek zamanlı geri sayım (PrayerTimeUtils.countdown, Diyanet vakitleri).
struct PrayerHeroCard: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let times: PrayerTimes
  let now: Date
  let countdown: CountdownResult
  var ramadanWatermark = false
  /// Takip sekmesine geçer
  var openTracking: () -> Void = {}

  var body: some View {
    HStack(spacing: 0) {
      ringSide
        .frame(maxWidth: .infinity)
      Rectangle().fill(LinearGradient(colors: [.clear, Midnight.border.opacity(0.8), .clear], startPoint: .top, endPoint: .bottom))
        .frame(width: 1).padding(.vertical, 6)
      CountdownPanel(result: countdown)
        .frame(maxWidth: .infinity)
    }
    .padding(.vertical, 18).padding(.horizontal, 12)
    .background(
      ZStack {
        GlassShape(radius: 30, glow: true)
        if ramadanWatermark { CrescentWatermark().clipShape(RoundedRectangle(cornerRadius: 30, style: .continuous)) }
      }
    )
    .snowCap(SnowSeason.active(now), radius: 30, seed: 3, thickness: 9)
  }

  @State private var showMarkSheet = false

  private var ringSide: some View {
    let _ = store.prayerLogVersion
    let prayed = PrayerLog.prayed(on: DateUtil.dateKey(now))
    let current = PrayerLog.currentVakit(times, now: now)
    let streak = PrayerLog.streak(today: now)
    return VStack(spacing: 12) {
      // Halkaya dokununca bugünün vakitleri işaretlenir / kaldırılır (vakti geçmiş olanlar dahil)
      Button { showMarkSheet = true } label: {
        ZStack {
          Circle().fill(RadialGradient(colors: [Midnight.accent.opacity(0.18), .clear], center: .center, startRadius: 4, endRadius: 80))
          PrayerRing(prayed: prayed, current: current.flatMap { prayed.contains($0) ? nil : $0 },
                     color: Midnight.bright, track: Midnight.well, lineWidth: 12)
            .shadow(color: Midnight.bright.opacity(0.45), radius: 6)
          VStack(spacing: 2) {
            Image(systemName: "moon.fill").font(.system(size: 16)).foregroundStyle(Midnight.light)
            (Text("\(prayed.count)").font(.system(size: 40, weight: .heavy)).foregroundColor(p.onBackground)
              + Text("/5").font(.system(size: 20, weight: .bold)).foregroundColor(p.onSurfaceVariant))
              .minimumScaleFactor(0.7)
            Text(t("kılındı")).font(.system(size: 13, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
          }
        }
        .frame(maxWidth: 150, maxHeight: 150)
        .aspectRatio(1, contentMode: .fit)
        .contentShape(Circle())
      }
      .buttonStyle(.plain)
      .accessibilityLabel(Text("\(t("Bugün")) \(prayed.count) / 5 \(t("kılındı"))"))
      .accessibilityHint(Text(L10n.isEnglish ? "Mark today's prayers" : "Bugünün vakitlerini işaretle"))
      .accessibilityIdentifier("home_prayer_ring")

      KildimButton(times: times, now: now)
      if streak > 0 {
        Button(action: openTracking) {
          HStack(spacing: 5) {
            Image(systemName: "flame.fill").font(.system(size: 12, weight: .bold)).foregroundStyle(Midnight.light)
            Text("\(streak) \(t("gün seri"))").font(.system(size: 13, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
          }
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("home_streak")
      }
    }
    .padding(.horizontal, 6)
    .sheet(isPresented: $showMarkSheet) {
      DayMarkSheet(dateKey: DateUtil.dateKey(now)).presentationDetents([.medium, .large])
    }
  }
}

// MARK: - "Kıldım" düğmesi (ana kart, halkanın altında)

/// Vakti girmiş son farzı (imsaktan önce dünün yatsısı) tek dokunuşla kılındı işaretler; tekrar dokununca geri alır.
struct KildimButton: View {
  @EnvironmentObject var store: AppData
  let times: PrayerTimes
  let now: Date

  var body: some View {
    let _ = store.prayerLogVersion
    let target = PrayerLog.markTarget(times, now: now)
    let done = PrayerLog.isPrayed(target.vakit, on: target.dateKey)
    let fill = done ? [Color(hex: 0x3FD49A), Color(hex: 0x1E9E6E)] : [Color(hex: 0x16B9FF), Color(hex: 0x168BFA)]
    return Button {
      PrayerLog.toggle(target.vakit, on: target.dateKey)
      if done { UIImpactFeedbackGenerator(style: .light).impactOccurred() }
      else { UINotificationFeedbackGenerator().notificationOccurred(.success) }
    } label: {
      HStack(spacing: 6) {
        Image(systemName: done ? "checkmark.circle.fill" : "hand.raised.fill").font(.system(size: 15, weight: .bold))
        Text("\(target.vakit.name) · " + (done ? t("Kılındı") : t("Kıldım")))
          .font(.system(size: 14, weight: .heavy)).lineLimit(1).minimumScaleFactor(0.7)
      }
      .foregroundStyle(.white)
      .frame(maxWidth: .infinity, minHeight: 44)
      .padding(.horizontal, 8)
      .background(Capsule().fill(LinearGradient(colors: fill, startPoint: .leading, endPoint: .trailing)))
      .overlay(Capsule().stroke(Color.white.opacity(0.45), lineWidth: 1))
      .shadow(color: fill[0].opacity(0.5), radius: 8, y: 2)
      .snowCap(SnowSeason.active(now), radius: 22, seed: 9, thickness: 6)
    }
    .buttonStyle(.plain)
    .accessibilityLabel(Text("\(target.vakit.name), " + (done ? t("Kılındı") : t("Kıldım"))))
    .accessibilityHint(Text(L10n.isEnglish ? "Marks this prayer as prayed; tap again to undo" : "Bu vakti kılındı olarak işaretler; geri almak için tekrar dokunun"))
    .accessibilityIdentifier("home_mark_current_prayer")
  }
}

// MARK: - Kaza özeti (ana sayfa)

struct KazaSummaryCard: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData

  var body: some View {
    NavigationLink(value: Route.kaza) {
      HStack(spacing: 12) {
        VStack(alignment: .leading, spacing: 3) {
          Text(t("Kaza Namazı")).font(.system(size: 16, weight: .bold)).foregroundStyle(p.onBackground)
          Text(store.autoKaza ? t("Kaçırılan vakitler otomatik eklenir") : t("Kıldıkça işaretleyin"))
            .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
        }
        Spacer()
        VStack(alignment: .trailing, spacing: 0) {
          Text("\(store.kazaTotalRemaining)").font(.system(size: 24, weight: .heavy)).foregroundStyle(Midnight.light)
          Text(t("kalan")).font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
        }
        Image(systemName: "chevron.right").foregroundStyle(Midnight.light)
      }
      .padding(16).card()
    }
    .buttonStyle(.plain)
  }
}

// MARK: - Geri sayım paneli (ana kartın sağ yarısı)

struct CountdownPanel: View {
  @Environment(\.palette) var p
  let result: CountdownResult
  @State private var showCannon = false

  var body: some View {
    VStack(spacing: 10) {
      HStack(spacing: 6) {
        Image(systemName: "alarm").font(.system(size: 15, weight: .semibold)).foregroundStyle(Midnight.light)
        Text(result.title).font(.system(size: 14, weight: .bold)).foregroundStyle(p.onBackground).lineLimit(1).minimumScaleFactor(0.6)
      }
      HStack(spacing: 5) {
        unit(result.hours, t("Saat"))
        unit(result.minutes, t("Dakika"))
        unit(result.seconds, t("Saniye"))
      }
      .accessibilityElement(children: .ignore)
      .accessibilityLabel(Text("\(result.hours) \(t("Saat")) \(result.minutes) \(t("Dakika"))"))
      HStack(spacing: 6) {
        Image(systemName: "sunrise.fill").font(.system(size: 13)).foregroundStyle(Midnight.light)
        Text(result.targetTimeName).font(.system(size: 13, weight: .medium)).foregroundStyle(p.onSurfaceVariant).lineLimit(1).minimumScaleFactor(0.7)
      }
      Text(result.targetTimeString).font(.system(size: 28, weight: .bold).monospacedDigit()).foregroundStyle(p.onBackground)
      GeometryReader { g in
        ZStack(alignment: .leading) {
          Capsule().fill(Midnight.well)
          Capsule().fill(LinearGradient(colors: [Midnight.accent, Midnight.bright], startPoint: .leading, endPoint: .trailing))
            .frame(width: max(6, g.size.width * min(1, max(0, result.progress))))
            .shadow(color: Midnight.bright.opacity(0.5), radius: 4)
        }
      }.frame(height: 6)
      if result.mode == .iftar {
        Button { showCannon = true } label: {
          Text(t("💥 Topu Test Et")).font(.system(size: 12.5, weight: .semibold)).foregroundStyle(Midnight.light)
            .frame(maxWidth: .infinity).padding(.vertical, 8)
            .background(RoundedRectangle(cornerRadius: 12).fill(Midnight.well.opacity(0.9)))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Midnight.border, lineWidth: 1))
        }.buttonStyle(.plain)
      } else {
        HStack(spacing: 5) {
          Image(systemName: "calendar").font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
          Text("\(t("Sonra")): \(result.nextLabel)").font(.system(size: 12, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity).padding(.vertical, 8)
        .background(RoundedRectangle(cornerRadius: 12).fill(Midnight.well.opacity(0.9)))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Midnight.border.opacity(0.7), lineWidth: 1))
      }
    }
    .padding(.horizontal, 8)
    .fullScreenCover(isPresented: $showCannon) { CannonView() }
  }

  private func unit(_ v: Int, _ label: String) -> some View {
    VStack(spacing: 1) {
      Text(String(format: "%02d", v)).font(.system(size: 24, weight: .bold).monospacedDigit()).foregroundStyle(p.onBackground)
        .lineLimit(1).minimumScaleFactor(0.6)
      Text(label).font(.system(size: 10, weight: .medium)).foregroundStyle(p.onSurfaceVariant).lineLimit(1).minimumScaleFactor(0.7)
    }
    .frame(maxWidth: .infinity).padding(.vertical, 8)
    .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Midnight.well))
    .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(Midnight.border.opacity(0.8), lineWidth: 1))
  }
}

/// İftar topu: ses + konfeti.
struct CannonView: View {
  @Environment(\.dismiss) var dismiss
  @State private var burst = false
  var body: some View {
    ZStack {
      Midnight.bg.opacity(0.92).ignoresSafeArea()
      ForEach(0..<40, id: \.self) { i in
        Circle()
          .fill([Midnight.bright, Midnight.light, Midnight.accent, .white][i % 4])
          .frame(width: 8, height: 8)
          .offset(x: burst ? CGFloat.random(in: -180...180) : 0, y: burst ? CGFloat.random(in: -380...120) : 0)
          .opacity(burst ? 0 : 1)
          .animation(.easeOut(duration: 1.6).delay(Double(i) * 0.01), value: burst)
      }
      VStack(spacing: 16) {
        Text("💥").font(.system(size: 90)).scaleEffect(burst ? 1.2 : 0.6).animation(.spring(), value: burst)
        Text(t("İftar vakti! Allah kabul etsin 🤲")).font(.title2.bold()).foregroundStyle(.white).multilineTextAlignment(.center)
        Button(t("Kapat")) { dismiss() }.buttonStyle(.borderedProminent)
      }
    }
    .onAppear {
      SoundPlayer.play("ezan_aksam")
      burst = true
    }
  }
}

// MARK: - Hızlı erişim (Kaza Namazı • Dua Et • Zikirmatik)

struct QuickActionsRow: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let times: PrayerTimes
  let now: Date

  var body: some View {
    ZStack {
      HStack(spacing: 10) {
        NavigationLink(value: Route.kaza) {
          sideCard(icon: "ic_hub_kaza", title: t("Kaza Namazı"), label: t("Kalan"), value: store.kazaTotalRemaining, inset: .trailing)
        }.buttonStyle(.plain)
        NavigationLink(value: Route.zikirmatik) {
          sideCard(icon: "ic_hub_tasbih", title: t("Zikirmatik"), label: t("Toplam"), value: store.zikirTotal, inset: .leading)
        }.buttonStyle(.plain)
      }
      vakitButton
    }
    .frame(height: 132)
  }

  /// Ortadaki büyük düğme: Kıble Bulucu (Android ile aynı). "Kıldım" ana karttaki düğmede.
  private var vakitButton: some View {
    NavigationLink(value: Route.qibla) {
      ZStack {
        Circle().fill(Midnight.bg).frame(width: 128, height: 128)
        Circle().stroke(Midnight.accent.opacity(0.35), lineWidth: 1).frame(width: 124, height: 124)
        Circle()
          .fill(RadialGradient(colors: [Color(hex: 0x16B9FF), Color(hex: 0x168BFA), Color(hex: 0x0B3D8C)],
                               center: UnitPoint(x: 0.5, y: 0.3), startRadius: 4, endRadius: 64))
          .frame(width: 108, height: 108)
          .overlay(Circle().stroke(Color.white.opacity(0.55), lineWidth: 1.5))
          .shadow(color: Midnight.bright.opacity(0.45), radius: 14)
        VStack(spacing: 4) {
          Image("ic_hub_qibla").resizable().renderingMode(.template).scaledToFit()
            .foregroundStyle(Color.white.opacity(0.95)).frame(width: 30, height: 30)
          Text(t("Kıble")).font(.system(size: 19, weight: .heavy)).foregroundStyle(.white)
            .lineLimit(1).minimumScaleFactor(0.7)
        }
        .padding(.horizontal, 10)
      }
    }
    .buttonStyle(.plain)
    .accessibilityLabel(Text(t("Kıble Bulucu")))
    .accessibilityIdentifier("home_qibla_center")
  }

  private func sideCard(icon: String, title: String, label: String, value: Int, inset: Edge) -> some View {
    VStack(spacing: 6) {
      Image(icon).resizable().renderingMode(.template).scaledToFit()
        .foregroundStyle(Midnight.light).frame(width: 30, height: 30)
      Text(title).font(.system(size: 15, weight: .bold)).foregroundStyle(p.onBackground).lineLimit(1).minimumScaleFactor(0.7)
      HStack(spacing: 3) {
        (Text(label + ": ").foregroundColor(p.onSurfaceVariant) + Text("\(value)").foregroundColor(Midnight.light).bold())
          .font(.system(size: 13)).lineLimit(1).minimumScaleFactor(0.7)
        Image(systemName: "chevron.right").font(.system(size: 10, weight: .bold)).foregroundStyle(p.onSurfaceVariant)
      }
    }
    .padding(.vertical, 14)
    .padding(inset == .trailing ? .trailing : .leading, 44)   // ortadaki düğmeye yer
    .padding(.horizontal, 8)
    .frame(maxWidth: .infinity, maxHeight: .infinity)
    .card(radius: 26)
    .snowCap(SnowSeason.active(now), radius: 26, seed: UInt64(title.count), thickness: 7)
  }
}

// MARK: - Günün namaz vakitleri

struct PrayerTimesCard: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  let times: PrayerTimes
  let now: Date

  private let icons = ["moon.haze", "sunrise", "sun.max", "sun.min", "sunset", "moon"]

  var currentIndex: Int {
    let m = DateUtil.cal.component(.hour, from: now) * 60 + DateUtil.cal.component(.minute, from: now)
    let mins = times.all.map { PrayerTimeUtils.minutes($0) }
    var idx = 5
    for (i, v) in mins.enumerated() where m >= v { idx = i }
    if m < mins[0] { idx = 5 }
    return idx
  }

  var body: some View {
    VStack(spacing: 14) {
      HStack(spacing: 10) {
        Image(systemName: "clock").font(.system(size: 20, weight: .semibold)).foregroundStyle(Midnight.light)
        Text(t("Günün Namaz Vakitleri")).font(.system(size: 18, weight: .bold)).lineLimit(1).minimumScaleFactor(0.7)
        Spacer(minLength: 4)
        HStack(spacing: 5) {
          Image(systemName: "calendar").font(.system(size: 12))
          Text(DateUtil.trDate(now)).font(.system(size: 13, weight: .medium)).lineLimit(1).minimumScaleFactor(0.7)
        }
        .foregroundStyle(p.onSurfaceVariant)
        .padding(.horizontal, 10).padding(.vertical, 6)
        .background(Capsule().fill(Midnight.well.opacity(0.9)))
        .overlay(Capsule().stroke(Midnight.border.opacity(0.7), lineWidth: 1))
      }
      let _ = store.prayerLogVersion
      let todayKey = DateUtil.dateKey(now)
      let prayed = PrayerLog.prayed(on: todayKey)
      let entered = Set(PrayerLog.enteredVakits(times, now: now))
      // İmsaktan önce Yatsı kutusu dünün yatsısını işaretler (yatsı vakti imsaka kadar sürer)
      let yatsiKey = PrayerLog.dateKey(for: .yatsi, times: times, now: now)
      let lateYatsi = yatsiKey != todayKey
      HStack(spacing: 5) {
        ForEach(0..<6, id: \.self) { i in
          let sel = i == currentIndex
          let farz = FarzVakit.from(timeIndex: i)
          let isLateYatsi = lateYatsi && farz == .yatsi
          let canMark = isLateYatsi || (farz.map { entered.contains($0) } ?? false)
          let isPrayed = isLateYatsi ? PrayerLog.isPrayed(.yatsi, on: yatsiKey) : (farz.map { prayed.contains($0) } ?? false)
          Button {
            guard let v = farz, canMark else { return }
            if isLateYatsi { PrayerLog.toggle(.yatsi, on: yatsiKey) } else { store.togglePrayed(v, on: now) }
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
          } label: {
            VStack(spacing: 7) {
              Image(systemName: icons[i]).font(.system(size: 17, weight: .medium))
                .foregroundStyle(sel ? Color.white : Midnight.light)
              Text(t(PrayerTimes.names[i])).font(.system(size: 12, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.6)
                .foregroundStyle(sel ? Color.white : p.onSurfaceVariant)
              Text(times.all[i]).font(.system(size: 15, weight: .bold).monospacedDigit()).lineLimit(1).minimumScaleFactor(0.7)
              if farz != nil {
                Image(systemName: isPrayed ? "checkmark.circle.fill" : "circle")
                  .font(.system(size: 20, weight: .semibold))
                  .foregroundStyle(isPrayed ? (sel ? Color.white : Midnight.accent) : (sel ? Color.white.opacity(0.85) : p.onSurfaceVariant.opacity(canMark ? 0.9 : 0.35)))
              } else {
                Image(systemName: "circle").font(.system(size: 20)).hidden()
              }
            }
            .foregroundStyle(sel ? Color.white : p.onBackground)
            .frame(maxWidth: .infinity).padding(.vertical, 12)
            .background(
              RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(sel ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Midnight.well.opacity(0.85)))
                .shadow(color: sel ? Midnight.bright.opacity(0.45) : .clear, radius: 10, y: 2)
            )
            .overlay(
              RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(sel ? Midnight.light.opacity(0.8) : Midnight.border.opacity(0.45), lineWidth: 1)
            )
          }
          .buttonStyle(.plain)
          .disabled(!canMark)
          .accessibilityLabel(Text("\(t(PrayerTimes.names[i])) \(times.all[i])" + (isPrayed ? " ✓" : "")))
        }
      }
      Label(t("Kıldığınız vakte dokunun"), systemImage: "info.circle")
        .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 12).padding(.vertical, 9)
        .background(RoundedRectangle(cornerRadius: 12).fill(Midnight.well.opacity(0.7)))
      // Resmi Diyanet tablosu indirilemediyse kullanıcı açıkça uyarılır (sessizce yaklaşık vakit gösterilmez)
      if !times.isOfficial && !AppData.shared.useCoordinates {
        Label(t("Yaklaşık vakit: Diyanet tablosu indirilemedi, internete bağlanınca düzelir"), systemImage: "exclamationmark.triangle")
          .font(.system(size: 11, weight: .semibold)).foregroundStyle(Midnight.light)
          .frame(maxWidth: .infinity, alignment: .leading)
      }
    }
    .padding(16).card(radius: 28)
  }
}

// MARK: - Günün manevi iklimi (Ayet / Hadis / Dua)

struct DailySpiritualCard: View {
  @Environment(\.palette) var p
  @State private var tab = 0
  let item = AppContent.shared.spiritualToday()

  var body: some View {
    VStack(spacing: 14) {
      HStack {
        Image(systemName: "book").foregroundStyle(Midnight.light)
        Text(t("Günün Manevi İklimi")).font(.system(size: 18, weight: .bold))
        Spacer()
        Button { ShareHelper.share(items: [shareText]) } label: {
          Label(t("Paylaş"), systemImage: "square.and.arrow.up").font(.system(size: 13, weight: .semibold))
            .padding(.horizontal, 10).padding(.vertical, 6)
            .background(RoundedRectangle(cornerRadius: 10).fill(p.surfaceVariant))
        }.buttonStyle(.plain).foregroundStyle(Midnight.light)
      }
      PillTabs(items: [t("📖 Ayet"), t("💬 Hadis"), t("🤲 Dua")], selection: $tab)
      VStack(spacing: 10) {
        if tab == 0 && !item.verseArabic.isEmpty {
          Text(item.verseArabic).font(AppFont.amiri(22)).foregroundStyle(Midnight.light).multilineTextAlignment(.center)
        }
        Text("“\(text.0)”").font(.system(size: 15)).italic().multilineTextAlignment(.center)
        Text("— \(text.1)").font(.system(size: 12, weight: .semibold)).foregroundStyle(p.onSurfaceVariant)
      }
      .frame(maxWidth: .infinity)
      .padding(.vertical, 6)
    }
    .padding(16).card()
  }

  var text: (String, String) {
    switch tab {
    case 1: return (item.hadithTurkish, item.hadithSource)
    case 2: return (item.prayerTurkish, item.prayerSource)
    default: return (item.verseTurkish, item.verseSource)
    }
  }

  var shareText: String { "“\(text.0)”\n— \(text.1)\n\n" + "Ezan & Vakit" }
}

// MARK: - Bayram / Ramazan geri sayımı

struct HolidayCountdownCard: View {
  @Environment(\.palette) var p
  let now: Date
  var body: some View {
    let info = HolidayCountdown.calculate(now)
    VStack(alignment: .leading, spacing: 12) {
      HStack(spacing: 8) {
        Image(systemName: "calendar").foregroundStyle(Midnight.light)
        Text(info.title).font(.system(size: 18, weight: .bold))
      }
      Text(info.subtitle).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
      HStack(spacing: 8) {
        box(info.days, t("Gün")); box(info.hours, t("Saat")); box(info.minutes, t("Dakika")); box(info.seconds, t("Saniye"))
      }
    }
    .padding(16).card()
  }
  private func box(_ v: Int, _ l: String) -> some View {
    VStack(spacing: 4) {
      Text("\(v)").font(.system(size: 22, weight: .bold).monospacedDigit()).foregroundStyle(Midnight.light)
      Text(l).font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
    }
    .frame(maxWidth: .infinity).padding(.vertical, 12)
    .background(RoundedRectangle(cornerRadius: 14).fill(p.surfaceVariant.opacity(0.7)))
  }
}

// MARK: - İsim önerileri

struct NameSuggestionsCard: View {
  @Environment(\.palette) var p
  var body: some View {
    let names = AppContent.shared.namesToday()
    VStack(alignment: .leading, spacing: 10) {
      Text(t("👶 Bugün Doğanlara İsim Önerileri")).font(.system(size: 18, weight: .bold))
      Text(t("Anlamı güzel, Kur'an ve İslam tarihinde geçen isimler")).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
      HStack(alignment: .top, spacing: 10) {
        column(L10n.isEnglish ? "👧 Girl" : "👧 Kız", Color(hex: 0xF29BB8), names.0, Midnight.well)
        column(L10n.isEnglish ? "👦 Boy" : "👦 Erkek", Midnight.light, names.1, Midnight.well)
      }
    }
    .padding(16).card()
  }
  private func column(_ title: String, _ accent: Color, _ list: [NameSuggestion], _ darkBg: Color) -> some View {
    VStack(alignment: .leading, spacing: 10) {
      Text(title).font(.system(size: 14, weight: .bold)).foregroundStyle(accent)
      ForEach(list, id: \.name) { n in
        VStack(alignment: .leading, spacing: 2) {
          Text(n.name).font(.system(size: 16, weight: .bold))
          Text(n.meaning).font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
        }
      }
    }
    .padding(12).frame(maxWidth: .infinity, alignment: .leading)
    .background(RoundedRectangle(cornerRadius: 16).fill(p.dark ? darkBg : accent.opacity(0.10)))
  }
}

// MARK: - Bayram tebriği

struct FestiveGreetingCard: View {
  let festival: Festival
  let name: String
  var body: some View {
    let colors = FestiveColors.bayram
    VStack(spacing: 10) {
      BulbString(colors: colors, count: 20, sag: 0.9).frame(height: 30).padding(.horizontal, -6)
      CrescentStar().frame(width: 52, height: 52)
        .shadow(color: FestiveColors.gold.opacity(0.7), radius: 10)
      Text(festival.greeting).font(AppFont.playfair(23)).multilineTextAlignment(.center)
        .foregroundStyle(LinearGradient(colors: [FestiveColors.titleA, FestiveColors.titleB], startPoint: .leading, endPoint: .trailing))
      Text(L10n.isEnglish ? "Dear \(name), may your Eid be blessed." : "Sevgili \(name), bayramınız mübarek olsun.")
        .font(.system(size: 14)).foregroundStyle(Midnight.text2)
      HStack(spacing: 6) {
        ForEach(0..<colors.count, id: \.self) { i in Circle().fill(colors[i]).frame(width: 6, height: 6).shadow(color: colors[i], radius: 3) }
      }.padding(.top, 2)
    }
    .frame(maxWidth: .infinity).padding(.horizontal, 20).padding(.top, 8).padding(.bottom, 18)
    .background(ConfettiStars(colors: colors).clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous)))
    .card(glow: true)
  }
}

/// Hilal ve yıldız (altın).
struct CrescentStar: View {
  var body: some View {
    Canvas { ctx, size in
      let r = min(size.width, size.height) * 0.44
      let c = CGPoint(x: size.width * 0.44, y: size.height / 2)
      ctx.fillCrescent(center: c, radius: r, innerOffset: CGSize(width: r * 0.32, height: 0), innerRadius: r * 0.80,
                       with: .linearGradient(Gradient(colors: [FestiveColors.moonTop, FestiveColors.moonBottom]),
                                             startPoint: CGPoint(x: c.x, y: c.y - r), endPoint: CGPoint(x: c.x, y: c.y + r)))
      // beş köşeli yıldız
      let sc = CGPoint(x: c.x + r * 0.70, y: c.y), so = r * 0.27, si = so * 0.42   // yıldız hilalin açıklığında
      var star = Path()
      for k in 0..<10 {
        let a = -CGFloat.pi / 2 + CGFloat(k) * .pi / 5
        let rr = k % 2 == 0 ? so : si
        let q = CGPoint(x: sc.x + cos(a) * rr, y: sc.y + sin(a) * rr)
        if k == 0 { star.move(to: q) } else { star.addLine(to: q) }
      }
      star.closeSubpath()
      ctx.fill(star, with: .color(FestiveColors.moonTop))
    }
    .allowsHitTesting(false)
  }
}

/// Kart zemininde renkli küçük yıldız ve noktalar (sabit desen, animasyonsuz).
struct ConfettiStars: View {
  var colors: [Color]
  var body: some View {
    Canvas { ctx, size in
      var rnd = SeededRandom(seed: 7)
      for i in 0..<34 {
        // yalnız üst kısım (yazıların üstüne binmesin)
        let x = rnd.next() * size.width, y = rnd.next() * size.height * 0.38
        let col = colors[i % colors.count].opacity(0.35 + rnd.next() * 0.35)
        let d = 2 + rnd.next() * 3
        if i % 3 == 0 {
          var p = Path()
          p.move(to: CGPoint(x: x, y: y - d)); p.addLine(to: CGPoint(x: x, y: y + d))
          p.move(to: CGPoint(x: x - d, y: y)); p.addLine(to: CGPoint(x: x + d, y: y))
          ctx.stroke(p, with: .color(col), lineWidth: 1.2)
        } else {
          ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: d, height: d)), with: .color(col))
        }
      }
    }
    .allowsHitTesting(false)
  }
}
