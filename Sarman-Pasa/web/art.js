const SF='700 17px "Baloo 2", sans-serif';
const TAU=Math.PI*2;
function rng(s){return()=>{s=s+0x6D2B79F5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296}}
function hex(c){return[1,3,5].map(i=>parseInt(c.substr(i,2),16))}
function mix(a,b,t){a=hex(a);b=hex(b);return'#'+a.map((v,i)=>Math.round(v+(b[i]-v)*t).toString(16).padStart(2,'0')).join('')}
const dk=(c,t)=>mix(c,'#1a1026',t),lt=(c,t)=>mix(c,'#ffffff',t);
function rr(g,x,y,w,h,r){g.beginPath();g.roundRect(x,y,w,h,r)}
function R(g,x,y,w,h,c,r=0){g.fillStyle=c;rr(g,x,y,w,h,r);g.fill()}
function E(g,x,y,rx,ry,c,rot=0){g.fillStyle=c;g.beginPath();g.ellipse(x,y,rx,ry??rx,rot,0,TAU);g.fill()}
function P(g,pts,c){g.fillStyle=c;g.beginPath();pts.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.closePath();g.fill()}
function L(g,pts,c,w,cap='round'){g.strokeStyle=c;g.lineWidth=w;g.lineCap=cap;g.lineJoin='round';g.beginPath();pts.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.stroke()}
function S(g,d,c,w){g.strokeStyle=c;g.lineWidth=w;g.lineCap='round';g.lineJoin='round';g.stroke(new Path2D(d))}
function F(g,d,c){g.fillStyle=c;g.fill(new Path2D(d))}
function T(g,s,x,y,font,c,al='center'){g.font=font;g.fillStyle=c;g.textAlign=al;g.textBaseline='middle';g.fillText(s,x,y)}
function VG(g,y0,y1,st){const q=g.createLinearGradient(0,y0,0,y1);st.forEach(([p,c])=>q.addColorStop(p,c));return q}
function glow(g,x,y,r,c,a=1){const q=g.createRadialGradient(x,y,0,x,y,r);q.addColorStop(0,c);q.addColorStop(1,c+'00');g.save();g.globalAlpha=a;g.fillStyle=q;g.fillRect(x-r,y-r,2*r,2*r);g.restore()}

/* ---------- SARMAN PAŞA ---------- */
const K={out:'#5a2e18',a:'#f9b54c',b:'#ec9532',st:'#cf7424',cr:'#fff1d8',must:'#5e2e14',cap:'#5d6873',cap2:'#475059',pink:'#e98b86'};
function group(g,parts,ow=6){ // önce kontur, sonra dolgu
  for(const p of parts){g.strokeStyle=K.out;g.lineJoin='round';g.lineCap='round';g.lineWidth=(p.w||0)+ow;g.stroke(p.d)}
  for(const p of parts){if(p.w){g.strokeStyle=p.c;g.lineWidth=p.w;g.stroke(p.d)}else{g.fillStyle=p.c;g.fill(p.d)}}}
const D=s=>new Path2D(s);
function catHead(g,x,y,o={}){g.save();g.translate(x,y);g.rotate(o.r||0);const s=(o.s||1)*1.06;g.scale(s,s);
  const fur=VG(g,-36,34,[[0,'#ffc463'],[.55,K.a],[1,K.b]]);
  // yuvarlak kulaklar ve tombul yanaklar
  group(g,[{d:D('M-37 -8C-42 -30 -40 -52 -33 -53C-24 -53 -12 -42 -5 -30Z'),c:K.a},{d:D('M9 -30C18 -44 30 -55 38 -53C45 -50 45 -28 39 -8Z'),c:K.a},
    {d:D('M-48 8C-49 -22 -24 -37 2 -37C28 -37 50 -22 49 8C53 12 51 18 46 19C40 32 22 37 2 37C-20 37 -38 32 -45 19C-51 18 -52 12 -48 8Z'),c:fur}],5);
  F(g,'M-33 -18C-36 -32 -34 -44 -31 -45C-26 -44 -18 -37 -14 -32Z','#f7a9a0');F(g,'M18 -32C24 -39 32 -46 36 -45C39 -42 38 -28 35 -18Z','#f7a9a0');
  S(g,'M-47 7 Q-39 5 -34 8 M-46 16 Q-39 13 -34 15',K.st,4);S(g,'M48 7 Q42 5 39 8 M47 16 Q42 13 39 15',K.st,4);
  E(g,1,21,27,15,K.cr);
  // iri, parlak gözler
  const ey=(ex,ey_,rx,ry)=>{if(o.eye==='closed'){S(g,`M${ex-rx+1} ${ey_+1} Q${ex} ${ey_+11} ${ex+rx-1} ${ey_+1}`,K.out,3.8);return}
    const big=o.eye==='big';if(big){rx+=1;ry+=1.5}const lx=(o.look?.[0]||0)*2.6,ly=(o.look?.[1]||0)*3;g.save();g.beginPath();g.ellipse(ex,ey_,rx,ry,0,0,TAU);g.fillStyle='#fffdf6';g.fill();g.clip();
    E(g,ex+1+lx,ey_+1.5+ly,rx*.86,ry*.86,VG(g,ey_-ry,ey_+ry,[[0,'#3f7a34'],[1,'#b6dd62']]));E(g,ex+1+lx,ey_+1+ly,rx*(big?.68:.56),ry*(big?.72:.64),'#1c1212');
    E(g,ex+4.4+lx,ey_-4.2+ly,rx*.3,ry*.3,'#fff');E(g,ex-2.6+lx,ey_+5+ly,rx*.16,ry*.15,'#fff');E(g,ex+1+lx,ey_+ry*.95+ly,rx*.6,ry*.26,'#e9ffb255');
    if(o.eye==='half'){g.fillStyle=K.a;g.fillRect(ex-16,ey_-18,32,18-ry+4.6)}g.restore();g.strokeStyle=K.out;g.lineWidth=2.4;g.beginPath();g.ellipse(ex,ey_,rx,ry,0,0,TAU);g.stroke();
    if(o.eye!=='half')S(g,ex<0?`M${ex-rx+1} ${ey_-7} l-5 -3 M${ex-rx+3} ${ey_-10} l-4 -4`:`M${ex+rx-1} ${ey_-7} l5 -3 M${ex+rx-3} ${ey_-10} l4 -4`,K.out,2)};
  ey(-15,-1,12,14);ey(22,-1,11.4,14);
  // pembe yanaklar, minik burun, küçük pos bıyık
  E(g,-31,14,7.5,4.8,'#ff7f6e66');E(g,38,14,6.5,4.6,'#ff7f6e66');
  if(o.mouth==='open'){F(g,'M-4 25 Q4 28 12 25 Q12 37 4 37 Q-4 37 -4 25Z','#8a2a36');E(g,4,33.5,4.8,3,'#ff9a9a')}else S(g,'M-3 26.5 Q1 30.5 4 26.5 Q7 30.5 11 26.5',K.out,2.4);
  F(g,'M4 18C0 15.5 -8 16 -12 19C-16 22 -20 21 -21.5 18.5C-21.5 25 -14 27 -9 25.5C-3 25 1 23.5 4 20.5C7 23.5 11 25 17 25.5C22 27 29.5 25 29.5 18.5C28 21 24 22 20 19C16 16 8 15.5 4 18Z',K.must);
  F(g,'M-1.5 12.5 Q4 10 9.5 12.5 Q8.5 18.5 4 18.8 Q-.5 18.5 -1.5 12.5Z','#f2857f');E(g,2.4,13.4,1.8,1,'#ffd0c8');
  S(g,'M-28 22 L-52 21 M-28 27 L-50 31 M36 22 L59 20 M36 27 L57 30','#fff6e6',1.7);
  // küçük kasket, hafif yana yatık
  if(o.cap!==false){g.save();g.translate(3,-5);g.rotate(.05);g.scale(.82,.82);group(g,[{d:D('M-31 -23C-37 -46 -12 -57 12 -54C34 -51 45 -40 42 -24C22 -33 -8 -33 -31 -23Z'),c:VG(g,-56,-22,[[0,lt(K.cap,.2)],[1,K.cap]])}],5);
    S(g,'M-20 -45 Q-13 -36 -12 -30 M4 -54 Q7 -42 7 -32 M27 -48 Q26 -40 24 -30',K.cap2,2.2);E(g,8,-55,4,2.6,K.cap2);
    group(g,[{d:D('M2 -31C22 -36 44 -31 58 -19C60 -15 55 -14 50 -15C36 -22 20 -24 4 -23Z'),c:K.cap2}],4.5);g.restore()}
  g.restore()}
function nazar(g,x,y,r=7){E(g,x,y,r+1.6,r+1.6,K.out);E(g,x,y,r,r,'#1f56b8');E(g,x,y,r*.68,r*.68,'#fff');E(g,x,y,r*.44,r*.44,'#59b3e8');E(g,x,y,r*.22,r*.22,'#111')}
function leg(x0,y0,x1,y1,w,c){const mx=(x0+x1)/2,my=(y0+y1)/2;return[{d:D(`M${x0} ${y0} Q${mx} ${my} ${x1} ${y1}`),w,c}]}
function paw(g,x,y,r=9.5){g.strokeStyle=K.out;g.lineWidth=5;g.beginPath();g.ellipse(x+3,y,r+1,r*.72,0,0,TAU);g.stroke();E(g,x+3,y,r+1,r*.72,K.cr);S(g,`M${x+3} ${y-1} l0 4 M${x+8} ${y-1} l0 4`,'#c99a6c',1.6)}
function tail(g,d,w=15){group(g,[{d:D(d),w,c:K.b}]);g.save();g.setLineDash([7,13]);g.lineDashOffset=-6;g.lineCap='butt';g.lineWidth=w;g.strokeStyle=K.st;g.stroke(D(d));g.restore()}
const stripes=(g,d)=>S(g,d,K.st,6);
function cat(g,x,y,pose,o={}){g.save();g.translate(x,y);const s=o.s||1;g.scale(s*(o.flip?-1:1),s);if(o.r)g.rotate(o.r);if(o.sq)g.scale(1+o.sq,1-o.sq);
  const fur=VG(g,-90,0,[[0,K.a],[1,K.b]]);const dkf=mix(K.b,K.out,.22);
  if(pose==='walk'||pose==='run'||pose==='jump'){
    const ph=o.ph||0,wg=Math.sin((o.tw||0)*3)*7;
    const st=(bx,by,cx,A,lift,off)=>{const a=ph+off;return[bx,by,cx+A*Math.cos(a),-6-Math.max(0,Math.sin(a))*lift]};
    const Q=pose==='walk'?{fb:st(-44,-30,-44,17,9,0),ff:st(28,-30,30,17,9,Math.PI),nb:st(-32,-30,-34,17,9,Math.PI),nf:st(34,-30,34,17,9,0),tail:`M-54 -58C-78 -64 ${-88+wg*.5} -92 ${-74+wg} -114C${-68+wg} -124 ${-56+wg} -122 ${-56+wg} -112`}
      :pose==='run'?{fb:st(-42,-34,-46,34,18,.5),ff:st(30,-34,40,36,18,3.5),nb:st(-34,-32,-36,34,18,0),nf:st(34,-34,44,36,18,3),tail:`M-54 -60C-80 -66 -100 ${-78+wg} -116 ${-70+wg}C-126 ${-66+wg} -130 ${-76+wg} -124 ${-82+wg}`}
      :{fb:[-44,-32,-76,2],ff:[32,-46,72,-52],nb:[-34,-30,-58,10],nf:[36,-40,78,-32],tail:'M-54 -58C-80 -56 -96 -36 -112 -44C-122 -50 -118 -62 -110 -60'};
    tail(g,Q.tail);
    group(g,[...leg(...Q.fb,18,dkf),...leg(...Q.ff,18,dkf)]);paw(g,Q.fb[2],Q.fb[3]);paw(g,Q.ff[2],Q.ff[3]);
    const body=D('M-62 -50C-64 -82 -24 -92 8 -88C42 -86 60 -68 56 -44C52 -18 22 -11 -8 -11C-40 -11 -60 -22 -62 -50Z');
    group(g,[{d:body,c:fur},...leg(...Q.nb,20,K.b),...leg(...Q.nf,20,K.b)]);
    g.save();g.clip(body);E(g,0,-8,46,20,K.cr);stripes(g,'M-46 -84 Q-42 -66 -48 -52 M-26 -92 Q-22 -70 -28 -52 M-4 -94 Q0 -72 -6 -56 M18 -92 Q21 -76 17 -64');g.restore();
    paw(g,Q.nb[2],Q.nb[3]);paw(g,Q.nf[2],Q.nf[3]);
    S(g,'M34 -72 Q50 -58 62 -56','#c8283a',8);catHead(g,52,-90+Math.sin(ph*2)*1.6,o);nazar(g,58,-50);
  }else if(pose==='sit'){
    tail(g,o.tail||'M-34 -12C-66 -6 -84 -26 -74 -52C-70 -64 -84 -72 -88 -62');
    const body=D('M-40 -2C-60 -14 -54 -58 -28 -84C-12 -100 28 -100 36 -78C48 -50 46 -14 38 -2Z');
    group(g,[{d:body,c:fur},{d:D('M10 -52 Q12 -26 10 -8'),w:20,c:K.b},{d:D('M32 -52 Q34 -26 32 -8'),w:20,c:K.b}]);
    g.save();g.clip(body);E(g,22,-44,19,36,K.cr);stripes(g,'M-52 -58 Q-38 -58 -30 -50 M-56 -40 Q-40 -42 -32 -34 M-42 -76 Q-28 -74 -20 -66');g.restore();
    group(g,[{d:D('M-46 -4C-52 -30 -30 -44 -12 -34C2 -26 0 -6 -6 -2Z'),c:K.b}]);S(g,'M-34 -26 Q-26 -30 -18 -26',K.st,5);
    S(g,'M10 -48 L10 -12 M32 -48 L32 -12',K.b,18);paw(g,-10,-3,11);paw(g,10,-3);paw(g,33,-3);
    S(g,'M-6 -86 Q18 -74 40 -84','#c8283a',8);catHead(g,14,-116,o);nazar(g,22,-76);
  }else if(pose==='loaf'){
    tail(g,o.tail||'M-60 -10C-92 -4 -112 10 -108 36C-106 50 -94 50 -94 40');
    const body=D('M-74 -1C-90 -46 -46 -70 0 -66C46 -64 74 -40 68 -1Z');
    group(g,[{d:body,c:fur}]);g.save();g.clip(body);E(g,4,2,60,16,K.cr);stripes(g,'M-56 -62 Q-50 -44 -56 -30 M-34 -72 Q-28 -48 -34 -32 M-10 -74 Q-4 -50 -10 -36 M12 -72 Q16 -54 12 -44');g.restore();
    group(g,[{d:D('M46 -10 Q66 -8 86 -7'),w:19,c:K.b}]);paw(g,88,-7,10.5);S(g,'M10 -34 Q34 -10 60 -14','#c8283a',8);catHead(g,48,-52,o);nazar(g,20,-16);
  }else if(pose==='reach'){ // iki ayak üstünde uzanma
    tail(g,'M-22 -14C-54 -4 -76 -20 -72 -46C-70 -58 -82 -60 -84 -52');
    group(g,[...leg(-16,-24,-26,-6,20,dkf),...leg(14,-24,18,-6,20,K.b),...leg(-20,-96,-44,-140,17,dkf)]);paw(g,-28,-5,11);paw(g,18,-5,11);paw(g,-47,-144,9);
    const body=D('M-38 -40C-44 -10 34 -8 38 -38C42 -70 34 -104 8 -108C-18 -110 -34 -76 -38 -40Z');
    group(g,[{d:body,c:fur}]);g.save();g.clip(body);E(g,10,-46,24,38,K.cr);stripes(g,'M-44 -60 Q-30 -62 -22 -54 M-44 -42 Q-32 -44 -24 -38 M-34 -80 Q-24 -80 -16 -74');g.restore();
    group(g,leg(22,-92,56,-136,18,K.b));paw(g,56,-141,9.5);S(g,'M-12 -100 Q8 -92 28 -100','#c8283a',8);catHead(g,4,-128,o);nazar(g,8,-90);
  }
  g.restore()}

/* ---------- İNSANLAR (ayak tabanı 0, boy ~190) ---------- */
function person(g,x,y,p){g.save();g.translate(x,y);g.scale((p.flip?-1:1)*(p.s||1),p.s||1);
  const sk=p.skin||'#e8b48c',top=p.top||'#3f6f8f',bot=p.bot||'#39404f',W=p.fat?1.2:1;
  E(g,0,2,40,6,'#00000022');
  if(p.skirt){F(g,'M-22 -92 L22 -92 L31 -18 Q0 -10 -31 -18Z',bot);R(g,-17,-20,11,16,dk(sk,.12));R(g,6,-20,11,16,sk)}
  else{R(g,-19,-94,18,90,dk(bot,.18),5);R(g,1,-94,18,90,bot,5)}
  R(g,-22,-9,24,10,'#2b2024',[6,8,2,2]);R(g,0,-9,24,10,'#3a2b2f',[6,8,2,2]);
  const arm=(pts,c)=>{L(g,pts,c,14);const e=pts[pts.length-1];E(g,e[0],e[1],7.5,7.5,sk)};
  const A={idle:[[[-22,-140],[-27,-112],[-22,-86]],[[20,-140],[27,-112],[22,-86]]],phone:[[[-20,-140],[-6,-116],[22,-128]],[[20,-140],[34,-118],[34,-132]]],
    wave:[[[-22,-140],[-28,-112],[-22,-86]],[[20,-140],[42,-156],[46,-182]]],pet:[[[-22,-140],[-28,-112],[-20,-88]],[[20,-140],[40,-118],[52,-92]]],tray:[[[-22,-140],[-28,-112],[-22,-86]],[[20,-140],[36,-124],[48,-146]]],
    hips:[[[-22,-140],[-42,-118],[-20,-100]],[[22,-140],[42,-118],[20,-100]]],throw:[[[-22,-140],[-44,-150],[-54,-176]],[[20,-140],[38,-124],[50,-120]]]}[p.arm||'idle'];
  arm(A[0],dk(top,.22));
  F(g,`M${-24*W} -146 Q0 -158 ${24*W} -146 L${25*W} -86 Q0 -78 ${-25*W} -86Z`,top);
  if(p.stripe)for(let i=0;i<4;i++)R(g,-24*W,-138+i*14,48*W,5,p.stripe);
  if(p.apron)F(g,`M${-17*W} -134 L${17*W} -134 L${22*W} -58 Q0 -50 ${-22*W} -58Z`,p.apron);
  if(p.tie)P(g,[[-4,-150],[4,-150],[6,-112],[0,-104],[-6,-112]],p.tie);
  arm(A[1],lt(top,.05));
  if(p.arm==='phone'){R(g,24,-146,20,30,'#23232d',4);R(g,26,-143,16,23,'#9fd6f2',2)}
  R(g,-8,-162,16,16,dk(sk,.12),4);
  if(p.hair==='long')F(g,'M-26 -178C-30 -212 28 -212 27 -178L28 -142Q14 -138 12 -150L-12 -150Q-16 -138 -28 -142Z',p.hc||'#3b2417');
  E(g,1,-177,22,24,sk);E(g,-20,-175,5,7,dk(sk,.08));
  if(p.hair==='scarf'){F(g,'M-28 -176C-30 -212 30 -214 27 -178Q30 -158 18 -148Q0 -138 -26 -140Q-34 -156 -28 -176Z',p.hc||'#b5415e');E(g,6,-176,17,20,sk)}
  else if(p.hair!=='bald')F(g,'M-23 -174C-29 -208 26 -212 25 -184Q12 -194 -6 -191Q-16 -188 -16 -174Z',p.hc||'#3b2417');
  if(p.hat==='kasket'){F(g,'M-25 -186C-26 -212 22 -214 25 -190L42 -184Q42 -180 34 -181L-24 -181Z',p.hatc||'#6b5a48')}
  if(p.hat==='hasir'){E(g,1,-192,38,8,'#e6c27a');F(g,'M-20 -193C-18 -216 20 -216 22 -193Z','#e6c27a');R(g,-20,-198,42,6,'#c04848')}
  E(g,8,-179,2.4,3,'#241713');E(g,18,-179,2.2,3,'#241713');S(g,p.angry?'M3 -188 L12 -184 M23 -187 L15 -184':'M3 -187 Q8 -189 12 -187 M15 -187 Q19 -189 22 -186','#3b2417',2.4);
  S(g,'M14 -177 Q18 -171 13 -170',dk(sk,.25),2.2);
  if(p.must)F(g,'M3 -165Q13 -170 23 -165Q23 -160 13 -162Q5 -160 3 -165Z',p.mc||'#3b2417');else S(g,p.angry?'M8 -161 Q13 -165 19 -161':'M7 -164 Q13 -158 19 -164','#8d3b30',2.6);
  if(p.glasses){g.strokeStyle='#222';g.lineWidth=2;g.strokeRect(2,-185,11,10);g.strokeRect(14,-185,10,10)}
  E(g,3,-168,4,2.4,'#ff6b5a44');
  g.restore()}

/* ---------- İSTANBUL ---------- */
function dome(g,x,y,r,c){g.fillStyle=c;g.beginPath();g.ellipse(x,y,r,r*.82,0,Math.PI,TAU);g.fill();L(g,[[x,y-r*.8],[x,y-r*.8-r*.32]],c,Math.max(1.5,r*.07));}
function minaret(g,x,y,h,w,c,c2){R(g,x-w/2,y-h,w,h,c);P(g,[[x-w*.62,y-h],[x+w*.62,y-h],[x,y-h-w*3.4]],c2||c);R(g,x-w*.95,y-h*.62,w*1.9,w*.55,c);R(g,x-w*.95,y-h*.82,w*1.9,w*.55,c)}
function mosque(g,x,y,s,c,c2,o={}){g.save();g.translate(x,y);g.scale(s,s);(o.m||[-92,92]).forEach(m=>minaret(g,m,0,(o.mh||170)-(Math.abs(m)>100?22:0),7,c,c2));
  R(g,-78,-46,156,46,c);R(g,-52,-70,104,30,c);dome(g,-50,-46,24,c2);dome(g,50,-46,24,c2);dome(g,-30,-62,20,c2);dome(g,30,-62,20,c2);R(g,-34,-84,68,18,c);dome(g,0,-82,36,c2);
  for(let i=0;i<9;i++)R(g,-70+i*16,-32,7,14,dk(c,.22),[4,4,0,0]);for(let i=0;i<6;i++)R(g,-28+i*10,-80,5,8,dk(c,.22),[3,3,0,0]);g.restore()}
function galata(g,x,y,s,c,roof){g.save();g.translate(x,y);g.scale(s,s);const w=VG(g,-200,0,[[0,lt(c,.1)],[1,c]]);R(g,-30,-150,60,150,w);R(g,-36,-158,72,10,dk(c,.12),3);R(g,-28,-184,56,28,c);R(g,-34,-190,68,8,dk(c,.12),3);P(g,[[-31,-190],[31,-190],[0,-252]],roof);L(g,[[0,-252],[0,-268]],roof,3);
  g.save();g.globalAlpha=.16;R(g,8,-184,22,184,'#1a1026');g.restore();
  for(let i=0;i<5;i++)R(g,-22+i*10,-178,6,16,dk(c,.45),[3,3,0,0]);for(const [a,b] of [[-14,-128],[8,-110],[-8,-84],[10,-62],[-14,-44]])R(g,a,b,7,13,dk(c,.45),[4,4,0,0]);g.restore()}
function kizkulesi(g,x,y,s,c,roof){g.save();g.translate(x,y);g.scale(s,s);F(g,'M-70 6Q-60 -10 -40 -10L44 -10Q64 -8 74 6Z',dk(c,.35));R(g,-42,-34,84,26,c,2);P(g,[[-46,-34],[46,-34],[38,-46],[-38,-46]],roof);R(g,-13,-86,26,54,lt(c,.1));R(g,-17,-92,34,7,dk(c,.12),2);R(g,-11,-108,22,18,c);dome(g,0,-107,13,roof);L(g,[[0,-117],[0,-142]],dk(c,.4),2);P(g,[[0,-142],[16,-137],[0,-132]],'#d3323b');
  for(let i=0;i<5;i++)R(g,-34+i*16,-28,7,11,dk(c,.5),[3,3,0,0]);R(g,-4,-76,8,13,dk(c,.5),[4,4,0,0]);g.restore()}
function kopru(g,x0,x1,y,h,c,lit){const w=x1-x0,a=x0+w*.2,b=x0+w*.8,top=y-h;for(const t of[a,b]){L(g,[[t-6,y+h*.42],[t-3,top]],c,5,'butt');L(g,[[t+6,y+h*.42],[t+3,top]],c,5,'butt');for(let i=1;i<4;i++)L(g,[[t-5,top+i*h*.22],[t+5,top+i*h*.22]],c,3)}
  const cab=t=>top+(y-6-top)*(1-Math.pow(2*t-1,2));g.strokeStyle=c;g.lineWidth=3;g.beginPath();g.moveTo(x0,y);g.lineTo(a,top);for(let i=0;i<=40;i++){const t=i/40;g.lineTo(a+(b-a)*t,cab(t))}g.lineTo(x1,y);g.stroke();
  for(let i=1;i<36;i++){const t=i/36;L(g,[[a+(b-a)*t,cab(t)],[a+(b-a)*t,y]],c+'99',1.1)}R(g,x0,y-3,w,8,c);
  if(lit){for(let i=0;i<=44;i++){const t=i/44,px=a+(b-a)*t;glow(g,px,cab(t),12,lit,.75);E(g,px,cab(t),1.8,1.8,'#fff')}for(let i=0;i<30;i++)E(g,x0+w*i/29,y+4,1.7,1.7,'#ffe2a0');for(const t of[a,b])glow(g,t,top+h*.4,h*.7,lit,.35)}}
function vapur(g,x,y,s,o={}){g.save();g.translate(x,y);g.scale(s*(o.flip?-1:1),s);F(g,'M-170 -26L176 -30Q168 0 146 8L-150 8Q-166 -6 -170 -26Z','#23303f');R(g,-168,-34,344,9,'#c43a34',2);F(g,'M-164 -34L170 -34L160 -62L-150 -62Z','#fbf6ea');R(g,-136,-92,262,30,'#fbf6ea',[4,10,0,0]);R(g,-70,-116,150,24,'#fbf6ea',[4,14,0,0]);R(g,-140,-95,274,5,'#d9cdb6',2);R(g,-74,-119,160,5,'#d9cdb6',2);
  for(let i=0;i<17;i++)R(g,-146+i*17.6,-55,11,12,'#46697f',2);for(let i=0;i<14;i++)R(g,-126+i*17.6,-84,11,14,'#46697f',2);for(let i=0;i<7;i++)R(g,-60+i*18,-111,12,12,'#46697f',2);
  F(g,'M-22 -118L-16 -166L18 -166L16 -118Z','#e9b52b');R(g,-17,-168,37,12,'#22262e',2);L(g,[[62,-118],[62,-162]],'#8b7f6c',3);L(g,[[-130,-92],[-130,-140]],'#8b7f6c',3);P(g,[[-130,-140],[-104,-133],[-130,-125]],'#d3323b');
  g.restore();}
function gull(g,x,y,s,f=.6,o={}){g.save();g.translate(x,y);g.scale(s*(o.flip?-1:1),s);if(o.r)g.rotate(o.r);const u=-34*f;
  F(g,`M-6 -4Q-20 ${u*.7} -52 ${u*.75}Q-34 ${u*.2} -14 6Z`,'#aab4c2');F(g,`M-42 ${u*.72}L-58 ${u*.8}L-44 ${u*.5}Z`,'#2c3038');
  F(g,'M-34 4Q-12 -10 14 -8Q26 -12 31 -4Q28 4 18 6Q-6 14 -34 4Z','#ffffff');F(g,'M-30 3L-46 0L-44 9Z','#fff');
  F(g,`M4 -4Q0 ${u} -26 ${u*1.6}Q-22 ${u*.6} -12 4Z`,'#c5cfdb');F(g,`M-17 ${u*1.35}L-30 ${u*1.72}L-22 ${u}Z`,'#2c3038');
  F(g,'M30 -5L43 -1L30 2Z','#f2a22c');E(g,25,-5,2,2,'#1b1b22');g.restore()}
function simit(g,x,y,r,rot=0){g.save();g.translate(x,y);g.rotate(rot);g.scale(1,.86);const c=(w,cl)=>{g.strokeStyle=cl;g.lineWidth=w;g.beginPath();g.arc(0,0,r,0,TAU);g.stroke()};c(r*.78+4,'#5a2a10');c(r*.78,'#b4631f');c(r*.42,'#d08431');const q=rng(7);for(let i=0;i<34;i++){const a=q()*TAU,d=r+(q()-.5)*r*.55;E(g,Math.cos(a)*d,Math.sin(a)*d,r*.075,r*.045,'#ffe9b8',a)}g.restore()}
function balik(g,x,y,s,r=0){g.save();g.translate(x,y);g.rotate(r);g.scale(s,s);glow(g,0,0,30,'#fff2a8',.7);F(g,'M-20 0L-31 -9L-31 9Z','#4d93b8');F(g,'M-22 0Q-4 -15 20 0Q-4 15 -22 0Z','#7cc4e4');F(g,'M-22 0Q-4 -15 20 0Q0 -5 -22 0Z','#4d93b8');E(g,11,-2,2.4,2.4,'#14202c');S(g,'M4 -6Q0 0 4 6','#3f7d9e',1.8);g.restore()}
function cloud(g,x,y,s,c,a=.8){g.save();g.globalAlpha=a;for(const [dx,dy,r] of[[-46,6,22],[-20,-8,30],[14,-14,36],[46,0,26],[70,8,16]])E(g,x+dx*s,y+dy*s,r*s,r*s*.8,c);R(g,x-66*s,y+6*s,150*s,20*s,c,10*s);g.restore()}
function hills(g,x0,x1,y,h,seed,c,hc){const q=rng(seed);g.fillStyle=c;g.beginPath();g.moveTo(x0,y);for(let i=0;i<=30;i++){const t=i/30;g.lineTo(x0+(x1-x0)*t,y-h*(.45+.35*Math.sin(t*7+seed)+.2*Math.sin(t*17+seed*2)))}g.lineTo(x1,y);g.fill();
  if(hc)for(let i=0;i<(x1-x0)/9;i++){const t=q(),px=x0+(x1-x0)*t,hh=h*(.45+.35*Math.sin(t*7+seed)+.2*Math.sin(t*17+seed*2)),py=y-hh*(q()*.95),w=9+q()*12,z=9+q()*14;R(g,px,py-z*.6,w,z,hc[q()*hc.length|0]);P(g,[[px-1,py-z*.6],[px+w+1,py-z*.6],[px+w/2,py-z*.6-5]],hc[0])}}
function sea(g,x,y,w,h,st,gl,seed=3){g.fillStyle=VG(g,y,y+h,st);g.fillRect(x,y,w,h);const q=rng(seed);for(let i=0;i<w*h/900;i++){const t=q(),py=y+3+(h-6)*t*t,l=6+t*46*q();g.globalAlpha=.25+.4*q();R(g,x+q()*w,py,l,1.2+t*2.6,gl,2)}g.globalAlpha=1}
function speech(g,x,y,lines,o={}){g.font=o.font||SF;const w=Math.max(...lines.map(l=>g.measureText(l).width))+30,h=lines.length*22+20,bx=x-w*(o.a??.5);g.save();g.shadowColor='#0004';g.shadowBlur=12;g.shadowOffsetY=4;R(g,bx,y-h,w,h,o.bg||'#fffaf0',16);g.restore();P(g,[[x-9,y-2],[x+11,y-2],[x+(o.tx??-4),y+15]],o.bg||'#fffaf0');lines.forEach((l,i)=>T(g,l,bx+w/2,y-h+21+i*22,o.font||SF,o.c||'#3a2418'))}

/* Kaptan Rıfkı: kaptan şapkalı martı, gagasında Paşa'nın minderi */
function rifki(g,x,y,s,f,o={}){g.save();g.translate(x,y);g.scale(s*(o.flip?-1:1),s);
  if(o.minder){L(g,[[42,0],[46,16]],'#7a2a24',2);g.save();g.translate(50,26);g.rotate(.1);R(g,-26,-11,52,22,'#d3423a',9);for(let i=0;i<4;i++)E(g,-16+i*11,0,2.6,2.6,'#ffd98a');g.restore()}
  if(o.tun){L(g,[[-4,8],[-4,22]],'#f2a22c',3);L(g,[[8,8],[8,22]],'#f2a22c',3);F(g,'M-34 4Q-22 -14 12 -8Q28 -12 30 -2Q26 8 14 10Q-10 16 -34 4Z','#fff');F(g,'M-38 4Q-20 -12 8 -4Q-2 10 -38 4Z','#c5cfdb');F(g,'M-38 4L-50 6L-34 9Z','#2c3038');F(g,'M30 -5L43 -1L30 2Z','#f2a22c');E(g,25,-5,2,2,'#1b1b22')}else gull(g,0,0,1,f);
  F(g,'M13 -13Q11 -27 25 -26Q37 -25 35 -12Z','#22355a');R(g,12,-15,27,5,'#fff',2);E(g,27,-19,2.6,2.6,'#ffd062');g.restore()}
