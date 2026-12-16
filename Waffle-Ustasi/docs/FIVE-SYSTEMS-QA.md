# Waffle Ustası 0.9.2 — beş sistem, onay kapısı

Kapsam: önceki 1–12 maddelerin yerel olarak tamamlanmış ve regresyon testlerinden geçmiş dosyalarını koruyarak yalnızca talep edilen beş sistem üzerinde yeni çalışma yapıldı. Başka proje değiştirilmedi.

- Müşteri motoru: 100 gün için değişen talep hedefi, ekipman kapasitesi, 5 trafik profili, kontrollü rastgelelik, son 10 saniye kapanış, eşzamanlı en çok 4 müşteri. Gerçek gelen, hedeflenen ve doluluk nedeniyle karşılanamayan talepler ayrı izlenir.
- İtibar: 0–100 aralığında, son üç günün gerçek servis oranı ve sınırlı günlük değişim. Önceki kayıtlar güvenli varsayılanlarla okunur.
- Dokunmatik: en çok iki bağımsız gerçek native parmak, her biri kendi hareket verisine sahip. Çakışan nesneler kilitli; iptal/değişen geometri kayıp üretmez. Fare emülasyonu mükerrer işlem yapamaz.
- Ekonomi: sekiz temel üretim yükseltmesinin altın/token fiyatları yumuşatıldı; altın yolu ve tüm 50 malzeme/62 tarif/72 yükseltme korunuyor. Günlük hedef bonusları trafik planına bağlandı. İsteğe bağlı reklam, çevrimdışı oynama ve mevcut oyun süresi korundu.
- Karakter: mevcut portre ve sesler korunur, bazı profiller daha erken gelir, müşteri tercihi ve sabır/idle davranışı farklılaşır, yakın tekrarlardan kaçınılır ve özel olaylar sınırlı rastgele seçilir.
- Ses: özgün "Çilekli Sabah" enstrümantal 32 vuruşlu tema ve daha sakin servis düzenlemesi; müzik/efekt/ses ayarları korunur. Vokal şarkı veya yeni kayıtlı seslendirme henüz yok.

## 100 günlük model simülasyonu
Gerçek model komutlarıyla sabit seed ve eylem aralığı; hiçbir reklam veya ücretsiz para/yükseltme enjeksiyonu yok. Bot insan oyun deneyimini temsil etmez; her gün ayrı performans/ekipman geçmişi oluşur.
| Profil | İlk 5 gün gelen/gün | Gün 16–22 gelen/gün | Gün 22 gelen/teslim |
|---|---:|---:|---:|
| 1.6 sn işlem aralığı | 5.2 | 7.29 | 7/5 |
| 0.9 sn işlem aralığı | 5.2 | 13.71 | 14/14 |
| 0.45 sn işlem aralığı | 5.8 | 14.43 | 16/16 |

Gün 100'de yavaş bot için 11 karşılanamayan talep gözlendi; bunlar doğrudan oyuncu cezasına dönüşmüyor, fiziksel cihazda deneyim doğrulaması gerekir. Denge öneri değeridir.

Android test paketi: 0.9.2-test, ayrı debug paket kimliği ve offline export (eski test uygulamasını/kaydını silmez; ayrı kayıttan başlar). Fiziksel telefonda gerçek çoklu dokunma, ses kalitesi, FPS, 22 günlük oynanış ve iOS derlemesi henüz doğrulanmış değildir. Başka aşamaya kullanıcı onayı olmadan geçilmez.
