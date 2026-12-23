import cv2, numpy as np, json, sys
from PIL import Image
src=sys.argv[1]; out=sys.argv[2]
tt={'ASURE':195,'BERAT':193,'CUMA':192,'HICRI_YILBASI':197,'KADIR':193,'KURBAN_BAYRAMI':214,'MEVLID':201,'MIRAC':206,'RAMAZAN':181,'RAMAZAN_BAYRAMI':211}
excl={'ASURE':[(0,.77,.34,1)],'CUMA':[(0,.84,.62,1)],'RAMAZAN':[(.08,.30,.33,.42)],'MEVLID':[(0,.88,.3,1)],'KURBAN_BAYRAMI':[],}
im=cv2.imread(src)
xs=[(5,309),(320,613),(622,915),(925,1220),(1227,1531)]; ys=[(5,478),(489,961)]
names=['ASURE','BERAT','CUMA','HICRI_YILBASI','KADIR','KURBAN_BAYRAMI','MEVLID','MIRAC','RAMAZAN','RAMAZAN_BAYRAMI']
zones={}
i=0
for y0,y1 in ys:
  for x0,x1 in xs:
    n=names[i]; i+=1
    c=im[y0:y1,x0:x1].copy(); H,W=c.shape[:2]
    top=tt[n]-8; bot=H-46
    med=cv2.medianBlur(c,21)
    diff=np.abs(c.astype(int)-med.astype(int)).max(2)
    lum=c.max(2)
    m=((diff>22)|(lum>150)).astype(np.uint8)*255
    box=np.zeros_like(m); box[top:bot,int(W*.06):int(W*.94)]=1
    for (a,b,cc,d) in excl.get(n,[]): box[int(b*H):int(d*H),int(a*W):int(cc*W)]=0
    m=m*box
    m=cv2.dilate(m,np.ones((5,5),np.uint8),iterations=2)
    fixed=cv2.inpaint(c,m,7,cv2.INPAINT_TELEA)
    # zone smoothing for clean gradient
    x0b,x1b=int(W*.06),int(W*.94)
    t2=max(0,top-24)
    reg=fixed[t2:bot,x0b:x1b].astype(np.float32)
    bl=cv2.GaussianBlur(reg,(0,0),10)
    bx=np.zeros((H,W),np.float32); bx[top:bot,x0b+6:x1b-6]=1
    for (a1,b1,c1,d1) in excl.get(n,[]): bx[int(b1*H):int(d1*H),int(a1*W):int(c1*W)]=0
    fm=cv2.GaussianBlur(bx,(0,0),7)
    fm=np.maximum(fm,bx*(box>0))[t2:bot,x0b:x1b]
    keep=np.ones_like(fm)
    for (a1,b1,c1,d1) in excl.get(n,[]):
      yy0=max(int(b1*H)-t2,0); yy1=max(int(d1*H)-t2,0); xx0=max(int(a1*W)-x0b,0); xx1=max(int(c1*W)-x0b,0)
      keep[yy0:yy1,xx0:xx1]=0
    fm=(fm*keep)[...,None]
    fixed[t2:bot,x0b:x1b]=(reg*(1-fm)+bl*fm).clip(0,255).astype(np.uint8)
    # upscale to 1080 width
    s=1080/W
    up=cv2.resize(fixed,(1080,int(round(H*s))),interpolation=cv2.INTER_LANCZOS4)
    T=int(top*s); B=int(bot*s); Hs=up.shape[0]
    extra=1920-Hs
    mid=cv2.resize(up[T:B],(1080,(B-T)+extra),interpolation=cv2.INTER_CUBIC)
    full=np.vstack([up[:T],mid,up[B:]])
    g=cv2.GaussianBlur(full,(0,0),1.2); full=cv2.addWeighted(full,1.5,g,-0.5,0)
    Image.fromarray(cv2.cvtColor(full,cv2.COLOR_BGR2RGB)).save(f'{out}/card_bg_{n.lower()}.webp',quality=82,method=6)
    zones[n]=(round(T/2), round((B+extra)/2))
print(json.dumps(zones))
