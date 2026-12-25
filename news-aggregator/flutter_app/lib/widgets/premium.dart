
import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';

import '../backend/schema/articles_record.dart';
import '../backend/schema/categories_record.dart';
import '../theme.dart';
import '../utils/storage.dart';
import 'category_icons.dart';


/// Günün saatine göre bülten dilimi:
/// 05–12 sabah · 12–18 öğle · 18–22 akşam · 22–05 gece.
String heroSceneFor(DateTime t) {
  final h = t.hour;
  if (h >= 5 && h < 12) return 'sabah';
  if (h >= 12 && h < 18) return 'ogle';
  if (h >= 18 && h < 22) return 'aksam';
  return 'gece';
}

/// Olay görseli (lisanslı) ya da kategoriye uygun nötr yer tutucu. Kartta etiket yok; temsili olduğu ve fotoğraf
/// hakkı haber detayında fotoğrafın altındaki künye satırında yazar.
class StoryThumb extends StatelessWidget {
  const StoryThumb({super.key, required this.article, this.radius = 14, this.iconSize = 34});

  final ArticlesRecord article;
  final double radius;
  final double iconSize;

  @override
  Widget build(BuildContext context) {
    final p = HaberPalette.of(context);
    final v = article.visual;
    final cat = CategoriesRecord.known[article.categoryId?.id];
    final placeholder = DecoratedBox(
      decoration: BoxDecoration(
        gradient: LinearGradient(colors: [p.surface2, p.card], begin: Alignment.topLeft, end: Alignment.bottomRight),
      ),
      child: Center(
        child: Icon(iconForCategory(cat?.iconName), size: iconSize, color: p.accentLight.withValues(alpha: 0.7)),
      ),
    );
    return ClipRRect(
      borderRadius: BorderRadius.circular(radius),
      child: Stack(
        fit: StackFit.expand,
        children: [
          if (v == null)
            placeholder
          else
            CachedNetworkImage(
              cacheManager: AppStorage.images,
              imageUrl: v.url,
              fit: BoxFit.cover,
              memCacheWidth: 640,
              fadeInDuration: const Duration(milliseconds: 120),
              placeholder: (_, _) => placeholder,
              errorWidget: (_, _, _) => placeholder,
              // 1.1.2: küçük resimde etiket yok (profesyonel düzen); "Temsili görsel" ve fotoğraf hakkı haber
              // detayında, fotoğrafın altındaki künye satırında yazar.
            ),
        ],
      ),
    );
  }
}
