"""Regenerate only Twin Buster geometry. Keep existing hand poses and palette."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]/'resourcepack/assets/funnel/models/item'
graphite, steel, silver, teal, gold, cavity, lens, red = range(8)

def box(x, y, z, w, h, depth, color, pitch=0):
    u = color*2+.75
    face = dict(texture='#0',uv=[u,6,u+.5,10])
    part = {'from':[round(a-b/2,4) for a,b in zip((x,y,z),(w,h,depth))],
            'to':[round(a+b/2,4) for a,b in zip((x,y,z),(w,h,depth))],
            'faces':dict.fromkeys('east west up down north south'.split(),face)}
    if pitch:
        part['rotation']=dict(axis='x',angle=pitch,origin=[x,y,z])
    parts.append(part)

def half(x, outer):
    def b(y,z,w,h,d,c,p=0):
        box(x,y,z,w,h,d,c,p)

    # Stock, grip, trigger and lower guard. Grip center stays at Z=6.7.
    b(8.66,4.4,2.12,1.85,7.2,graphite)
    b(8.65,1.22,2.52,2.24,.98,cavity)
    b(9.61,4.6,1.83,.42,6.1,steel)
    b(9.88,4.9,.54,.15,4.3,silver)
    b(5.86,6.7,1.16,3.94,1.46,cavity,22.5)
    b(4.03,5.97,1.57,.62,1.96,graphite)
    b(6.35,8.2,.42,1.1,.4,steel,-22.5)
    b(5.47,8.46,.59,.3,2.86,steel)
    b(6.24,9.81,.59,1.8,.32,steel,22.5)

    # Sloping receiver, recessed top optic and raised twin sight guards.
    b(9.06,11.7,2.87,3.18,10.4,graphite)
    b(10.28,6.68,2.78,1.02,3.56,steel,-22.5)
    b(11.01,11.91,2.8,.86,7.5,steel)
    b(11.48,11.62,1.64,.2,5.22,cavity)
    b(11.62,10.69,1.1,.14,1.96,teal)
    b(11.72,10.62,.76,.09,1.49,lens)
    b(11.61,13.3,.72,.1,1.34,graphite)
    b(11.2,16.93,2.69,.73,3.5,steel,22.5)
    b(9.14,18.16,2.42,2.75,4.8,steel)
    b(10.54,19.22,1.62,.4,3.37,graphite)
    b(7.58,14.4,2.45,.72,7.67,cavity)
    b(7.61,18.8,1.96,.69,2.47,graphite,-22.5)
    for side in (-1,1):
        def plate(dx,y,z,w,h,d,c,p=0):
            box(x+side*dx,y,z,w,h,d,c,p)
        plate(1.16,11.52,11.85,.37,.46,6.19,graphite)
        plate(1.16,11.78,11.98,.15,.07,5.4,silver)
        plate(1.49,9.31,11.88,.42,2.75,7.98,steel)
        plate(1.71,9.38,11.47,.12,1.54,6.1,cavity)
        plate(1.79,9.89,11.28,.09,.14,5.31,silver)
        if side == outer:
            plate(1.81,9.21,9.74,.16,.66,1.77,teal)
            plate(1.91,9.21,9.74,.07,.33,1.28,lens)
            for z in (11.43,12.14,12.85,13.56):
                plate(1.82,9.19,z,.18,.87,.31,graphite,22.5)
        plate(1.46,10.09,16.96,.47,.86,3.78,graphite,22.5)
        plate(1.29,9.21,18.56,.23,.25,3.46,gold)
        plate(1.21,8.51,5.01,.38,.29,4.61,steel)
        plate(1.16,8.07,15.28,.68,.63,5.56,graphite)

    # Long split shroud with a dark bore and a bright inset emitter.
    b(9.15,25.16,1.47,1.29,10.38,cavity)
    for sign in (-1,1):
        b(9.15+sign*.96,24.9,2.02,.57,9.75,graphite)
        b(9.15+sign*1.29,23.68,1.19,.16,6.04,steel)
        b(9.15+sign*1.08,30.2,2.42,.63,2.15,steel)
        b(9.15+sign*.79,31.2,1.88,.16,.37,silver)
        box(x+sign*.88,9.15,25.23,.37,1.31,8.92,steel)
        box(x+sign*1.08,9.15,25.32,.08,.29,7.04,cavity)
        box(x+sign*1.09,9.15,30.27,.32,1.56,2.12,graphite)
        for z in (21.23,27.52):
            box(x+sign*1.08,9.15,z,.26,1.41,.45,graphite)
    b(9.15,30.43,1.84,1.51,.21,cavity)
    b(9.15,30.56,1.28,.92,.11,teal)
    b(9.15,30.64,.86,.5,.07,lens)

for variant,gap in [('dual_left',0),('dual_right',0),('dual',4.165),('combined',1.96)]:
    parts=[]
    if gap:
        for side in (-1,1):
            half(round(8+side*gap,4),side)
    else:
        half(8,-1 if variant=='dual_left' else 1)
    if variant=='combined':
        box(8,9.26,12,1.26,2.9,8.96,cavity)
        for z in (8.86,14.85):
            box(8,10.91,z,1.28,.94,1.36,graphite)
            box(8,11.41,z,.61,.12,.83,gold)
        box(8,9.18,19.76,1.74,1.67,1.45,graphite)
        box(8,9.18,28.02,2.12,.8,.78,steel)
    file=root/f'twin_buster_rifle_{variant}.json'
    model=json.loads(file.read_text())
    model['elements']=parts
    file.write_text(json.dumps(model,separators=(',',':'))+'\n')
    print(variant,len(parts))
