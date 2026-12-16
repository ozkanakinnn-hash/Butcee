# Aşama 1 — Mutfak hissi / v0.9.3-test

Kapsam: yalnızca kullanıcı tarafından onaylanan sekiz mutfak ve kontrol iyileştirmesi.
Mevcut özgün görseller, 120 saniyelik gün, müşteri yoğunluğu/kapasitesi,
fiyat ve stok miktarları, kayıt formatı ve mevcut beş sistem korunur.

- Karıştırma: hareket eden asıl parmağın açısını izleyen çırpıcı, hamur girdabı;
  dairesel hareket ölçümü; dokunma ile erişilebilir hazırlık alternatifi korunur.
- Dökme: kepçe eğimi, uca bağlı kavisli ve ilerleyen akış, akışın boşalması,
  temas damlaları, biriken hamur; kapak döküm bitmeden kapanmaz.
- Pişirme: pişme ilerlemesiyle renk ve buhar yoğunluğu, farklı hazır/yanık
  ışıkları ve duman; süreler modeldeki özgün değerlerdir.
- Kesme: bağımsız tutulan bıçak, kademeli ayrılan dilimler, kalan meyve;
  kesme ve stok transferi ayrı işlemlerdir.
- Sos: daha seyrek dokunma olayları arasına örnekleme; en fazla 64 nokta,
  birim diskle sınırlı, sadece geçerli bırakışta stok harcanır.
- Kaplar: düşen miktarı gösteren fiziksel çukurluk, yüzey ve gölge;
  stok değeri modelden okunur, işlem yapılmaz.
- Katlama/kutulama: iki yarıdan menteşe efekti, üst kapağın kapanışı,
  kutulama katmanı malzeme yığınının üstünde görünür; teslimatta yüzü
  kapatmayan el hedefli uçuş; ayrı geri dönüş kanalları.
- Çoklu dokunma: iki yerel parmak bağlamı, iki yönlü bırakma, bağımsız
  görsel takip, ortak kaynak kilidi, iptal/yeniden boyutlandırmada sıfırlama.

Doğrulama: test_kitchen_stage1.gd gerçek InputEventScreenTouch/ScreenDrag
nesnelerini Playfield girişine verir. Önceki Godot testleri ve Python Android
preflight testleri tekrar çalıştırılır. capture_kitchen_stage1.gd gerçek
Counter sahnesinden 1920x1080 PNG'ler üretir. CI Android debug APK'sı
çevrimdışı, iki ARM mimarili, ayrı paket kimliğine sahip ve test anahtarlı.
Fiziksel Android cihazda kurulum, iki el ile deneyim, ses ve FPS doğrulaması
kullanıcı testine bırakılmıştır. Aşama 2 ve sonrası bu revizyona dahil değildir.
