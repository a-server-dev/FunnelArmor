"""Rebuild the rifle sprites and two-sided planes with numpy and Pillow."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

root = Path(__file__).resolve().parents[1]/'resourcepack/assets/funnel'
def grid(size):
    axis = (np.arange(size) + 0.5) * (2.0 / size) - 1
    return np.meshgrid(axis, axis)
def g(v):
    return np.exp(-v*v)

def sprite(kind):
    if kind == 'beam':
        d = np.abs(y)
        light = 1.35*g(d/.135)+.27*g(d/.24)
        alpha = .96*g(d/.26)+.46*g(d/.58)
        for i,k in enumerate([-.52,.39,.61,-.32]):
            path = k+.07*np.sin(x*4+i*2)
            line = g((y-path)/.014)*g((x-.45*np.sin(i*5))/.42)
            light += .48*line
            alpha += .8*line
        return light, alpha
    rays = g(x/.015)*g(y/.45)+g(y/.013)*g(x/.58)
    if kind == 'flare':
        rim = g((r-.44)/.018)*(.65+.35*np.cos(a*4))
        return 1.6*g(r/.14)+rays+.55*rim, g(r/.38)+1.6*rays+rim+.32*g((r-.44)/.067)
    if kind == 'ring':
        rim = g((r-.78)/.018)+.45*g((r-.695)/.009)*np.maximum(0,np.sin(a*3))
        return .68*rim, rim+.46*g((r-.76)/.09)
    rng = np.random.default_rng(302)
    spikes = np.zeros_like(x)
    for angle in rng.uniform(0,2*np.pi,36):
        u,v = r*np.cos(a-angle), r*np.sin(a-angle)
        offset = rng.uniform(.24,.76)
        spikes += g((u-offset)/rng.uniform(.05,.24))*g(v/rng.uniform(.005,.022))
    return 1.4*g(r/.19)+.84*spikes+rays, 1.3*g(r/.34)+1.65*spikes+rays

def save(path,data):
    path.write_text(json.dumps(data,separators=(',',':'))+'\n')

for kind in ['beam','flare','ring','impact']:
    x,y = grid(256 if kind == "beam" else 192)
    r,a = np.hypot(x,y),np.arctan2(y,x)
    light,alpha = sprite(kind)
    for tone, color in dict(rose=[255,26,121],green=[32,255,87],cyan=[24,175,255],mint=[8,255,186],gold=[255,170,16],blue=[9,47,255]).items():
        name = 'rifle_fx_'+tone+'_'+kind
        rgb = color+(255-np.array(color))*np.clip(light[...,None],0,1)
        opacity = alpha
        if tone == 'blue' and kind == 'beam':
            # Narrow white spine, azure inner plasma and saturated cobalt rim.
            rgb = np.array(color) + [28,87,0]*g(y/.31)[...,None]
            rgb += (255-rgb)*np.clip(light[...,None]**3*.29,0,1)
            opacity = alpha + .68*g(y/.56) + .26*g((np.abs(y)-.49)/.023)
        pixels = np.dstack([rgb,255*np.clip(opacity,0,1)])
        Image.fromarray(pixels.astype('uint8')).save(root/'textures/item'/f'{name}.png', optimize=True)
        tex = 'funnel:item/'+name
        save(root/'items'/f'{name}.json',{'model':{'type':'minecraft:model','model':tex}})
        parts = []
        for axis,faces in ([(0,['east','west']),(1,['up','down'])] if kind=='beam' else [(2,['north','south'])]):
            lo,hi = [0]*3,[16]*3
            lo[axis]=hi[axis]=8
            face = dict(texture='#0',uv=[0,0,16,16],rotation=90 if axis==1 else 0)
            parts.append(dict(shade=False,**{'from':lo},to=hi,faces=dict.fromkeys(faces,face)))
        save(root/'models/item'/f'{name}.json',dict(ambientocclusion=False,gui_light='front',
            textures={'0':tex,'particle':tex},elements=parts))
