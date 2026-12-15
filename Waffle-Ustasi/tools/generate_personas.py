#!/usr/bin/env python3
"""Build six original Turkish synthetic character voice banks with eSpeak NG + ffmpeg.
The synthesis engine is not bundled in the game. All phrases are authored here.
"""
import argparse,json,os,subprocess,tempfile,wave
from pathlib import Path
P={
 'young_m':('tr+Diogo',176,65,['Bol çikolatalı olsun usta!','Harika olmuş!','Çok bekledim usta!','Başka zaman gelirim.','Bu benim siparişim değil.','Biraz acelem var.','Ödemeyi sonra yapayım.']),
 'young_f':('tr+Annie',183,68,['Çilekli bir waffle lütfen!','Çok güzel görünüyor!','Siparişim hazır mı?','Görüşürüz!','Ben başka bir şey istemiştim.','Hemen alabilir miyim?','Şimdi ödeyemeyeceğim.']),
 'adult_m':('tr+Denis',155,43,['Bir waffle alabilir miyim?','Eline sağlık usta.','Biraz hızlanalım lütfen.','Kolay gelsin.','Siparişim farklıydı.','İşim var, çabuk olsun.','Şu an ödeyemiyorum.']),
 'adult_f':('tr+Andrea',153,58,['Merhaba, bir waffle lütfen.','Ellerinize sağlık!','Biraz bekledim, hazır mı?','İyi günler.','Sanırım sipariş karıştı.','Çabuk olursa sevinirim.','Ödemeyi yapamadım.']),
 'elder_m':('tr+m3',117,36,['Evladım bir waffle alayım.','Allah bereket versin.','Biraz gecikti evladım.','Sağlıcakla kal.','Ben bunu istememiştim.','Çabucak olsun evladım.','Üzerimde para yok.']),
 'elder_f':('tr+aunty',119,52,['Yavrum bir waffle hazırla.','Ellerine sağlık yavrum!','Bekledim yavrum, hazır mı?','Hoşça kal yavrum.','Siparişim böyle değildi.','Biraz erken hazırlayabilir misin?','Bugün ödeyemiyorum.']),
}
C=['regular','happy','impatient','leave','wrong','hurry','payment']
parser=argparse.ArgumentParser();parser.add_argument('--espeak',default='espeak-ng');parser.add_argument('--data-path');a=parser.parse_args()
root=Path(__file__).resolve().parents[1]
out=root/'assets/audio/voice/personas';out.mkdir(parents=True,exist_ok=True)
index={}
with tempfile.TemporaryDirectory() as tmp:
 for profile,(voice,speed,pitch,lines) in P.items():
  clips={};frames=bytearray();sample_rate=22050
  for cat,line in zip(C,lines):
   wav=Path(tmp)/'phrase.wav'
   command=[a.espeak]+(['--path='+a.data_path] if a.data_path else [])+['-v',voice,'-s',str(speed),'-p',str(pitch),'-w',str(wav),line]
   subprocess.run(command,check=True,stdout=subprocess.DEVNULL)
   with wave.open(str(wav),'rb') as w:
    assert w.getframerate()==sample_rate and w.getnchannels()==1 and w.getsampwidth()==2
    frame=w.readframes(w.getnframes())
   start=len(frames)/2/sample_rate
   duration=len(frame)/2/sample_rate
   clips[cat]={'start':round(start,4),'duration':round(duration,4),'tr':line}
   frames.extend(frame);frames.extend(b'\x00\x00'*int(sample_rate*0.35))
  bank=Path(tmp)/'bank.wav'
  with wave.open(str(bank),'wb') as w:
   w.setnchannels(1);w.setsampwidth(2);w.setframerate(sample_rate);w.writeframes(frames)
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(bank),'-af','highpass=f=90,alimiter=limit=0.88','-c:a','libvorbis','-q:a','4',str(out/(profile+'.ogg'))],check=True)
  index[profile]={'voice':voice,'speed':speed,'pitch':pitch,'clips':clips}
(root/'data/voice_personas.json').write_text(json.dumps(index,ensure_ascii=False,indent=2)+'\n')
