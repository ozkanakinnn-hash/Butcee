#!/usr/bin/env python3
"""Offline additional language banks plus original localized song arrangements."""
import argparse,hashlib,json,pathlib,subprocess,tempfile
import numpy as np
from scipy import signal
from scipy.io import wavfile
import generate_audio_stage4 as base
ROOT=pathlib.Path(__file__).resolve().parents[1]
LANGS={'es':'es','de':'de','pt_BR':'pt-br','fr':'fr','ar':'ar','en':'en-us'}
EVENTS=base.EVENTS
def say_locale(text,lang,variant,pitch,speed):
    with tempfile.TemporaryDirectory() as d:
        wav=pathlib.Path(d)/'voice.wav'
        subprocess.run(['espeak-ng','-v',LANGS[lang]+'+'+variant,'-p',str(pitch),'-s',str(speed),'-a','150','-w',str(wav),text],check=True,stdout=subprocess.DEVNULL)
        sr,x=wavfile.read(wav)
    x=x.astype(float)/32768
    if sr!=base.VRATE:x=signal.resample_poly(x,base.VRATE,sr)
    x=signal.sosfilt(signal.butter(2,90,fs=base.VRATE,btype='highpass',output='sos'),x)
    mask=np.flatnonzero(abs(x)>.009)
    if len(mask):x=x[max(0,mask[0]-220):min(len(x),mask[-1]+550)]
    n=min(176,len(x)//2)
    if n:x[:n]*=np.linspace(0,1,n);x[-n:]*=np.linspace(1,0,n)
    return base.normalize(x,.64)
def theme(out,lang,lyrics):
    # Eight language-specific sung/rhythmic phrases projected onto the original
    # 32-note melody, clear synthetic consonants retained. No third-party music.
    track=np.tile(base.arrangement('service'),(2,1))*.62
    for i,line in enumerate(lyrics):
        x=say_locale(line,lang,'f3',62,145)
        n=round(4.45*base.VRATE)
        x=signal.resample(x,n)
        t=np.arange(n)/base.VRATE
        pitches=np.array([base.hz(base.MELODY[(i*8+int(k/.6))%32]) for k in t])
        phase=2*np.pi*np.cumsum(pitches)/base.VRATE
        carrier=sum(np.sin(phase*k)/k for k in range(1,17))
        _,_,S=signal.stft(x,base.VRATE,nperseg=512,noverlap=384)
        _,_,C=signal.stft(carrier,base.VRATE,nperseg=512,noverlap=384)
        env=np.apply_along_axis(lambda row:np.convolve(row,np.ones(7)/7,mode='same'),0,np.abs(S))
        _,v=signal.istft(C/np.maximum(abs(C),.001)*np.sqrt(abs(C))*env,base.VRATE,nperseg=512,noverlap=384)
        y=.53*base.normalize(x,.8)+.47*base.normalize(signal.resample(v,n),.8)
        base.add(track,signal.resample_poly(y,2,1),i*4.8,.55,0)
    track=base.normalize(track,.89);track[-int(.3*base.RATE):]*=np.linspace(1,0,int(.3*base.RATE))[:,None]
    base.encode(track,base.RATE,out/f'assets/audio/music/global/{lang}.ogg')
def main():
    p=argparse.ArgumentParser();p.add_argument('--output',required=True,type=pathlib.Path);args=p.parse_args();out=args.output
    data=json.loads((ROOT/'data/global_audio_lines.json').read_text())
    cat=json.loads((ROOT/'data/customer_personas.json').read_text())
    rigs={c['id']:c['voice'] for c in json.loads((ROOT/'data/catalog.json').read_text())['customers']}
    result={'version':1,'synthetic_engine':'eSpeak NG','profiles':{}}
    for i,(pid,profile) in enumerate(cat.items()):
        result['profiles'][pid]={}
        variant,pitch,speed=base.voice_style(i,profile|{'voice_rig':rigs[pid]})
        for lang in LANGS:
            if lang=='en':continue
            clips={};parts=[];pos=0
            for j,event in enumerate(EVENTS):
                # Select a speech manner based on existing personality motion,
                # then rotate per profile for multilingual contextual variety.
                manner={'gentle':0,'bounce':1,'fidget':2,'look':3}.get(profile.get('motion'),0)
                line=data[lang][event][(manner+(i//4)%2)%4]
                x=say_locale(line,lang,variant,pitch+([2,-3,-5,8,0,2][j]),speed+([0,-10,-5,10,2,-3][j]))
                clips[event]={'text':line,'start':pos/base.VRATE,'duration':len(x)/base.VRATE}
                gap=np.zeros(round(.3*base.VRATE));parts.extend([x,gap]);pos+=len(x)+len(gap)
            path=f'assets/audio/voice/global/{lang}/{pid}.ogg'
            base.encode(np.concatenate(parts),base.VRATE,out/path)
            result['profiles'][pid][lang]={'path':'res://'+path,'clips':clips,'style':variant,'pitch':pitch,'speed':speed,'voice_rig':rigs[pid]}
    for lang in LANGS:theme(out,lang,data[lang]['song'])
    (out/'data').mkdir(parents=True,exist_ok=True)
    (out/'data/voice_global.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
    files=sorted(p for p in out.rglob('*') if p.is_file())
    (out/'sha256.txt').write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+str(p.relative_to(out))+'\n' for p in files))
    print(len(files),'generated files')
if __name__=='__main__':main()
