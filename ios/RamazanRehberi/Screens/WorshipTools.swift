import SwiftUI

private func tr(_ a: String, _ b: String) -> String { L10n.isEnglish ? b : a }

// MARK: - Zikirmatik

struct ZikirmatikView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @State private var pulse = false
  @State private var confirmReset = false
  @State private var savedToast = false

  private let tesbihat: [(String, String, String)] = [
    ("سُبْحَانَ اللّٰهِ", "Sübhânallah", "SubhanAllah"),
    ("اَلْحَمْدُ لِلّٰهِ", "Elhamdülillâh", "Alhamdulillah"),
    ("اَللّٰهُ اَكْبَرُ", "Allâhu Ekber", "Allahu Akbar"),
  ]

  var target: Int? { ["33": 33, "99": 99, "tesbihat": 33][store.zikirMode] }
  var tesbihatDone: Bool { store.zikirMode == "tesbihat" && store.zikirTesbihatStep >= tesbihat.count }

  var body: some View {
    VStack(spacing: 14) {
      HStack(spacing: 0) {
        ForEach([("free", tr("Serbest", "Free")), ("33", "33"), ("99", "99"), ("tesbihat", tr("Tesbihat", "Tasbihat"))], id: \.0) { key, label in
          Button {
            store.zikirMode = key; store.zikirCount = 0; store.zikirTesbihatStep = 0
          } label: {
            Text(label).font(.system(size: 15, weight: .semibold)).frame(maxWidth: .infinity).padding(.vertical, 11)
              .foregroundStyle(store.zikirMode == key ? Color.white : p.onSurfaceVariant)
              .background(Capsule().fill(store.zikirMode == key ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Color.clear)))
          }.buttonStyle(.plain)
          .accessibilityAddTraits(store.zikirMode == key ? .isSelected : [])
        }
      }
      .padding(4)
      .background(Capsule().fill(Midnight.well.opacity(0.9)))
      .overlay(Capsule().stroke(Midnight.border, lineWidth: 1))
      Text(tr("Hedef seçin: serbest, 33, 99 veya tesbihat", "Choose a target: free, 33, 99 or tasbihat"))
        .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
      ZStack(alignment: .topTrailing) {
        VStack(spacing: 10) {
          Spacer()
          if tesbihatDone {
            Image(systemName: "checkmark.circle.fill").font(.system(size: 72)).foregroundStyle(Midnight.bright)
              .shadow(color: Midnight.bright.opacity(0.5), radius: 12)
            Text(tr("Tesbihat tamamlandı", "Tasbihat completed")).font(.system(size: 18, weight: .bold))
            Text(tr("Allah kabul etsin 🤲", "May Allah accept it 🤲")).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
          } else {
            if store.zikirMode == "tesbihat" {
              let s = tesbihat[store.zikirTesbihatStep]
              Text(s.0).font(AppFont.amiri(30)).foregroundStyle(Midnight.light)
              Text(L10n.isEnglish ? s.2 : s.1).font(.system(size: 16, weight: .semibold))
              Text("\(store.zikirTesbihatStep + 1) / \(tesbihat.count)").font(.system(size: 11)).foregroundStyle(p.onSurfaceVariant)
            }
            counterButton
            Text(target.map { tr("Hedef", "Target") + ": \($0)" } ?? tr("Saymak için dokunun", "Tap anywhere to count"))
              .font(.system(size: 16, weight: .medium)).foregroundStyle(p.onSurfaceVariant)
          }
          Spacer()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .card(radius: 30)
        .contentShape(Rectangle())
        .onTapGesture { tap() }
        Button { if store.zikirCount > 0 || store.zikirTesbihatStep > 0 { confirmReset = true } } label: {
          Label(tr("Sıfırla", "Reset"), systemImage: "arrow.counterclockwise").font(.system(size: 14, weight: .bold)).foregroundStyle(Midnight.light)
            .padding(.horizontal, 14).padding(.vertical, 9).background(Capsule().fill(Midnight.well))
            .overlay(Capsule().stroke(Midnight.border, lineWidth: 1))
        }.padding(14)
      }
      Text(tr("Toplam zikir: ", "Total dhikr: ") + "\(store.zikirTotal)").font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
      if !store.zikirSaved.isEmpty {
        ScrollView(.horizontal, showsIndicators: false) {
          HStack {
            ForEach(store.zikirSaved.prefix(10), id: \.self) { e in
              let parts = e.split(separator: "|")
              Text(parts.count == 3 ? "\(parts[2]) • \(parts[0])" : e).font(.system(size: 11)).padding(8).card(radius: 10)
            }
          }
        }
      }
    }
    .padding(16)
    .screen()
    .navigationTitle(t("Zikirmatik"))
    .toolbar {
      ToolbarItem(placement: .navigationBarTrailing) {
        Button { save() } label: { Image(systemName: "bookmark") }
      }
    }
    .alert(tr("Sayaç sıfırlansın mı?", "Reset counter?"), isPresented: $confirmReset) {
      Button(tr("Vazgeç", "Cancel"), role: .cancel) {}
      Button(tr("Sıfırla", "Reset"), role: .destructive) { store.zikirCount = 0; store.zikirTesbihatStep = 0 }
    } message: {
      Text(tr("Mevcut sayı (\(store.zikirCount)) sıfırlanacak. Toplam zikir korunur.", "The current count (\(store.zikirCount)) will be reset. Total dhikr is kept."))
    }
    .overlay(alignment: .bottom) {
      if savedToast {
        Text(tr("Kaydedildi", "Saved")).padding(12).background(Capsule().fill(p.primary)).foregroundStyle(p.onPrimary).padding(.bottom, 40)
      }
    }
  }

  /// Büyük yuvarlak sayaç: hedef varsa ilerleme halkası gösterir. Kartın tamamı da dokunmaya açıktır.
  private var counterButton: some View {
    let progress = target.map { min(1, Double(store.zikirCount) / Double($0)) } ?? 0
    return Button { tap() } label: {
      ZStack {
        Circle().fill(RadialGradient(colors: [Midnight.card, Midnight.bg2], center: UnitPoint(x: 0.5, y: 0.35), startRadius: 10, endRadius: 130))
        Circle().stroke(Midnight.well, lineWidth: 12).padding(10)
        Circle().trim(from: 0, to: progress)
          .stroke(LinearGradient(colors: [Midnight.accent, Midnight.bright], startPoint: .top, endPoint: .bottom),
                  style: StrokeStyle(lineWidth: 12, lineCap: .round))
          .rotationEffect(.degrees(-90)).padding(10)
          .shadow(color: Midnight.bright.opacity(0.5), radius: 6)
          .animation(.easeOut(duration: 0.2), value: progress)
        Circle().strokeBorder(LinearGradient(colors: [Midnight.light.opacity(0.55), Midnight.border.opacity(0.4)], startPoint: .top, endPoint: .bottom), lineWidth: 1)
        VStack(spacing: 2) {
          Text("\(store.zikirCount)").font(.system(size: 76, weight: .bold, design: .rounded).monospacedDigit())
            .lineLimit(1).minimumScaleFactor(0.4)
          Image(systemName: "hand.tap.fill").font(.system(size: 18)).foregroundStyle(Midnight.light.opacity(0.8))
        }
        .padding(30)
      }
      .frame(width: 220, height: 220)
      .scaleEffect(pulse ? 0.96 : 1)
      .shadow(color: Midnight.accent.opacity(0.25), radius: 18)
    }
    .buttonStyle(.plain)
    .accessibilityLabel(Text(tr("Zikir say", "Count dhikr")))
    .accessibilityValue(Text("\(store.zikirCount)"))
  }

  private func tap() {
    guard !tesbihatDone else { return }
    store.zikirCount += 1
    store.zikirTotal += 1
    DailyLog.addZikir()
    withAnimation(.easeOut(duration: 0.08)) { pulse = true }
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { withAnimation { pulse = false } }
    if let tg = target, store.zikirCount >= tg {
      UINotificationFeedbackGenerator().notificationOccurred(.success)
      if store.zikirMode == "tesbihat" { store.zikirTesbihatStep += 1; store.zikirCount = 0 }
      else { save(); store.zikirCount = 0 }
    } else {
      UIImpactFeedbackGenerator(style: .light).impactOccurred()
    }
  }

  private func save() {
    let value = store.zikirCount == 0 ? (target ?? 0) : store.zikirCount
    let f = DateFormatter(); f.dateFormat = "dd.MM.yyyy HH:mm"
    store.saveZikir("\(f.string(from: Date()))|\(store.zikirMode)|\(value)")
    savedToast = true
    DispatchQueue.main.asyncAfter(deadline: .now() + 1.4) { savedToast = false }
  }
}

// MARK: - Kaza namazı

struct KazaView: View {
  @Environment(\.palette) var p
  @EnvironmentObject var store: AppData
  @State private var showCalc = false
  @State private var showReset = false
  @State private var years = ""
  @State private var days = ""
  @State private var vitir = true

  var body: some View {
    ScrollView {
      VStack(spacing: 12) {
        Text(tr("Borcunu gir, kıldıkça işaretle", "Enter your debt, mark as you pray")).font(.system(size: 14)).foregroundStyle(p.onSurfaceVariant)
          .frame(maxWidth: .infinity, alignment: .leading)
        kazaSummary
        QadaPlanCard()
        HStack(spacing: 10) {
          Button { showCalc = true } label: {
            Text(tr("➕ Borç hesapla / ekle", "➕ Calculate / add")).font(.system(size: 14, weight: .bold)).foregroundStyle(p.onPrimary)
              .frame(maxWidth: .infinity).padding(12).background(RoundedRectangle(cornerRadius: 14).fill(Midnight.selectedFill))
              .shadow(color: Midnight.bright.opacity(0.3), radius: 8, y: 3)
          }
          Button { showReset = true } label: {
            Text(tr("↻ Sıfırla", "↻ Reset")).font(.system(size: 14, weight: .bold)).padding(12).card(radius: 14)
          }
        }.buttonStyle(.plain)
        ForEach(KazaVakit.allCases) { v in
          let r = store.kazaRemaining(v), pr = store.kazaPrayed(v)
          HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 5) {
              HStack { Text(v.name).font(.system(size: 16, weight: .bold)); Text(v.arabic).font(AppFont.amiri(16)).foregroundStyle(Midnight.light) }
              Text(tr("Kalan \(r) • Kılınan \(pr)", "Remaining \(r) • Prayed \(pr)")).font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
              progressBar(done: pr, left: r).frame(maxWidth: 150)
            }
            Spacer()
            roundBtn("−", enabled: r > 0) { store.kazaAdd(v, -1) }
            roundBtn("+", enabled: true) { store.kazaAdd(v, 1) }
            Button { store.kazaMarkPrayed(v); UINotificationFeedbackGenerator().notificationOccurred(.success) } label: {
              Text(tr("✓ Kıldım", "✓ Prayed")).font(.system(size: 12, weight: .bold)).foregroundStyle(p.onPrimary)
                .padding(.horizontal, 10).padding(.vertical, 8)
                .background(Capsule().fill(r > 0 ? AnyShapeStyle(Midnight.selectedFill) : AnyShapeStyle(Midnight.well)))
            }.disabled(r == 0)
          }
          .padding(14).card(radius: 18)
        }
        Text(tr("ⓘ Kaza borcu, ergenlik çağından itibaren kılınmayan namazlar için yaklaşık hesaplanır. Vitir, Hanefî mezhebine göre vaciptir. Kesin bilgi için müftülüklere danışabilirsiniz.",
                "ⓘ Missed prayers are estimated from the age of maturity. Witr is wajib in the Hanafi school. Consult a local mufti for certainty."))
          .font(.system(size: 12)).foregroundStyle(p.onSurfaceVariant)
      }.padding(16)
    }
    .screen()
    .navigationTitle(tr("Kaza Namazı Takibi", "Missed Prayer Tracker"))
    .alert(tr("Kaza borcu ekle", "Add missed prayers"), isPresented: $showCalc) {
      TextField(tr("Yıl", "Years"), text: $years).keyboardType(.numberPad)
      TextField(tr("Gün", "Days"), text: $days).keyboardType(.numberPad)
      Button(tr("Vazgeç", "Cancel"), role: .cancel) {}
      Button(tr("Vitirsiz ekle", "Add without witr")) { add(vitir: false) }
      Button(tr("Ekle (vitir dahil)", "Add (incl. witr)")) { add(vitir: true) }
    } message: {
      Text(tr("Kılınmayan süreyi yazın; her vakte o kadar gün eklenir.", "Enter the missed period; that many days are added to each prayer."))
    }
    .alert(tr("Sıfırla", "Reset"), isPresented: $showReset) {
      Button(tr("Vazgeç", "Cancel"), role: .cancel) {}
      Button(tr("Sil", "Delete"), role: .destructive) { store.kazaReset() }
    } message: { Text(tr("Tüm kaza kayıtları silinecek.", "All missed-prayer records will be deleted.")) }
  }

  private func add(vitir: Bool) {
    let total = (Int(years) ?? 0) * 365 + (Int(days) ?? 0)
    if total > 0 { store.kazaAddDays(total, includeVitir: vitir) }
    years = ""; days = ""
  }

  private func roundBtn(_ s: String, enabled: Bool, action: @escaping () -> Void) -> some View {
    Button(action: action) {
      Text(s).font(.system(size: 18, weight: .bold)).frame(width: 36, height: 36)
        .background(Circle().fill(Midnight.well)).overlay(Circle().stroke(Midnight.border, lineWidth: 1))
    }.buttonStyle(.plain).disabled(!enabled).opacity(enabled ? 1 : 0.4)
  }

  /// Kılınan / toplam oranı (toplam 0 ise boş).
  private func progressBar(done: Int, left: Int) -> some View {
    let total = done + left
    let ratio = total > 0 ? Double(done) / Double(total) : 0
    return GeometryReader { g in
      ZStack(alignment: .leading) {
        Capsule().fill(Midnight.well)
        Capsule().fill(LinearGradient(colors: [Midnight.accent, Midnight.bright], startPoint: .leading, endPoint: .trailing))
          .frame(width: g.size.width * ratio)
      }
    }
    .frame(height: 5)
    .accessibilityHidden(true)
  }

  /// Üst özet: kalan ve kılınan toplamlar + genel ilerleme halkası.
  private var kazaSummary: some View {
    let total = store.kazaTotalRemaining + store.kazaTotalPrayed
    let ratio = total > 0 ? Double(store.kazaTotalPrayed) / Double(total) : 0
    return HStack(spacing: 16) {
      ZStack {
        Circle().stroke(Midnight.well, lineWidth: 10)
        Circle().trim(from: 0, to: ratio)
          .stroke(LinearGradient(colors: [Midnight.accent, Midnight.bright], startPoint: .top, endPoint: .bottom), style: StrokeStyle(lineWidth: 10, lineCap: .round))
          .rotationEffect(.degrees(-90))
          .shadow(color: Midnight.bright.opacity(0.4), radius: 5)
        Text(L10n.percent(Int((ratio * 100).rounded()))).font(.system(size: 18, weight: .heavy))
      }
      .frame(width: 84, height: 84)
      VStack(alignment: .leading, spacing: 10) {
        HStack(alignment: .firstTextBaseline) {
          Text(tr("Kalan kaza", "Remaining")).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
          Spacer()
          Text("\(store.kazaTotalRemaining)").font(.system(size: 26, weight: .heavy)).foregroundStyle(Midnight.light)
        }
        HStack(alignment: .firstTextBaseline) {
          Text(tr("Kılınan", "Prayed")).font(.system(size: 13)).foregroundStyle(p.onSurfaceVariant)
          Spacer()
          Text("\(store.kazaTotalPrayed)").font(.system(size: 26, weight: .heavy))
        }
      }
    }
    .padding(18).card(radius: 26, glow: true)
    .accessibilityElement(children: .combine)
  }
}
