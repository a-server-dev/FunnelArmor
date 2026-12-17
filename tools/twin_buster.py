"""Regenerate only Twin Buster geometry. Keep existing hand poses and palette."""
import json
from PIL import Image
from pathlib import Path

root = Path(__file__).resolve().parents[1]/'resourcepack/assets/funnel/models/item'
navy, steel, silver, blue, gold, cavity, white, red = range(8)
palette = Image.new('RGB',(64,16))
for i,c in enumerate(['#243961','#59677e','#9baec6','#38548a','#ffca55','#192131','#d7e3f1','#ce3526']):
    palette.paste(c,(8*i,0,8*i+8,16))
palette.save(root.parents[1]/'textures/item/twin_buster_rifle.png')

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

    # Long beveled rear housing, grip and undercut behind the receiver.
    b(8.95,3.48,1.86,1.72,7.98,steel)
    b(8.94,-.44,1.78,1.25,1.25,steel,45)
    b(9.89,1.82,1.66,.39,4.14,silver)
    b(9.69,4.25,1.67,.4,1.25,silver,22.5)
    b(8.05,3.74,1.42,.24,7.68,cavity)
    b(6.69,6.65,1.12,3.15,1.04,cavity,22.5)
    b(6.13,6.42,1.2,1.92,.94,steel,22.5)
    b(5.14,6.03,1.28,.32,1.13,silver,-22.5)
    b(8.62,9.29,1.92,1.79,4.22,cavity)
    b(8.04,8.91,1.83,.92,1.8,steel,45)
    b(9.51,9.18,2.07,1.31,5.62,silver)
    b(10.33,8.6,1.59,.44,3.46,steel)
    b(10.48,10.76,1.94,.69,1.87,silver)

    # Stepped blue upper module and ribbed power conduit.
    b(9.11,12.03,2.42,1.94,4.61,navy)
    b(10.82,13.35,1.98,1.85,2.67,blue)
    b(11.34,12.09,1.94,.84,1.15,blue,-45)
    b(10.71,11.73,1.74,.82,1.23,navy)
    b(10.92,14.93,1.67,1.42,.54,steel)
    b(10.91,15.24,1.39,1.17,.15,cavity)
    for i in range(15):
        t=i/14
        b(10.84+3.7*t-2.64*t*t,9.92+2.48*t,.51,.44,.24,
          red if i%2==0 else gold,-45 if i<5 else -22.5 if i<11 else 0)

    # Lower floating jaw and exposed mechanical hinge.
    b(7.58,13.54,1.94,1.71,1.03,cavity)
    b(6.95,13.63,2.05,1.58,.85,blue)
    b(6.32,11.72,2.02,.68,4.61,navy)
    b(5.91,10.91,1.88,.79,1.76,navy)
    b(6.04,9.97,1.85,.84,1.07,navy,-45)
    b(7.18,12.22,1.61,1.16,2.29,steel)
    b(7.35,10.92,1.58,.56,1.39,steel,-22.5)
    for side in (-1,1):
        def plate(dx,y,z,w,h,d,c,p=0):
            box(x+side*dx,y,z,w,h,d,c,p)
        plate(.99,9.05,2.19,.13,.83,3.18,steel)
        plate(1.09,9.05,.64,.16,.64,.64,silver,45)
        plate(1.2,9.05,.64,.1,.42,.42,steel)
        plate(1.13,9.41,7.47,.34,.94,5.54,steel)
        plate(1.16,9.91,7.68,.19,.09,5.19,silver)
        plate(1.28,9.08,11.99,.38,1.79,4.74,blue)
        plate(1.31,8.71,9.36,.36,.64,1.82,navy)
        plate(1.04,10.43,12.44,.36,.33,2.92,silver)
        plate(1.5,9.18,13.69,.12,.42,.42,navy,45)
        plate(1.04,7.96,13.45,.2,.57,.57,silver,45)
        plate(1.07,6.02,11.01,.18,.62,.62,blue,45)
        for i in range(4):
            plate(1.5,8.79,11.54+.43*i,.09,.87,.16,white,22.5)
            plate(.85,7.18,11.55+.43*i,.13,.82,.14,silver,-22.5)
        if side==outer:
            plate(1.55,9.57,10.21,.18,.98,.52,navy,22.5)

    # Continuous silver spine, segmented lower rail, narrow barrel and red tab.
    b(9.31,20.18,1.68,1.18,12.27,silver)
    b(9.98,20.12,1.24,.19,12.31,steel)
    b(10.1,20.11,.52,.08,11.96,white)
    b(8.53,18.71,1.4,.44,9.41,navy)
    b(8.54,24.64,1.18,.32,2.35,blue)
    for z in (15.33,19.64,25.92):
        b(9.34,z,1.76,1.32,.14,steel)
    b(10.25,18.95,1.02,.41,1.55,silver)
    for i in range(3):
        b(10.39,18.57+i*.37,1.07,.27,.13,steel,22.5)
    b(9.34,28.2,.97,.92,4.21,steel)
    b(9.81,28.09,.57,.1,3.94,silver)
    b(9.36,30.58,.71,.68,1.98,silver)
    b(9.35,31.6,.61,.56,.09,cavity)
    b(9.35,31.66,.32,.24,.06,gold)
    b(8.58,26.98,.67,.94,.53,navy)
    b(8.12,26.66,.71,.16,1.15,red)

for variant,gap in [('dual_left',0),('dual_right',0),('dual',4.165),('combined',1.69)]:
    parts=[]
    if gap:
        for side in (-1,1):
            half(round(8+side*gap,4),side)
    else:
        half(8,-1 if variant=='dual_left' else 1)
    if variant=='combined':
        box(8,9.26,12,1.26,1.42,6.96,cavity)
        for z in (9.18,13.55):
            box(8,9.89,z,1.63,.54,1.36,navy)
            box(8,10.19,z,.61,.12,.83,gold)
        box(8,9.18,19.76,1.84,.87,1.45,navy)
        box(8,9.18,25.88,2.12,.62,.78,steel)
    file=root/f'twin_buster_rifle_{variant}.json'
    model=json.loads(file.read_text())
    model['elements']=parts
    file.write_text(json.dumps(model,separators=(',',':'))+'\n')
    print(variant,len(parts))
