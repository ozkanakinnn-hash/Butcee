#!/usr/bin/env python3
"""Deterministic original arrangements, synthetic bilingual dialogue and theme song.
Requires numpy, scipy, espeak-ng and ffmpeg; no network or external audio assets.
"""
import argparse, json, pathlib, subprocess, tempfile, hashlib
import numpy as np
from scipy import signal
from scipy.io import wavfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
RATE = 44100
VRATE = 22050
BEAT = .6
MELODY = [72,76,79,76,74,77,81,79,72,76,79,76,74,72,69,71,72,76,79,84,83,79,77,74,76,79,81,77,74,71,72,72]
ROOTS = [48,48,48,48,50,50,55,55,48,48,48,48,53,53,55,55,57,57,57,57,55,55,55,55,53,53,53,53,55,55,48,48]
EVENTS = ['greeting','wait','wrong','happy','leave','return']
RNG = np.random.default_rng(80519)
def hz(n): return 440*2**((n-69)/12)
def time(n): return np.arange(int(n*RATE))/RATE
def env(t,a,d): return np.minimum(t/a,1)*np.exp(-t/d)*np.minimum((t[-1]-t)/.018,1)
def tone(note,dur,kind):
    t=time(dur); p=2*np.pi*hz(note)*t
    if kind=='pluck':
        return (.66*np.sin(p)+.19*np.sin(2*p)*np.exp(-3*t)+.12*np.sin(3*p)*np.exp(-9*t)+.08*np.sin(4*p)*np.exp(-15*t))*env(t,.008,.26)
    if kind=='bass':
        return (.8*np.sin(p)+.17*np.sin(2*p))*env(t,.02,.38)
    if kind=='pad':
        return (.60*np.sin(p)+.23*np.sin(p*1.003)+.12*np.sin(2*p))*np.minimum(t/.12,1)*np.minimum((t[-1]-t)/.15,1)
    return (.7*np.sin(p+.13*np.sin(p*2))+ .20*np.sin(p*2))*env(t,.017,.32)
def add(buf, v, sec, amp=1, pan=0):
    idx=round(sec*RATE); n=len(v); indices=(np.arange(n)+idx)%len(buf)
    buf[indices,0]+=v*amp*np.sqrt((1-pan)/2)
    buf[indices,1]+=v*amp*np.sqrt((1+pan)/2)
def normalize(x,peak=.9):
    return x*peak/max(float(np.max(np.abs(x))),1e-8)
def arrangement(mode):
    y=np.zeros((round(len(MELODY)*BEAT*RATE),2))
    for i,(m,r) in enumerate(zip(MELODY,ROOTS)):
        start=i*BEAT
        add(y,tone(m,.57,'pluck'),start,{'menu':.30,'service':.22,'rush':.20}[mode],-.27)
        if i%4==2:add(y,tone(m-12,.46,'key'),start+.13,.08,.35)
        add(y,tone(r-12,.56,'bass'),start,.22 if mode=='rush' else .17,-.05)
        if i%2==0:
            triad=[0,3 if r%12 in [2,9] else 4,7]
            for j,n in enumerate(triad):
                add(y,tone(r+n+12,1.12,'pad'),start,.055,(-.5+j*.5))
                add(y,tone(r+n+12,.34,'pluck'),start+.08*j,.057,.4)
        if mode!='menu':
            t=time(.16)
            kick=np.sin(2*np.pi*(52*t+3*(1-np.exp(-40*t))))*env(t,.004,.041)
            if i%2==0 or mode=='rush':add(y,kick,start,.145 if mode=='rush' else .10)
            if i%2:
                noise=RNG.normal(0,1,len(t)); noise=signal.sosfilt(signal.butter(2,[1100,7900],fs=RATE,btype='bandpass',output='sos'),noise)
                add(y,noise*env(t,.002,.025),start,.087,.14)
            for ofs in ([0,.3] if mode=='service' else [0,.15,.3,.45]):
                t2=time(.065); n=RNG.normal(0,1,len(t2));n=signal.sosfilt(signal.butter(2,5600,fs=RATE,btype='highpass',output='sos'),n)
                add(y,n*env(t2,.002,.014),start+ofs,.038,.42 if ofs>.1 else -.37)
    dry=y.copy()
    for delay,gain in [(.079,.11),(.147,.065),(.211,.035)]:
        y+=np.roll(dry[:,::-1],round(delay*RATE),axis=0)*gain
    # Fixed RMS relationship, preserve peak headroom across all loop layers.
    y=normalize(y,.76)
    return y
def encode(y,rate,path):
    path.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory() as d:
        wav=pathlib.Path(d)/'in.wav';wavfile.write(wav,rate,np.int16(np.clip(y,-1,1)*32767))
        opts=['-c:a','libvorbis','-q:a','4'] if path.suffix=='.ogg' else ['-c:a','libmp3lame','-b:a','160k']
        subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(wav),*opts,str(path)],check=True)
def say(line, lang, variant, pitch, speed):
    with tempfile.TemporaryDirectory() as d:
        wav=pathlib.Path(d)/'voice.wav'
        subprocess.run(['espeak-ng','-v',('tr' if lang=='tr' else 'en-us')+'+'+variant,'-p',str(pitch),'-s',str(speed),'-a','150','-w',str(wav),line],check=True,stdout=subprocess.DEVNULL)
        sr,x=wavfile.read(wav)
    x=x.astype(float)/32768
    if sr!=VRATE:x=signal.resample_poly(x,VRATE,sr)
    x=signal.sosfilt(signal.butter(2,90,fs=VRATE,btype='highpass',output='sos'),x)
    mask=np.flatnonzero(np.abs(x)>.009)
    if len(mask):x=x[max(0,mask[0]-220):min(len(x),mask[-1]+550)]
    n=min(176,len(x)//2);x[:n]*=np.linspace(0,1,n);x[-n:]*=np.linspace(1,0,n)
    return normalize(x,.64)
def voice_style(i,profile):
    rig=profile['voice_rig']
    female=rig.endswith('_f')
    style=('f' if female else 'm')+str(1+i%4)
    pitch=(63 if female else 43)+(i%5-2)*4+(-7 if 'elder' in rig else 6 if 'young' in rig else 0)
    speed={'fidget':185,'bounce':177,'gentle':142,'look':157}.get(profile.get('motion'),165)+(i%3-1)*5
    return style,pitch,speed
def voice_banks(out):
    catalog=json.loads((ROOT/'data/customer_personas.json').read_text())
    voices={p['id']:p['voice'] for p in json.loads((ROOT/'data/catalog.json').read_text())['customers']}
    result={'version':1,'synthetic_engine':'eSpeak NG','profiles':{}}
    for i,(pid,p) in enumerate(catalog.items()):
        style,pitch,speed=voice_style(i,p | {'voice_rig':voices[pid]})
        result['profiles'][pid]={}
        for lang in ['tr','en']:
            clips={}; parts=[]; pos=0
            for event in EVENTS:
                line=p['lines'][event][lang]
                es={'greeting':0,'return':-3,'wait':-10,'wrong':-5,'happy':10,'leave':2}[event]
                ep={'greeting':2,'return':2,'wait':-3,'wrong':-5,'happy':8,'leave':0}[event]
                x=say(line,lang,style,pitch+ep,speed+es)
                clips[event]={'start':pos/VRATE,'duration':len(x)/VRATE,'text':line}
                gap=np.zeros(round(.30*VRATE));parts += [x,gap];pos+=len(x)+len(gap)
            path=f'assets/audio/voice/stage4/{lang}/{pid}.ogg'
            encode(np.concatenate(parts),VRATE,out/path)
            result['profiles'][pid][lang]={'path':'res://'+path,'clips':clips,'style':style,'pitch':pitch,'speed':speed,'voice_rig':voices[pid]}
    (out/'data').mkdir(parents=True,exist_ok=True)
    (out/'data/voice_stage4.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
def sing_word(word,note):
    # Articulate Turkish syllables with a harmonically tuned carrier; retain
    # consonants from the synthetic voice rather than hiding them in a pad.
    x=say(word,'tr','f3',65,165)
    x=signal.resample(x,round(.48*VRATE))
    t=np.arange(len(x))/VRATE;f=hz(note)
    carrier=sum(np.sin(2*np.pi*f*k*t)/k for k in range(1,20))
    freqs,_,S=signal.stft(x,VRATE,nperseg=512,noverlap=384)
    _,_,C=signal.stft(carrier,VRATE,nperseg=512,noverlap=384)
    # Smoothed speech spectral envelope and harmonic carrier.
    envelope=np.abs(S)
    kernel=np.ones(7)/7
    envelope=np.apply_along_axis(lambda row:np.convolve(row,kernel,mode='same'),0,envelope)
    V=C/np.maximum(np.abs(C),.001)*np.sqrt(np.abs(C))*envelope
    _,v=signal.istft(V,VRATE,nperseg=512,noverlap=384)
    v=signal.resample(v,len(x))
    mixed=.43*normalize(x,.8)+.57*normalize(v,.8)
    return signal.resample_poly(mixed,2,1)
def song(out,base):
    syllables=[
        'Va','fıl','Us','ta','sı','tat','lı','mo','la','Çi','lek','muz','çi','ko','la','ta',
        'Çırp','pi','şir','süs','le','pay','laş','İs','tan','bul','da','ne','şe','var','','',
        'Sa','bah','dü','kân','a','çı','lır','Mi','s','ko','ku','lar','ya','yı','lır','',
        'El','e','me','ği','bir','gü','lüş','Ta','dın','dan','kal','sın','ha','tı','ra','']
    y=np.tile(base,(2,1))*.67
    for i,word in enumerate(syllables):
        if not word:continue
        add(y,sing_word(word,MELODY[i%32]),i*BEAT,.57,0)
    y=normalize(y,.89)
    y[-round(.3*RATE):]*=np.linspace(1,0,round(.3*RATE))[:,None]
    encode(y,RATE,out/'assets/audio/music/theme_song.ogg')
    encode(y,RATE,out/'deliverables/Waffle-Ustasi-Tema-Sarkisi.mp3')
    social=y[:round(12*RATE)].copy();social[-round(.45*RATE):]*=np.linspace(1,0,round(.45*RATE))[:,None]
    encode(social,RATE,out/'deliverables/Waffle-Ustasi-12-Saniye.mp3')
def main():
    p=argparse.ArgumentParser();p.add_argument('--output',type=pathlib.Path,required=True);args=p.parse_args()
    out=args.output.resolve();out.mkdir(parents=True,exist_ok=True)
    for mode in ['menu','service','rush']:
        track=arrangement(mode);encode(track,RATE,out/f'assets/audio/music/{mode}.ogg')
        if mode=='service':base=track
    voice_banks(out);song(out,base)
    files=sorted(x for x in out.rglob('*') if x.is_file())
    (out/'sha256.txt').write_text(''.join(hashlib.sha256(x.read_bytes()).hexdigest()+'  '+str(x.relative_to(out))+'\n' for x in files))
    print(f'{len(files)} audio/index files, {sum(x.stat().st_size for x in files):,} bytes')
if __name__=='__main__':main()
