import 'package:flutter/material.dart';

import '../widgets/responsive.dart';
import '../data/cities.dart';
import 'city_picker_page.dart';
import 'home_layout_page.dart';

import 'package:flutter/services.dart' show Clipboard, ClipboardData;
import 'package:geolocator/geolocator.dart';
import 'package:url_launcher/url_launcher.dart';

import '../ads/ads_service.dart';
import '../app_settings.dart';
import '../config.dart';
import '../l10n/app_strings.dart';
import '../services/analytics.dart';
import '../services/library_store.dart';
import '../services/notification_service.dart';
import '../utils/storage.dart';
import '../services/weather_service.dart';
import 'interests_page.dart';
import 'library_page.dart';
import 'team_picker_page.dart';

/// Ayarlar & yasal uyumluluk: dil seçimi, gizlilik/kullanım koşulları ve "Uyar-Kaldır" bildirimi.
class SettingsPage extends StatefulWidget {
  const SettingsPage({super.key, required this.settings});

  final AppSettings settings;

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> with WidgetsBindingObserver {
  NotificationPermission? _notif;
  LocationPermission? _loc;

  AppSettings get settings => widget.settings;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refreshPermissions();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  /// Sistem ayarlarından dönünce izin durumlarını yenile.
  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _refreshPermissions();
  }

  Future<void> _refreshPermissions() async {
    final n = await NotificationService.instance.permissionStatus();
    final l = await WeatherService.permission();
    if (!mounted) return;
    setState(() {
      _notif = n;
      _loc = l;
    });
  }

  Future<void> _requestNotifications() async {
    await NotificationService.instance.requestPermission();
    await _refreshPermissions();
  }

  Future<void> _requestLocation({bool enableWeather = false}) async {
    final p = await WeatherService.requestPermission();
    if (enableWeather && WeatherService.isGranted(p)) await settings.setWeatherEnabled(true);
    await _refreshPermissions();
  }

  Future<void> _open(Uri uri) => launchUrl(uri, mode: LaunchMode.externalApplication);

  /// İzin satırı: durum + dokununca izin iste / ayarları aç.
  Widget _permissionTile({
    required IconData icon,
    required String title,
    required bool? granted,
    required bool blocked,
    required VoidCallback onRequest,
  }) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final ok = granted ?? false;
    return ListTile(
      leading: Icon(icon),
      title: Text(title),
      subtitle: Text(
        granted == null
            ? '…'
            : ok
            ? s.permissionGranted
            : blocked
            ? s.permissionBlocked
            : s.permissionDenied,
      ),
      trailing: granted == null
          ? null
          : ok
          ? Icon(Icons.check_circle_rounded, color: Colors.green.shade500)
          : FilledButton.tonal(
              onPressed: blocked ? NotificationService.openSystemSettings : onRequest,
              child: Text(
                blocked
                    ? s.settings
                    : s.isEnglish
                    ? 'Allow'
                    : 'İzin ver',
              ),
            ),
      onTap: ok ? null : (blocked ? NotificationService.openSystemSettings : onRequest),
      iconColor: ok ? null : theme.colorScheme.primary,
    );
  }

  Future<void> _showDiagnostics() async {
    final s = S.of(context);
    var rows = await NotificationService.instance.diagnostics();
    if (!mounted) return;
    String text() => rows.map((r) => '${r.$1}: ${r.$2}').join('\n');
    await showDialog<void>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setDialog) => AlertDialog(
          title: Text(s.notifDiagnostics),
          content: SingleChildScrollView(child: SelectableText(text(), style: const TextStyle(fontSize: 13))),
          actions: [
            TextButton(
              onPressed: () async {
                await NotificationService.instance.resubscribeAll();
                rows = await NotificationService.instance.diagnostics();
                setDialog(() {});
              },
              child: Text(s.resubscribe),
            ),
            TextButton(
              onPressed: () {
                Clipboard.setData(ClipboardData(text: text()));
                ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.copied)));
              },
              child: Text(s.copy),
            ),
            TextButton(onPressed: () => Navigator.of(ctx).pop(), child: Text(s.close)),
          ],
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final theme = Theme.of(context);
    final notifGranted = _notif == null ? null : _notif == NotificationPermission.granted;
    final locGranted = _loc == null ? null : WeatherService.isGranted(_loc!);

    return Scaffold(
      appBar: AppBar(title: Text(s.settings)),
      body: ReadableWidth(
        child: ListenableBuilder(
          listenable: settings,
          builder: (context, _) => ListView(
            children: [
              ListTile(
                leading: const Icon(Icons.tune_rounded),
                title: Text(s.manageInterests),
                trailing: const Icon(Icons.chevron_right_rounded),
                onTap: () =>
                    Navigator.of(context)
                        .push(MaterialPageRoute<void>(builder: (_) => InterestsPage(settings: settings))),
              ),
              ListTile(
                key: const ValueKey('settings-home-layout'),
                leading: const Icon(Icons.dashboard_customize_outlined),
                title: Text(s.editHome),
                subtitle: Text(s.editHomeDesc),
                trailing: const Icon(Icons.chevron_right_rounded),
                onTap: () => Navigator.of(context).push(HomeLayoutPage.route(settings)),
              ),
              ListTile(
                key: const ValueKey('settings-city'),
                leading: const Icon(Icons.location_city_rounded),
                title: Text(s.localNews),
                subtitle: Text(settings.city.isEmpty ? s.chooseCityDesc : cityName(settings.city)),
                trailing: const Icon(Icons.chevron_right_rounded),
                onTap: () => Navigator.of(context).push(CityPickerPage.route(settings)),
              ),
              const Divider(),
              _Header(s.myLibrary),
              ListenableBuilder(
                listenable: LibraryStore.instance,
                builder: (context, _) {
                  final lib = LibraryStore.instance;
                  return Column(
                    children: [
                      ListTile(
                        leading: const Icon(Icons.bookmarks_outlined),
                        title: Text(s.savedArticles),
                        trailing: Text('${lib.saved.length}'),
                        onTap: () =>
                            Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => const SavedPage())),
                      ),
                      ListTile(
                        leading: const Icon(Icons.history_rounded),
                        title: Text(s.readingHistory),
                        trailing: const Icon(Icons.chevron_right_rounded),
                        onTap: () =>
                            Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => const HistoryPage())),
                      ),
                      ListTile(
                        key: const ValueKey('settings-muted'),
                        leading: const Icon(Icons.visibility_off_outlined),
                        title: Text(s.mutedSources),
                        subtitle: Text(s.mutedSourcesCount(lib.mutedSources.length)),
                        trailing: const Icon(Icons.chevron_right_rounded),
                        onTap: () =>
                            Navigator.of(context)
                                .push(MaterialPageRoute<void>(builder: (_) => const MutedSourcesPage())),
                      ),
                    ],
                  );
                },
              ),
              const Divider(),
              _Header(s.notifications),
              _permissionTile(
                icon: Icons.notifications_active_outlined,
                title: s.notificationPermission,
                granted: notifGranted,
                blocked: _notif == NotificationPermission.blocked,
                onRequest: _requestNotifications,
              ),
              SwitchListTile(
                secondary: const Icon(Icons.newspaper_rounded),
                title: Text(s.newsNotifications),
                subtitle: Text(s.newsNotificationsDesc),
                value: settings.newsNotifications,
                onChanged: (v) async {
                  await settings.setNewsNotifications(v);
                  if (v && notifGranted != true) await _requestNotifications();
                },
              ),
              if (settings.newsNotifications) ...[
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 8, 16, 0),
                  child: Text(s.notifLevel, style: theme.textTheme.titleSmall),
                ),
                RadioGroup<NotifLevel>(
                  groupValue: settings.notifLevel,
                  onChanged: (v) {
                    if (v != null) settings.setNotifLevel(v);
                  },
                  child: Column(
                    children: [
                      for (final (level, title, desc) in [
                        (NotifLevel.important, s.notifLevelImportant, s.notifLevelImportantDesc),
                        (NotifLevel.balanced, s.notifLevelBalanced, s.notifLevelBalancedDesc),
                        (NotifLevel.all, s.notifLevelAll, s.notifLevelAllDesc),
                      ])
                        RadioListTile<NotifLevel>(value: level, title: Text(title), subtitle: Text(desc), dense: true),
                    ],
                  ),
                ),
                SwitchListTile(
                  secondary: const Icon(Icons.wb_twilight_outlined),
                  title: Text(s.bulletins),
                  subtitle: Text(s.bulletinsDesc),
                  value: settings.bulletins,
                  onChanged: settings.setBulletins,
                ),
              ],
              SwitchListTile(
                secondary: const Icon(Icons.sports_soccer_outlined),
                title: Text(s.matchNotifications),
                subtitle: Text(s.matchNotificationsDesc),
                value: settings.matchNotifications,
                onChanged: (v) async {
                  await settings.setMatchNotifications(v);
                  if (v && notifGranted != true) await _requestNotifications();
                },
              ),
              if (settings.followsFootball)
                SwitchListTile(
                  secondary: const Icon(Icons.scoreboard_outlined),
                  title: Text(s.liveScorePanel),
                  subtitle: Text(s.liveScorePanelDesc),
                  value: settings.liveScorePanel,
                  onChanged: (v) => settings.setLiveScorePanel(v),
                ),
              SwitchListTile(
                secondary: const Icon(Icons.crisis_alert_outlined),
                title: Text(s.earthquakeAlerts),
                subtitle: Text(s.earthquakeAlertsDesc),
                value: settings.earthquakeAlerts,
                onChanged: (v) async {
                  await settings.setEarthquakeAlerts(v);
                  if (v && notifGranted != true) await _requestNotifications();
                },
              ),
              SwitchListTile(
                key: const ValueKey('setting-local-quakes'),
                secondary: const Icon(Icons.share_location_outlined),
                title: Text(s.localQuakeAlerts),
                subtitle: Text(
                  settings.city.isEmpty ? s.localQuakeAlertsNoCity : s.localQuakeAlertsDesc(cityName(settings.city)),
                ),
                value: settings.localQuakeAlerts && settings.city.isNotEmpty,
                onChanged: (v) async {
                  var on = v;
                  if (settings.city.isEmpty) {
                    // İl seçilmemişse önce il seçtirilir; seçilince uyarı açılır
                    await Navigator.of(context).push(CityPickerPage.route(settings));
                    if (settings.city.isEmpty) return;
                    on = true;
                  }
                  await settings.setLocalQuakeAlerts(on);
                  if (on && notifGranted != true) await _requestNotifications();
                },
              ),
              SwitchListTile(
                secondary: const Icon(Icons.flag_outlined),
                title: Text(s.observanceNotifications),
                subtitle: Text(s.observanceNotificationsDesc),
                value: settings.observanceNotifications,
                onChanged: (v) async {
                  await settings.setObservanceNotifications(v);
                  if (v && notifGranted != true) await _requestNotifications();
                },
              ),
              if (settings.followsFootball)
                ListTile(
                  leading: const Icon(Icons.shield_outlined),
                  title: Text(s.myTeams),
                  subtitle: Text(
                    settings.followedTeams.isEmpty ? s.chooseTeams : s.teamsSelected(settings.followedTeams.length),
                  ),
                  trailing: const Icon(Icons.chevron_right_rounded),
                  onTap: () =>
                      Navigator.of(context)
                          .push(MaterialPageRoute<void>(builder: (_) => TeamPickerPage(settings: settings))),
                ),
              ListTile(
                leading: const Icon(Icons.troubleshoot_outlined),
                title: Text(s.notifDiagnostics),
                subtitle: Text(s.notifDiagnosticsDesc),
                onTap: _showDiagnostics,
              ),
              const Divider(),
              _Header(s.location),
              _permissionTile(
                icon: Icons.location_on_outlined,
                title: s.locationPermission,
                granted: locGranted,
                blocked: _loc == LocationPermission.deniedForever,
                onRequest: _requestLocation,
              ),
              SwitchListTile(
                secondary: const Icon(Icons.wb_sunny_outlined),
                title: Text(s.weatherCard),
                subtitle: Text(s.locationDesc),
                value: settings.weatherEnabled && (locGranted ?? false),
                onChanged: (v) async {
                  if (!v) return settings.setWeatherEnabled(false);
                  if (locGranted == true) return settings.setWeatherEnabled(true);
                  await _requestLocation(enableWeather: true);
                },
              ),
              const Divider(),
              SwitchListTile(
                secondary: const Icon(Icons.insights_outlined),
                title: Text(s.analyticsSetting),
                subtitle: Text(s.analyticsSettingDesc),
                value: settings.analyticsEnabled,
                onChanged: (v) async {
                  await settings.setAnalyticsEnabled(v);
                  await Analytics.instance.setEnabled(v);
                },
              ),
              if (AdsService.instance.privacyOptionsRequired)
                ListTile(
                  leading: const Icon(Icons.privacy_tip_outlined),
                  title: Text(s.adPrivacy),
                  onTap: AdsService.instance.showPrivacyOptions,
                ),
              _Header(s.appearance),
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                child: SegmentedButton<ThemeMode>(
                  showSelectedIcon: false,
                  segments: [
                    ButtonSegment(
                      value: ThemeMode.system,
                      label: Text(s.themeSystem),
                      icon: const Icon(Icons.brightness_auto_outlined),
                    ),
                    ButtonSegment(
                      value: ThemeMode.light,
                      label: Text(s.themeLight),
                      icon: const Icon(Icons.light_mode_outlined),
                    ),
                    ButtonSegment(
                      value: ThemeMode.dark,
                      label: Text(s.themeDark),
                      icon: const Icon(Icons.dark_mode_outlined),
                    ),
                  ],
                  selected: {settings.themeMode},
                  onSelectionChanged: (v) => settings.setThemeMode(v.first),
                ),
              ),
              const Divider(),
              _Header(s.feedLayout),
              RadioGroup<FeedLayout>(
                groupValue: settings.feedLayout,
                onChanged: (v) => settings.setFeedLayout(v ?? FeedLayout.standard),
                child: Column(
                  children: [
                    for (final (l, label, icon) in [
                      (FeedLayout.standard, s.layoutStandard, Icons.view_agenda_outlined),
                      (FeedLayout.compact, s.layoutCompact, Icons.view_headline_rounded),
                    ])
                      RadioListTile<FeedLayout>(value: l, title: Text(label), secondary: Icon(icon)),
                  ],
                ),
              ),
              const Divider(),
              _Header(s.language),
              RadioGroup<String>(
                groupValue: settings.locale?.languageCode ?? 'system',
                onChanged: (v) => settings.setLocale(v == null || v == 'system' ? null : Locale(v)),
                child: Column(
                  children: [
                    RadioListTile<String>(value: 'system', title: Text(s.systemLanguage)),
                    const RadioListTile<String>(value: 'tr', title: Text('Türkçe')),
                    const RadioListTile<String>(value: 'en', title: Text('English')),
                  ],
                ),
              ),
              const Divider(),
              _Header(s.storage),
              const _CacheTile(),
              const Divider(),
              _Header(s.legal),
              ListTile(
                leading: const Icon(Icons.privacy_tip_outlined),
                title: Text(s.privacyPolicy),
                onTap: () => _open(Uri.parse(AppConfig.privacyPolicyUrl)),
              ),
              ListTile(
                leading: const Icon(Icons.description_outlined),
                title: Text(s.terms),
                onTap: () => _open(Uri.parse(AppConfig.termsUrl)),
              ),
              ListTile(
                leading: const Icon(Icons.policy_outlined),
                title: Text(s.kvkkNotice),
                onTap: () => _open(Uri.parse(AppConfig.kvkkUrl)),
              ),
              ListTile(
                leading: const Icon(Icons.badge_outlined),
                title: Text(s.imprint),
                onTap: () => _open(Uri.parse(AppConfig.imprintUrl)),
              ),
              ListTile(
                leading: const Icon(Icons.copyright),
                title: Text(s.copyrightNotice),
                subtitle: Text('${s.copyrightNoticeDesc}\n${AppConfig.copyrightEmail}'),
                isThreeLine: true,
                onTap: () => _open(
                  Uri(
                    scheme: 'mailto',
                    path: AppConfig.copyrightEmail,
                    query: _encodeQuery({'subject': s.copyrightMailSubject, 'body': s.copyrightMailBody}),
                  ),
                ),
              ),
              const Divider(),
              _Header(s.about),
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
                child: Text(s.aboutContent, style: theme.textTheme.bodySmall),
              ),
            ],
          ),
        ),
      ),
    );
  }

  /// mailto: için boşlukları "+" yerine %20 ile kodlar (e-posta uygulamaları "+" gösterir).
  static String _encodeQuery(Map<String, String> params) =>
      params.entries.map((e) => '${Uri.encodeComponent(e.key)}=${Uri.encodeComponent(e.value)}').join('&');
}

class _Header extends StatelessWidget {
  const _Header(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 16, 16, 4),
    child: Text(
      text,
      style: Theme.of(context).textTheme.labelLarge?.copyWith(color: Theme.of(context).colorScheme.primary),
    ),
  );
}

/// Önbellek boyutu + temizle.
class _CacheTile extends StatefulWidget {
  const _CacheTile();

  @override
  State<_CacheTile> createState() => _CacheTileState();
}

class _CacheTileState extends State<_CacheTile> {
  int? _bytes;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _measure();
  }

  Future<void> _measure() async {
    final b = await AppStorage.cacheSizeBytes();
    if (mounted) setState(() => _bytes = b);
  }

  Future<void> _clear() async {
    final s = S.of(context);
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _busy = true);
    await AppStorage.clearCaches();
    await _measure();
    if (!mounted) return;
    setState(() => _busy = false);
    messenger.showSnackBar(SnackBar(content: Text(s.cacheCleared)));
  }

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return ListTile(
      leading: const Icon(Icons.cleaning_services_outlined),
      title: Text(s.clearCache),
      subtitle: Text(_bytes == null ? '…' : s.cacheSize(AppStorage.formatBytes(_bytes!))),
      trailing: _busy ? const SizedBox(width: 20, height: 20, child: CircularProgressIndicator(strokeWidth: 2)) : null,
      onTap: _busy ? null : _clear,
    );
  }
}
