const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage({viewport:{width:390,height:844},deviceScaleFactor:1});const er=[];p.on('pageerror',e=>er.push(e.message+(e.stack||'').split('\n')[1]));
await p.goto('file://'+require('path').resolve(__dirname,'../web/index.html'));await p.waitForSelector('#k1');
const r=await p.evaluate(()=>{const out=[];const dt=1/60;window.requestAnimationFrame=()=>0;const B=()=>{In.x=0;In.jp=0;In.jh=0;In.act=0;In.down=0;In.ah=0};
 const step=()=>{guncelle(dt)};
 // hedef platforma çık: zincir
 function git(x,tol=16,max=1500,yavas){for(let i=0;i<max;i++){const d=x-W.c.x;if(Math.abs(d)<tol){B();return true}In.x=Math.sign(d)*(yavas?.45:1);if(W.mo&&Math.abs(W.mo.x-W.c.x)<150&&W.c.on){In.jp=1;In.jh=1}step()}B();return false}
 function zipla(px,py){for(let k=0;k<7;k++){for(let i=0;i<4;i++)step();In.jp=1;In.jh=1;for(let i=0;i<70;i++){const d=px-W.c.x;In.x=Math.abs(d)<9?0:Math.sign(d);step();if(W.c.on&&i>5)break}B();for(let i=0;i<14;i++)step();if(Math.abs(W.c.y-py)<3)return true}return false}
 function cik(b,lvl){/* önce basamak */const a=b.plats[0];const st=W.pl.filter(p=>p.y>-120&&p.y<-40&&p.x<a.x+a.w+170&&p.x+p.w>a.x-170).sort((p,q)=>Math.abs(p.x+p.w/2-a.x-a.w/2)-Math.abs(q.x+q.w/2-a.x-a.w/2));
   for(const s of st){const cx=s.x+s.w/2;if(W.c.y<-1){W.c.y=0}git(cx,12);if(!zipla(cx,s.y))continue;let ok=true;for(let l=0;l<=lvl;l++){const q=b.plats[l],tx=Math.max(q.x+18,Math.min(q.x+q.w-18,W.c.x));const from=W.c.x;if(!zipla(tx,q.y)){ok=false;break}if(l<lvl){const n=b.plats[l+1];const e=Math.max(q.x+12,Math.min(q.x+q.w-12,n.x+n.w/2));git(e,10,200)}}if(ok)return true}return false}
 function bas_(){In.act=1;step();B()}
 for(let i=0;i<9;i++){hikaye(i);document.getElementById('b_').click();mod='bot';W.moto=1e9;const L=[];let tt=0;
  // çıkılabilirlik: her binanın üst balkonu
  let nok=[];for(const b of W.b){if(!cik(b,2))nok.push(b.i)}L.push('ulasilamayan bina:'+(nok.join('/')||'yok'));W.c.y=0;W.c.vy=0;for(let k=0;k<5;k++)step();
  if(W.naz&&!W.naz.u){const b=W.b.find(b=>W.naz.x>b.x&&W.naz.x<b.x+300);cik(b,2);git(W.naz.x,12,200);In.jp=1;In.jh=1;for(let k=0;k<50;k++)step();B()}L.push('nazar:'+(W.naz.u?1:0));W.c.y=0;
  for(const g of W.lv.gorev){const t=g[0];if(t==='sev'||t==='poz')for(const q of W.pe.filter(q=>q.r===t)){W.c.y=0;git(q.x-50,20);for(let a=0;a<4&&!q.done;a++){if(!W.mg)bas_();for(let k=0;k<1500&&W.mg;k++){const m=W.mg;if(m.t>.3&&Math.abs(m.a-m.z)<m.zw*.5)In.act=1;step();B()}}}
   if(t==='asir')for(const q of W.pe.filter(q=>q.r==='asir')){for(let k=0;k<4000&&!q.bos;k++){const x=q.x+q.f*92,d=x-W.c.x;if(Math.abs(d)>170){In.x=Math.sign(d);}else if(q.s==='bak'||q.s==='don'){In.x=0}else if(Math.abs(d)>20)In.x=Math.sign(d);else{In.x=0;const a=ozel();if(a&&a.k==='asir')In.act=1}step();In.act=0}}
   if(t==='devir'){for(const k of W.kn){if(W.top[W.lv.gorev.indexOf(g)]>=g[1])break;const pr=W.pl.find(p=>k.x>p.x-5&&k.x<p.x+p.w+5&&Math.abs(p.y-k.y)<2);if(!pr||pr.y<-120)continue;W.c.y=0;const cx=pr.x+pr.w/2;git(cx,12);if(!zipla(cx,pr.y))continue;for(let q=0;q<5;q++)bas_(),step()}
     for(const b of W.b){if(W.top[W.lv.gorev.indexOf(g)]>=g[1])break;for(const l of[1,2]){const k=W.kn.find(k=>!k.s&&k.y===b.plats[l].y&&k.x>=b.plats[l].x&&k.x<=b.plats[l].x+b.plats[l].w);if(k&&(W.c.y=0,cik(b,l))){git(k.x,24,200);bas_();for(let q=0;q<60;q++)step()}}}}
   if(t==='corap')for(const k of W.ko){const b=W.b.find(b=>k.x>b.x&&k.x<b.x+300),l=b.plats.findIndex(p=>Math.abs(p.y-88-k.y)<2);W.c.y=0;cik(b,l);git(k.x,10,200);In.jp=1;In.jh=1;for(let q=0;q<50;q++)step();B()}
   if(t==='nap'){const q=W.pr.find(q=>q.nap);W.c.y=0;git(q.x,10);zipla(q.x,-PR[q.t].h);bas_();for(let k=0;k<260;k++)step()}
   if(t==='ozel'){const b=W.b.find(b=>W.oz.x>b.x&&W.oz.x<b.x+300);W.c.y=0;cik(b,2);git(W.oz.x,20,200);bas_()}
   if(t==='guvercin'){W.c.y=0;for(let k=0;k<6000&&W.top[W.lv.gorev.indexOf(g)]<g[1];k++){const q=W.gu.filter(q=>q.s==='yer').sort((a,b)=>Math.abs(a.x-W.c.x)-Math.abs(b.x-W.c.x))[0];if(q){const d=q.x-W.c.x;In.x=Math.sign(d)*(Math.abs(d)<260?.45:1)}else In.x=0;step()}B()}}
  L.push('gorev:'+W.top.map((v,k)=>v+'/'+W.lv.gorev[k][1]).join(' ')+' sure:'+Math.round(W.t)+' tok:'+(D0.tok|0)+' en:'+(D0.en|0)+' balik:'+D0.fish);out.push(LV[i].id+' | '+L.join(' | '));D0.tok=70;D0.en=85}
 kapat();
 for(let i=0;i<9;i++){const res=[];for(let q=0;q<3;q++){yolKur(i);const eski=yolBitti;let hata=0;for(let f=0;f<60*60&&Y&&!Y.son;f++){B();const c=Y.c;if(q>0||1){if(Y.k==='vapur'){const o=Y.ob.filter(o=>!o.u&&!o.al&&o.t!=='cay'&&o.y>-420).sort((a,b)=>b.y-a.y)[0];const cay=Y.ob.find(o=>!o.u&&o.t==='cay'&&o.y>-260&&Math.abs(o.x-c.x)<80);if(cay)In.x=c.x<cay.x?-1:1;else if(o)In.x=Math.abs(o.x-c.x)<16?0:Math.sign(o.x-c.x)}
    if(Y.k==='tramvay'){const o=Y.ob.filter(o=>o.t!=='f'&&!o.u&&o.x>c.x-50).sort((a,b)=>a.x-b.x)[0];if(o){const s=(o.x-c.x)/Y.hiz;if(o.t==='kutu'&&s<.36&&s>.1&&c.on){In.jp=1;In.jh=1}else if(o.t==='kutu')In.jh=1;if(o.t==='tabela'&&s<.3)In.ah=1}}
    if(Y.k==='metro'){const s=Y.a+Y.w*.35;In.x=Math.abs(s)<.05?0:-Math.sign(s)*(Math.random()<.85?1:0)}
    if(Y.k==='metrobus'){const n=Y.ay.filter(a=>a.x>c.x-46).sort((a,b)=>a.x-b.x)[0];if(!n)In.x=1;else{const ph=((Y.t*n.h*.42+n.f)%2.2),d=n.x-c.x;if(d>80)In.x=1;else if(ph>.75&&ph<1.2||d<20&&ph<1.5)In.x=1;else In.x=0}}}
    const dd=document.getElementById('ek');yolGun(dt)}
   res.push('p'+Y.p+' carpma'+Y.can+(Y.yer?' yer':'')+' t'+(Y.t|0))}out.push('yol '+i+' '+Y.k+' '+res.join('; '))}
 return out});console.log(r.join('\n'));console.log(er.join('\n')||'hata yok');await b.close()})()
