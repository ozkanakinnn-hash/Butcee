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
