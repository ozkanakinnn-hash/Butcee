import 'package:flutter/widgets.dart';

/// Türkçe (varsayılan) + İngilizce arayüz metinleri.
/// Kullanım: `S.of(context).close`
class S {
  const S._(this.isEnglish);

  final bool isEnglish;

  static S of(BuildContext context) => S.forLanguage(Localizations.localeOf(context).languageCode);

  /// Context dışında (test, bildirim vb.) kullanım için.
  factory S.forLanguage(String languageCode) => S._(languageCode == 'en');

  String _t(String tr, String en) => isEnglish ? en : tr;

  /// Dile uygun büyük harf (Türkçede i → İ).
  String upper(String v) => isEnglish ? v.toUpperCase() : v.replaceAll('i', 'İ').toUpperCase();

  // Genel
  String get appName => _t('Haber Akışı', 'News Feed');
  String get all => _t('Tümü', 'All');
  String get retry => _t('Tekrar dene', 'Retry');
  String get close => _t('Kapat', 'Close');
  String get settings => _t('Ayarlar', 'Settings');

  // 1.2 arayüzü
  String get liveTab => _t('Canlı Takip', 'Live');
  String get meTab => _t('Sana Özel', 'For You');
  String get everything => _t('Hepsi', 'All');
  String get breakingInline => _t('Son dakika', 'Breaking');
  String sourcesConfirmed(int n) => _t('$n kaynak doğruladı', 'confirmed by $n sources');
  String get openSources => _t('Kaynakları aç', 'Open sources');
  String todaysStories(int n) => _t('Günün $n haberi', "$n stories of the day");
  String get read => _t('Oku', 'Read');
  String get allNews => _t('Tüm haberler', 'All news');
  String rightNow(String clock) => _t('Şu an, $clock', 'Now, $clock');
  String weekday(DateTime d) => isEnglish
      ? const ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'][d.weekday - 1]
      : const ['Pazartesi', 'Salı', 'Çarşamba', 'Perşembe', 'Cuma', 'Cumartesi', 'Pazar'][d.weekday - 1];
  String dayMonth(DateTime d) => isEnglish
      ? '${const ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'][d.month - 1]} ${d.day}'
      : '${d.day} ${const ['Ocak', 'Şubat', 'Mart', 'Nisan', 'Mayıs', 'Haziran', 'Temmuz', 'Ağustos', 'Eylül', 'Ekim', 'Kasım', 'Aralık'][d.month - 1]}';
  String get market => _t('Piyasa', 'Markets');
  String get weatherShort => _t('Hava', 'Weather');
  String get setAlarm => _t('Alarm kur', 'Set alert');
  String get pickTeam => _t('Takım seç', 'Pick a team');
  String get allMatches => _t('Tüm maçlar', 'All matches');
  String get noTeamMatchToday => _t('Takip ettiğin takımın bugün maçı yok.', 'Your team has no match today.');
  String get noMatchToday => _t('Bugün maç yok. Takımını seçersen maçları burada görünür.', 'No matches today. Pick a team to see its matches here.');
  String depthKm(int km) => _t('$km km derinlik', '$km km deep');
  String get noQuakesNow => _t('Son 24 saatte 3 ve üzeri deprem kaydı yok.', 'No magnitude 3+ earthquakes in the last 24 hours.');
  String get quakeAlertTitle => _t('Deprem', 'Earthquake');
  String get halfTimeLong => _t('Devre arası', 'Half-time');
  String get finished => _t('Bitti', 'Finished');
  String get penaltyGoal => _t('penaltı', 'pen.');
  String get ownGoal => _t('kendi kalesine', 'own goal');
  String get nextHours => _t('Saatlik', 'Hourly');
  String get nextDays => _t('Önümüzdeki günler', 'Next days');
  String get chooseCityForWeather => _t('İlini seç, hava durumu burada görünsün.', 'Choose your province to see the weather.');
  String get weatherUnavailable => _t('Hava durumu şu an alınamadı.', 'Weather is unavailable right now.');
  String get followingMine => _t('Takip ettiklerim', 'Following');
  String get myInterests => _t('İlgi alanlarım', 'My interests');
  String topicsCount(int n) => _t('$n konu', '$n topics');
  String get myTeamsRow => _t('Takımlarım', 'My teams');
  String get myCity => _t('Şehrim', 'My city');
  String get choose => _t('Seç', 'Choose');
  String get application => _t('Uygulama', 'App');
  String get generalSettings => _t('Genel ayarlar', 'General settings');
  String get themeRow => _t('Tema', 'Theme');
  String get privacySection => _t('Gizlilik', 'Privacy');
  String get textSizeRow => _t('Yazı boyu', 'Text size');
  String get sizeNormal => _t('Normal', 'Normal');
  String get sizeLarge => _t('Büyük', 'Large');
  String get sizeLargest => _t('Çok büyük', 'Largest');
  String get levelImportant => _t('Yalnız önemli', 'Important only');
  String get levelBalanced => _t('Dengeli', 'Balanced');
  String get levelAll => _t('Tümü', 'Everything');
  String get off => _t('Kapalı', 'Off');
  String get breakingQuiet => _t('Son bir haftada son dakika haberi olmadı.', 'No breaking news in the last week.');

  // Akış
  String get noArticles => _t('Bu kategoride henüz haber yok.', 'No news in this category yet.');
  String get loadError => _t(
    'Haberler yüklenemedi. İnternet bağlantınızı kontrol edin.',
    'Could not load news. Please check your connection.',
  );
  String get endOfFeed => _t('Hepsi bu kadar', "You're all caught up");

  // Zaman
  String get justNow => _t('az önce', 'just now');
  String minutesAgo(int n) => _t('$n dk önce', '${n}m ago');
  String hoursAgo(int n) => _t('$n saat önce', '${n}h ago');
  String get yesterday => _t('dün', 'yesterday');
  String daysAgo(int n) => _t('$n gün önce', '${n}d ago');

  // WebView
  String get share => _t('Haberi paylaş', 'Share article');
  String get openInBrowser => _t('Tarayıcıda aç', 'Open in browser');
  String get copyLink => _t('Bağlantıyı kopyala', 'Copy link');
  String get linkCopied => _t('Bağlantı kopyalandı', 'Link copied');
  String get reload => _t('Yenile', 'Reload');
  String get secureConnection => _t('Güvenli bağlantı', 'Secure connection');
  String get insecureConnection => _t('Güvenli olmayan bağlantı', 'Not secure');
  String get pageLoadError => _t('Sayfa açılamadı.', 'The page could not be opened.');

  // Ayarlar
  String get language => _t('Dil', 'Language');
  String get systemLanguage => _t('Sistem dili', 'System default');
  String get legal => _t('Yasal', 'Legal');
  String get privacyPolicy => _t('Gizlilik Politikası (KVKK/GDPR)', 'Privacy Policy (GDPR)');
  String get terms => _t('Kullanım Koşulları', 'Terms of Use');
  String get kvkkNotice => _t('KVKK Aydınlatma Metni', 'Personal Data Notice (KVKK)');
  String get imprint => _t('Künye ve İletişim', 'Imprint & Contact');
  String get copyrightNotice => _t('Telif Hakkı Bildirimi (Uyar-Kaldır)', 'Copyright Notice (Takedown)');
  String get copyrightNoticeDesc => _t(
    'İçeriğinizin kaldırılmasını istiyorsanız bize e-posta gönderin; talepler en geç 48 saat içinde işleme alınır.',
    'Email us to request removal of your content; requests are handled within 48 hours.',
  );
  String get copyrightMailSubject => _t('Telif hakkı - içerik kaldırma talebi', 'Copyright - takedown request');
  String get copyrightMailBody => _t(
    'Kaldırılmasını istediğiniz haberin bağlantısı:\n\nHak sahibi kurum / kişi:\n\nAçıklama:\n',
    'Link of the article to be removed:\n\nRights holder:\n\nDescription:\n',
  );
  String get aboutContent => _t(
    'Haberler, kaynakların herkese açık RSS yayınlarından alınır ve orijinal sitelerinde açılır. '
        'Tüm içerik hakları ilgili yayıncılara aittir.',
    'Articles come from publishers\' public RSS feeds and open on the original website. '
        'All content rights belong to their respective publishers.',
  );
  String get about => _t('Hakkında', 'About');

  // İlgi alanları
  String get interests => _t('İlgi Alanların', 'Your Interests');
  String get manageInterests => _t('İlgi alanlarını düzenle', 'Edit interests');
  String get following => _t('Takip ettiklerin', 'Following');
  String get discover => _t('Keşfet', 'Discover');
  String get followingHint =>
      _t('Sürükleyerek sırala, sekmeler bu sırayla görünür.', 'Drag to reorder; tabs follow this order.');
  String get noFollowing =>
      _t('Henüz bir ilgi alanı seçmedin. Aşağıdan + ile ekle.', 'No interests yet. Add some with + below.');
  String get allFollowed => _t('Tüm kategorileri takip ediyorsun.', 'You follow every category.');
  String get chooseInterestsTitle => _t('Neleri okumak istersin?', 'What do you want to read?');
  String get chooseInterestsSubtitle => _t(
    'İlgi alanlarını seç; akışın buna göre şekillensin. Sonra Ayarlar\'dan değiştirebilirsin.',
    'Pick your interests to shape your feed. You can change them later in Settings.',
  );
  String continueWith(int n) => _t('Devam et ($n)', 'Continue ($n)');
  String add(String name) => _t('$name ekle', 'Add $name');
  String remove(String name) => _t('$name kaldır', 'Remove $name');
  String get reorder => _t('Sırala', 'Reorder');

  // Görünüm
  String get appearance => _t('Görünüm', 'Appearance');
  String get themeSystem => _t('Sistem', 'System');
  String get themeLight => _t('Açık', 'Light');
  String get themeDark => _t('Koyu', 'Dark');

  // Bildirimler ve izinler
  String get notifications => _t('Bildirimler', 'Notifications');
  String get notificationPermission => _t('Bildirim izni', 'Notification permission');
  String get permissionGranted => _t('İzin verildi', 'Allowed');
  String get permissionDenied => _t('İzin verilmedi — dokunarak izin ver', 'Not allowed — tap to allow');
  String get permissionBlocked => _t('Kapalı — sistem ayarlarından aç', 'Blocked — enable in system settings');
  String get newsNotifications => _t('İlgi alanı haberleri', 'Interest news');
  String get newsNotificationsDesc => _t(
    'İlgi alanlarınızdaki haberler; yoğunluğu aşağıdan seçin.',
    'News from your interests; choose the frequency below.',
  );
  String get notifLevel => _t('Bildirim yoğunluğu', 'Notification frequency');
  String get notifLevelImportant => _t('Sadece önemli', 'Important only');
  String get notifLevelImportantDesc => _t(
    'Birçok kaynağın doğruladığı son dakikalar, sabah ve akşam bülteni. Günde 3–6',
    'Major breaking news confirmed by several sources, morning and evening briefing. 3–6 a day',
  );
  String get notifLevelBalanced => _t('Dengeli (önerilen)', 'Balanced (recommended)');
  String get notifLevelBalancedDesc => _t(
    'Önemli son dakikalar ve ilgi alanlarından en çok 3 saatte bir özet. Günde 5–8',
    'Major breaking news and a digest at most every 3 hours. 5–8 a day',
  );
  String get notifLevelAll => _t('Tümü', 'Everything');
  String get notifLevelAllDesc =>
      _t('Her son dakika ve daha sık özetler. Günde yaklaşık 15', 'Every breaking story and more frequent digests. About 15 a day');
  String get bulletins => _t('Sabah ve Akşam Bülteni', 'Morning and evening bulletins');
  String get bulletinsDesc => _t(
    '08.30 ve 19.00: en çok kaynağın verdiği haberler',
    'At 08:30 and 19:00: the most widely reported stories',
  );
  String get matchNotifications => _t('Maç ve gol bildirimleri', 'Match & goal alerts');
  String get matchNotificationsDesc => _t(
    'Takımlarının golleri (sesli), maç başlangıcı, devre ve sonuç.',
    "Your teams' goals (with sound), kick-off, half-time and full-time.",
  );
  String get location => _t('Konum', 'Location');
  String get locationPermission => _t('Konum izni', 'Location permission');
  String get locationDesc => _t(
    'Yalnızca bulunduğun ilin hava durumunu göstermek için, yaklaşık konum kullanılır.',
    'Approximate location is used only to show the weather for your city.',
  );
  String get weatherCard => _t('Hava durumu kartı', 'Weather card');
  String get weatherSource => _t('Veri: MET Norway (CC BY 4.0)', 'Data: MET Norway (CC BY 4.0)');

  // Futbol
  String get myTeams => _t('Takımların', 'Your teams');
  // Kimler verdi
  String inSources(int n) => _t('$n kaynakta', 'in $n sources');
  String get whoReported => _t('Bu haberi kimler verdi?', 'Who reported this?');
  String whoReportedDesc(int n) =>
      _t('Aynı olayı $n farklı yayıncı haberleştirdi.', '$n different publishers covered the same story.');

  // Gündem (sabah/akşam)
  String get briefingMorning => _t('Sabah gündemi', 'Morning briefing');
  String get briefingEvening => _t('Akşam gündemi', 'Evening briefing');
  String get briefingSubtitle => _t('5 dakikada gündem', 'The day in 5 minutes');
  String get briefingHeadlines => _t('Gündem', 'Top stories');
  String get briefingInterests => _t('İlgi alanların', 'Your interests');
  String get briefingMatches => _t('Bugünün maçları', "Today's matches");
  String get briefingNoMatches => _t('Takip ettiğin takımların bugün maçı yok.', 'Your teams have no matches today.');
  String briefingEdition(bool evening) => evening
      ? _t('Akşam baskısı · 19:00', 'Evening edition · 19:00')
      : _t('Sabah baskısı · 08:30', 'Morning edition · 08:30');
  String get briefingReadTime => _t('5 dk okuma', '5 min read');
  String get briefingLead => _t('Manşet', 'Lead');
  String get briefingDaySummary => _t('Günün özeti', 'Summary of the day');
  String get briefingAiNote => _t('Yapay zekâ ile derlendi', 'Compiled with AI');
  String get briefingBreaking => _t('Son dakika', 'Breaking');
  String get briefingPreparing => _t(
    'Bu bülten hazırlanıyor. Birkaç dakika içinde burada olacak.',
    'This bulletin is being prepared. It will be here in a few minutes.',
  );
  String get briefingShowPrevious => _t('Önceki bülteni göster', 'Show previous bulletin');
  String newsCount(int n) => _t('$n haber', '$n stories');
  String longDate(DateTime d) {
    const tr = [
      'Ocak',
      'Şubat',
      'Mart',
      'Nisan',
      'Mayıs',
      'Haziran',
      'Temmuz',
      'Ağustos',
      'Eylül',
      'Ekim',
      'Kasım',
      'Aralık',
    ];
    const trDays = ['Pazartesi', 'Salı', 'Çarşamba', 'Perşembe', 'Cuma', 'Cumartesi', 'Pazar'];
    const en = [
      'January',
      'February',
      'March',
      'April',
      'May',
      'June',
      'July',
      'August',
      'September',
      'October',
      'November',
      'December',
    ];
    const enDays = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];
    return isEnglish
        ? '${enDays[d.weekday - 1]}, ${en[d.month - 1]} ${d.day}, ${d.year}'
        : '${d.day} ${tr[d.month - 1]} ${d.year}, ${trDays[d.weekday - 1]}';
  }

  String get briefingEmpty =>
      _t('Bültenler 08.30, 12.30, 19.00 ve 22.30\'da hazırlanır.', 'Bulletins are prepared at 08:30, 12:30, 19:00 and 22:30.');

  // Deprem
  String get earthquakeAlerts => _t('Deprem uyarıları', 'Earthquake alerts');
  String get earthquakeAlertsDesc => _t(
    '4,5 ve üzeri depremler anında (gece de). Kaynak: AFAD',
    'Magnitude 4.5+ instantly (also at night). Source: AFAD',
  );
  String get recentQuakes => _t('Son depremler', 'Recent earthquakes');
  String get quakesEmpty => _t('Son 6 saatte 3,0 ve üzeri deprem yok.', 'No 3.0+ earthquakes in the last 6 hours.');
  String get moreCategories => _t('Diğer kategoriler', 'More categories');
  String get rateTitle => _t('Haber Akışı\'nı beğendin mi?', 'Enjoying Haber Akışı?');
  String get sharedNotFound => _t(
    'Bu haber artık bulunmuyor ya da henüz yayında değil.',
    'This story is no longer available or not published yet.',
  );
  String sharedVia(String link) => _t('Haber Akışı ile paylaşıldı: $link', 'Shared via Haber Akışı: $link');

  String get notifDiagnostics => _t('Bildirim tanılama', 'Notification diagnostics');
  String get notifDiagnosticsDesc => _t(
    'Bildirim gelmiyorsa: durum, jeton ve abonelikler',
    'If notifications do not arrive: status, token and topics',
  );
  String get copy => _t('Kopyala', 'Copy');
  String get copied => _t('Kopyalandı', 'Copied');
  String get resubscribe => _t('Yeniden abone ol', 'Resubscribe');
  String get chooseTeams => _t('Takımını seç', 'Choose your team');
  String get chooseTeamsDesc => _t(
    'Seçtiğin takımların canlı skorunu görürsün, golde sesli bildirim alırsın.',
    'See live scores for your teams and get a sound alert on every goal.',
  );
  String teamsSelected(int n) => _t('$n takım seçildi', '$n teams selected');
  String maxTeams(int n) => _t('En fazla $n takım seçebilirsin.', 'You can pick up to $n teams.');
  String get searchTeam => _t('Takım ara', 'Search team');
  String get noTeamsYet => _t(
    'Takım listesi henüz yüklenmedi. Canlı skor botu ilk çalıştığında gelecek.',
    'Team list is not loaded yet. It arrives when the live-score bot first runs.',
  );
  String get live => _t('CANLI', 'LIVE');
  String get halfTime => _t('Devre', 'HT');
  String get fullTime => _t('MS', 'FT');
  String get today => _t('Bugün', 'Today');
  String get tomorrow => _t('Yarın', 'Tomorrow');
  String get goals => _t('Goller', 'Goals');
  String get noGoals => _t('Henüz gol yok', 'No goals yet');
  String get matchNotStarted => _t('Maç henüz başlamadı', 'Match has not started');
  String get done => _t('Tamam', 'Done');

  // Alt menü, arama, bildirim listesi, piyasa paneli
  String get home => _t('Ana Sayfa', 'Home');
  String get search => _t('Ara', 'Search');
  String get searchHint => _t('Haber, kaynak, konu ara', 'Search news, sources, topics');
  String get searchMinChars => _t('En az 3 harf yaz', 'Type at least 3 letters');
  String get noResults => _t('Sonuç bulunamadı', 'No results');
  String get recentSearches => _t('Son aramalar', 'Recent searches');
  String get clear => _t('Temizle', 'Clear');
  String get searchIndexNotReady => _t(
    'Arama dizini hazırlanıyor, birkaç dakika sonra tekrar dene.',
    'Search index is being prepared, try again in a few minutes.',
  );
  String get noNotifications => _t(
    'Henüz bildirim yok. İlgi alanlarına haber geldikçe burada görünecek.',
    'No notifications yet. News for your interests will appear here.',
  );
  String get notificationsOff =>
      _t('Bildirimler kapalı. Ayarlar\'dan açabilirsin.', 'Notifications are off. Turn them on in Settings.');
  String get breakingLabel => _t('SON DAKİKA', 'BREAKING');
  String get matchLabel => _t('MAÇ', 'MATCH');
  String get markets => _t('Piyasalar', 'Markets');
  // 1.1.0 alt menü sekmeleri
  String get newsTab => _t('Gündem', 'News');
  String get quakesTab => _t('Deprem', 'Quakes');
  String get scoresTab => _t('Skorlar', 'Scores');
  String quakesSummary(int n, int h) =>
      _t('Son $h saatte $n deprem (M3 ve üzeri)', '$n earthquakes in the last $h hours (M3+)');
  String get strongestQuake => _t('En büyüğü', 'Strongest');
  String get allMagnitudes => _t('Tümü', 'All');
  String get quakeDepth => _t('Derinlik', 'Depth');
  String get quakeTime => _t('Saat', 'Time');
  String get quakeSource => _t('Kaynak', 'Source');
  String get quakeSafety => _t(
    'Deprem anında: Çök, kapan, tutun. Asansör kullanmayın, merdivenlerden uzak durun. Resmî açıklamaları AFAD\'dan takip edin.',
    'During a quake: Drop, cover, hold on. Do not use elevators. Follow official updates from AFAD.',
  );
  String get quakeAlertsSetting => _t('Deprem uyarıları', 'Earthquake alerts');
  String get liveNow => _t('Şu an oynananlar', 'Live now');
  String get todayMatches => _t('Bugün', 'Today');
  String get tomorrowMatches => _t('Yarın', 'Tomorrow');
  String get yesterdayMatches => _t('Dün', 'Yesterday');
  String get myTeamsMatches => _t('Takımlarım', 'My teams');
  String get noMatchesDay => _t('Bu gün için maç yok.', 'No matches on this day.');
  String get chooseTeamsCta =>
      _t('Takımını seç: canlı skor paneli ve gol uyarıları', 'Pick your team: live score panel and goal alerts');
  String get lastDays => _t('Son 14 gün', 'Last 14 days');
  String get noHistoryYet =>
      _t('Grafik için veri birikiyor (saatte bir nokta).', 'Collecting data for the chart (one point per hour).');
  String get dayHigh => _t('En yüksek', 'High');
  String get dayLow => _t('En düşük', 'Low');
  String marketUpdated(String t) => _t('Güncelleme: $t', 'Updated: $t');
  String get marketDisclaimer => _t(
    'Bilgi amaçlıdır, yatırım tavsiyesi değildir. Döviz: TCMB gösterge kurları (günde bir kez).',
    'For information only, not investment advice. FX: CBRT indicative rates (daily).',
  );
  String get marketUnavailable => _t('Piyasa verileri henüz yok.', 'Market data not available yet.');
  String get weather => _t('Hava Durumu', 'Weather');
  String get showWeather => _t('Konumundaki hava durumunu göster', 'Show weather for your location');
  String get feedLayout => _t('Haber dizilimi', 'News layout');
  String get layoutStandard => _t('Standart', 'Standard');
  String get layoutLarge => _t('Büyük kart', 'Large cards');
  String get layoutCompact => _t('Sade liste', 'Compact');
  String get menu => _t('Menü', 'Menu');

  // Reklam
  String get ad => _t('Reklam', 'Ad');
  String get adPrivacy => _t('Reklam gizlilik seçenekleri', 'Ad privacy options');

  // Depolama
  String get storage => _t('Depolama', 'Storage');
  String get clearCache => _t('Önbelleği temizle', 'Clear cache');
  String cacheSize(String size) =>
      _t('Önbellekte $size (haber görselleri ve sayfalar)', '$size cached (images and pages)');
  String get cacheCleared => _t('Önbellek temizlendi', 'Cache cleared');

  // Canlı skor paneli
  String get liveScorePanel => _t('Canlı skor paneli', 'Live score panel');
  String get liveScorePanelDesc => _t(
    'Takımınızın ve Türkiye milli maçlarının skoru bildirimlerde sabit durur, kendini günceller.',
    'A pinned, self-updating score panel for your team\'s and Türkiye national team matches.',
  );

  // Bayram ve anma
  String get observanceNotifications => _t('Bayram, kandil ve anma günleri', 'Holidays, holy nights & commemorations');
  String get observanceNotificationsDesc => _t(
    'Resmi ve dini bayramlarda kutlama, kandillerde tebrik, 10 Kasım gibi günlerde anma bildirimi.',
    'Greetings on national and religious holidays and holy nights, remembrance on days like November 10.',
  );

  // Firebase kurulmamış
  String get setupRequired => _t('Firebase yapılandırması bulunamadı', 'Firebase is not configured');
  String get setupRequiredDesc => _t(
    'android/app/google-services.json dosyasını ekleyip uygulamayı yeniden derleyin. Ayrıntılar README dosyasında.',
    'Add android/app/google-services.json and rebuild the app. See README for details.',
  );

  // Kitaplığım: kaydedilenler, okuma geçmişi, gizlenen kaynaklar, çevrimdışı
  String get myLibrary => _t('Kitaplığım', 'My library');
  String get save => _t('Kaydet', 'Save');
  String get unsave => _t('Kaydedilenlerden çıkar', 'Remove from saved');
  String get savedToast => _t('Kaydedilenlere eklendi', 'Saved for later');
  String get unsavedToast => _t('Kaydedilenlerden çıkarıldı', 'Removed from saved');
  String get undo => _t('Geri al', 'Undo');
  String get moreOptions => _t('Seçenekler', 'More options');
  String get savedArticles => _t('Kaydedilenler', 'Saved');
  String savedHint(int n) => _t(
    '$n haber. Kaldırmak için sola ya da sağa kaydırın. Kayıtlar yalnızca bu cihazda tutulur.',
    '$n articles. Swipe left or right to remove. Saved items stay on this device only.',
  );
  String get savedEmptyTitle => _t('Henüz kaydedilen haber yok', 'Nothing saved yet');
  String get savedEmptyBody => _t(
    'Haber kartındaki ⋮ menüsünden ya da haberi okurken üstteki yer imi simgesinden "Kaydet"e dokunun; sonra okumak istedikleriniz burada toplanır.',
    'Tap "Save" in a story\'s ⋮ menu or the bookmark icon while reading; stories you want to read later collect here.',
  );
  String get readingHistory => _t('Okuma geçmişi', 'Reading history');
  String get historyHint => _t(
    'Son açtığınız haberler. Okunan haberler akışta soluk görünür. Geçmiş yalnızca bu cihazda tutulur.',
    'Stories you opened recently. Read stories appear dimmed in the feed. History stays on this device only.',
  );
  String get historyEmptyTitle => _t('Geçmiş boş', 'No history yet');
  String get historyEmptyBody => _t('Açtığınız haberler burada listelenir.', 'Stories you open will be listed here.');
  String get yesterdayTitle => _t('Dün', 'Yesterday');
  String get earlier => _t('Daha önce', 'Earlier');
  String get clearHistory => _t('Geçmişi temizle', 'Clear history');
  String get clearHistoryConfirm => _t(
    'Okuma geçmişinin tamamı silinsin mi? Kaydedilen haberler etkilenmez.',
    'Delete your whole reading history? Saved stories are not affected.',
  );
  String get cancel => _t('Vazgeç', 'Cancel');
  String get mutedSources => _t('Gizlenen kaynaklar', 'Hidden sources');
  String mutedSourcesCount(int n) => n == 0 ? _t('Yok', 'None') : _t('$n kaynak', '$n sources');
  String muteSource(String name) => _t('$name haberlerini gösterme', 'Hide stories from $name');
  String get muteSourceHint =>
      _t('Ayarlar > Gizlenen kaynaklar\'dan geri alabilirsiniz', 'You can undo this in Settings > Hidden sources');
  String sourceMuted(String name) => _t('$name gizlendi', '$name hidden');
  String get mutedHint => _t(
    'Bu kaynakların haberleri akışta ve aramada gösterilmez.',
    'Stories from these sources are hidden from the feed and search.',
  );
  String get mutedEmptyTitle => _t('Gizlenen kaynak yok', 'No hidden sources');
  String get mutedEmptyBody => _t(
    'Bir haberin ⋮ menüsünden "… haberlerini gösterme" ile kaynağı gizleyebilirsiniz.',
    'Use "Hide stories from …" in a story\'s ⋮ menu to hide a source.',
  );
  String get show => _t('Göster', 'Show');
  String get offlineTitle => _t('Çevrimdışısınız', "You're offline");
  String get offlineBody => _t('Son yüklenen haberler gösteriliyor', 'Showing the last loaded stories');

  // Uzaktan ayar
  String get updateAvailable =>
      _t('Yeni sürüm hazır. Lütfen uygulamayı güncelleyin.', 'A new version is available. Please update.');
  String get updateNow => _t('Güncelle', 'Update');

  // Haber detayı (uygulama içi okuma ekranı)
  String readFullAt(String source) => source.isEmpty
      ? _t('Haberin tamamını yayıncıda oku', 'Read the full story at the publisher')
      : _t('Haberin tamamını $source sitesinde oku', 'Read the full story at $source');
  String get summaryLabel => _t('Özet', 'Summary');
  String get noSummary => _t(
    'Bu haber için yayıncı özet paylaşmadı. Haberin tamamını aşağıdaki düğmeyle yayıncının sitesinde okuyabilirsiniz.',
    'The publisher did not provide a summary. Use the button below to read the full story on the publisher\'s site.',
  );
  String get singleSource =>
      _t('Bu haberi şimdilik tek yayıncı verdi.', 'Only one publisher has reported this so far.');
  String get relatedNews => _t('Aynı konuda diğer haberler', 'More on this story');
  String get textSize => _t('Yazı boyutu', 'Text size');
  String get contentNoticeShort => _t(
    'Özeti, yayıncıların haberlerinden Haber Akışı\'nın yapay zekâ editörü yazdı. Fotoğraf konuyu gösterir, olay anına ait olmayabilir.',
    'The summary was written by Haber Akışı\'s AI editor from publishers\' reports. The photo illustrates the topic and may not show the event itself.',
  );
  String get contentNotice => _t(
    'Editör özeti, Haber Akışı\'nın yapay zekâ editörü tarafından yayıncıların başlıklarından kendi cümleleriyle derlenir; yayıncı metni kopyalanmaz. Haberin tamamı ve görselin hakları yayıncıya aittir.',
    'The editor\'s brief is written in its own words by Haber Akışı\'s AI editor from publishers\' headlines; publisher text is not copied. The full story and image belong to the publisher.',
  );
  String get editorBrief => _t('Editör özeti', 'Editor\'s brief');
  String get contentNoticeVerified => _t(
    'Başlık ve özet, Haber Akışı\'nın yapay zekâ editörü tarafından yayıncıların başlıklarından kendi cümleleriyle yazılır; yayıncı metni ve fotoğrafı kullanılmaz. Fotoğraflar gerçektir ve özgür lisanslıdır (Wikimedia Commons, Pixabay); çoğu olay anını değil konuyu gösterir, atıfları altındadır. Haberin tamamı yayıncıya aittir.',
    'Headline and summary are written by Haber Akışı\'s AI editor in its own words from publishers\' headlines; publisher text and photos are not used. Photos are real and freely licensed (Wikimedia Commons, Pixabay); most show the topic rather than the event itself, with credits below. The full story belongs to the publisher.',
  );
  String get notVerifiedYet => _t(
    'Bu haber henüz birden çok bağımsız kaynakla doğrulanmış olaylar arasında değil. Haberin tamamını yayıncının sayfasında okuyabilirsin.',
    'This story is not yet among events confirmed by several independent sources. You can read it in full on the publisher\'s page.',
  );
  String get noVerifiedInCategory => _t(
    'Bu konuda şu an doğrulanmış olay yok. Birden çok bağımsız kaynak teyit ettiğinde burada görünür.',
    'No confirmed events on this topic right now. They appear here once several independent sources confirm them.',
  );
  String get goToAgenda => _t('Gündeme git', 'Go to agenda');
  String get todayIntro => _t(
    'Günün doğrulanmış olayları, saatine göre bülten ve sana özel gündem.',
    "Today's verified events, a bulletin for the time of day and your own agenda.",
  );
  String get forYouTitle => _t('Senin İçin', 'For You');

  /// Günün bülteni başlığı, saat dilimine göre (sabah · ogle · aksam · gece).
  String bulletinTitle(String slot) => switch (slot) {
    'sabah' => _t('Sabah Bülteni', 'Morning Bulletin'),
    'ogle' => _t('Öğle Bülteni', 'Midday Bulletin'),
    'aksam' => _t('Akşam Bülteni', 'Evening Bulletin'),
    _ => _t('Gece Bülteni', 'Night Bulletin'),
  };
  String get forYouDesc => _t('İlgi alanlarına göre öne çıkan haberler', 'Top stories based on your interests');
  String get editorPickLabel => _t('Editörün Seçimi', "Editor's Pick");
  String get aboutAiEditor => _t('Yapay zekâ editörü nasıl seçer?', 'How does the AI editor choose?');
  String get aboutAiEditorText => _t(
    'Yapay zekâ editörü yüzlerce haberi önem ve kaynaklar arası teyide göre puanlar. Burada yalnızca birden çok bağımsız kaynağın verdiği olaylar yer alır; başlık ve özet editörün kendi cümleleridir. Kaynak sayısı bir doğruluk garantisi değildir; haberin tamamı yayıncının sayfasındadır.',
    'The AI editor scores hundreds of stories by importance and cross-source confirmation. Only events reported by several independent sources appear here; headline and summary are the editor\'s own words. Source count is not a guarantee of accuracy; the full story is on the publisher\'s page.',
  );
  String verifiedPct(int p) => _t('%$p doğrulandı', '$p% verified');
  String verifyDetail(int groups, int agencies) => agencies > 0
      ? _t(
          '$groups bağımsız yayıncı, $agencies ajans/kamu kaynağı teyit etti',
          'Confirmed by $groups independent outlets, $agencies agency/public',
        )
      : _t('$groups bağımsız yayıncı teyit etti', 'Confirmed by $groups independent outlets');
  String get representativeImage => _t('Temsili görsel', 'Representative image');
  String get representativeShort => _t('Temsili', 'Illustrative');
  String get breakingShort => _t('Son Dakika', 'Breaking');
  String get flashLabel => _t('FLAŞ', 'FLASH');
  String get liveLabel => _t('CANLI', 'LIVE');
  String get breakingNoneNow => _t('Şu an süren son dakika yok. Olduğunda burada ve bildirimde ilk siz görürsünüz.', 'No breaking news right now. You will see it here and in a notification first.');
  String get breakingLast24h => _t('Son 24 saat', 'Last 24 hours');
  String get breakingEmpty24h => _t('Son 24 saatte son dakika haberi olmadı.', 'No breaking news in the last 24 hours.');
  String get breakingError => _t('Son dakika haberleri yüklenemedi.', 'Could not load breaking news.');
  String get archivePhoto => _t('Arşiv fotoğrafı', 'Archive photo');
  String photoCredit(String c) => _t('Fotoğraf: $c', 'Photo: $c');
  String get sourcesSection => _t('Kaynaklar', 'Sources');
  String get sourcesSectionDesc => _t(
    'Haberin tamamı yayıncının sayfasında, uygulama içinde açılır.',
    'The full story opens in the app on the publisher\'s page.',
  );
  String sourcesCount(int n) => _t('$n kaynak', '$n sources');
  String get listen => _t('Dinle', 'Listen');
  String get stopListening => _t('Durdur', 'Stop');
  String get listenBriefing => _t('Gündemi dinle', 'Listen to the briefing');
  String get morningBriefingIntro => _t('Haber Akışı sabah gündemi', 'Haber Akışı morning briefing');
  String get eveningBriefingIntro => _t('Haber Akışı akşam gündemi', 'Haber Akışı evening briefing');
  String briefCompiled(int n) => n >= 2
      ? _t(
          '$n yayıncının haberlerinden derlendi · yapay zekâ ile hazırlandı',
          'Compiled from $n publishers · prepared with AI',
        )
      : _t('Yapay zekâ ile hazırlandı', 'Prepared with AI');
  String get keyPoints => _t('Öne çıkanlar', 'Key points');
  String get whyItMatters => _t('Neden önemli?', 'Why it matters');
  String get publisherExcerpt => _t('Yayıncının kısa açıklaması', 'Publisher\'s description');
  String get readFullStory => _t('Daha fazlası için kaynağa bakın', 'See the source for more');
  String readFullStoryAt(String source) => source.isEmpty
      ? _t('Yayıncının sitesinde', 'On the publisher\'s site')
      : _t('$source sitesinde, uygulama içinde', 'On $source, inside the app');
  String get bulletinLeadTitle => _t('BÜLTENİN ÖZETİ', 'BULLETIN SUMMARY');
  String bulletinCount(int n) => _t('$n haber', '$n stories');
  String moreAtSource(String source) => source.isEmpty
      ? _t('Daha fazlası için kaynağa bakın', 'See the source for more')
      : _t('Daha fazlası: $source', 'More at $source');
  String get analyticsSetting => _t('Kullanım istatistikleri', 'Usage statistics');
  String get analyticsSettingDesc => _t(
    'Anonim ölçüm: hangi ekranların kullanıldığı (kişisel bilgi yok)',
    'Anonymous: which screens are used (no personal data)',
  );
  String get localQuakeAlerts => _t('Bölgemdeki depremler', 'Earthquakes near me');
  String localQuakeAlertsDesc(String city) =>
      _t('$city merkezine 100 km içindeki 3,5 ve üzeri depremler', 'Magnitude 3.5+ within 100 km of $city');
  String get localQuakeAlertsNoCity =>
      _t('İlini seç: yakınındaki küçük depremler de bildirilsin', 'Choose your province to get nearby smaller quakes');
  String get priceAlarmAdd => _t('Fiyat alarmı kur', 'Set price alert');
  String get priceAlarmRemove => _t('Alarmı sil', 'Remove alert');
  String priceAlarmTitle(String name) => _t('$name alarmı', '$name alert');
  String get priceAlarmUp => _t('Üstüne çıkınca', 'Goes above');
  String get priceAlarmDown => _t('Altına inince', 'Goes below');
  String get priceAlarmValue => _t('Eşik değer', 'Threshold');
  String get priceAlarmSave => _t('Alarmı kur', 'Set alert');
  String get priceAlarmSaved => _t('Alarm kuruldu; fiyat eşiği geçince bildirim gelecek.', 'Alert set; you will be notified.');
  String get priceAlarmFull => _t('En çok 6 alarm kurabilirsiniz.', 'You can set up to 6 alerts.');
  String get priceAlarmFailed =>
      _t('Alarm kurulamadı. Bildirim izni ve internet bağlantısını kontrol edin.', 'Could not set the alert. Check notifications and connection.');
  String get priceAlarmTcmbNote => _t(
    'Dolar ve euro TCMB gösterge kurudur; günde bir kez (yaklaşık 15:30) güncellenir.',
    'USD and EUR use the central bank indicative rate, updated once a day (~15:30).',
  );
  String get editorByline => _t('Haber Akışı editörü', 'Haber Akışı editor');
  String verifiedInSources(int n) => _t('$n kaynakta doğrulandı', 'Verified in $n sources');
  String imageCredit(String source) => _t('Görsel: $source', 'Image: $source');
  String publishedOn(String date) => _t('Yayın: $date', 'Published: $date');

  // Ana ekran öne çıkanlar
  String get todayInApp => _t('Bugün', 'Today');
  String get briefingCardTitleMorning => _t('Sabah gündemi · 5 dakikada', 'Morning briefing · 5 minutes');
  String get briefingCardTitleEvening => _t('Akşam gündemi · 5 dakikada', 'Evening briefing · 5 minutes');
  String get briefingCardDesc => _t(
    'Günün en çok konuşulan haberleri, kaç yayıncının verdiğiyle birlikte tek ekranda.',
    'The day\'s most-reported stories on one screen, with how many publishers covered each.',
  );
  String get quakesTileDesc => _t('Türkiye ve çevresi', 'Türkiye and region');
  String get marketsTileDesc => _t('Döviz · altın · hava', 'FX · gold · weather');
  String get liveScoresTile => _t('Canlı skor', 'Live scores');
  String get liveScoresTileDesc => _t('Takımını seç, golleri kaçırma', 'Pick your team, never miss a goal');
  String get libraryTileDesc => _t('Kaydedilenler ve geçmiş', 'Saved and history');

  // Yapay zekâ editörü
  String get editorPicksTitle => _t('Editörün seçimi', "Editor's picks");
  String get editorPicksDesc => _t(
    'Yapay zekâ editörümüz yüzlerce haberi önem ve kaynaklar arası teyide göre puanlar; ilgi alanlarına uyanlar önce.',
    'Our AI editor scores hundreds of stories by importance and cross-source confirmation; your interests come first.',
  );
  String get forYou => _t('Senin için', 'For you');
  String get importance => _t('Önem', 'Importance');
  String get reliability => _t('Doğruluk', 'Reliability');
  String get editorAssessment => _t('Editör değerlendirmesi', 'Editor assessment');
  String get editorAssessmentHint => _t(
    'Puanlar otomatik hesaplanır: önem, haberi veren yayıncı sayısı ve gündemdeki hızıyla; doğruluk, kaynakların birbirini teyit etmesiyle.',
    'Scores are automatic: importance from publisher count and momentum; reliability from sources confirming each other.',
  );
  String get seeAll => _t('Tümünü gör', 'See all');

  // Kitaplık 1.0.5
  String get favorites => _t('Favoriler', 'Favorites');
  String get addFavorite => _t('Favorilere ekle', 'Add to favorites');
  String get removeFavorite => _t('Favorilerden çıkar', 'Remove from favorites');
  String get favoriteAdded => _t('Favorilere eklendi', 'Added to favorites');
  String get favoriteRemoved => _t('Favorilerden çıkarıldı', 'Removed from favorites');
  String get favoritesEmptyTitle => _t('Henüz favori yok', 'No favorites yet');
  String get favoritesEmptyBody => _t(
    'Saklamak istediğiniz haberleri ☆ simgesiyle favorilere ekleyin. Favoriler kaydedilenlerden ayrı, kalıcı arşivinizdir.',
    'Star stories you want to keep. Favorites are your permanent archive, separate from Saved.',
  );
  String get markRead => _t('Okundu olarak işaretle', 'Mark as read');
  String get markUnread => _t('Okunmadı olarak işaretle', 'Mark as unread');
  String get edit => _t('Düzenle', 'Edit');
  String deleteSelected(int n) => _t('Seçilenleri sil ($n)', 'Delete selected ($n)');
  String get selectAll => _t('Tümünü seç', 'Select all');
  String get offlineCopy =>
      _t('Yalnızca bu cihazda saklanır, internetsiz de açılır.', 'Stored on this device only, opens offline.');

  // Arama süzgeçleri
  String get categoryFilter => _t('Kategori', 'Category');
  String get sourceFilter => _t('Kaynak', 'Source');
  String get dateFilter => _t('Tarih', 'Date');
  String get anyTime => _t('Her zaman', 'Any time');
  String get last3Days => _t('Son 3 gün', 'Last 3 days');
  String get last7Days => _t('Son 7 gün', 'Last 7 days');
  String get clearFilters => _t('Süzgeçleri temizle', 'Clear filters');
  String noResultsTitle(String q) => _t('"$q" için sonuç yok', 'No results for "$q"');
  String get noResultsHint => _t(
    'Daha kısa ya da farklı bir kelime deneyin. Arama, doğrulanmış olayların başlıklarında ve kaynak adlarında yapılır.',
    'Try a shorter or different word. Search covers verified event headlines and source names.',
  );
  String get noResultsFiltered => _t('Seçtiğiniz süzgeçlere uyan haber yok.', 'No stories match your filters.');
  String get searchErrorTitle => _t('Arama şu an yapılamadı', 'Search is unavailable right now');

  // Olay dosyası / kaynak karşılaştırması
  String get storyFile => _t('Olay dosyası', 'Story file');
  String storyFileKicker(int n) => _t('Olay dosyası · $n yayıncı', 'Story file · $n publishers');
  String get storyFileDesc => _t(
    'Aynı olayı veren yayıncıların başlıkları. Eşleştirme yalnızca başlık benzerliğine değil, zamana ve ortak kelimelere de bakar; emin olunamayanlar ayrı gösterilir.',
    'Headlines from publishers covering the same event. Matching uses timing and shared terms, not just similar titles; uncertain matches are shown separately.',
  );
  String get possiblyRelated => _t('Olası ilgili haberler', 'Possibly related');
  String get possiblyRelatedDesc => _t('Aynı olay olduğu kesin değil.', 'Not certain to be the same event.');
  String get conflictTitle => _t('Kaynaklar arasında farklı rakamlar', 'Publishers report different figures');
  String get conflictHint => _t('Resmî açıklamayı bekleyin.', 'Wait for an official statement.');
  String get firstReport => _t('ilk haber', 'first report');
  String sourceComparison(int n) => _t('Kaynak karşılaştırması · $n yayıncı', 'Source comparison · $n publishers');
  String openStoryFile(int n) => _t('Olay dosyasını aç ($n yayıncı)', 'Open story file ($n publishers)');
  String unitName(String k) => isEnglish
      ? k
      : const {
              'kisi': 'kişi',
              'olu': 'ölü',
              'yarali': 'yaralı',
              'supheli': 'şüpheli',
              'gozalti': 'gözaltı',
              'arac': 'araç',
              'yuzde': 'yüzde',
              'buyuklugunde': 'büyüklük',
              'gun': 'gün',
              'yil': 'yıl',
            }[k] ??
            k;

  // Bugün panosu
  String get todayTab => _t('Bugün', 'Today');
  String get goodMorning => _t('Günaydın', 'Good morning');
  String get goodAfternoon => _t('İyi günler', 'Good afternoon');
  String get goodEvening => _t('İyi akşamlar', 'Good evening');
  String get goodNight => _t('İyi geceler', 'Good night');
  String get inYourInterests => _t('Takip ettiğin alanlarda', 'In your interests');
  String get storyFiles => _t('Olay dosyaları', 'Story files');
  String get storyFilesDesc =>
      _t('Aynı olayı veren yayıncıları karşılaştır.', 'Compare how publishers report the same event.');
  String get compare => _t('karşılaştır', 'compare');
  String get localNews => _t('Yerel haberler', 'Local news');
  String fromCity(String c) => _t("${ablative(c)} haberler", 'News from $c');

  /// Türkçe ayrılma eki: "İzmir'den", "Ankara'dan", "Kars'tan", "Van'dan".
  static String ablative(String name) {
    final lower = name.replaceAll('I', 'ı').replaceAll('İ', 'i').toLowerCase();
    final vowels = RegExp('[aeıioöuü]');
    final lastVowel = vowels.allMatches(lower).isEmpty ? 'e' : vowels.allMatches(lower).last.group(0)!;
    final back = 'aıou'.contains(lastVowel);
    final hard = 'çfhkpsşt'.contains(lower.isEmpty ? '' : lower[lower.length - 1]);
    return "$name'${hard ? 't' : 'd'}${back ? 'an' : 'en'}";
  }

  String get chooseCityTitle => _t('İlini seç', 'Choose your province');
  String get chooseCityDesc =>
      _t('İlindeki haberler panoda görünsün.', 'See news from your province on the dashboard.');
  String get noLocalNews => _t('Bu ilde son günlerde haber yok.', 'No recent news from this province.');
  String get change => _t('Değiştir', 'Change');
  String get continueReading => _t('Kaldığın yer', 'Continue reading');
  String get editHome => _t('Bugün sayfasını düzenle', 'Edit the Today page');
  String get editHomeDesc => _t(
    'Bölümleri açıp kapatın, tutup sürükleyerek sıralayın. Tercihler yalnızca bu cihazda saklanır.',
    'Turn sections on or off and drag to reorder. Preferences stay on this device.',
  );
  String get reset => _t('Sıfırla', 'Reset');
  String get sectionPaused => _t('Şu an geçici olarak kapalı', 'Temporarily unavailable');
  String sectionName(String id) => switch (id) {
    'interests' => _t('Günün haberleri', 'Stories of the day'),
    'stories' => _t('Olay dosyaları', 'Story files'),
    'local' => _t('Yerel haberler', 'Local news'),
    'continue' => _t('Kaldığın yer', 'Continue reading'),
    'saved' => _t('Kaydedilenler', 'Saved'),
    'shortcuts' => _t('Deprem ve piyasa kısayolları', 'Earthquake and market shortcuts'),
    _ => id,
  };
  String get searchCity => _t('İl ara', 'Search province');
  String get cityPrivacy =>
      _t('Seçtiğiniz il bu cihazda saklanır. Hava durumu için hava servisine yalnız il merkezinin koordinatı sorulur.', 'Your province is stored on this device. For the weather, only the coordinates of the provincial centre are sent to the weather service.');
  String get fromYourLocation => _t('Konumunuza göre', 'From your location');
  String get clearCity => _t('İl seçimini kaldır', 'Clear province');
}
