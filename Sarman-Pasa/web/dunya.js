let UCB=false; // 3B görüntü katmanı açık mı
/* Semt motoru: çizim önbelleği, sokak, kedi fiziği, görevler */
const V={w:0,h:0,s:1,rs:1,gy:0,port:false};let cv,G;
const cache=new Map();
function spr(key,w,h,ox,oy,fn){let c=cache.get(key);if(!c){const k=Math.min(V.rs,2);c=document.createElement('canvas');c.width=Math.ceil(w*k);c.height=Math.ceil(h*k);const g=c.getContext('2d');g.scale(k,k);g.translate(ox,oy);fn(g);c._=[w,h,ox,oy];cache.set(key,c)}return c}
function put(g,c,x,y,sc=1,sy=1){const[w,h,ox,oy]=c._;g.drawImage(c,x-ox*sc,y-oy*sy,w*sc,h*sy)}
const cl=(v,a,b)=>v<a?a:v>b?b:v,lp=(a,b,t)=>a+(b-a)*t,rnd=(a,b)=>a+Math.random()*(b-a),pick=a=>a[Math.random()*a.length|0];
function txW(s){G.font=SF;return G.measureText(s).width}
function wrap(s,max=230){const o=[];let l='';for(const w of s.split(' ')){const t=l?l+' '+w:w;if(txW(t)>max&&l){o.push(l);l=w}else l=t}o.push(l);return o}

/* ---- eşya ---- */
const PR={masa:{w:128,h:80,d(g){R(g,-6,-76,12,72,'#4a3b36');R(g,-30,-7,60,7,'#4a3b36',3);R(g,-64,-80,128,11,'#e9e1d2',5);R(g,-64,-72,128,5,'#bfae96',3);for(const x of[-92,92]){R(g,x-19,-46,38,8,'#b8383a',3);L(g,[[x-14,-40],[x-17,0]],'#3a3036',4);L(g,[[x+14,-40],[x+17,0]],'#3a3036',4)}}},
 kasa:{w:96,h:78,d(g){for(const y of[-39,-78]){R(g,-48,y,96,37,'#a86a35',3);for(let i=0;i<3;i++)R(g,-44,y+4+i*11,88,8,'#c98a4b',2)}const q=rng(4);for(let i=0;i<9;i++)E(g,-38+i*9.6,-79,7,7,['#e0432f','#f08a24','#e8b52b'][i%3])}},
 konteyner:{w:150,h:98,d(g){R(g,-70,-88,140,78,'#2f7d57',6);for(let i=0;i<6;i++)R(g,-60+i*22,-80,6,62,'#27684a',3);R(g,-75,-98,150,14,'#276b4a',6);E(g,-50,-6,8,8,'#2a2a30');E(g,50,-6,8,8,'#2a2a30');T(g,'BURAYA DEĞİL',0,-48,'800 13px "Baloo 2",sans-serif','#d8f0dc')}},
 bank:{w:150,h:52,d(g){for(const x of[-58,58]){L(g,[[x,0],[x,-48]],'#33383e',6);L(g,[[x,-48],[x-4,-92]],'#33383e',5)}for(const y of[-52,-72,-88])R(g,-75,y,150,10,'#a86f3f',4)}},
 motor:{w:80,h:84,d(g){E(g,-48,-19,19,19,'#26262c');E(g,48,-19,19,19,'#26262c');E(g,-48,-19,9,9,'#8d939c');E(g,48,-19,9,9,'#8d939c');F(g,'M-56 -38Q-50 -62 -14 -62L18 -44L40 -62L52 -62L58 -30L26 -20L-28 -20Z','#d3423a');R(g,-54,-84,64,32,'#f2b233',5);T(g,'KURYE',-22,-67,'800 13px "Baloo 2",sans-serif','#4a2412');L(g,[[44,-60],[36,-92],[26,-94]],'#2c2c33',5)}},
 taksi:{w:140,h:112,d(g){F(g,'M-128 -22L-126 -56Q-122 -64 -92 -68L-62 -106Q-58 -112 -46 -112L46 -112Q58 -112 66 -102L92 -68Q124 -64 128 -50L130 -22Z','#f5b81f');F(g,'M-78 -68L-56 -100L-6 -100L-6 -68Z','#2c4254');F(g,'M4 -68L4 -100L46 -100L74 -68Z','#2c4254');E(g,-78,-20,22,22,'#25252b');E(g,78,-20,22,22,'#25252b');E(g,-78,-20,10,10,'#b9bec6');E(g,78,-20,10,10,'#b9bec6');for(let i=0;i<13;i++)R(g,-120+i*18.6,-52,9,7,i%2?'#222':'#f5b81f');R(g,-26,-124,52,14,'#fff6d8',4);T(g,'TAKSİ',0,-116,'800 12px "Baloo 2",sans-serif','#222');E(g,124,-46,6,7,'#fff3c0')}},
 boga:{w:130,h:150,d(g){R(g,-96,-34,192,34,'#b9b0a4',4);R(g,-104,-10,208,10,'#a49a8d',3);const c='#4d5a50',c2='#66756a';F(g,'M-70 -34L-66 -92Q-84 -110 -74 -138Q-40 -156 8 -148Q50 -156 66 -130Q96 -124 104 -98Q96 -84 80 -90Q68 -84 58 -80L56 -34L40 -34L36 -72Q0 -62 -34 -76L-42 -34Z',c);F(g,'M-60 -134Q-20 -152 40 -142Q0 -128 -60 -118Z',c2);S(g,'M74 -122Q82 -146 102 -140M62 -126Q58 -148 74 -156','#e3dccb',7);E(g,82,-108,3,3,'#1c221d');S(g,'M-74 -130Q-96 -112 -90 -78',c,6)}},
 tombul:{w:0,h:0,d(g){R(g,-60,-22,120,22,'#a49a8d',3);g.globalAlpha=1;const c='#7b7f7a';E(g,-6,-46,42,26,c,.15);E(g,34,-72,20,18,c);P(g,[[20,-84],[22,-100],[34,-88]],c);P(g,[[38,-90],[50,-100],[50,-82]],c);S(g,'M-40 -34Q-62 -30 -60 -22',c,9);S(g,'M30 -70l5 2 M42 -70l5 1','#3d403c',2.5);T(g,'Mahallenin efsanesi',0,-10,'700 11px "Baloo 2",sans-serif','#3d382f')}},
 hali:{w:200,h:92,d(g){for(let i=0;i<4;i++){const c=['#8e2f35','#2f5a7a','#b5642f','#7a2440'][i],y=-23*(i+1);R(g,-100,y,200,21,c,5);for(let k=0;k<9;k++)P(g,[[-86+k*21,y+10],[-77+k*21,y+3],[-68+k*21,y+10],[-77+k*21,y+17]],k%2?'#e9cf9a':'#f3ead2')}for(let k=0;k<20;k++)R(g,-108,-90+k*4.5,8,2,'#f3ead2')}},
 koltuk:{w:120,h:76,d(g){L(g,[[0,-40],[0,-12]],'#77808c',9);L(g,[[-34,-6],[0,-14],[34,-6]],'#4a515c',7);R(g,-60,-76,120,34,'#2c2f3a',12);R(g,-66,-168,30,110,'#363a47',14);R(g,30,-100,34,12,'#363a47',6);T(g,'PATRON',4,-58,'800 13px "Baloo 2",sans-serif','#e9b52b')}},
 minder:{w:150,h:46,d(g){R(g,-84,-30,168,30,'#b9a08e',5);R(g,-75,-47,150,20,'#d3423a',10);for(let i=0;i<6;i++)E(g,-60+i*24,-37,4,4,'#ffd98a')}},
 kopek:{w:0,h:0,d(){}}};
const DV={cay:(g)=>{g.globalAlpha=.9;F(g,'M-8 -24Q-3 -13 -8 -2L8 -2Q3 -13 8 -24Z','#c4421f');g.globalAlpha=1;S(g,'M-8 -26Q-3 -13 -8 -1L8 -1Q3 -13 8 -26','#ffffffcc',2);E(g,0,0,13,3.5,'#f3ead8')},kahve:g=>{P(g,[[-9,-26],[9,-26],[7,0],[-7,0]],'#f7f2e8');P(g,[[-8.5,-19],[8.5,-19],[7.5,-7],[-7.5,-7]],'#8c5a3a');R(g,-10,-30,20,6,'#3a2a24',2)},laptop:g=>{P(g,[[-20,-3],[-26,-28],[8,-28],[14,-3]],'#444b58');P(g,[[-17,-5],[-22,-25],[6,-25],[11,-5]],'#8fd0f2');R(g,-20,-4,44,4,'#9aa3b0',2)},
 vazo:g=>{F(g,'M-5 -34L5 -34L4 -26Q16 -16 9 0L-9 0Q-16 -16 -4 -26Z','#2f7fa8');S(g,'M-10 -14Q0 -8 10 -14','#f3ead2',3)},baharat:g=>{P(g,[[-20,-10],[0,-34],[20,-10]],'#d8472b');P(g,[[-22,-12],[22,-12],[16,0],[-16,0]],'#c9a06a')},saksi:g=>{for(const[a,b,c]of[[-9,-32,'#e8486a'],[3,-40,'#f27a94'],[12,-30,'#e8486a']]){L(g,[[0,-16],[a,b]],'#3f8a4a',3);E(g,a,b,7,7,c);E(g,a,b,2.5,2.5,'#ffe08a')}E(g,-3,-22,12,8,'#4f9e58');P(g,[[-13,-18],[13,-18],[9,0],[-9,0]],'#c2622f');R(g,-15,-20,30,6,'#d57a42',2)}};
const YM={midye:g=>{E(g,0,-6,16,9,'#23263a',-.3);E(g,1,-8,11,5,'#f0a84a',-.3)},istavrit:g=>balik(g,0,-8,.8,.2),'suşi':g=>{R(g,-13,-13,26,13,'#fbfbf5',5);R(g,-15,-19,30,9,'#ff8a5c',5);R(g,-3,-20,6,20,'#22332c')},'köfte':g=>{E(g,-7,-6,12,7,'#7a4423',.2);E(g,8,-7,12,7,'#8c5230',-.2)},
 'balıkekmek':g=>{F(g,'M-34 -4Q-36 -26 0 -28Q36 -26 34 -4Z','#d9964a');R(g,-32,-10,64,7,'#7cc46a',3);R(g,-36,-6,72,8,'#9db6c4',4);R(g,-32,0,64,10,'#c47f38',5)},burger:g=>{E(g,0,-18,28,15,'#b8421f');R(g,-29,-16,58,9,'#5a2c17',4);R(g,-26,-8,52,10,'#c9552b',6);E(g,-8,-24,9,4,'#e8886a')},cheesecake:g=>{P(g,[[-28,0],[28,0],[28,-22],[-28,-30]],'#f3d897');P(g,[[-28,-30],[28,-22],[28,-28],[-28,-37]],'#5e3214')},
 kumpir:g=>{F(g,'M-40 0Q-46 -28 0 -26Q46 -28 40 0Q0 10 -40 0Z','#a9713a');E(g,0,-20,33,10,'#ffe48c');for(const[a,b,c]of[[-20,-24,'#d8412f'],[-6,-28,'#6db04e'],[8,-26,'#f5f0e0'],[20,-23,'#d8412f'],[0,-22,'#3a2a3a']])E(g,a,b,6,4.5,c)}};

/* ---- bina ---- */
function bina(lv,i,x,q){const c=lv.col[(i*3+(q()*9|0))%lv.col.length],r=i%2;return{x,i,c,r,kat:2+(q()*2|0),sign:lv.signs[i%lv.signs.length],aw:['#c8443c','#2f7d6f','#d99a2b','#34608f','#8c3b62'][(i+lv.name.length)%5],
  plats:[{x:x+(r?96:12),y:-192,w:192},{x:x+(r?16:146),y:-318,w:138},{x:x+(r?150:20),y:-440,w:130}]}}
function binaCiz(g,b,lv){const st=lv.style,c=b.c,W=292,H=192+b.kat*122,n=lv.night||0,q=rng(b.i*77+5);
  R(g,4,-H,W,H,VG(g,-H,0,[[0,lt(c,.1)],[1,c]]));g.save();g.globalAlpha=.1;R(g,W-26,-H,30,H,'#1a1026');g.restore();
  if(st==='cam'){for(let y=-H+8;y<-200;y+=40)for(let k=0;k<7;k++){const on=q()<n+.12;R(g,12+k*40,y,36,34,on?'#ffeeb0':mix(c,'#eaf6ff',.25+q()*.4),2)}R(g,4,-H,W,8,'#5a6b7a')}
  else{ // çatı
    if(st==='ahsap'||st==='balat'){P(g,[[-6,-H],[306,-H],[280,-H-46],[20,-H-46]],'#a8492f');for(let k=0;k<14;k++)L(g,[[8+k*21,-H],[26+k*19,-H-46]],'#8e3a26',2);R(g,226,-H-70,22,40,'#8c5a48')}
    else{R(g,-4,-H-12,308,16,lt(c,.25),3);for(let k=0;k<18;k++)R(g,4+k*16.6,-H+4,8,7,dk(c,.12))}
    if(st==='ahsap')for(let y=-H+8;y<-196;y+=12)R(g,4,y,W,1.6,dk(c,.13));
    for(let f=0;f<b.kat;f++){const y=-192-(f+1)*122;R(g,4,y+116,W,6,dk(c,.16));for(let k=0;k<3;k++){const wx=34+k*88,on=q()<n*.85,gl=on?'#ffd87a':mix('#33475c','#a9cbe0',q()*.6);
        const h=70,wy=y+30;if(st==='pera'||st==='han'){R(g,wx-6,wy-8,60,h+16,lt(c,.35),[30,30,3,3]);R(g,wx,wy,48,h,gl,[24,24,0,0])}else{R(g,wx-5,wy-5,58,h+10,'#fbf6ea',3);R(g,wx,wy,48,h,gl,2)}
        R(g,wx+22,wy,4,h,'#fbf6ea');R(g,wx,wy+30,48,4,'#fbf6ea');if(q()<.4){F(g,`M${wx} ${wy}h20q-2 34 -20 ${h-6}z`,'#ffffffaa')}if(st==='balat'||st==='ahsap'){R(g,wx-17,wy-3,11,h+6,dk(c,.35),2);R(g,wx+54,wy-3,11,h+6,dk(c,.35),2)}if(q()<.18&&st!=='ahsap'){R(g,wx+4,wy+h+6,36,20,'#e8eaec',3);E(g,wx+16,wy+h+16,7,7,'#aab0b6')}}}
    if(st==='balat'){R(g,86,-192-122,120,112,lt(c,.18),4);R(g,80,-196,132,8,dk(c,.3),3);for(let k=0;k<3;k++)R(g,94+k*37,-192-104,30,74,'#4a6276',2);P(g,[[80,-314],[212,-314],[200,-328],[92,-328]],'#a8492f')}}
  // dükkân
  const lit=n>.3;R(g,14,-150,272,150,dk(c,.45),4);R(g,24,-134,146,118,lit?'#ffdf94':'#7fa3b5',3);g.save();g.globalAlpha=.25;P(g,[[34,-16],[84,-134],[116,-134],[66,-16]],'#fff');g.restore();for(let k=0;k<5;k++)R(g,32+k*27,-46-q()*18,20,34,['#d9634a','#e8b84a','#5f9a7a','#7a6aa8','#e8e0cc'][(k+b.i)%5],3);R(g,24,-22,146,8,dk(c,.6));
  R(g,190,-134,76,134,dk(c,.62),3);R(g,198,-126,60,76,lit?'#ffe6a8':'#8fb0c0',2);E(g,204,-40,4,4,'#e8c45a');
  R(g,20,-188,260,34,mix(b.aw,'#1a1026',.35),4);let fs=22;g.font=`800 ${fs}px "Baloo 2",sans-serif`;while(g.measureText(b.sign).width>240)g.font=`800 ${--fs}px "Baloo 2",sans-serif`;T(g,b.sign,150,-169,g.font,'#fff4d6');
  if(b.yalin)return;
  // tente (platform)
  const a=b.plats[0],ax=a.x-b.x;P(g,[[ax,-194],[ax+a.w,-194],[ax+a.w+12,-150],[ax-12,-150]],b.aw);for(let k=0;k<6;k++){const s=a.w/12;P(g,[[ax+s*(2*k+1),-194],[ax+s*(2*k+2),-194],[ax-12+(a.w+24)/12*(2*k+2),-150],[ax-12+(a.w+24)/12*(2*k+1),-150]],'#fff4e0')}for(let k=0;k<12;k++)E(g,ax-12+(a.w+24)/12*(k+.5),-150,(a.w+24)/24,7,k%2?'#fff4e0':b.aw);R(g,ax-2,-198,a.w+4,7,lt(b.aw,.2),3);
  // balkonlar
  for(let k=1;k<3;k++){const p=b.plats[k];if(k===2&&b.kat<2)continue;const px=p.x-b.x;R(g,px,p.y,p.w,10,dk(c,.4),2);P(g,[[px+8,p.y+10],[px+22,p.y+10],[px+8,p.y+26]],dk(c,.45));P(g,[[px+p.w-8,p.y+10],[px+p.w-22,p.y+10],[px+p.w-8,p.y+26]],dk(c,.45));for(let j=0;j<=p.w/13;j++)L(g,[[px+2+j*13*(p.w-4)/(p.w),p.y],[px+2+j*13*(p.w-4)/(p.w),p.y-30]],'#2f3038',2);R(g,px-1,p.y-33,p.w+2,4,'#2f3038',2)}}

/* ---- semt arka planları (paralaks) ---- */
const BK={kadikoy(g,H){hills(g,0,2000,0,60,9,H(.5),[H(.6),H(.4),H(.55)]);mosque(g,420,-20,.8,H(.6),H(.7));/* Haydarpaşa */const c=H(.45,'#b98a6a'),k='#56697a';R(g,1010,-120,330,120,c);R(g,1000,-128,350,10,lt(c,.2));P(g,[[1010,-128],[1340,-128],[1310,-180],[1040,-180]],H(.3,k));for(const x of[1010,1340]){R(g,x-24,-170,48,170,c);P(g,[[x-30,-170],[x+30,-170],[x,-250]],H(.3,k))}for(let r=0;r<2;r++)for(let i=0;i<15;i++)R(g,1044+i*18,-106+r*46,10,28,H(.8,'#4a3a44'),[5,5,0,0])},
 eminonu(g,H){hills(g,0,2000,0,90,4,H(.45),[H(.55),H(.35),H(.5)]);galata(g,330,-60,.95,H(.35,'#c8ae90'),H(.35,'#4d6478'));mosque(g,1050,-6,1.55,H(.35,'#cbb79a'),H(.35,'#6d8494'));mosque(g,1700,-40,1,H(.5),H(.6),{m:[-110,-92,92,110]})},
 balat(g,H){hills(g,0,2100,0,170,6,H(.4),['#e0806a','#e9b765','#6fb0a8','#dd93a8','#8fb0d8'].map(c=>H(.35,c)));/* Kırmızı Mektep */const c=H(.2,'#a8402f');R(g,900,-250,240,130,c);R(g,985,-320,70,200,lt(c,.08));dome(g,1020,-318,40,H(.2,'#7a8b96'));P(g,[[892,-250],[985,-250],[985,-276],[900,-276]],dk(c,.2));P(g,[[1055,-250],[1148,-250],[1140,-276],[1055,-276]],dk(c,.2));for(let r=0;r<2;r++)for(let i=0;i<8;i++)R(g,914+i*27,-236+r*50,14,32,H(.3,'#3a2a34'),[7,7,0,0]);mosque(g,1700,-120,.6,H(.4),H(.5))},
 levent(g,H){const q=rng(12);for(let i=0;i<26;i++){const x=i*82,h=180+q()*430,w=60+q()*60,c=H(.3+q()*.25,['#7fa8c4','#9dbdd0','#5f87a5','#b8cdd8'][i%4]);R(g,x,-h,w,h,c,[q()<.3?26:3,q()<.3?26:3,0,0]);for(let y=-h+14;y<-10;y+=15)R(g,x+5,y,w-10,6,lt(c,.28));if(q()<.3)L(g,[[x+w/2,-h],[x+w/2,-h-50]],c,4)}},
 taksim(g,H){hills(g,0,2000,0,80,8,H(.5),[H(.6),H(.4)]);R(g,60,-330,150,330,H(.4,'#a8a294'));for(let y=-315;y<-20;y+=22)R(g,70,y,130,11,H(.6,'#6a7a88'));mosque(g,520,-10,1.35,H(.3,'#cfc6b4'),H(.3,'#8a98a0'));/* Cumhuriyet Anıtı */const c=H(.25,'#c9b9a4');E(g,960,-4,90,14,H(.3,'#8a9a80'));R(g,925,-150,70,150,c,[35,35,0,0]);R(g,940,-120,40,110,H(.3,'#8f7d6c'),[20,20,0,0]);E(g,960,-70,8,8,H(.2,'#4a4038'));R(g,951,-62,18,44,H(.2,'#4a4038'),4);R(g,1240,-240,330,240,H(.4,'#b4b9bc'));for(let i=0;i<12;i++)R(g,1250+i*27,-230,18,220,H(.55,'#7b8d9a'))},
 galata(g,H){hills(g,0,2100,0,140,3,H(.4),['#d9a48c','#e0c39a','#c49a86'].map(c=>H(.4,c)));galata(g,860,-20,2.15,H(.18,'#c9ad8c'),H(.18,'#4d6478'));mosque(g,1700,-60,.8,H(.5),H(.6))},
 sultanahmet(g,H){hills(g,0,2100,0,40,5,H(.3,'#7a9a5a'));mosque(g,520,-4,1.75,H(.15,'#c9beae'),H(.15,'#7d8f9c'),{m:[-122,-92,92,122]});/* Ayasofya */g.save();g.translate(1330,-4);g.scale(1.75,1.75);const c=H(.15,'#c97a5a'),r=H(.2,'#8d99a0');for(const m of[-112,-90,92,114])minaret(g,m,0,m===-90?150:140,8,m===-90?H(.2,'#b5654a'):H(.15,'#e0d2bc'),r);R(g,-82,-54,164,54,c);P(g,[[-82,-54],[-40,-54],[-40,-80],[-66,-80]],lt(c,.1));P(g,[[82,-54],[40,-54],[40,-80],[66,-80]],lt(c,.1));R(g,-44,-86,88,40,c);dome(g,0,-84,48,r);dome(g,-56,-52,22,r);dome(g,56,-52,22,r);for(let i=0;i<9;i++)R(g,-72+i*17,-38,8,20,dk(c,.4),[4,4,0,0]);g.restore()},
 uskudar(g,H){hills(g,0,2100,0,60,7,H(.55),[H(.65),H(.5),H(.6)]);mosque(g,260,-24,.75,H(.65),H(.75));mosque(g,640,-26,.7,H(.65),H(.75),{m:[-110,-92,92,110]});galata(g,1380,-40,.7,H(.6),H(.75))},
 ortakoy(g,H){hills(g,0,2100,0,70,2,H(.45,'#1d2250'),['#2c3264','#ffd98a','#39407a','#232856'])}};
function haze(lv){return(t,c)=>c?mix(c,lv.haze,t):mix(lv.haze,'#2a1c3c',t*.55)}

/* ---- dünya durumu ---- */
let W=null;const UZ=3600,DUR=3420;
function semtKur(i){cache.clear();const lv=LV[i],q=rng(i*991+13);W={i,lv,t:0,b:[],pl:[],pr:[],kn:[],fi:[],pe:[],gu:[],ko:[],par:[],fl:[],bub:null,shake:0,mg:null,fish:0,kombo:0,kt:0,top:lv.gorev.map(()=>0),done:false,cam:{x:120,y:0},laf:6,lafi:0,moto:rnd(9,14),mo:null,naz:null,mama:[],terlik:[],flash:0,bek:0};
  W.c={x:130,y:0,vx:0,vy:0,f:1,on:1,co:0,bf:0,ph:0,st:'free',t:0,idle:0,sq:0,pose:'sit',sw:0,hurt:0,eye:'half'};
  [...lv.cells].forEach((ch,k)=>{if(ch!=='B')return;const b=bina(lv,k,k*300,q);W.b.push(b);b.plats.forEach((p,j)=>W.pl.push({...p}));
    const st=['kasa','konteyner','motor','bank','taksi'][(q()*5)|0],sx_=b.r?b.x+70:b.x+232;if(!lv.p.some(p=>Math.abs(p[1]-sx_)<190))W.pr.push({t:st,x:sx_});else W.pr.push({t:'kasa',x:b.r?b.x+30:b.x+270,sm:1});
    for(const p of b.plats)for(let n=0;n<3;n++)if(q()<.62)W.fi.push({x:p.x+24+n*(p.w-48)/2,y:p.y-34});
    if(lv.pots||q()<.45){const p=b.plats[1];W.kn.push({t:'saksi',x:p.x+(q()<.5?22:p.w-22),y:p.y,s:0})}if(lv.pots){const p=b.plats[2];W.kn.push({t:'saksi',x:p.x+p.w/2,y:p.y,s:0})}
    if(lv.cor&&q()<.95){const p=b.plats[1+(k%2)];W.ko.push({x:p.x+p.w/2,y:p.y-88,c:pick(['#e4572e','#3aa6a0','#f3a712','#8a5fc0'])})}});
  lv.p.forEach(([t,x,k,r])=>{const o={t,x,nap:r==='nap'};W.pr.push(o);if(k)k.forEach((n,j)=>W.kn.push({t:n,x:x-42+j*84/Math.max(1,k.length-1),y:-PR[t].h,s:0}));if(t==='kopek')W.kop={x,s:'uyu',t:0,f:1}});
  W.pr=W.pr.filter(p=>p.t!=='kopek');W.pr.forEach(p=>{const d=PR[p.t];if(d.w)W.pl.push({x:p.x-d.w/2,y:-d.h,w:d.w})});
  for(let x=300;x<3200;x+=rnd(240,420))W.fi.push({x,y:-40-(q()<.4?90:0)});
  lv.n.forEach(([r,x,k,fd],j)=>W.pe.push({r,x,x0:x,k,fd,f:x%2?-1:1,s:r==='asir'?'arka':'dur',t:rnd(0,2),done:0,id:j,ar:YUZ[k].arm||'idle',say:null}));
  (lv.g||[]).forEach(([x,n])=>{for(let j=0;j<n;j++)W.gu.push({x:x+rnd(-80,80),y:0,x0:x,s:'yer',t:rnd(0,3),f:pick([-1,1]),c:pick(['#8a93a5','#6e7688','#a49a92'])})});
  if(lv.oz){const b=W.b[Math.min(lv.oz[2],W.b.length-1)],p=b.plats[2];W.oz={x:p.x+p.w/2,y:p.y,t:lv.oz[0],ad:lv.oz[1]}}
  {const b=W.b[(i*2+1)%W.b.length],p=b.plats[2];W.naz={x:p.x+(W.oz&&Math.abs(W.oz.x-p.x-p.w/2)<20?18:p.w/2),y:p.y-150}}
  W.mama=[{x:lv.cells[2]==='_'?700:1010,u:0},{x:2420,u:0}];W.rf={x:360,y:-330,s:'don',t:0}}
function ilerle(tip,n=1){W.lv.gorev.forEach((g,i)=>{if(g[0]===tip&&W.top[i]<g[1]){W.top[i]=Math.min(g[1],W.top[i]+n);if(W.top[i]===g[1]){sx('ok');toast('Görev tamam: '+g[2]);D0.fish+=5;fx('konf',W.c.x,W.c.y-80,24)}hudGorev()}})}
const biten=()=>W.lv.gorev.filter((g,i)=>W.top[i]>=g[1]).length;
function fx(t,x,y,n,c){for(let i=0;i<n;i++)W.par.push({t,x:x+rnd(-14,14),y:y+rnd(-10,10),vx:rnd(-150,150),vy:t==='kalp'||t==='z'?rnd(-90,-40):rnd(-320,-60),l:0,m:rnd(.5,1.1),c:c||pick(['#ffd062','#e4572e','#3aa6a0','#fff4d6','#e86a92']),r:rnd(0,6)})}
function yaz(s,x,y,c='#fff4d6'){W.fl.push({s,x,y,t:0,c})}
function de(s,o,sure=2.6){W.bub={s:wrap(s),o,t:sure}}
function ozel(){/* yakındaki eylem */const c=W.c;let best=null,bd=1e9;const ek=(d,o)=>{if(d<bd){bd=d;best=o}};
  if(c.st!=='free')return null;
  for(const p of W.pe){if(c.y>-60&&Math.abs(p.x-c.x)<82){if(p.r==='sev'&&!p.done)ek(Math.abs(p.x-c.x),{k:'sev',o:p,l:'Mırla'});if(p.r==='kedisever'&&!p.done)ek(Math.abs(p.x-c.x),{k:'sev',o:p,l:'Mırla'});if(p.r==='poz'&&!p.done)ek(Math.abs(p.x-c.x),{k:'poz',o:p,l:'Poz ver'})}
    if(p.r==='asir'&&!p.bos&&c.y>-110){const d=Math.abs(p.x+p.f*92-c.x);if(d<62)ek(d-10,{k:'asir',o:p,l:'Aşır'})}}
  for(const k of W.kn)if(!k.s&&Math.abs(k.y-c.y)<46&&Math.abs(k.x-c.x)<66)ek(Math.abs(k.x-c.x)+8,{k:'devir',o:k,l:'Devir'});
  for(const p of W.pr)if(p.nap&&Math.abs(p.x-c.x)<PR[p.t].w/2+4&&Math.abs(c.y+PR[p.t].h)<8)ek(5,{k:'uyu',o:p,l:'Kestir'});
  for(const m of W.mama)if(!m.u&&c.y>-20&&Math.abs(m.x-c.x)<54)ek(20,{k:'mama',o:m,l:'Ye'});
  if(W.oz&&!W.oz.u&&Math.abs(W.oz.x-c.x)<70&&Math.abs(W.oz.y-c.y)<50)ek(1,{k:'oz',o:W.oz,l:'Ye'});
  if(c.y>-20&&Math.abs(DUR-c.x)<90)ek(2,{k:'dur',l:'Kart bas'});
  return best}
function eylem(){const c=W.c;if(W.mg){mgBas();return}if(c.st==='uyu'){if(c.t>1){c.st='free'}return}if(c.st!=='free')return;const a=ozel();
  if(!a){sx('meow');c.eye='open';c.my=.5;for(const g of W.gu)if(g.s==='yer'&&Math.abs(g.x-c.x)<200)ucur(g);return}
  if(a.k==='sev'||a.k==='poz'){c.st='mg';c.vx=0;c.f=Math.sign(a.o.x-c.x)||1;a.o.f=-c.f;W.mg={k:a.k,o:a.o,hit:0,need:a.k==='sev'?3:1,a:-1,d:1,sp:1.5,z:rnd(-.4,.4),zw:.34,t:0};sx('purr',.4)}
  if(a.k==='devir'){c.sw=.35;c.f=Math.sign(a.o.x-c.x)||1;a.o.s=1;a.o.vx=c.f*rnd(70,130);a.o.vy=-170;a.o.r=0;sx('jump');W.kombo=W.kt>0?W.kombo+1:1;W.kt=4;ilerle('devir');D0.keyif=Math.min(100,D0.keyif+6);if(W.kombo>1)yaz('Yaramazlık x'+W.kombo,c.x,c.y-130,'#ffd062');D0.fish+=W.kombo;
    const p=W.pe.find(p=>Math.abs(p.x-c.x)<330&&p.r!=='kedisever');if(p&&c.y>-200){de(pick(['Hop hop hop! Bardak o!','Paşa! Yine mi sen!','Aa! Bilerek yaptı, gördüm!','Pist! Geçen hafta da devirdin!']),p,2);p.ang=2;if(p.r==='asir'||p.r==='yuru')terlik(p)}}
  if(a.k==='asir'){const p=a.o;if(p.s==='bak'){yakala(p);return}c.sw=.35;p.al=(p.al||0)+1;p.bos=p.al>=2;ilerle('asir');sx('fish',3);D0.tok=Math.min(100,D0.tok+14);D0.fish+=3;yaz(p.fd[0].toLocaleUpperCase('tr')+p.fd.slice(1)+' aşırıldı!',c.x,c.y-120);fx('konf',c.x,c.y-60,8)}
  if(a.k==='uyu'){c.st='uyu';c.t=0;c.vx=0;c.x=a.o.x;c.nap=a.o}
  if(a.k==='mama'){a.o.u=1;D0.tok=Math.min(100,D0.tok+35);c.sw=.3;sx('fish',2);yaz('Mahallelinin eline sağlık',c.x,c.y-120);D0.keyif=Math.min(100,D0.keyif+5)}
  if(a.k==='oz'){a.o.u=1;D0.tok=100;D0.gobek=Math.min(1,D0.gobek+.12);D0.fish+=10;ilerle('ozel');fx('konf',a.o.x,a.o.y-30,30);sx('win');de('Göbek bir tık büyüdü. Gurur duyuyorum.',c,3)}
  if(a.k==='dur'){if(biten()>=2){W.done=true;sx('bip');setTimeout(()=>semtBitti(),500)}else{sx('no');toast('Yetersiz bakiye! En az 2 görev bitir.');de('Turnike bile benden iş bekliyor.',c,2.6)}}}
function mgBas(){const m=W.mg,c=W.c;if(m.t<.25)return;if(Math.abs(m.a-m.z)<m.zw){m.hit++;sx('fish',m.hit);if(m.k==='sev')sx('purr',.7);fx('kalp',m.o.x-m.o.f*-30,-120,5);m.z=rnd(-.65,.65);m.zw*=.82;m.sp*=1.18;if(m.hit>=m.need){m.o.done=1;W.mg=null;c.st='free';D0.keyif=Math.min(100,D0.keyif+18);D0.fish+=4;
      if(m.k==='poz'){W.flash=1;sx('bip');ilerle('poz');de(pick(['Çok tatlı! Bıyığa bak!','Bu kedi benden iyi poz veriyor.','Bunu hemen paylaşıyorum!']),m.o)}else{ilerle('sev');fx('kalp',c.x,-90,14);de(pick(['Kurban olurum bıyığına!','Gel eve götüreyim seni.','Sen buranın muhtarı mısın?','Aslanım benim, şu göbeğe bak!']),m.o)}}}
  else{sx('no');m.hit=Math.max(0,m.hit-1);m.mis=(m.mis||0)+1;W.shake=.15;if(m.mis>=3){W.mg=null;c.st='free';de(m.k==='poz'?'Of, gözü kapalı çıktı. Bir daha!':'Bugün pek havasında değil galiba.',m.o)}}}
function terlik(p){const c=W.c;W.terlik.push({x:p.x,y:-170,vx:cl((c.x-p.x)/.75,-520,520),vy:-330,r:0,d:.45})}
function yakala(p){if(W.c.hurt>0)return;sx('no');p.ang=2;de(pick(['Pist! Elini gördüm!','Hırsız var! Bıyıklı hırsız!','Çek patini oradan!']),p,2);terlik(p)}
function vur(k){const c=W.c;if(c.hurt>0)return;c.hurt=1.2;c.vy=-420;c.vx=(k||-c.f)*320;c.on=0;c.st='free';W.mg=null;W.shake=.3;sx('thud');sx('meow',1.4);D0.keyif=Math.max(0,D0.keyif-10);const n=Math.min(3,D0.fish);D0.fish-=n;for(let i=0;i<n;i++)fx('balik',c.x,c.y-50,1)}
function ucur(g){if(g.s!=='yer')return;g.s='uc';g.t=0;g.vx=rnd(-1,1)*220+(g.x>W.c.x?160:-160);g.vy=-rnd(260,420);sx('flap')}

function guncelle(dt){const c=W.c,lv=W.lv;W.t+=dt;
  D0.tok=Math.max(0,D0.tok-dt*.42);D0.keyif=Math.max(0,D0.keyif-dt*.3);W.kt-=dt;if(W.kt<=0)W.kombo=0;W.shake=Math.max(0,W.shake-dt);W.flash=Math.max(0,W.flash-dt*2.2);
  if(In.act){In.act=0;eylem()}
  c.hurt=Math.max(0,c.hurt-dt);c.sw=Math.max(0,c.sw-dt);c.my=Math.max(0,(c.my||0)-dt);c.sq*=Math.exp(-dt*12);
  if(c.st==='uyu'){c.t+=dt;D0.en=Math.min(100,D0.en+dt*26);if(Math.random()<dt*2.4)fx('z',c.x+40,c.y-60,1);if(c.t>.1&&c.t-dt<=.1)sx('purr',2.4);if(c.t>3){c.st='free';if(!c.nap.u){c.nap.u=1;ilerle('nap');D0.keyif=Math.min(100,D0.keyif+15);de(lv.id==='levent'?'Bu koltuk maaştan daha rahat.':'Beş dakika demiştim. Beş saat olsun.',c)}}}
  if(W.mg){const m=W.mg;m.t+=dt;m.a+=m.d*m.sp*dt;if(m.a>1){m.a=1;m.d=-1}if(m.a<-1){m.a=-1;m.d=1}}
  const free=c.st==='free'&&!W.done,ix=free?In.x:0,yor=D0.en<8?.68:1,ac_=D0.tok<12?.8:1,sneak=In.down||(Math.abs(ix)>0&&Math.abs(ix)<.55),mx=(sneak?118:345)*yor*ac_;
  const tv=Math.sign(ix)*(Math.abs(ix)>.1?mx:0);if(c.hurt<.75)c.vx=lp(c.vx,tv,1-Math.exp(-dt*(c.on?14:7)));if(Math.abs(ix)>.1&&free)c.f=Math.sign(ix);
  D0.en=Math.max(0,D0.en-dt*(Math.abs(c.vx)>200?.75:-.35));c.sneak=sneak&&c.on;
  c.co=c.on?.1:c.co-dt;c.bf=In.jp?.13:c.bf-dt;
  if(In.jp&&c.st==='uyu'&&c.t>.6)c.st='free';In.jp=0;
  if(free&&c.bf>0&&c.co>0){if(In.down&&c.y<-5){c.y+=6;c.on=0;c.drop=.18;c.bf=0;c.co=0}else{c.vy=-830*(yor<1?.92:1);c.on=0;c.co=0;c.bf=0;c.sq=-.18;sx('jump');D0.en=Math.max(0,D0.en-.7)}}
  if(!In.jh&&c.vy<-300)c.vy+=dt*2600;c.vy=Math.min(1100,c.vy+2050*dt);c.drop=Math.max(0,(c.drop||0)-dt);const py=c.y;c.x=cl(c.x+c.vx*dt,40,UZ-60);c.y+=c.vy*dt;let was=c.on;c.on=0;
  if(c.vy>=0){if(c.y>=0){c.y=0;c.on=1}else if(!c.drop)for(const p of W.pl)if(c.x>p.x-14&&c.x<p.x+p.w+14&&py<=p.y+3&&c.y>=p.y){c.y=p.y;c.on=1;break}if(c.on){if(!was&&c.vy>300){c.sq=cl(c.vy/4200,.05,.22);sx('land');fx('toz',c.x,c.y,5,'#ffffff88')}c.vy=0}}
  c.ph+=Math.abs(c.vx)*dt*.056;c.idle=Math.abs(c.vx)<20&&c.on?c.idle+dt:0;
  // toplananlar
  for(const f of W.fi)if(!f.u&&Math.abs(f.x-c.x)<48&&Math.abs(f.y-(c.y-38))<56){f.u=1;D0.fish++;W.fish++;sx('fish',W.fish);fx('konf',f.x,f.y,4,'#bfe9ff')}
  for(const k of W.ko)if(!k.u&&Math.abs(k.x-c.x)<46&&Math.abs(k.y-(c.y-50))<62){k.u=1;ilerle('corap');sx('fish',4);yaz('Çorap! Tek tabii.',k.x,k.y-20);fx('konf',k.x,k.y,8,k.c)}
  if(W.naz&&!W.naz.u&&Math.abs(W.naz.x-c.x)<46&&Math.abs(W.naz.y-(c.y-50))<58){W.naz.u=1;D0.naz[lv.id]=1;sx('win');toast('Gizli nazar boncuğu bulundu!');fx('konf',W.naz.x,W.naz.y,26,'#2f7fe0')}
  // devrilenler
  for(const k of W.kn)if(k.s===1){k.vy+=1500*dt;k.x+=k.vx*dt;k.y+=k.vy*dt;k.r+=dt*9*Math.sign(k.vx);if(k.y>-4){k.s=2;sx('brk');fx('kir',k.x,-8,16,k.t==='saksi'?'#c2622f':k.t==='laptop'?'#8fd0f2':'#f7f2e8');W.shake=.18}}
  // insanlar
  for(const p of W.pe){p.t+=dt;p.ang=Math.max(0,(p.ang||0)-dt);const yk=Math.abs(p.x-c.x);
    if(p.r==='yuru'){p.x+=p.f*46*dt;if(Math.abs(p.x-p.x0)>230)p.f=-Math.sign(p.x-p.x0)}
    if(p.r==='asir'&&!p.bos){if(p.s==='arka'&&p.t>(p.w||2.4)){p.s='don';p.t=0}else if(p.s==='don'&&p.t>.6){p.s='bak';p.t=0}else if(p.s==='bak'&&p.t>1.7){p.s='arka';p.t=0;p.w=rnd(2,3.4)}
      if(p.s==='bak'&&p.t>.15&&c.y>-110&&Math.abs(p.x+p.f*92-c.x)<150&&Math.abs(c.vx)>45&&c.hurt<=0&&!p.ang)yakala(p)}
    if((p.r==='sev'||p.r==='poz'||p.r==='kedisever')&&yk<240)p.f=Math.sign(c.x-p.x)||p.f}
  for(const s of W.terlik){if(s.d>0){s.d-=dt;continue}s.vy+=900*dt;s.x+=s.vx*dt;s.y+=s.vy*dt;s.r+=dt*12;if(Math.abs(s.x-c.x)<34&&s.y>c.y-90&&s.y<c.y+6&&!s.u){s.u=1;vur(Math.sign(s.vx));yaz('Terlik isabeti!',c.x,c.y-130,'#ff9a8a')}if(s.y>0)s.u=1}W.terlik=W.terlik.filter(s=>!s.u);
  // güvercinler
  for(const g of W.gu){g.t+=dt;const d=Math.abs(g.x-c.x);if(g.s==='yer'){if(Math.random()<dt*.4)g.f*=-1;if(!g.y&&d<58&&c.y>-70){if(c.on===0||Math.abs(c.vx)<=150||c.sneak){g.s='yer';ucur(g);ilerle('guvercin');yaz('Hop!',g.x,-80);fx('tuy',g.x,-30,9,'#dfe4ec');D0.keyif=Math.min(100,D0.keyif+4)}else ucur(g)}else if(d<190&&c.on&&Math.abs(c.vx)>170&&c.y>-40)ucur(g)}
    else{g.x+=g.vx*dt;g.y+=g.vy*dt;if(g.t>5){g.vy=0;g.vx=0;g.y=0;g.x=g.x0+rnd(-90,90);if(Math.abs(g.x-c.x)>330||g.t>9){g.s='yer';g.t=0}else g.y=-900}}}
  // köpek: koşarsan uyanır, yükseğe çıkarsan vazgeçer
  const k=W.kop;if(k){const d=k.x-c.x;if(k.s==='uyu'){if(Math.abs(d)<170&&c.y>-30&&Math.abs(c.vx)>230){k.s='kos';k.t=0;sx('hav');k.f=-Math.sign(d)}}else if(k.s==='kos'){k.t+=dt;k.f=-Math.sign(d)||1;k.x+=k.f*265*dt;if(Math.random()<dt*1.4)sx('hav');if(Math.abs(d)<48&&c.y>-50&&c.hurt<=0){vur(k.f);k.t=9;de('Hav! Sadece selam verecektim.',k,2.2)}if(k.t>3.4||c.y<-60&&k.t>1){k.s='uyu'}}}
  // kurye motoru
  W.moto-=dt;if(!W.mo&&W.moto<1.2&&W.moto>0&&!W.uy){W.uy=1;W.md=pick([-1,1]);sx('bip');toast('Kurye geliyor! Zıpla ya da yükseğe çık.')}if(W.moto<=0&&!W.mo){W.mo={x:c.x-W.md*(V.w/2+220),f:W.md}}
  if(W.mo){W.mo.x+=W.mo.f*560*dt;if(Math.abs(W.mo.x-c.x)<62&&c.y>-58)vur(W.mo.f);if(Math.abs(W.mo.x-c.x)>V.w/2+420&&Math.sign(W.mo.x-c.x)===W.mo.f){W.mo=null;W.uy=0;W.moto=rnd(16,26)}}
  // Kaptan Rıfkı: başta minderle kaçar, durağın tepesinde bekler, Paşa yaklaşınca yine kaçar
  const r=W.rf;if(r){r.t+=dt;if(r.s==='don'){r.x+=(r.t<1.6?60:430)*dt;r.y+=Math.sin(r.t*3)*30*dt-(r.t>1.6?34*dt:0);if(!r.d&&r.t>.7){r.d=1;sx('gull')}if(r.x>c.x+V.w/2+260&&r.t>3){r.s='bek';r.x=DUR-60;r.y=-318}}else if(r.s==='bek'&&Math.abs(r.x-c.x)<330){r.s='kac';r.t=0;sx('gull');de(pick(['Geç kaldın Paşa! Bir sonraki durakta görüşürüz.','Minder hâlâ sıcak, haberin olsun!','Kartı bas da gel, bekletme beni!']),r,2.6)}else if(r.s==='kac'&&r.t>1.4){r.x+=460*dt;r.y-=150*dt}}
  // düşünceler
  W.laf-=dt;if(W.laf<0&&!W.bub&&c.st==='free'){W.laf=rnd(13,19);let s=lv.laf[W.lafi++%lv.laf.length];if(D0.tok<20)s='Mama kabı görmezsem bayılacağım. Gösterişli bayılırım.';else if(D0.en<12)s='Enerjim bitti. Bir yere kıvrılmam lazım.';de(s,c,3.6)}
  if(W.bub){W.bub.t-=dt;if(W.bub.t<0)W.bub=null}
  for(const p of W.par){p.l+=dt;p.x+=p.vx*dt*(p.t==='z'||p.t==='kalp'?.25:1);p.y+=p.vy*dt;if(p.t!=='z'&&p.t!=='kalp'&&p.t!=='toz')p.vy+=(p.t==='tuy'?160:900)*dt}W.par=W.par.filter(p=>p.l<p.m);
  for(const f of W.fl){f.t+=dt;f.y-=46*dt}W.fl=W.fl.filter(f=>f.t<1.5);
  // kamera
  const tx=cl(c.x+c.f*V.w*.1,V.w/2-30,UZ-V.w/2+30),ty=Math.min(0,c.y+Math.max(150,V.gy*.42));W.cam.x=lp(W.cam.x,tx,1-Math.exp(-dt*4.5));W.cam.y=lp(W.cam.y,ty,1-Math.exp(-dt*4));
  // duruş
  c.pose=!c.on?'jump':Math.abs(c.vx)>190?'run':Math.abs(c.vx)>16?'walk':c.st==='uyu'?'loaf':c.st==='mg'||c.idle>1.1?'sit':'walk'}

/* ---- çizim ---- */
function gokCiz(g,lv,par=0,t=0){const w=V.w,h=V.h,gy=V.gy;const s=spr('gok'+lv.id,w,h,0,0,g=>{g.fillStyle=VG(g,0,gy,lv.sky);g.fillRect(0,0,w,h);if((lv.night||0)>.8){const q=rng(3);for(let i=0;i<120;i++)E(g,q()*w,q()*gy*.7,.6+q()*1.3,.6+q()*1.3,'#ffffff'+['55','aa','ff'][i%3])}
    if(lv.sun){const x=w*lv.sun[0],y=gy*lv.sun[1];glow(g,x,y,300,lv.sun[2],.85);E(g,x,y,34,34,lv.sun[2])}if(lv.moon){const x=w*lv.moon[0],y=gy*lv.moon[1];glow(g,x,y,150,'#cfd8ff',.5);E(g,x,y,30,30,'#f4f1dc');E(g,x-8,y-6,6,5,'#ddd9c0');E(g,x+9,y+8,8,6,'#ddd9c0')}});g.drawImage(s,0,0,w,h);
  const bc=lv.rain?'#7b8796':(lv.night||0)>.8?'#3a4280':mix(lv.haze,'#ffffff',.6);for(let i=0;i<4;i++){const c=spr('bulut'+lv.id+i,270,110,120,65,g=>cloud(g,0,0,1+(i%2)*.4,bc,.62));const x=((i*330+t*(6+i*2)-par*.08)%(w+400)+w+400)%(w+400)-180;put(g,c,x,gy*(.12+.13*((i*7)%4)))}
  if(lv.bow){g.save();g.globalAlpha=.3;['#e4572e','#f3a712','#f6e05c','#5fb06a','#4f86c6','#7a5fb0'].forEach((c,i)=>{g.strokeStyle=c;g.lineWidth=9;g.beginPath();g.arc(w*.7-par*.05,gy*1.02,w*.62-i*9,Math.PI,TAU);g.stroke()});g.restore()}}
function manzara(g,lv,cx,t){const hz=lv.sea?-128:0,k=.36,c=spr('bk'+lv.id,2100,680,0,660,g=>BK[lv.back](g,haze(lv)));put(g,c,cx*(1-k)-V.w/2*k-(lv.sea?60:80),hz+2);
  if(lv.back==='ortakoy'){const x=cx*(1-k)-V.w/2*k+60;const b=spr('kop',1500,430,30,400,g=>kopru(g,0,1440,-110,250,'#6a74c0','#ff5fa8'));put(g,b,x,hz+10);const m=spr('omos',420,420,210,400,g=>{mosque(g,0,0,1.5,'#d9cdb8','#8f97b8',{mh:150});glow(g,0,-60,200,'#ffd98a',.35)});put(g,m,cx*(.4)+1050,-86)}
  if(lv.sea){const s=lv.sky,d=mix(s[s.length-1][1],'#24486a',(lv.night||0)>.8?.86:.55);const q=spr('deniz'+lv.id,V.w+20,150,0,0,g=>sea(g,0,0,V.w+20,150,[[0,mix(d,lv.haze,.5)],[1,d]],(lv.night||0)>.8?'#ffb0d8':'#ffffff'));g.drawImage(q,cx-V.w/2-10,-128,V.w+20,150);
    for(let i=0;i<14;i++){const yy=-118+i*8,xx=((i*173+t*(8+i*2))%V.w)+cx-V.w/2;g.globalAlpha=.35+.3*Math.sin(t*2+i);R(g,xx,yy,16+i*3,1.6+i*.14,'#fff',1)}g.globalAlpha=1;
    const vx=((t*16)%(V.w*2+900))-V.w-300;const vp=spr('vapur',380,200,190,180,g=>vapur(g,0,0,1));put(g,vp,cx+vx,-84+Math.sin(t*1.3)*1.5,.62,.62);
    if(lv.back==='uskudar'){const kz=spr('kizk',260,260,130,220,g=>kizkulesi(g,0,0,1.5,'#d9a48c','#5a3560'));put(g,kz,cx*.55+760,-62)}}}
function zemin(g,lv,cx){const s=spr('zem'+lv.id,300,420,0,0,g=>{R(g,0,0,300,64,lv.gr[0]);for(let r=0;r<3;r++)for(let i=0;i<8;i++)R(g,i*37.5+(r%2?-18:0)+1,3+r*21,35,18,(i+r)%3?lv.gr[0]:lv.gr[1],3);R(g,0,0,300,3,lt(lv.gr[0],.3));R(g,0,64,300,14,lt(lv.gr[1],.18));R(g,0,78,300,342,VG(g,78,420,[[0,'#4a4752'],[1,'#2f2d38']]));R(g,40,150,120,8,'#d9d4c8');for(const y of[206,252]){R(g,0,y,300,5,'#8c8f98');R(g,0,y+5,300,3,'#24232c')}});for(let x=Math.floor((cx-V.w/2)/300)*300;x<cx+V.w/2;x+=300)g.drawImage(s,x,0,300.6,420)}
function kediCiz(g,c,o={}){const lk=o.look||[c.f===1?.5:.5,0],h=c.hurt>0;cat(g,c.x,c.y+2,c.pose,{s:(o.s||.74),flip:c.f<0,ph:c.ph,tw:o.t||0,sq:c.sq+(D0.gobek||0)*.09,r:c.pose==='jump'?cl(c.vy/2600,-.32,.3):0,eye:h||c.my>0?'big':c.st==='uyu'||(c.st==='mg'&&W.mg?.k==='sev')?'closed':((o.t||0)%4.3<.13?'closed':c.eye2||'open'),mouth:c.my>0||h?'open':'',blush:c.st==='mg',look:lk})}
function kisi(g,p,o={}){const y=YUZ[p.k],ar=o.arm||p.ar,fl=p.f<0,an=p.ang>0||o.angry;const s=spr('ki'+p.k+ar+(an?1:0),170,260,85,245,g=>person(g,0,0,{...y,arm:ar,angry:an,s:1.12}));const br=1+Math.sin((W?.t||0)*2.2+p.x)*.006;g.save();g.translate(p.x,0);if(fl)g.scale(-1,1);if(p.r==='yuru')g.rotate(Math.sin(p.t*7)*.02);put(g,s,0,p.r==='yuru'?-Math.abs(Math.sin(p.t*7))*3:0,1,br);g.restore()}
function gGuv(g,b,t){g.save();g.translate(b.x,b.y);g.scale(b.f*.95,.95);const u=b.s==='uc';if(u){const a=Math.sin(b.t*28)*20;E(g,0,-16,15,8,b.c);P(g,[[-6,-18],[6,-18],[-6,-18-a*1.3]],dk(b.c,.25));E(g,14,-22,6,6,dk(b.c,.2));P(g,[[-12,-18],[-28,-14],[-14,-12]],dk(b.c,.2))}else{const pk=Math.max(0,Math.sin(b.t*3+b.x))*9;E(g,0,-14,14,9,b.c,.1);P(g,[[-10,-16],[-27,-10],[-10,-9]],dk(b.c,.25));E(g,-2,-15,9,5,dk(b.c,.18),.15);E(g,12,-26+pk,6,6,'#5d7a78');L(g,[[9,-16],[12,-24+pk]],'#6a6f90',7);E(g,14,-27+pk,1.5,1.5,'#f08a24');P(g,[[17,-27+pk],[23,-25+pk],[17,-23+pk]],'#d8c9a8');L(g,[[-2,-6],[-2,0]],'#d8604a',2);L(g,[[4,-6],[4,0]],'#d8604a',2)}g.restore()}
function gKop(g,k,t){g.save();g.translate(k.x,0);g.scale(k.f*1.15,1.15);const c='#d2a76c',d='#a97b45';if(k.s==='uyu'){const b=Math.sin(t*2)*1.5;F(g,`M-54 0Q-60 ${-34-b} -14 ${-38-b}Q34 -36 44 0Z`,c);E(g,44,-14,20,15,c);E(g,58,-9,10,8,'#efdcb8');E(g,65,-12,4,3,'#2a1c18');F(g,'M36 -28Q28 -12 36 -4Q44 -14 42 -26Z',d);S(g,'M46 -16q5 3 9 0','#2a1c18',2.4);S(g,'M-50 -6Q-72 -4 -66 -16',c,9);R(g,33,-24,6,8,'#f2b233',2);T(g,'z',72,-36-b*3,SF,'#fff')}else{const a=Math.sin(k.t*18)*16;for(const[x,o]of[[-30,a],[-22,-a],[26,-a],[34,a]])L(g,[[x,-26],[x+o,0]],d,9);F(g,'M-44 -34Q-40 -58 0 -54Q36 -58 42 -36Q36 -18 -4 -20Q-40 -18 -44 -34Z',c);E(g,52,-56,18,16,c);E(g,66,-50,11,8,'#efdcb8');E(g,74,-54,4,3,'#2a1c18');F(g,'M42 -70Q34 -54 42 -46Q50 -56 48 -68Z',d);E(g,56,-60,2.5,3,'#2a1c18');P(g,[[60,-46],[72,-44],[62,-38]],'#c8443c');S(g,'M-42 -42Q-60 -60 -58 -72',c,8);R(g,40,-66,6,8,'#f2b233',2)}g.restore()}
function durak(g,lv){const s=spr('durak'+lv.id,420,360,210,340,g=>{const k=lv.yol.k,c={vapur:'#1f5f8f',tramvay:lv.yol.nos?'#b5302f':'#1f7f8c',metro:'#c8202f',metrobus:'#5a5f6a'}[k];R(g,-150,-214,300,214,'#dfe6ea',8);R(g,-138,-150,276,150,'#a9c4d2',4);g.save();g.globalAlpha=.35;P(g,[[-120,0],[-60,-150],[-10,-150],[-70,0]],'#fff');P(g,[[20,0],[80,-150],[104,-150],[44,0]],'#fff');g.restore();R(g,-168,-230,336,30,c,6);R(g,-150,-292,300,58,c,12);let f=27;g.font=`800 ${f}px "Baloo 2",sans-serif`;while(g.measureText(lv.yol.durak).width>270)g.font=`800 ${--f}px "Baloo 2",sans-serif`;T(g,lv.yol.durak,0,-262,g.font,'#fff');
    for(const x of[-54,54]){R(g,x-16,-86,32,86,'#58636f',6);R(g,x-13,-82,26,20,'#ffd062',4);R(g,x+(x<0?16:-50),-62,34,7,'#c9d2da',3)}});put(g,s,DUR,0)}
const FX={kalp(g,p,a){g.save();g.translate(p.x,p.y);g.scale(1.1,1.1);g.globalAlpha=a;F(g,'M0 4C-14 -8 -7 -18 0 -10C7 -18 14 -8 0 4Z','#f0506a');g.restore()},z(g,p,a){g.globalAlpha=a;T(g,'z',p.x,p.y,`800 ${18+p.l*16}px "Baloo 2",sans-serif`,'#fff')},konf(g,p,a){g.globalAlpha=a;g.save();g.translate(p.x,p.y);g.rotate(p.r+p.l*7);R(g,-4,-2.5,8,5,p.c);g.restore()},kir(g,p,a){g.globalAlpha=a;g.save();g.translate(p.x,p.y);g.rotate(p.r+p.l*9);P(g,[[-6,3],[2,-6],[6,4]],p.c);g.restore()},toz(g,p,a){g.globalAlpha=a*.6;E(g,p.x,p.y-4,5+p.l*12,4+p.l*8,'#fff')},tuy(g,p,a){g.globalAlpha=a;E(g,p.x,p.y,7,2.6,p.c,p.r+p.l*4)},balik(g,p,a){g.globalAlpha=a;balik(g,p.x,p.y,.6,p.r+p.l*6)}};
function parCiz(g,ps){for(const p of ps)FX[p.t](g,p,1-p.l/p.m);g.globalAlpha=1}
function balon(g,b,x,y){const w=Math.max(...b.s.map(txW))+30;const nx=cl(x,W.cam.x-V.w/2+w/2+8,W.cam.x+V.w/2-w/2-8),ny=Math.max(y,W.cam.y-V.gy+b.s.length*22+74);speech(g,nx,ny,b.s,{tx:cl(x-nx,-w/2+14,w/2-14)})}
function ciz(t){const g=G,lv=W.lv,c=W.c,cx=W.cam.x,cy=W.cam.y;g.setTransform(V.rs,0,0,V.rs,0,0);if(UCB){g.clearRect(0,0,V.w,V.h);Uc.sokak(t)}else gokCiz(g,lv,cx,t);const sh=W.shake>0?Math.sin(t*70)*W.shake*16:0;
  g.save();g.translate(V.w/2-cx+sh,V.gy-cy);const L0=cx-V.w/2-160,R0=cx+V.w/2+160,vis=x=>x>L0&&x<R0;if(!UCB){
  g.save();g.translate(0,cy*.35);manzara(g,lv,cx,t);g.restore();
  // açıklıklarda korkuluk, ağaç, lamba
  [...lv.cells].forEach((ch,i)=>{const x=i*300;if(ch==='B'||!(x+300>L0&&x<R0))return;const s=spr('ac'+(lv.sea?1:0)+(i%2)+lv.id,300,440,0,420,g=>{if(lv.sea){R(g,0,-58,300,6,'#3b434f',3);R(g,0,-34,300,4,'#3b434f',2);for(let k=0;k<6;k++)R(g,k*50+20,-60,7,60,'#3b434f',3)}else{R(g,0,-46,300,46,mix(lv.gr[1],'#5a4a48',.3));R(g,0,-54,300,10,lt(lv.gr[0],.15),3)}
      if(i%2){L(g,[[210,0],[212,-150]],'#6a4a36',16);L(g,[[212,-110],[250,-160]],'#6a4a36',8);const gr=lv.rain?'#5d7a5e':(lv.night||0)>.8?'#2f5a58':'#5f9a52';for(const[a,b,r]of[[170,-190,46],[222,-230,56],[268,-186,44],[214,-176,48]])E(g,a,b,r,r*.86,mix(gr,'#1a3a2a',.18));for(const[a,b,r]of[[164,-198,36],[218,-242,44],[262,-196,34]])E(g,a,b,r,r*.8,gr)}else{R(g,146,-240,8,240,'#2f343d',3);L(g,[[150,-236],[176,-254],[196,-246]],'#2f343d',5);R(g,184,-248,26,16,'#ffe9b0',6);R(g,136,-10,28,10,'#2f343d',3)}});g.drawImage(s,x,-420,300,440)});
  for(const b of W.b)if(b.x+300>L0&&b.x<R0){const h=192+b.kat*122+80;put(g,spr('b'+b.i,320,h+4,10,h,g=>binaCiz(g,b,lv)),b.x,0)}
  if(vis(DUR)||vis(DUR-200)||vis(DUR+200))durak(g,lv);
  zemin(g,lv,cx);
  // çamaşır ipi ve çoraplar
  for(const k of W.ko)if(vis(k.x)){L(g,[[k.x-64,k.y-22],[k.x,k.y-14],[k.x+64,k.y-22]],'#f3ead8',2);R(g,k.x-52,k.y-19,24,34,'#e8eef4',3);R(g,k.x+30,k.y-18,20,28,'#f2c1b0',3);if(!k.u){g.save();g.translate(k.x,k.y+Math.sin(t*3+k.x)*2);F(g,'M-8 -14L6 -14L7 8L20 14Q20 24 8 23L-7 18Z',k.c);R(g,-8,-15,14,6,'#fff');g.restore()}}
  for(const p of W.pr)if(vis(p.x)){const d=PR[p.t];put(g,spr('p'+p.t,300,200,150,185,g=>d.d(g)),p.x,0);if(p.nap&&!p.u){g.globalAlpha=.5+.4*Math.sin(t*4);T(g,'z z',p.x,-d.h-22,'800 22px "Baloo 2",sans-serif','#fff');g.globalAlpha=1}}
  for(const m of W.mama)if(vis(m.x)){R(g,m.x-24,-14,48,14,'#4f86c6',[3,3,8,8]);if(!m.u){E(g,m.x,-15,20,6,'#8c5230');T(g,'Mama',m.x,-34,'800 14px "Baloo 2",sans-serif','#fff4d6')}}
  if(W.kop&&vis(W.kop.x))gKop(g,W.kop,t);
  for(const p of W.pe)if(vis(p.x)){if(p.r==='asir'){const bx=p.x+p.f*92,back=p.s==='arka';g.save();if(back){g.save();g.translate(p.x,0);g.scale(-p.f,1);g.translate(-p.x,0);kisi(g,{...p,f:1},{arm:'idle'});g.restore()}else kisi(g,p,{arm:p.s==='bak'?'hips':'idle',angry:p.s==='bak'});
        R(g,bx-34,-48,68,48,'#3a6f8f',[4,4,12,12]);R(g,bx-38,-54,76,10,'#5a93b5',4);if(!p.bos)for(let j=0;j<3-(p.al||0);j++){g.save();g.translate(bx-20+j*20,-52);YM[p.fd](g);g.restore()}
        const m=p.bos?'':p.s==='arka'?'':p.s==='don'?'?':'!';if(m){E(g,p.x,-262,17,17,m==='!'?'#e0402f':'#ffd062');T(g,m,p.x,-261,'800 24px "Baloo 2",sans-serif',m==='!'?'#fff':'#4a2412')}g.restore()}
      else{kisi(g,p,W.mg?.o===p&&W.mg.k==='sev'?{arm:'pet'}:{});if((p.r==='sev'||p.r==='poz')&&!p.done&&lv.gorev.some(g=>g[0]===p.r)){const y=-268+Math.sin(t*4+p.x)*4;if(p.r==='sev')FX.kalp(g,{x:p.x,y},1);else{R(g,p.x-15,y-10,30,20,'#2c2f3a',4);E(g,p.x,y,7,7,'#9fd6f2')}}}
      if(lv.rain&&p.r!=='asir'){g.save();g.translate(p.x+p.f*14,-250);F(g,'M-62 0Q-58 -46 0 -50Q58 -46 62 0Q46 -10 31 0Q15 -10 0 0Q-15 -10 -31 0Q-46 -10 -62 0Z',['#c8443c','#34608f','#d99a2b','#2f7d6f'][p.id%4]);L(g,[[0,0],[0,92]],'#33363d',3);g.restore()}}
  for(const k of W.kn)if(k.s<2&&vis(k.x)){g.save();g.translate(k.x,k.y);if(k.r)g.rotate(k.r);put(g,spr('k'+k.t,70,60,35,52,g=>DV[k.t](g)),0,0);g.restore()}
  if(W.oz&&!W.oz.u&&vis(W.oz.x)){glow(g,W.oz.x,W.oz.y-24,80,'#fff0a0',.6+.2*Math.sin(t*4));g.save();g.translate(W.oz.x,W.oz.y-8+Math.sin(t*3)*3);YM[W.oz.t](g);g.restore()}
  for(const f of W.fi)if(!f.u&&vis(f.x))put(g,spr('fish',70,60,35,30,g=>balik(g,0,0,.8)),f.x,f.y+Math.sin(t*3+f.x)*4);
  if(W.naz&&!W.naz.u&&vis(W.naz.x)){glow(g,W.naz.x,W.naz.y,46,'#8fd0ff',.6);nazar(g,W.naz.x,W.naz.y+Math.sin(t*2)*4,15)}
  for(const b of W.gu)if(vis(b.x))gGuv(g,b,t);if(W.rf&&vis(W.rf.x))rifki(g,W.rf.x,W.rf.y,1.15,Math.sin(t*9)*.9,{minder:1,tun:W.rf.s==='bek'||(W.rf.s==='kac'&&W.rf.t<1.4)});
  E(g,c.x,c.on?c.y+2:Math.min(0,...W.pl.filter(p=>c.x>p.x&&c.x<p.x+p.w&&p.y>=c.y).map(p=>p.y))+2,38,5,'#00000030');
  if(!(c.hurt>0&&t*20%2<1))kediCiz(g,c,{t});if(c.sw>0){g.save();g.globalAlpha=c.sw*2.4;S(g,`M${c.x+c.f*34} ${c.y-70}Q${c.x+c.f*78} ${c.y-52} ${c.x+c.f*62} ${c.y-14}`,'#fff',6);g.restore()}
  for(const s of W.terlik)if(s.d<=0){g.save();g.translate(s.x,s.y);g.rotate(s.r);R(g,-20,-7,40,13,'#3a6fa8',7);R(g,-4,-11,18,9,'#e4572e',4);g.restore()}
  if(W.mo){g.save();g.translate(W.mo.x,0);g.scale(W.mo.f,1);put(g,spr('pmotor',300,200,150,185,g=>PR.motor.d(g)),0,Math.sin(t*30));E(g,4,-120,15,15,'#e8b48c');F(g,'M-14 -122Q-14 -142 6 -142Q24 -140 22 -122Z','#d3423a');F(g,'M-14 -62Q-20 -104 4 -106Q22 -100 18 -62Z','#33485c');L(g,[[8,-96],[34,-86]],'#33485c',10);g.restore()}
  }else for(const p of W.pe)if(vis(p.x)){const y=-272+Math.sin(t*4+p.x)*4;if(p.r==='asir'){const m=p.bos||p.s==='arka'?'':p.s==='don'?'?':'!';if(m){E(g,p.x,y,18,18,m==='!'?'#e0402f':'#ffd062');T(g,m,p.x,y+1,'800 25px "Baloo 2",sans-serif',m==='!'?'#fff':'#4a2412')}}else if((p.r==='sev'||p.r==='poz')&&!p.done&&lv.gorev.some(g=>g[0]===p.r)){if(p.r==='sev')FX.kalp(g,{x:p.x,y},1);else{R(g,p.x-15,y-10,30,20,'#2c2f3a',4);E(g,p.x,y,7,7,'#9fd6f2')}g.globalAlpha=1}}
  parCiz(g,W.par);
  // gece / yağmur
  const n=lv.night||0;if(!UCB&&lv.tint[1]>0){g.save();g.globalCompositeOperation='multiply';g.globalAlpha=lv.tint[1]*1.5>1?1:lv.tint[1]*1.5;g.fillStyle=lv.tint[0];g.fillRect(cx-V.w/2-30,cy-V.gy-10,V.w+60,V.h+20);g.restore()}
  if(!UCB&&n>0){g.save();g.globalCompositeOperation='lighter';const lamp=spr('lamp',360,360,180,180,g=>glow(g,0,0,175,'#ffcf7a',.8));g.globalAlpha=n*.8;[...lv.cells].forEach((ch,i)=>{const x=i*300;if(!vis(x+150))return;if(ch==='B')put(g,lamp,x+110,-80,1.15,.8);else if(i%2===0)put(g,lamp,x+196,-236)});g.globalAlpha=1;g.restore()}
  if(lv.rain){g.strokeStyle='#dfe9f566';g.lineWidth=1.6;g.beginPath();for(let i=0;i<110;i++){const x=cx-V.w/2+((i*97.3+t*-160)%V.w+V.w)%V.w,y=cy-V.gy+((i*61.7+t*(900+i%5*60))%V.h);g.moveTo(x,y);g.lineTo(x-6,y+24)}g.stroke()}
  for(const f of W.fl){g.globalAlpha=1-f.t/1.5;g.lineWidth=5;g.strokeStyle='#2a1c2ccc';g.font='800 24px "Baloo 2",sans-serif';g.textAlign='center';g.strokeText(f.s,cl(f.x,cx-V.w/2+110,cx+V.w/2-110),f.y);T(g,f.s,cl(f.x,cx-V.w/2+110,cx+V.w/2-110),f.y,'800 24px "Baloo 2",sans-serif',f.c);g.globalAlpha=1}
  // eylem ipucu
  const a=!W.mg&&ozel();if(a&&mod==='semt'&&!(D0.ip||(D0.ip={}))[a.k]){D0.ip[a.k]=1;toast(IPUCU[a.k])}In.lbl=W.mg?'Bas!':a?a.l:'Miyav';if(a){const o=a.o,x=a.k==='asir'?o.x+o.f*92:a.k==='dur'?DUR:o.x,y=(a.k==='sev'||a.k==='poz')?-150:a.k==='dur'?-120:a.k==='uyu'?c.y-128:(o.y||0)-(a.k==='asir'?88:62);const w=txW(a.l)+34;R(g,x-w/2,y-17,w,34,a.k==='asir'&&o.s==='bak'?'#e0402f':'#2a1c2c',17);T(g,a.l,x,y+1,SF,'#ffd062')}
  if(W.mg){const m=W.mg,x=(m.o.x+c.x)/2,y=-300,r=74;g.save();g.translate(x,y);E(g,0,0,96,96,'#2a1c2cdd');g.lineCap='butt';g.lineWidth=20;g.strokeStyle='#6a5a6c';g.beginPath();g.arc(0,16,r,Math.PI*1.08,Math.PI*1.92);g.stroke();const an=v=>Math.PI*1.5+v*Math.PI*.42;g.strokeStyle='#5fc46a';g.beginPath();g.arc(0,16,r,an(Math.max(-1,m.z-m.zw)),an(Math.min(1,m.z+m.zw)));g.stroke();const q=an(m.a);L(g,[[0,16],[Math.cos(q)*(r+8),16+Math.sin(q)*(r+8)]],'#ffd062',6);E(g,0,16,9,9,'#ffd062');T(g,m.k==='sev'?'Mırla':'Poz!',0,48,'800 20px "Baloo 2",sans-serif','#fff4d6');for(let i=0;i<m.need;i++)FX.kalp(g,{x:(i-(m.need-1)/2)*26,y:74},i<m.hit?1:.25);g.globalAlpha=1;g.restore()}
  if(W.bub){const o=W.bub.o;balon(g,W.bub,o.x,o===c?c.y-118:o===W.kop?-80:o===W.rf?o.y-44:-285)}
  g.restore();
  if(W.flash>0){g.globalAlpha=Math.min(1,W.flash);g.fillStyle='#fff';g.fillRect(0,0,V.w,V.h);g.globalAlpha=1}}

const IPUCU={sev:'Mırla: iğne yeşildeyken üç kez bas',poz:'Poz ver: iğne yeşildeyken bir kez bas',asir:'Aşır: sırtı dönükken al, ünlem çıkınca kıpırdama',devir:'Devir: masadaki eşyayı patinle it',uyu:'Kestir: enerjin dolar',mama:'Mama kabı: tokluğun dolar',oz:'Büyük ödül! Hemen ye',dur:'Kart bas: iki görev bitince kapı açılır'};
