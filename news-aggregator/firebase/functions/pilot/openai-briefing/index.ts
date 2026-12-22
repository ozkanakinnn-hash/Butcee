import { createClient } from 'jsr:@supabase/supabase-js@2';
import { parseBriefing, buildRequest, extractDraft, charge, MODEL, RESERVED_MICROS } from './openai-briefing-pilot.mjs';
import plans from './plan.json' with { type: 'json' };
const FIRESTORE='https://firestore.googleapis.com/v1/projects/haber-68a3c/databases/(default)/documents/briefings/';
const reply=(body:unknown,status=200)=>new Response(JSON.stringify(body),{status,headers:{'Content-Type':'application/json','Cache-Control':'no-store'}});
Deno.serve(async req=>{
  if(req.method!=='POST')return reply({error:'method'},405);
  const secret=req.headers.get('x-scheduler-secret');
  if(!secret)return reply({error:'forbidden'},403);
  const db=createClient(Deno.env.get('SUPABASE_URL')!,Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!);
  const {data:auth,error:authErr}=await db.from('editorial_automation_settings').select('discovery_secret').eq('id',true).maybeSingle();
  if(authErr || !auth?.discovery_secret || auth.discovery_secret!==secret)return reply({error:'forbidden'},403);
  const body=await req.json().catch(()=>null);
  const plan=plans.find(p=>p.slot===body?.slot);
  if(!plan || !['read','preview'].includes(body?.mode))return reply({error:'not_approved'},400);
  let sample:any, request:any;
  try{
    const res=await fetch(FIRESTORE+encodeURIComponent(plan.slot),{method:'GET',redirect:'error',signal:AbortSignal.timeout(12000)});
    if(!res.ok)return reply({status:'source_unavailable',http:res.status,slot:plan.slot});
    sample=parseBriefing(await res.json(),plan.slot); request=buildRequest(sample);
  }catch{return reply({status:'source_or_input_invalid',slot:plan.slot});}
  if(body.mode==='read')return reply({status:'ready',slot:plan.slot,item_count:sample.items.length,has_existing_summary:!!sample.originalSummary,input_bytes:new TextEncoder().encode(JSON.stringify(request)).length});
  const key=Deno.env.get('OPENAI_API_KEY'); if(!key)return reply({status:'key_unavailable'});
  // Only the three fixed, manually budget-reserved rows can be claimed once.
  // A non-null finish timestamp on a reserved row is the one-shot claim marker;
  // an interrupted provider call retains its full reservation, never retries.
  const {data:anomaly, error:ae}=await db.from('ai_provider_calls').select('id').eq('provider','openai').eq('accounting_anomaly',true).limit(1);
  if(ae || anomaly?.length)return reply({status:'accounting_hold'});
  const claimAt=new Date().toISOString();
  const {data:row,error:ce}=await db.from('ai_provider_calls').update({finished_at:claimAt}).eq('id',plan.id).eq('request_hash',plan.hash).eq('provider','openai').eq('model',MODEL).eq('reserved_micros',RESERVED_MICROS).eq('status','reserved').is('finished_at',null).select('id').maybeSingle();
  if(ce || !row)return reply({status:'not_reserved_or_already_claimed',slot:plan.slot});
  let status='failed',cost:number|null=null,flag=false,result:any=null,err='provider_unknown',usage:any=null;
  try{
    const res=await fetch('https://api.openai.com/v1/responses',{method:'POST',redirect:'error',signal:AbortSignal.timeout(40000),headers:{'Authorization':'Bearer '+key,'Content-Type':'application/json'},body:JSON.stringify(request)});
    if(res.ok){const response=await res.json();const accounting=charge(response);cost=accounting.charged;flag=accounting.anomaly;usage=response.usage?{input_tokens:response.usage.input_tokens,output_tokens:response.usage.output_tokens}:null;if(!flag){result=extractDraft(response,sample);status='completed';err='';}else err='accounting_anomaly';}
    else {err='provider_http_'+res.status;status=res.status===429?'rate_limited':'failed';}
  }catch{err='provider_or_validation_failed';}
  const output=JSON.stringify({slot:plan.slot,error:err,usage,original_summary:sample.originalSummary,source_items:sample.items,draft:result});
  const {data:done,error:fe}=await db.from('ai_provider_calls').update({status,output,charged_micros:cost,accounting_anomaly:flag,finished_at:new Date().toISOString()}).eq('id',plan.id).eq('status','reserved').eq('finished_at',claimAt).select('id').maybeSingle();
  if(fe||!done)return reply({status:'settle_failed_reservation_retained',slot:plan.slot});
  return reply({status,slot:plan.slot,charged_micros:cost,accounting_anomaly:flag,error:err});
});
