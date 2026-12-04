#!/usr/bin/env python3
"""Widget galerisi için gerçek widget kaynaklarını kopyalar ve uygulama içinde çizilebilecek hale getirir.
Asıl widget koduna dokunmaz; değişiklikler yalnız Generated/ kopyasındadır.
- @main kaldırılır (galeri uygulamasının kendi @main'i var)
- @Environment(\\.widgetFamily) → parametre (uygulamada aile ortam değeri ayarlanamaz)
- containerBackground yerine iOS 16 yolu (.background) kullanılır (uygulamada widget kabı yoktur)
"""
import pathlib, sys
here = pathlib.Path(__file__).resolve().parent
src = here.parent.parent / "ios" / "RamazanWidget"
out = here / "Generated"
out.mkdir(exist_ok=True)
for name in ["RamazanWidget.swift", "TrackingWidgets.swift"]:
    s = (src / name).read_text(encoding="utf-8")
    s = s.replace("@main\n", "")
    s = s.replace("  @Environment(\\.widgetFamily) var family", "  var family: WidgetFamily = .systemSmall")
    s = s.replace("if #available(iOS 17.0, *) { containerBackground(for: .widget)", "if #available(iOS 99.0, *) { containerBackground(for: .widget)")
    (out / name).write_text(s, encoding="utf-8")
    print("hazır:", name)
