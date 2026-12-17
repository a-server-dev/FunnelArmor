"""Project panel art onto the outer skin of the assembled shield before detaching its bits."""
from pathlib import Path
import json,subprocess
from PIL import Image,ImageDraw
base=Path(__file__).resolve().parents[1]
root=base/'resourcepack/assets/funnel'
path=root/'models/item/aerial_v2_escutcheon.json'
tex=root/'textures/item/aerial_escutcheon.png'
model=json.loads(path.read_text())
im=Image.open(tex).convert('RGBA').resize((1024,1024),Image.Resampling.NEAREST)
# Original palette ends at V=10.43. Leave all existing swatches intact.
white='#f2f6fd'
blue='#2454b8'
dark='#152748'
cyan='#59fbff'
for i,(fill,trim,edge) in enumerate([(white,'#b3c4d9',blue),(blue,'#173c92',white),
                                     ('#354155','#18243a','#9db4cb'),('#e2ebf6','#94a5c0',dark)]):
    patch=Image.new('RGB',(256,304),fill)
    d=ImageDraw.Draw(patch)
    for side in [1,-1]:
        def poly(points,color):
            d.polygon([(128+side*x,y) for x,y in points],color)
        poly([(47,0),(61,52),(61,207),(34,238),(34,304),(128,304),(128,0)],trim)
        poly([(55,0),(69,49),(69,210),(42,241),(42,304),(128,304),(128,0)],fill)
        poly([(87,8),(108,42),(108,151),(87,179)],edge)
        poly([(0,243),(29,243),(29,256),(0,273)],edge)
        for y in [66,81,96]:
            poly([(31,y),(53,y+5),(53,y+11),(31,y+6)],edge)
    d.polygon([(128,74),(146,96),(146,179),(128,203),(110,179),(110,96)],dark)
    d.rectangle([120,101,135,169], '#128baf')
    d.rectangle([124,108,131,157],cyan)
    d.rectangle([114,215,141,222],'#ffbf30')
    im.paste(patch,(256*i,720))
im.save(tex)
offset=0
for id,count in enumerate([45,20,20,54,22,22,96,96,65,23,23],1):
    group=model['elements'][offset:offset+count]
    offset+=count
    lo=[min(e['from'][a] for e in group) for a in range(2)]
    hi=[max(e['to'][a] for e in group) for a in range(2)]
    # Mirrored shoulders share identical face data and a symmetric pattern.
    if id==5: left=group
    if id==6:
        for l,r in zip(left,group): r["faces"]=l["faces"]
        continue
    for e in group:
        f=e['faces']
        u,v=f['north']['uv'][:2]
        # The grip is on -Z. Restore the original armor swatch even on
        # models that previously had printed panels on both faces.
        if v>=11:
            f['north']['uv']=f['down']['uv'][:]
            continue
        r,g,b,_=im.getpixel((int(u*64),int(v*64)))
        if r>215 and b>210: k=3 if id in (4,9) else 0
        elif b>140 and r<80: k=1
        elif id in (10,11) and r<100:k=2
        else:continue
        def coords(a):
            return [(e[key][a]-lo[a])/(hi[a]-lo[a]) for key in ('from','to')]
        x0,x1=coords(0)
        y0,y1=coords(1)
        uv=[round(n,5) for n in (4*k+.1+3.8*x0,11.35+4.5*(1-y1),4*k+.1+3.8*x1,11.35+4.5*(1-y0))]
        f['south']['uv']=uv
# Grip midpoint (8,12.52,6.5), printed face toward +Z.
for hand in ('lefthand','righthand'):
    pose=model['display']['thirdperson_'+hand]
    pose.update(rotation=[-90,24,180],translation=[1.4,2,-6.2],scale=[1.38]*3)
path.write_text(json.dumps(model,separators=(',',':'))+'\n')
subprocess.run(['node','tools/generate_aerial_bit_first.mjs'],cwd=base,check=True)
