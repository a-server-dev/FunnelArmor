"""Synthesize original mono weapon cues. Requires numpy, scipy and ffmpeg."""
from pathlib import Path
import json
import subprocess
import numpy as np
from scipy.signal import butter, sosfilt

root = Path(__file__).resolve().parents[1]/'resourcepack/assets/funnel'
out = root/'sounds/weapons'
out.mkdir(parents=True, exist_ok=True)
rate = 44100
events = {}
rng = np.random.default_rng(907)

def noise(lo, hi):
    filt = butter(3, [lo, hi], btype='bandpass', fs=rate, output='sos')
    signal = sosfilt(filt, rng.normal(size=len(t)))
    return signal / signal.std()

def tone(freq):
    return np.sin(np.cumsum(np.broadcast_to(freq,t.shape))*(2*np.pi/rate))

def decay(seconds):
    return np.exp(-t/seconds)

def delayed(y, seconds):
    n=int(rate*seconds)
    return np.pad(y, (n,0))[:len(t)]

def emit(name, duration, signal, echo=.064):
    global t
    t=np.arange(round(rate*duration))/rate
    y=signal()
    y=y+.19*delayed(y,echo)+.08*delayed(y,echo*1.85)
    y=np.tanh(.83*y)*np.minimum(t/.001,1)*np.clip((duration-t)/.025,0,1)
    y=sosfilt(butter(2,42,btype='highpass',fs=rate,output='sos'),y)
    y*=min(.78/np.max(abs(y)),.16/np.sqrt(np.mean(y*y)))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),
        '-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','6','-fflags','+bitexact',
        '-flags:a','+bitexact',str(out/(name+'.ogg'))],input=y.astype('<f4').tobytes(),check=True)
    events['weapons.'+name]={'sounds':['funnel:weapons/'+name]}

def hit():
    return .56*noise(1700,7200)*decay(.014)+tone(68+153*decay(.024))*decay(.085)

def beam(start, end, glide, sustain):
    f=end+(start-end)*decay(glide)
    plasma=tone(f+55*tone(41)*decay(.11))
    return (.68*hit()+(.53*plasma+.28*tone(f*1.48)+.27*tone(f*.504)
            +.18*noise(430,3100))*decay(sustain)+.16*tone(2*f)*decay(.045))

def cannon():
    throat=noise(75,370)+.34*noise(470,2300)
    roar=(throat*.65+tone(65+36*decay(.3))*.58)*decay(.46)
    return hit()+.82*beam(1220,115,.105,.33)+roar+.43*delayed(roar,.072)

def mechanical():
    return (hit()+.95*noise(130,950)*decay(.032)+.3*noise(1600,5600)*decay(.025)
            +delayed((.35*tone(1340)+.45*noise(700,4200))*decay(.009),.042))

def rocket():
    wash=noise(100,850)+.25*noise(950,5900)
    return (.76*hit()+(.58*wash+.22*tone(160+800*t))*decay(.21)*(1-decay(.022)))

emit('rifle',.52,lambda:beam(1860,255,.061,.12))
emit('bit',.25,lambda:beam(2380,630,.032,.055),.033)
emit('gn',.57,lambda:beam(2090,385,.048,.115)+.24*tone(1170+380*t)*decay(.16))
emit('sniper',.83,lambda:hit()+beam(2770,178,.073,.19)+.53*delayed(mechanical(),.143))
emit('burst',.92,lambda:beam(1590,175,.086,.24)+.66*delayed(beam(1930,250,.08,.18),.04))
emit('cannon',1.38,cannon,.114)
emit('satellite',1.94,lambda:cannon()+.52*delayed(cannon(),.052)+.44*tone(183+13*tone(8))*decay(.59),.15)
emit('gatling',.16,mechanical,.025)
emit('missile',.78,rocket)
emit('bazooka',1.21,lambda:rocket()+1.23*noise(65,320)*decay(.27)+.8*delayed(mechanical(),.09))
emit('charge',.69,lambda:(tone(190+1620*t*t)+.4*tone(385+3250*t*t)+.18*noise(440,2300))*np.sin(t*np.pi/.69)**2)
def magnum():
    # Short capacitor snap, descending resonant discharge, then the distant report.
    f=115+1420*decay(.079)+73*tone(24)*decay(.18)
    crack=(noise(1800,8300)*.52+tone(730+13300*t))*decay(.027)
    body=(.78*tone(f)+.36*tone(f*1.53)+.46*noise(150,1050))*decay(.23)
    tail=(.58*noise(65,390)+.44*tone(50+82*decay(.11)))*decay(.42)
    return crack+delayed(hit()+body+tail,.034)+.33*delayed(body,.178)+.23*delayed(mechanical(),.42)

emit('magnum',1.56,magnum,.122)
(root/'sounds.json').write_text(json.dumps(events,indent=2)+'\n')
