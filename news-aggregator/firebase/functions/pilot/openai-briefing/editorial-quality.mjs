// Proposed pre-publication gate. It is deliberately separate from the measured v1 test.
// This is a deterministic editorial lint, not a substitute for full-source verification.
const meta = /(?:aşağıdaki taslak|ön\s*izleme metni|rss başlık(?:ları)?|kaynaklar doğrulanmış kabul|ek doğrulama (?:gerekiyor|gerekli)|ek teyit (?:gerekiyor|gerekli)|ayrıntılar (?:haberde|kaynakta) yer alıyor|haberde .* (?:aktarılıyor|paylaşılıyor|bilgi bulunuyor)|teyidi gerekiyor|kaynak bilgisi dışında doğrulama)/iu;
export function assessEditorialQuality(draft){
  const issues=[];
  if(!draft || typeof draft.editorial_summary!=='string'||!draft.editorial_summary.trim())issues.push('missing_summary');
  else if(meta.test(draft.editorial_summary))issues.push('editorial_meta_in_reader_summary');
  for(const item of draft?.items||[]){if(meta.test(item.headline||'')||meta.test(item.summary||''))issues.push('reader_copy_has_meta_or_filler:'+item.id);}
  return {ok:issues.length===0,issues,human_review_required:true};
}

// Proposed v2 instruction for the next explicitly approved paid pilot.
// Never call automatically; preserve the one-shot v1 preview and live Gemini path.
export function refineSystemPrompt(original){
  return original + '\nOKURA YÖNELİK METİN: editorial_summary gerçek gündem özeti olmalıdır, editoryal uyarı veya yöntem açıklaması DEĞİL. En önemli 2–4 gelişmeyi somut ve birbirine bağlanan 2–3 kısa cümlede anlat. Başlığa/özete "taslak", "RSS", "doğrulama gerekiyor", "ayrıntılar haberde" gibi süreç ve dolgu ifadeleri yazma. Eksik veya çelişkili bilgi varsa yalnız doğrulanabilir kaynak ifadesini yaz ve yalnız needs_review alanında işaretle; kaynakta açıkça verilen önemli ve tutarlı sayıyı koru, eksik rakamı tamamlama. Okura her maddede yeni bir bilgi ver; başka bilgi yoksa kısa tut. Aynı olayı tekrar etme. Kaynakta olmayan iddiayı üretme. Yayına geçiş her zaman ayrı insan onayı gerektirir.';
}
