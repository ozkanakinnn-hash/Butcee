import { test } from 'node:test';
import assert from 'node:assert/strict';
import { runHybridEditor, ROLES, AKIS_SLOTS } from './hybrid-editor.mjs';
const valid = async v => typeof v === 'string' && v.startsWith('kaynak:');
const base = { role:'akis', jobKey:'2026-12-22-ogle', sources:[{id:'1'}], free:async()=> 'kaynak:free', validate:valid };
const run = (opts={}) => runHybridEditor({...base,...opts});
const enforce = {mode:'enforce'};
test('default off never requests paid service',async()=>{
  const r=await run({paidOnce:()=>{assert.fail('paid')}}); assert.equal(r.source,'free');
});
test('every role and four slots supported, weekend preserved',()=>{
  assert.deepEqual(ROLES,['akis','bulten','x','ozet']); assert.deepEqual(AKIS_SLOTS,['sabah','ogle','aksam','gece','haftasonu']);
});
test('successful free generation reviewed with stable key', async()=>{
  const r=await run({policy:enforce, paidOnce: async req=>{assert.equal(req.purpose,'review');assert.equal(req.jobKey,base.jobKey);assert.equal(req.draft,'kaynak:free');return {status:'ok',decision:'accept'};}});
  assert.equal(r.source,'free');assert.equal(r.reason,'review_pass');
});
test('editor improves original with validated revision',async()=>{
  const r=await run({policy:enforce,paidOnce:async()=>({status:'ok',decision:'revise',value:'kaynak:new'})});assert.equal(r.value,'kaynak:new');
});
test('free error, empty, invalid output triggers fallback',async()=>{
  for(const free of [async()=>{throw Error('quota')},async()=>'',async()=> 'bad']){
    const r=await run({policy:enforce,free,paidOnce:async req=>{assert.equal(req.purpose,'fallback'); assert.equal(req.draft,null);return {status:'ok',decision:'revise',value:'kaynak:backup'}}});
    assert.equal(r.reason,'fallback_generated');
  }
});
test('paid quota unavailable keeps valid free; no invalid fallback',async()=>{
  for(const free of [base.free,async()=>null]){
    const r=await run({policy:enforce,free,paidOnce:async()=>({status:'budget_denied'})});
    assert.equal(r.status,free===base.free?'ready':'hold');
  }
});
test('reject blocks original in enforce',async()=>{
  const r=await run({policy:enforce,paidOnce:async()=>({status:'ok',decision:'reject'})});assert.equal(r.status,'hold');
});
test('malformed revision or accept without original cannot publish',async()=>{
  const r=await run({policy:enforce,paidOnce:async()=>({status:'ok',decision:'revise',value:'bad'})});assert.equal(r.status,'hold');
  const f=await run({policy:enforce,free:async()=>null,paidOnce:async()=>({status:'ok',decision:'accept'})});assert.equal(f.status,'hold');
});
test('shadow reports rejected or corrected candidate without altering free',async()=>{
  const r=await run({policy:{mode:'shadow'},paidOnce:async()=>({status:'ok',decision:'reject'})});assert.equal(r.source,'free');assert.equal(r.shadow.status,'hold');
  const f=await run({policy:{mode:'shadow'},free:async()=>null,paidOnce:async()=>({status:'ok',decision:'revise',value:'kaynak:x'})});assert.equal(f.status,'hold');assert.equal(f.shadow.source,'openai');
});
test('disabled role or absent sources cannot invoke providers',async()=>{
  const fail=()=>assert.fail('provider');
  for(const opts of [{enabled:false},{sources:[]}]){const r=await run({...opts,policy:enforce,free:fail,paidOnce:fail});assert.equal(r.status,'hold');}
});
test('gateway throws or denies unknown outcome; no retry here',async()=>{
  let n=0;const r=await run({policy:enforce,paidOnce:async()=>{n++;throw Error('timeout')}});assert.equal(n,1);assert.equal(r.source,'free');
});
test('invalid policy rejects before calling providers',async()=>{await assert.rejects(()=>run({policy:{mode:'live'},free:()=>assert.fail()}),TypeError);});
