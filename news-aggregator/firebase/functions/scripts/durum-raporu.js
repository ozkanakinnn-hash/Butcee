'use strict';

/**
 * Durum raporu (YALNIZCA OKUR): Make/sosyal ayarı, son paylaşımlar, bülten, canlı skor, piyasa.
 * Gizli değerler (webhook adresi, jetonlar) maskelenir.
 *
 *   GOOGLE_APPLICATION_CREDENTIALS=... node scripts/durum-raporu.js
 */

const { getFirestore } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

const mask = (v) => {
  const s = String(v || '');
  if (!s) return '(boş)';
  try {
    const u = new URL(s);
    return `${u.protocol}//${u.host}/…${s.slice(-4)} (${s.length} karakter)`;
  } catch {
    return `…${s.slice(-4)} (${s.length} karakter)`;
  }
};
const when = (ts) => (ts && ts.toDate ? ts.toDate().toISOString().replace('T', ' ').slice(0, 16) + ' UTC' : '-');

async function main() {
  initAdmin();
  const db = getFirestore();
  const line = (...a) => console.log(...a);

  line('══ Make / sosyal paylaşım (app_meta/social) ══');
  const social = (await db.doc('app_meta/social').get()).data();
  if (!social) {
    line('  ✘ Belge YOK → Make\'e hiçbir şey gönderilmez.');
  } else {
    for (const k of ['enabled', 'dry_run', 'x_enabled', 'daily_cap', 'min_gap_min', 'test_ping', 'test_result']) {
      line(`  ${k}: ${JSON.stringify(social[k])}`);
    }
    line(`  x_webhook: ${mask(social.x_webhook)}`);
    line(`  channel (Telegram): ${social.channel ? 'var' : 'yok'} | test_at: ${when(social.test_at)}`);
    line(`  Make son tur: ${social.make_status || '(henüz yok)'} | ${when(social.make_run_at)}`);
    if (social.rapor_status) line(`  Patron raporu: ${social.rapor_status} | ${when(social.rapor_run_at)}`);
    if (social.buffer_status) line(`  Buffer API (X): ${social.buffer_status}`);
    if (social.buffer_kesif_sonuc) line(`  Buffer keşif: ${String(social.buffer_kesif_sonuc).slice(0, 1500)}`);
    if (social.panel_status) {
      line(`  Telegram paneli: ${social.panel_status} | ${when(social.panel_at)}`);
      try {
        const st = (await db.doc('notify_state/panel').get()).data() || {};
        line(`  Panel son güncelleme: ${st.last_update_id ? `#${st.last_update_id} ${new Date(st.last_at).toISOString().slice(0, 16)} UTC` : '(henüz komut gelmedi)'}`);
        const logs = await db.collection('admin_log').orderBy('at', 'desc').limit(5).get();
        for (const d of logs.docs) line(`   - ${when(d.get('at'))} /${d.get('komut')} → ${String(d.get('sonuc') || '').slice(0, 70)}`);
      } catch (err) { line(`  Panel kaydı okunamadı: ${err.message}`); }
    }
    if (social.performans_status) line(`  Haftalık performans: ${social.performans_status} | ${when(social.performans_run_at)}`);
    const problems = [];
    if (social.enabled !== true) problems.push('enabled true değil');
    if (social.x_enabled !== true) problems.push('x_enabled true değil');
    if (!/^https:\/\/\S+$/.test(String(social.x_webhook || ''))) problems.push('x_webhook geçerli bir https adresi değil');
    if (social.dry_run !== false) problems.push('dry_run açık (deneme modu: gönderilmez, yalnızca social_log)');
    line(problems.length ? `  ⚠ ${problems.join(' | ')}` : '  ✔ Ayar tamam');
  }
  const logs = await db.collection('social_log').orderBy('at', 'desc').limit(6).get();
  line(`  Son paylaşım kayıtları (${logs.size}):`);
  for (const d of logs.docs) {
    const x = d.data();
    line(`   - ${when(x.at)} ${x.make ? `[Make:${x.tur}]` : '[Telegram]'} ${x.dry_run ? '[deneme]' : ''} ${String(x.title || '').slice(0, 60)} ${x.errors ? `HATA: ${x.errors.join(', ')}` : ''}`);
  }
  const st = (await db.doc('notify_state/social').get()).data() || {};
  line(`  notify_state/social: gün=${st.day || '-'} sayı=${st.count || 0} son=${st.last_at ? new Date(st.last_at).toISOString() : '-'}`);

  const mk = (await db.doc('notify_state/make').get()).data() || {};
  line(`  notify_state/make: gün=${mk.day || '-'} sayı=${mk.count || 0} son bülten=${mk.bulletin_last || '-'}`);
  const ai = (await db.doc('app_meta/ai').get()).data() || {};
  line(`  AI (app_meta/ai): model=${ai.model || '(varsayılan)'} aktif=${ai.active_model || '-'} son hata=${ai.last_error || '-'} | son başarı ${when(ai.last_ok_at)}`);

  line('\n══ Bülten ══');
  const latest = (await db.doc('briefings/latest').get()).data();
  line(`  briefings/latest: ${latest ? `${latest.id} (oluşturma ${when(latest.created_at)}, ${(latest.items || []).length} madde)` : 'YOK'}`);
  const news = (await db.doc('notify_state/news').get()).data() || {};
  line(`  notify_state/news: hikâye=${(news.stories || []).length} bülten.last=${(news.bulletin || {}).last || '-'}`);

  line('\n══ Canlı skor (football_meta/state) ══');
  const fm = (await db.doc('football_meta/state').get()).data() || {};
  for (const [k, v] of Object.entries(fm)) {
    line(`  ${k}: ${v && v.toDate ? when(v) : JSON.stringify(v).slice(0, 160)}`);
  }
  const recent = await db.collection('matches').orderBy('kickoff', 'desc').limit(3).get();
  for (const d of recent.docs) {
    const m = d.data();
    line(`  maç: ${when(m.kickoff)} ${m.home && m.home.name} ${m.goals ? `${m.goals.home}-${m.goals.away}` : ''} ${m.away && m.away.name} | canlı=${m.is_live} bitti=${m.is_finished} | güncelleme ${when(m.updated_at)}`);
  }

  line('\n══ Son gönderilen bildirimler (notifications kaydı; yalnızca depodaki kodun gönderdikleri) ══');
  const notes = await db.collection('notifications').orderBy('sent_at', 'desc').limit(15).get();
  for (const d of notes.docs) {
    const n = d.data();
    line(`  ${when(n.sent_at)} | ${String(n.title || '').slice(0, 28)} | ${String(n.body || '').split('\n')[0].slice(0, 50)} | ${(n.topics || []).join(',')}`);
  }

  line('\n══ Cloud Functions (Firebase\'deki fonksiyonlar) ══');
  try {
    const { GoogleAuth } = require('google-auth-library');
    const auth = new GoogleAuth({ scopes: ['https://www.googleapis.com/auth/cloud-platform'] });
    const client = await auth.getClient();
    const project = process.env.GCLOUD_PROJECT || 'haber-68a3c';
    const { data } = await client.request({ url: `https://cloudfunctions.googleapis.com/v2/projects/${project}/locations/-/functions?pageSize=100` });
    for (const f of data.functions || []) {
      const name = f.name.split('/').pop();
      const trig = f.eventTrigger
        ? `olay: ${f.eventTrigger.eventType}${(f.eventTrigger.eventFilters || []).map((x) => ` ${x.attribute}=${x.value}`).join('')}`
        : (f.labels && f.labels['deployment-scheduled']) ? 'zamanlanmış' : 'HTTP/zamanlanmış';
      line(`  ${name} | ${f.state} | güncelleme ${String(f.updateTime || '').slice(0, 16)} | ${trig} | ${f.buildConfig && f.buildConfig.runtime}`);
    }
  } catch (err) {
    line(`  (liste alınamadı: ${String(err.message).slice(0, 120)})`);
  }

  line('\n══ Haber çekimi ══');
  const last = await db.collection('articles').orderBy('fetched_at', 'desc').limit(1).get().catch(() => null);
  if (last && !last.empty) line(`  son çekilen haber: ${when(last.docs[0].data().fetched_at)}`);
  const pub = await db.collection('articles').orderBy('published_at', 'desc').limit(1).get();
  if (!pub.empty) line(`  en yeni haber yayın zamanı: ${when(pub.docs[0].data().published_at)}`);

  line('\n══ Yayın yasakları (etkin) ══');
  const bans = await db.collection('yayin_yasagi').where('until', '>', Date.now()).get().catch(() => ({ docs: [] }));
  for (const d of bans.docs) line(`  ${d.id} | ${String(d.get('title')).slice(0, 80)} | sonuç ${JSON.stringify(d.get('sonuc') || {}).slice(0, 120)}`);
  line(`  toplam: ${bans.docs.length}`);

  line('\n══ Hatalı RSS kaynakları (aktif) ══');
  const srcs = await db.collection('sources').get();
  const bad = srcs.docs.map((d) => ({ id: d.id, ...d.data() })).filter((x) => x.is_active !== false && x.last_error);
  for (const x of bad) {
    const cat = x.category_id && x.category_id.id ? x.category_id.id : String(x.category_id || '-');
    line(`  ${x.id} | ${x.source_name} | ${cat} | ${x.rss_url} | ${String(x.last_error).slice(0, 60)} | seri ${x.error_streak || 0}`);
  }
  line(`  toplam: ${bad.length}`);

  line('\n══ X akışı: son akışta atlanan maddeler ══');
  try {
    const ak = (await db.doc('notify_state/akis').get()).data() || {};
    const sa = ak.son_atlananlar;
    if (!sa) line('  henüz kayıt yok (bir sonraki akıştan itibaren tutulur)');
    else {
      line(`  ${sa.id} · ${new Date(sa.at).toISOString().slice(0, 16)} UTC · ${(sa.liste || []).length} atlanan · neden: ${sa.neden}`);
      // Hafıza karşılaştırması: atlanan konu gerçekten daha önce paylaşıldı mı? (hafızada yoksa yanlış atlama)
      const { Timestamp: TS } = require('firebase-admin/firestore');
      const TOP = 'bulletin_topics';
      for (const t of sa.liste || []) {
        let not = 'HAFIZADA YOK → yanlış atlama olabilir';
        try {
          const d = await db.collection(TOP).doc(require('../src/akis').topicId(t)).get();
          if (d.exists) {
            const v = d.data() || {};
            const ts = v.son_paylasim instanceof TS ? v.son_paylasim.toDate().toISOString().slice(5, 16).replace('T', ' ') : '?';
            not = `paylaşıldı ${ts} UTC (${v.son_akis || '-'}, ${v.paylasim_sayisi || 1} kez) · son durum: ${String(v.son_durum || '').slice(0, 90)}`;
          }
        } catch { /* okunamadı */ }
        line(`   - ${t} → ${not}`);
      }
      if ((sa.sigmayan || []).length) { line('  X metnine sığmadığı için çıkan:'); for (const t of sa.sigmayan) line(`   - ${t}`); }
    }
  } catch (err) { line(`  okunamadı: ${err.message}`); }
  line('\n══ Bildirim teşhisi: son 6 saatin büyük hikâyeleri neden bildirilmedi? ══');
  try {
    const nst = (await db.doc('notify_state/news').get()).data() || {};
    const aic2 = (await db.doc('app_meta/ai').get()).data() || {};
    const vm = aic2.notify_verified === false ? 0 : Number(aic2.notify_verify_min) || 75;
    line(`  eşik: doğruluk ≥ ${vm} | bugün önemli bildirim: ${(nst.breaking || {}).major_count || 0} | yapay zekâ: ${aic2.enabled !== false}`);
    for (const t of require('../src/notify').bildirimTeshis(nst, { verifyMin: vm, aiEnabled: aic2.enabled !== false })) line(`  [${t.kaynak} yay. · puan ${t.puan} · sv${t.seviye}] ${String(t.baslik || '').slice(0, 60)} → ${t.neden}`);
  } catch (err) { line(`  okunamadı: ${err.message}`); }
  line('\n══ Günlük kalite raporu (notify_state/kalite + şimdiki önizleme) ══');
  try {
    const kst = (await db.doc('notify_state/kalite').get()).data() || {};
    line(`  son gönderim: ${kst.last_at ? new Date(kst.last_at).toISOString().slice(0, 16) : '-'} UTC | puan: ${kst.puan ?? '-'} | geçmiş: ${(kst.gecmis || []).map((g) => `${g.gun.slice(5)}=${g.puan}`).join(' ')}`);
    const kr = require('../src/kalite-rapor');
    for (const l of kr.raporMetni(kr.ozetle(await kr.topla(db, Date.now()), Date.now()), Date.now()).split('\n')) line(`  ${l}`);
  } catch (err) { line(`  okunamadı: ${err.message}`); }
  line('\n══ OpenAI ajanları ve bütçe ══');
  try {
    const h = ((await db.doc('app_meta/ai').get()).data() || {}).hibrit_editor || {};
    const kalan = h.shadow_until_ms ? Math.round((h.shadow_until_ms - Date.now()) / 3_600_000) : null;
    line(`  mod: ${h.mode || 'off'} | openai: ${h.openai === true} | test bitişi: ${h.shadow_until_ms ? new Date(h.shadow_until_ms).toISOString().slice(0, 16) + ' UTC' : '-'}${kalan != null ? ` (${kalan > 0 ? `${kalan} sa kaldı` : 'SÜRE DOLDU'})` : ''}`);
    const usd = (m) => `${((Number(m) || 0) / 1e6).toFixed(4)} USD`;
    const defter = async (id) => { const d = (await db.doc(`hibrit_butce/${id}`).get()).data(); return d ? `harcanan ${usd(d.spent_micros)} / ${usd(d.limit_micros)}, rezerv ${usd(d.reserved_micros)}${d.hold ? ` ⚠ KİLİT: ${d.hold_reason}` : ''} | günlük çağrı: ${JSON.stringify(d.calls || {})} | rol: ${JSON.stringify(d.calls_rol || {})}` : '(kayıt yok)'; };
    if (h.shadow_until_ms) line(`  Test defteri: ${await defter(`test-${h.shadow_until_ms}`)}`);
    line(`  Aylık defter: ${await defter(new Date(Date.now() + 3 * 3_600_000).toISOString().slice(0, 7))}`);
    const isler = await db.collection('hibrit_isler').where('at', '>=', Date.now() - 96 * 3_600_000).limit(300).get();
    const say = {};
    for (const d of isler.docs) { const k = `${d.get('role')}/${d.get('purpose')}/${d.get('status')}${d.get('decision') ? `/${d.get('decision')}` : ''}`; say[k] = (say[k] || 0) + 1; }
    line(`  Ajanlar: yazar ${h.yedek === true} · denetçi ${h.denetci === true} · hakem ${h.hakem === true}`);
    { const d = (await db.doc(`hibrit_butce/${new Date(Date.now() + 3 * 3_600_000).toISOString().slice(0, 7)}`).get()).data() || {};
      line(`  Ajan harcaması: ${JSON.stringify(d.pay_spent || {})} · günlük: yazar ${JSON.stringify(d.calls_yedek || {})} denetçi ${JSON.stringify(d.calls_denetci || {})} hakem ${JSON.stringify(d.calls_hakem || {})}`); }
    { const hd = Object.values(((await db.doc('notify_state/hakem_deneme').get()).data() || {}).k || {}); if (hd.length) { line(`  Hakem denemesi: ${hd.filter((x) => x.acil === x.b).length}/${hd.length} doğru`); for (const x of hd) line(`   HAKEM ${x.acil === x.b ? '✓' : '✗'} beklenen ${x.b ? 'evet' : 'hayır'} karar ${x.acil == null ? 'yanıt yok' : x.acil ? 'evet' : 'hayır'} | ${x.t} — ${x.neden}`); } }
    { const dv = (await db.doc('notify_state/devam').get()).data() || {}; line(`  Haberin devamı: gün ${dv.gun || '-'} | yeni gelişme ${dv.gelisme || 0} | düzeltme ${dv.duzeltme || 0} | izlenen olay ${Object.keys(dv.k || {}).length}`);
      for (const [id, d] of Object.entries(dv.k || {}).filter(([, d]) => d.karar).slice(-12)) line(`   DEVAM ${id.slice(0, 6)} (${(d.items || []).length} haber, ${d.soru} soru) ${String(d.karar).slice(0, 160)}`);
      const dd = Object.values(((await db.doc('notify_state/devam_deneme').get()).data() || {}).k || {}); if (dd.length) { line(`  Devam denemesi: ${dd.filter((x) => x.tur === x.b).length}/${dd.length} doğru`); for (const x of dd) line(`   DENEME ${x.tur === x.b ? '✓' : '✗'} beklenen ${x.b} karar ${x.tur} | ${x.a} → ${String(x.metin || x.neden).replace(/\n/g, ' / ').slice(0, 330)}`); } }
    { const ib = (await db.doc('notify_state/ilk_bilgi').get()).data() || {}; line(`  İlk bilgi: gün ${ib.gun || '-'} | hakeme sorulan ${ib.soru || 0} | yayınlanan ${ib.yayin || 0}`); for (const d of Object.values(ib.k || {}).sort((x, y) => y.at - x.at).slice(0, 15)) line(`   ${new Date(d.at).toISOString().slice(11, 16)} ${d.sonuc}${d.teyit_dk != null ? ` (${d.teyit_dk} dk)` : ''} | ${d.b || ''}${d.neden ? ` — ${d.neden}` : ''}`); }
    { const st = (await db.doc('notify_state/ilk_bildirim').get()).data() || {}; const l = (st.liste || []).slice(-40);
      line(`  İlk bildirim: gönderim ${((await db.doc('app_meta/social').get()).data() || {}).ilk_bildirim === true ? 'AÇIK' : 'kapalı (deneme)'} | kayıt ${l.length}`);
      const bil = l.length ? (await db.collection('notifications').where('sent_at', '>=', new Date(l[0].at - 600_000)).limit(500).get()).docs.map((d) => d.data()) : [];
      const { ayniOlay } = require('../src/gonderilen');
      for (const x of l) {
        const a = (await db.doc(`articles/${x.id}`).get()).data() || {};
        const n = bil.filter((d) => d.type === 'article' && (ayniOlay(x.b, d.haber) || ayniOlay(x.h, d.article_title))).map((d) => d.sent_at.toMillis()).sort((p, q) => p - q)[0];
        line(`   İLK ${new Date(x.at + 3 * 3_600_000).toISOString().slice(5, 16)} ${x.durum}${x.engel ? ` (${x.engel})` : ''} | ${x.s}, ${x.dk} dk | ${x.b} | şimdi ${a.source_count || 1} yayıncı${a.verified === true ? '' : ', yayında değil'} | normal bildirim ${n ? `${Math.round((n - x.at) / 60_000)} dk sonra` : 'yok'}`);
        if (!x.engel) line(`      METİN ${String(x.m).replace(/\n/g, ' / ')}`);
      } }
    { const nb = require('../src/nobetci'); const st = await nb.oku(db); line(`  Nöbetçi: ${JSON.stringify(nb.durum(st))} · bugün ${JSON.stringify((st.gunler || {})[nb.gunOf(Date.now())] || {})}`); }
    line(`  Ücretli işler (96 sa): ${isler.size} → ${JSON.stringify(say)}`);
    for (const d of isler.docs.filter((x) => x.get('error')).slice(-5)) line(`   ! ${d.get('role')}/${d.get('status')}: ${String(d.get('error')).slice(0, 160)}`);
    const logs = await db.collection('hibrit_log').where('at', '>=', Date.now() - 96 * 3_600_000).limit(500).get();
    const lsay = {};
    for (const d of logs.docs) { const k = `${d.get('role')}:${d.get('shadow_reason') || d.get('reason')}`; lsay[k] = (lsay[k] || 0) + 1; }
    line(`  Gölge kayıtları (96 sa): ${logs.size} → ${JSON.stringify(lsay)}`);
    const ornek = logs.docs.filter((d) => d.get('shadow_source') === 'openai').slice(-3);
    for (const d of ornek) line(`   • ${d.get('role')} ${d.get('job')}\n     ücretsiz: ${String(d.get('free_value') || '').slice(0, 220)}\n     openai : ${String(d.get('shadow_value') || '').slice(0, 220)}`);
  } catch (err) { line(`  okunamadı: ${err.message}`); }

  line('\n══ Gölge yayın puanı ve yayın kaydı ══');
  try {
    line(require('../src/puan').golgeOzet((await db.doc('notify_state/golge_puan').get()).data() || {}).split('\n').map((x) => `  ${x}`).join('\n'));
    const xs = (await db.doc('notify_state/x_sayac').get()).data() || {};
    line(`  Toplam X sayacı: gün=${xs.gun || '-'} sayı=${xs.n || 0}`);
    const yk = await db.collection('x_yayin').orderBy('at', 'desc').limit(8).get();
    for (const d of yk.docs) { const v = d.data(); line(`  - ${new Date(v.at).toISOString().slice(11, 16)} UTC [${v.durum}] ${v.tur}: ${String(v.baslik || '').slice(0, 70)}`); }
  } catch (err) { line(`  okunamadı: ${err.message}`); }
  line('\n══ Gemini kullanımı (notify_state/ai_usage, bugün TSİ) ══');
  const au = (await db.doc('notify_state/ai_usage').get()).data() || {};
  const aic = (await db.doc('app_meta/ai').get()).data() || {};
  line(`  gün: ${au.day || '-'} | toplam çağrı: ${au.count || 0} / iç sınır ${Number(aic.daily_limit) || 400} | hata: ${au.errors || 0} | devre kesici: ${au.open_until && au.open_until > Date.now() ? `AÇIK (${new Date(au.open_until).toISOString().slice(11, 16)} UTC'ye kadar)` : 'kapalı'} (bugüne dek ${au.breaker_trips || 0} kez)`);
  line(`  görevlere göre: ${Object.entries(au.by_role || {}).sort((a, b) => b[1] - a[1]).map(([k, v]) => `${k}=${v}`).join(', ') || '-'}`);
  if (au.by_model) line(`  modellere göre: ${Object.entries(au.by_model).map(([k, v]) => `${k}=${JSON.stringify(v)}`).join(', ')}`);
  const blocked = Object.entries(au.models || {}).filter(([, v]) => v && v.until > Date.now());
  line(`  atlanan modeller: ${blocked.length ? blocked.map(([k, v]) => `${k} (${v.why}, ${new Date(v.until).toISOString().slice(5, 16).replace('T', ' ')} UTC'ye kadar)`).join(', ') : 'yok'}`);
  if (au.last_error) line(`  son hata: ${new Date(au.last_error_at || 0).toISOString().slice(11, 16)} UTC ${au.last_error}`);
  line(`  ayar: model=${aic.model || '(varsayılan)'} yedekler=${JSON.stringify(aic.fallback_models || '(varsayılan)')} aktif=${aic.active_model || '-'}`);
  line(`  keşfedilen modeller (${aic.models_day || 'henüz yok'}): ${(aic.available_models || []).length} metin modeli | ek yedekler: ${(aic.models_extras || []).join(', ') || '-'}${aic.models_error ? ` | hata: ${aic.models_error}` : ''}`);
  if ((aic.available_models || []).length) line(`  erişilebilir: ${aic.available_models.join(', ').slice(0, 900)}`);
  line(`  sağlayıcı sırası: ${aic.groq === false ? 'yalnız Gemini (Groq kapalı)' : aic.primary === 'gemini' ? 'Gemini → Groq' : 'Groq → Gemini'}`);
  if ((aic.groq_available || []).length) line(`  Groq modelleri: ${aic.groq_available.join(', ')}`);
  line(`  Groq: ${aic.groq_status || 'henüz denetlenmedi (kurulumdan sonraki ilk turda)'}${aic.groq_day ? ` [${aic.groq_day}]` : ''} | sıra: ${require('../src/groq').groqOrder(aic).join(', ')}`);
  {
    const gq = (((await db.doc('notify_state/ai_usage').get()).data() || {}).groq) || {};
    if (gq.day) line(`  Groq kullanımı (${gq.day}): ${gq.count || 0} çağrı, ${gq.ok || 0} başarılı, ${gq.errors || 0} hata${gq.last_model ? ` | son model ${gq.last_model}` : ''}${gq.last_error ? ` | son hata: ${gq.last_error}` : ''}`);
    const gb = Object.entries(gq.blocks || {}).filter(([, v]) => v && v.until > Date.now());
    if (gb.length) line(`  atlanan Groq modelleri: ${gb.map(([k, v]) => `${k} (${v.why}, ${new Date(v.until).toISOString().slice(5, 16).replace('T', ' ')} UTC'ye kadar)`).join(', ')}`);
  }

  {
    const bs = (await db.doc('notify_state/brief').get()).data() || {};
    const wd = (await db.doc('app_config/widget').get()).data();
    if (wd) { let j = {}; try { j = JSON.parse(wd.json || '{}'); } catch { /* bozuk */ }
      line(`  Widget belgesi (app_config/widget): ${new Date(wd.updated_ms || 0).toISOString().slice(0, 16)} UTC | başlık ${(j.headlines || []).length}, deprem ${j.quake ? `${j.quake.m} ${j.quake.p}` : '-'} (24 sa: ${j.quakes24 ?? 0}), piyasa ${Object.keys(j.market || {}).join('/') || '-'}, canlı maç ${(j.live || []).length}`);
    } else line('  Widget belgesi: henüz yok');
    const mh = (await db.doc('market/history').get()).data();
    line(`  Piyasa geçmişi: ${mh ? Object.entries(mh.series || {}).map(([k, v]) => `${k}=${v.length}`).join(', ') : 'henüz yok'}`);
    line(`  Doğrulanmış akış (notify_state/brief): gün ${bs.day || '-'} | eşik %${bs.verify_min || '-'} | yapay zekâ çağrısı ${bs.count || 0}, özet ${bs.written || 0}, yayına giren ${bs.published || 0}, puanı tazelenen ${bs.refreshed || 0}`);
    const vis = Object.values(bs.done || {}).filter((d) => d.visual).reduce((m, d) => ({ ...m, [d.visual.kind]: (m[d.visual.kind] || 0) + 1 }), {});
    line(`  görseller: ${JSON.stringify(vis)} | yayındaki olay: ${Object.values(bs.done || {}).filter((d) => d.pub).length} | son: ${bs.last || '-'}`);
  }
  {
    // Doğruluk dağılımı (son 24 saatin hikâyeleri): %80 eşiği günde kaç olay bırakır?
    const st = (await db.doc('notify_state/news').get()).data() || {};
    const { dogrulukPuani } = require('../src/puan');
    const recent = (st.stories || []).filter((x) => Date.now() - (x.last_ms || x.first_ms || 0) <= 24 * 3_600_000);
    const sc = recent.map((x) => dogrulukPuani(x).puan);
    const ge = (n) => sc.filter((v) => v >= n).length;
    line(`  Doğruluk dağılımı (son 24 sa, ${recent.length} hikâye): ≥80: ${ge(80)} · ≥75: ${ge(75)} · ≥70: ${ge(70)} · ≥65: ${ge(65)} · ≥60: ${ge(60)} · ≥50: ${ge(50)} · 2+ kaynak: ${recent.filter((x) => (x.srcs || []).length >= 2).length}`);
    const cats = {};
    recent.forEach((x, i) => { if (sc[i] >= 80) cats[x.cat || '-'] = (cats[x.cat || '-'] || 0) + 1; });
    line(`  ≥80 kategorilere göre: ${JSON.stringify(cats)}`);
    const freq = {};
    for (const x of recent) for (const n of new Set(x.srcs || [])) freq[n] = (freq[n] || 0) + 1;
    const { trustOf } = require('../src/trust');
    line(`  Kaynaklar (son 24 sa, hikâye sayısı · güven): ${Object.entries(freq).sort((a, b) => b[1] - a[1]).map(([k, v]) => `${k} ${v}·${trustOf(k)}`).join(', ')}`);
    try {
      const srcSnap = await db.collection('sources').get();
      line(`  Etkin RSS kaynakları (${srcSnap.size}): ${srcSnap.docs.filter((d) => d.get('is_active') !== false).map((d) => d.get('source_name') || d.get('name') || d.id).sort().join(', ')}`);
    } catch (err) { line(`  kaynak listesi okunamadı: ${err.message}`); }
  }
  line('\n══ Günlük X dizisi taslağı (notify_state/flood) ══');
  const fl = (await db.doc('notify_state/flood').get()).data() || {};
  line(`  durum: ${fl.status || '-'} | son: ${fl.last_at ? new Date(fl.last_at).toISOString().slice(0, 16).replace('T', ' ') + ' UTC' : '-'} | gönderi: ${fl.count || 0} | görsel: ${fl.gorsel || '-'}${fl.gorsel_hata ? ` (${fl.gorsel_hata})` : ''} | model: ${fl.model || '-'}`);
  if (fl.konu) line(`  konu: ${fl.konu} | neden: ${fl.neden || '-'}`);
  if (fl.checks) line(`  kontroller: ${JSON.stringify(fl.checks)}`);
  if (fl.onay_durum) line(`  X onayı: ${fl.onay_durum}${fl.onay_id ? ` (${fl.onay_id})` : ''}${fl.gorsel_url ? ' | görsel yüklendi' : ''}`);
  try {
    const xs = await db.collection('x_onay').where('kind', '==', 'dizi').limit(20).get();
    const son = xs.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => (b.at || 0) - (a.at || 0)).slice(0, 3);
    for (const d of son) line(`  dizi onayı ${d.id}: ${d.status}${d.error ? ` — ${String(d.error).slice(0, 160)}` : ''}`);
  } catch (err) { line(`  dizi onayları okunamadı: ${err.message}`); }
  for (const t of (fl.preview || []).slice(0, 8)) line(`  ─ ${String(t).replace(/\n+/g, ' ⏎ ').slice(0, 300)}`);
  if ((fl.dropped || []).length) line(`  atılan: ${fl.dropped.join(' | ').slice(0, 300)}`);

  line('\n══ 1.0.5: yerel haber (cities) ve olay dosyası (story_items) — son 150 haber ══');
  const { Timestamp } = require('firebase-admin/firestore');
  const son150 = await db.collection('articles').where('published_at', '>=', Timestamp.fromMillis(Date.now() - 6 * 3_600_000))
    .orderBy('published_at', 'desc').limit(150).get().catch(() => ({ docs: [] }));
  const withCity = son150.docs.filter((d) => (d.get('cities') || []).length);
  const withStory = son150.docs.filter((d) => (d.get('story_items') || []).length);
  line(`  haber: ${son150.docs.length} | ilde geçen: ${withCity.length} | olay dosyalı: ${withStory.length}`);
  for (const d of withCity.slice(0, 3)) line(`  il ${JSON.stringify(d.get('cities'))} | ${String(d.get('title')).slice(0, 70)}`);
  for (const d of withStory.slice(0, 3)) {
    const it = d.get('story_items') || [];
    line(`  olay ${it.length} yayıncı (${it.filter((x) => x.w).length} zayıf) | çelişki ${JSON.stringify(d.get('story_conflict') || {})} | ${String(d.get('title')).slice(0, 60)}`);
  }
}

main().then(() => process.exit(0)).catch((err) => {
  console.error('Rapor hatası:', err.message);
  process.exit(1);
});
