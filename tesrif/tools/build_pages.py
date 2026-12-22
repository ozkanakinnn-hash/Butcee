#!/usr/bin/env python3
"""Gizlilik, koşullar, destek ve hesap silme sayfaları (tr + en, aynı sayfada) ile og.jpg. Kaynak metin burada; çıktı web/public."""
# DESTEK_EPOSTA yer tutucusunu yayın iş akışı gerçek adresle değiştirir (adres depoya yazılmaz).
import json, os, subprocess, tempfile
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); WEB = os.path.join(ROOT, "web/public"); MAIL = "DESTEK_EPOSTA"; DATE = ("22 Aralık 2026", "22 December 2026")
P = {
 "gizlilik": (("Gizlilik", f"Yürürlük: {DATE[0]}", [
   ("Kısaca", ["Teşrif reklam göstermez, izleme yapmaz, verini satmaz. Uygulamada reklam ya da analiz yazılımı yoktur."]),
   ("Davet hazırlayan kişinin verileri", ["Hazırladığın davetler, davetli listesi (ad, telefon, grup, masa), yapılacaklar ve bütçe telefonunda saklanır. Daveti yayımladığında davet sayfasında görünen bilgiler ve kişiye özel bağlantılar için davetli listendeki adlar Google Firebase sunucularına kaydedilir. Hesabına e-posta eklersen davetli listesi, yapılacaklar ve bütçe de orada saklanır; bunları yalnızca sen kendi hesabınla okuyabilirsin.", "Yayımlamak için adsız bir hesap otomatik açılır. İstersen e-posta ve şifre ekleyebilirsin; e-posta yalnızca giriş ve şifre yenileme için kullanılır.", "Rehberden yalnızca senin seçtiğin kişi alınır; uygulama rehberinin tamamına erişmez."]),
   ("Davetlinin verileri", ["Davet sayfasında yazdığın ad, katılım yanıtı, kişi sayısı ve not yalnızca davet sahibine gösterilir. Hesap açman gerekmez. Yanıtını sonradan değiştirebilmen için tarayıcında küçük bir kayıt tutulur.", "Davet sayfasını bağlantıyı bilen herkes açabilir. Ev sahibinin eklediği IBAN, telefon ve adres bu sayfada görünür."]),
   ("Verilerin saklandığı yer", ["Veriler Google Firebase üzerinde, Avrupa'daki sunucularda tutulur. Google, hizmeti çalıştırmak için IP adresi gibi teknik kayıtları işleyebilir."]),
   ("Silme", ["Uygulamada Ayarlar > Hesabı ve verileri sil adımı davetlerini, davetli listeni, gelen yanıtları ve hesabını sunucudan kalıcı olarak siler. Tek bir daveti de silebilirsin.", f"Verdiğin yanıtın silinmesini davet sahibinden ya da {MAIL} adresinden isteyebilirsin. KVKK ve GDPR kapsamındaki tüm taleplerin için aynı adresi kullan."]),
   ("Çocuklar", ["Uygulama 13 yaşından küçükler için tasarlanmamıştır."])]),
  ("Privacy", f"Effective: {DATE[1]}", [
   ("In short", ["Teşrif shows no ads, does not track you and never sells your data. The app contains no advertising or analytics software."]),
   ("If you create invitations", ["Your invitations, guest list (name, phone, group, table), to-dos and budget are stored on your phone. When you publish, the details shown on the invitation page and, for personal links, the names on your guest list are saved on Google Firebase servers. If you add an email to your account, your guest list, to-dos and budget are stored there too, and only your account can read them.", "Publishing creates an anonymous account automatically. You may add an email and password; the email is used only for signing in and resetting your password.", "Only the contact you pick is read; the app never accesses your whole address book."]),
   ("If you are a guest", ["The name, reply, number of people and note you enter on an invitation page are shown only to the host. No account is needed. A small record is kept in your browser so you can change your reply.", "Anyone with the link can open the invitation page. The IBAN, phone number and address added by the host are visible there."]),
   ("Where data is stored", ["Data is kept on Google Firebase servers in Europe. Google may process technical records such as IP addresses to run the service."]),
   ("Deletion", ["Settings > Delete account and data permanently removes your invitations, guest list, replies and account from the server. You can also delete a single invitation.", f"To have your reply removed, ask the host or write to {MAIL}. Use the same address for any GDPR request."]),
   ("Children", ["The app is not intended for children under 13."])])),
 "kosullar": (("Kullanım koşulları", f"Yürürlük: {DATE[0]}", [
   ("Hizmet", ["Teşrif, davetiye hazırlama, paylaşma ve katılım yanıtı toplama aracıdır. Hizmet ücretsizdir ve olduğu gibi sunulur; kesintisiz çalışacağı garanti edilmez."]),
   ("İçerik", ["Davetindeki metin, fotoğraf, telefon ve IBAN bilgisinden sen sorumlusun. Başkasına ait bilgiyi izinsiz ekleme.", "Dolandırıcılık, nefret, taciz, müstehcenlik ya da yasa dışı içerik yasaktır. Bu tür davetler haber verilmeden kapatılır. Her davet sayfasında Bu daveti bildir düğmesi vardır; bildirimler incelenir ve kurala aykırı davetler kapatılır."]),
   ("Para gönderimi", ["Teşrif ödeme almaz ve para aktarmaz. IBAN yalnızca ev sahibinin yazdığı bilgidir; göndermeden önce doğruluğunu ev sahibinden teyit et."])]),
  ("Terms of use", f"Effective: {DATE[1]}", [
   ("The service", ["Teşrif is a tool for creating and sharing invitations and collecting replies. It is free and provided as is, without a guarantee of uninterrupted operation."]),
   ("Content", ["You are responsible for the text, photos, phone numbers and IBAN in your invitation. Do not add other people's information without permission.", "Fraud, hate, harassment, obscene or illegal content is forbidden and such invitations are taken down without notice. Every invitation page has a Report this invitation button; reports are reviewed and invitations that break the rules are taken down."]),
   ("Sending money", ["Teşrif does not take payments or transfer money. The IBAN is information typed by the host; confirm it with the host before sending."])])),
 "destek": (("Destek", f"Sorun ve öneriler için: {MAIL}", [
   ("Davetli daveti açamıyor", ["Bağlantının tamamının kopyalandığını kontrol et. Uygulamada davetin Yayında yazdığından emin ol."]),
   ("Daveti nasıl değiştiririm?", ["Uygulamada daveti aç, düzenle ve Değişiklikleri yayımla düğmesine dokun. Bağlantı aynı kalır."]),
   ("Yanıtlar neden görünmüyor?", ["Davetliler sekmesini aşağı çekerek yenile. Yanıtlar internet bağlantısı olduğunda alınır."]),
   ("Telefonumu değiştirdim", ["Ayarlar bölümünde hesabına e-posta eklediysen yeni telefonda aynı e-posta ile giriş yap. Eklemediysen eski telefonda yedek dosyası oluşturup yenisinde geri yükle."])]),
  ("Support", f"Questions and suggestions: {MAIL}", [
   ("A guest cannot open the invitation", ["Check that the whole link was copied and that the invitation is marked Live in the app."]),
   ("How do I change an invitation?", ["Open it in the app, edit it and tap Publish changes. The link stays the same."]),
   ("Why can't I see replies?", ["Pull down on the Guests tab to refresh. Replies arrive when you are online."]),
   ("I changed my phone", ["If you added an email in Settings, sign in with it on the new phone. Otherwise create a backup file on the old phone and restore it on the new one."])])),
 "hesap-silme": (("Hesap ve veri silme", "Uygulamayı silmek sunucudaki verileri silmez; aşağıdaki adımları izle.", [
   ("Uygulamadan", ["1. Teşrif'i aç, Ayarlar'a gir.", "2. Hesabı ve verileri sil seçeneğine dokun ve onayla.", "Davetler, davetli listesi, gelen yanıtlar ve hesap hemen ve kalıcı olarak silinir."]),
   ("Uygulamaya erişemiyorsan", [f"{MAIL} adresine davet bağlantını ya da hesabındaki e-postayı yaz. Talebin 30 gün içinde tamamlanır."])]),
  ("Delete account and data", "Uninstalling the app does not remove data from the server; follow these steps.", [
   ("In the app", ["1. Open Teşrif and go to Settings.", "2. Tap Delete account and data and confirm.", "Invitations, guest list, replies and account are removed immediately and permanently."]),
   ("If you cannot open the app", [f"Write to {MAIL} with your invitation link or account email. Requests are completed within 30 days."])])),
}
S = lambda l, x: f'<article lang="{l}" id="{l}"><h1>{x[0]}</h1><p class="sub">{x[1]}</p>' + "".join(f"<h2>{h}</h2>" + "".join(f"<p>{p}</p>" for p in ps) for h, ps in x[2]) + "</article>"
for k, (tr, en) in P.items():
    open(f"{WEB}/{k}.html", "w").write(f'''<!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>{tr[0]} | Teşrif</title><link rel="icon" href="/icon.svg"><link rel="stylesheet" href="/style.css"><link rel="stylesheet" href="/doc.css"></head><body class="plain doc"><header><a href="/"><img src="/icon.svg" alt="" width="40" height="40"><span class="wm">Teşrif</span></a><a href="#en">English</a></header><main>{S("tr", tr)}{S("en", en)}</main><footer><a href="/gizlilik">Gizlilik</a><a href="/kosullar">Koşullar</a><a href="/destek">Destek</a><a href="/hesap-silme">Hesap silme</a></footer></body></html>''')
open(f"{WEB}/doc.css", "w").write(".doc header,.doc main{max-width:680px;margin:auto;padding:20px 24px}.doc header{display:flex;justify-content:space-between;align-items:center}.doc header a{display:flex;gap:10px;align-items:center;color:inherit;text-decoration:none;min-height:48px}.doc h1{font:400 34px/1.2 yeseva,serif;margin-bottom:6px}.doc h2{margin:26px 0 6px;font-size:20px}.doc p{margin-bottom:8px}.doc article+article{border-top:1px solid var(--line);margin-top:44px;padding-top:32px}.doc header a[href=\"#en\"]{text-decoration:underline}\n")
t = tempfile.mkdtemp()
open(f"{t}/o.html", "w").write(f'''<style>@font-face{{font-family:v;src:url(file://{WEB}/fonts/vibes.woff2)}}body{{margin:0;width:1200px;height:630px;background:url(file://{WEB}/art/nar.webp) 50% 6%/1200px;position:relative}}div{{position:absolute;inset:0;background:#fdf8f0;display:flex;align-items:center;justify-content:center;gap:60px}}p{{font:120px/1.1 v;color:#7a0f29;margin:0}}img{{width:240px;border-radius:54px}}</style><div><img src="file://{WEB}/icon.svg"><p>Davetlisiniz</p></div>''')
open(f"{t}/o.js", "w").write(f"const {{chromium}}=require('playwright');(async()=>{{const b=await chromium.launch();const p=await b.newPage({{viewport:{{width:1200,height:630}}}});await p.goto('file://{t}/o.html');await p.waitForTimeout(300);await p.screenshot({{path:'{t}/o.png'}});await b.close()}})()")
subprocess.run(["node", f"{t}/o.js"], check=True); Image.open(f"{t}/o.png").convert("RGB").save(f"{WEB}/og.jpg", quality=86); print(list(P))
