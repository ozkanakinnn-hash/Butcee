import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../data/cities.dart';
import '../l10n/app_strings.dart';
import '../services/library_store.dart';
import '../theme.dart';
import '../widgets/responsive.dart';
import '../widgets/shell.dart';
import 'city_picker_page.dart';
import 'home_layout_page.dart';
import 'interests_page.dart';
import 'library_page.dart';
import 'settings_page.dart';
import 'team_picker_page.dart';

/// Sana Özel: kaydedilenler, takip edilenler ve ayarlar tek yerde. Her satır şu anki değerini gösterir.
class MePage extends StatelessWidget {
  const MePage({super.key, required this.settings});

  final AppSettings settings;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    void open(Widget page) => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => page));
    void section(SettingsSection v) => Navigator.of(context).push(SettingsPage.route(settings, v));
    return Scaffold(
      body: Column(
        children: [
          HaberHeader(title: s.meTab),
          Expanded(
            child: ReadableWidth(
              child: ListenableBuilder(
                listenable: Listenable.merge([settings, LibraryStore.instance, AppSettings.readingScale]),
                builder: (context, _) {
                  final lib = LibraryStore.instance;
                  return ListView(
                    key: const ValueKey('me-list'),
                    padding: const EdgeInsets.fromLTRB(14, 14, 14, 28),
                    children: [
                      _Group(
                        rows: [
                          _Row(
                            id: 'saved',
                            icon: Icons.bookmark_border_rounded,
                            label: s.savedArticles,
                            value: '${lib.saved.length}',
                            onTap: () => open(const LibraryPage()),
                          ),
                          if (lib.favorites.isNotEmpty)
                            _Row(
                              id: 'favorites',
                              icon: Icons.star_border_rounded,
                              label: s.favorites,
                              value: '${lib.favorites.length}',
                              onTap: () => open(const LibraryPage(initialTab: 1)),
                            ),
                          _Row(
                            id: 'history',
                            icon: Icons.history_rounded,
                            label: s.readingHistory,
                            onTap: () => open(const LibraryPage(initialTab: 2)),
                          ),
                        ],
                      ),
                      _Group(
                        title: s.followingMine,
                        rows: [
                          _Row(
                            id: 'interests',
                            icon: Icons.notes_rounded,
                            label: s.myInterests,
                            value: s.topicsCount(settings.interests.length),
                            onTap: () => open(InterestsPage(settings: settings)),
                          ),
                          _Row(
                            id: 'teams',
                            icon: Icons.shield_outlined,
                            label: s.myTeamsRow,
                            value: settings.followedTeams.isEmpty ? s.choose : '${settings.followedTeams.length}',
                            onTap: () => open(TeamPickerPage(settings: settings)),
                          ),
                          _Row(
                            id: 'city',
                            icon: Icons.location_on_outlined,
                            label: s.myCity,
                            value: settings.city.isEmpty ? s.choose : cityName(settings.city),
                            onTap: () => Navigator.of(context).push(CityPickerPage.route(settings)),
                          ),
                          _Row(
                            id: 'muted',
                            icon: Icons.visibility_off_outlined,
                            label: s.mutedSources,
                            value: s.mutedSourcesCount(lib.mutedSources.length),
                            onTap: () => open(const LibraryPage(initialTab: 3)),
                          ),
                        ],
                      ),
                      _Group(
                        title: s.application,
                        rows: [
                          _Row(
                            id: 'notifications',
                            icon: Icons.notifications_none_rounded,
                            label: s.notifications,
                            value: !settings.newsNotifications
                                ? s.off
                                : switch (settings.notifLevel) {
                                    NotifLevel.important => s.levelImportant,
                                    NotifLevel.balanced => s.levelBalanced,
                                    NotifLevel.all => s.levelAll,
                                  },
                            onTap: () => section(SettingsSection.notifications),
                          ),
                          _Row(
                            id: 'appearance',
                            icon: Icons.light_mode_outlined,
                            label: s.appearance,
                            value: switch (settings.themeMode) {
                              ThemeMode.system => s.themeSystem,
                              ThemeMode.light => s.themeLight,
                              ThemeMode.dark => s.themeDark,
                            },
                            onTap: () => section(SettingsSection.appearance),
                          ),
                          _Row(
                            id: 'text-size',
                            icon: Icons.format_size_rounded,
                            label: s.textSizeRow,
                            value: _sizeName(s, AppSettings.readingScale.value),
                            onTap: () => _showTextSize(context, settings),
                          ),
                          _Row(
                            id: 'home-layout',
                            icon: Icons.dashboard_customize_outlined,
                            label: s.editHome,
                            onTap: () => Navigator.of(context).push(HomeLayoutPage.route(settings)),
                          ),
                          _Row(
                            id: 'general',
                            icon: Icons.settings_outlined,
                            label: s.generalSettings,
                            onTap: () => section(SettingsSection.general),
                          ),
                          _Row(
                            id: 'about',
                            icon: Icons.info_outline_rounded,
                            label: s.about,
                            onTap: () => section(SettingsSection.about),
                          ),
                        ],
                      ),
                    ],
                  );
                },
              ),
            ),
          ),
        ],
      ),
    );
  }
}

String _sizeName(S s, double v) => switch (AppSettings.readingScales.indexOf(v)) {
  1 => s.sizeLarge,
  2 => s.sizeLargest,
  _ => s.sizeNormal,
};

/// Haber metninin yazı boyu: örnek satırla üç seçenek.
Future<void> _showTextSize(BuildContext context, AppSettings settings) => showModalBottomSheet<void>(
  context: context,
  showDragHandle: true,
  isScrollControlled: true,
  builder: (ctx) {
    final s = S.of(ctx);
    return SafeArea(
      child: ValueListenableBuilder<double>(
        valueListenable: AppSettings.readingScale,
        builder: (ctx, value, _) => RadioGroup<double>(
          groupValue: value,
          onChanged: (v) => settings.setReadingScale(v ?? 1),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 0, 20, 8),
                child: Text(s.textSizeRow, style: Theme.of(ctx).textTheme.titleLarge),
              ),
              for (final v in AppSettings.readingScales)
                RadioListTile<double>(
                  key: ValueKey('text-size-$v'),
                  value: v,
                  title: Text(_sizeName(s, v), style: TextStyle(fontSize: 16.5 * v)),
                ),
              const SizedBox(height: 12),
            ],
          ),
        ),
      ),
    );
  },
);

class _Group extends StatelessWidget {
  const _Group({this.title, required this.rows});

  final String? title;
  final List<_Row> rows;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (title != null)
          Padding(
            padding: const EdgeInsets.fromLTRB(4, 20, 4, 8),
            child: Semantics(
              header: true,
              child: Text(
                title!,
                style: TextStyle(color: p.text2, fontSize: 14, fontWeight: FontWeight.w700),
              ),
            ),
          ),
        Material(
          color: p.card,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
            side: BorderSide(color: p.border),
          ),
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              for (final (i, r) in rows.indexed) ...[if (i > 0) const Divider(indent: 54), r],
            ],
          ),
        ),
      ],
    );
  }
}

class _Row extends StatelessWidget {
  const _Row({required this.id, required this.icon, required this.label, required this.onTap, this.value});

  final String id;
  final IconData icon;
  final String label;
  final String? value;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    return InkWell(
      key: ValueKey('me-$id'),
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
        child: Row(
          children: [
            Icon(icon, size: 24, color: p.text2),
            const SizedBox(width: 16),
            Expanded(
              child: Text(
                label,
                style: TextStyle(color: p.text, fontSize: 16, fontWeight: FontWeight.w500),
              ),
            ),
            if (value != null) ...[
              const SizedBox(width: 10),
              // Etiket öncelikli: değer en çok genişliğin beşte ikisi
              ConstrainedBox(
                constraints: BoxConstraints(maxWidth: MediaQuery.sizeOf(context).width * 0.4),
                child: Text(
                  value!,
                  textAlign: TextAlign.end,
                  style: TextStyle(color: p.text2, fontSize: 14.5),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
