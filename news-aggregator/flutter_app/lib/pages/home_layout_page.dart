import 'package:flutter/material.dart';

import '../app_settings.dart';
import '../backend/remote_config.dart';
import '../l10n/app_strings.dart';
import '../widgets/responsive.dart';

/// Ana sayfa düzeni: "Bugün" panosunun bölümlerini aç/kapat ve sürükleyerek sırala (cihazda saklanır).
class HomeLayoutPage extends StatefulWidget {
  const HomeLayoutPage({super.key, required this.settings});

  final AppSettings settings;

  static Route<void> route(AppSettings settings) =>
      MaterialPageRoute<void>(builder: (_) => HomeLayoutPage(settings: settings));

  @override
  State<HomeLayoutPage> createState() => _HomeLayoutPageState();
}

class _HomeLayoutPageState extends State<HomeLayoutPage> {
  late List<String> _order;
  late Set<String> _hidden;

  @override
  void initState() {
    super.initState();
    final remote = RemoteConfigService.instance.value;
    // Gizlenenler dahil tam sıra
    _order = resolveHomeSections(userOrder: widget.settings.homeSectionOrder, remoteOrder: remote.homeSections);
    _hidden = {...widget.settings.hiddenHomeSections};
  }

  Future<void> _save() => widget.settings.setHomeSections(_order, _hidden);

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    final remoteHidden = RemoteConfigService.instance.value.hiddenSections;
    return Scaffold(
      appBar: AppBar(
        title: Text(s.editHome),
        actions: [
          TextButton(
            onPressed: () async {
              await widget.settings.resetHomeSections();
              if (!mounted) return;
              setState(() {
                _order = resolveHomeSections(remoteOrder: RemoteConfigService.instance.value.homeSections);
                _hidden = {};
              });
            },
            child: Text(s.reset),
          ),
        ],
      ),
      body: ReadableWidth(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 4, 20, 8),
              child: Text(s.editHomeDesc, style: Theme.of(context).textTheme.bodySmall),
            ),
            Expanded(
              child: ReorderableListView(
                buildDefaultDragHandles: false,
                onReorderItem: (o, n) {
                  setState(() => _order.insert(n, _order.removeAt(o)));
                  _save();
                },
                children: [
                  for (final (i, id) in _order.indexed)
                    SwitchListTile(
                      key: ValueKey('section-$id'),
                      secondary: ReorderableDragStartListener(index: i, child: const Icon(Icons.drag_handle_rounded)),
                      title: Text(s.sectionName(id)),
                      subtitle: remoteHidden.contains(id) ? Text(s.sectionPaused) : null,
                      value: !_hidden.contains(id),
                      onChanged: (v) {
                        setState(() => v ? _hidden.remove(id) : _hidden.add(id));
                        _save();
                      },
                    ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
