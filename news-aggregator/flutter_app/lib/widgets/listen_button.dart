import 'package:flutter/material.dart';

import '../l10n/app_strings.dart';
import '../services/speech.dart';

/// "Dinle / Durdur" düğmesi: metni telefonun kendi sesiyle okur (bkz. Speech).
class ListenButton extends StatelessWidget {
  const ListenButton({super.key, required this.id, required this.text, this.label, this.compact = false, this.outlined = false});

  final String id;
  final String text;
  final String? label;

  /// Üst çubukta yalnız simge.
  final bool compact;

  /// Çerçeveli metin düğmesi (bülten bandı).
  final bool outlined;

  @override
  Widget build(BuildContext context) {
    final s = S.of(context);
    return ValueListenableBuilder<String?>(
      valueListenable: Speech.instance.speakingId,
      builder: (context, speaking, _) {
        final on = speaking == id;
        final icon = Icon(on ? Icons.stop_circle_outlined : Icons.headphones_rounded);
        void tap() => Speech.instance.toggle(id, text, english: s.isEnglish);
        if (compact) {
          return IconButton(key: ValueKey('listen-$id'), icon: icon, tooltip: on ? s.stopListening : s.listen, onPressed: tap);
        }
        if (outlined) {
          return OutlinedButton(key: ValueKey('listen-$id'), onPressed: tap, child: Text(on ? s.stopListening : s.listen));
        }
        return TextButton.icon(
          key: ValueKey('listen-$id'),
          onPressed: tap,
          icon: icon,
          label: Text(on ? s.stopListening : (label ?? s.listen)),
        );
      },
    );
  }
}
