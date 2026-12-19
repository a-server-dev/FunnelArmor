"""Generate four double-sided wing panels and a small paired-wing controller."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

root = Path(__file__).resolve().parents[1]/"resourcepack/assets/funnel"
y,x = np.mgrid[0:256,0:256]/255
rng = np.random.default_rng(91)

def panel(side, lower, icon=False):
    w,h = ((5,2.4) if lower else (7,5)) if icon else ((12,5) if lower else (16,11))
    x0,x1 = sorted((8,8+side*w))
    y0,y1 = sorted((8,8+(-h if lower else h)))
    u,v = (0,16) if side==1 else (16,0)
    z = 8 if lower else 8.02
    return {"from":[x0,y0,z],"to":[x1,y1,z],"shade":False,"light_emission":15,
            "faces":{k:{"texture":"#"+str(lower),"uv":[a,0,b,16]}
                     for k,a,b in (("south",u,v),("north",v,u))}}

def save(key, elements):
    textures = {str(i):"funnel:item/moonlight_"+str(i) for i in range(2)}
    model = dict(ambientocclusion=False,textures=dict(textures,particle="#0"),elements=elements)
    (root/"models/item"/(key+".json")).write_text(json.dumps(model,separators=(',',':'))+'\n')
    (root/"items"/(key+".json")).write_text(json.dumps({"model":{"type":"minecraft:model","model":"funnel:item/"+key}})+'\n')

for lower in range(2):
    # Swept leading edge and scalloped trailing edge, meeting at the spine.
    v = y if lower else 1-y
    edge = (.96*x**.55 if not lower else .98*np.sin(x*2.35)**.8)
    base = edge*x**(3.5 if not lower else 6)
    t = (v-base)/np.maximum(.001,edge-base)
    ripples = t*7+.27*np.sin(x*6+t*4)
    veins = np.exp(-160*np.sin(np.pi*ripples)**2)
    rim = np.exp(-((t-.976)/.025)**2)+np.exp(-((t-.02)/.019)**2)
    phase = (x*.45+t*.67+.1*np.sin(7*x)+.18*lower)*2*np.pi
    color = .55+.45*np.cos(phase[...,None]+[0,2.094,4.189])
    sparks = rng.random(x.shape)>.986
    glow = np.clip(.63*veins+rim+sparks+.28*(1-x),0,1)
    rgb = color+(1-color)*glow[...,None]
    alpha = np.where((t>=0)&(t<=1)&(x>.001),.39+.24*np.sin(31*t+3*x)**2+.55*glow,0)
    pixels=np.dstack((rgb,alpha))
    Image.fromarray((255*np.clip(pixels,0,1)).astype('uint8')).save(root/f"textures/item/moonlight_{lower}.png")
    for side in (-1,1):
        save(f"moonlight_{lower}_{'l' if side<0 else 'r'}",[panel(side,lower)])
save("moonlight_controller",[panel(s,i,True) for s in (-1,1) for i in range(2)])
