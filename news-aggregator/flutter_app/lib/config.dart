import 'dart:io';

import 'package:flutter/foundation.dart';

/// Uygulama genelindeki sabitler. Yayından önce kendi bilgilerinizle değiştirin.
class AppConfig {
  AppConfig._();

  static const appName = 'Haber Akışı';

  /// Ana akışta her sayfada çekilecek haber sayısı (Firestore kuralı en fazla 50'ye izin verir).
  static const pageSize = 20;

  /// Firestore kuralı: articles listesinde tek sorguda en fazla 50 kayıt (firestore.rules → allow list limit <= 50).
  /// Aşan sorgu PERMISSION_DENIED alır (1.1.1'de arama bu yüzden bozulmuştu).
  static const maxArticlesQuery = 50;

  /// "Tüm haberler" akışı yalnız Android'de (iOS: Apple 4.2.2 nedeniyle yalnız doğrulanmış olaylar).
  static bool get fullFeed => !kIsWeb && Platform.isAndroid;

  /// Yasal sayfaların yayınlandığı site (Firebase Hosting: firebase/hosting/public).
  static const siteUrl = 'https://haberakisiapp.web.app';

  /// Paylaşımlarda indirme bağlantısı (telefona göre Play Store / App Store'a yönlendirir).
  static const downloadUrl = '$siteUrl/indir';

  /// Telif hakkı sahiplerinin içerik kaldırma talebi göndereceği adres ("Uyar-Kaldır").
  /// tool/fill-legal.sh iletişim e-postasıyla doldurur.
  static const copyrightEmail = 'haberakisinfo@gmail.com';

  static const privacyPolicyUrl = '$siteUrl/gizlilik';
  static const termsUrl = '$siteUrl/kullanim-kosullari';
  static const kvkkUrl = '$siteUrl/kvkk';
  static const imprintUrl = '$siteUrl/kunye';
}
