"""Build the weapon models and synchronize the corresponding Blockbench sources."""
import base64
import json
import math
import uuid
from pathlib import Path
from PIL import Image

base = Path(__file__).resolve().parents[1]
assets = base/'resourcepack/assets/funnel'
faces = 'north south east west up down'.split()
black, dark, gun, edge, pearl, white, navy, blue, azure, bronze, gold, sun, red, orange, cyan, purple = range(16)

def start(name, keep=0):
    global model, path, source, bb, elements, labels
    path = assets/f'models/item/{name}.json'
    model = json.loads(path.read_text())
    source = base/f'models/{name}.bbmodel'
    bb = json.loads(source.read_text()) if source.exists() else None
    elements = model['elements'][:keep]
    labels = []

def box(name,x,y,z,w,h,d,color,axis='y',angle=0,lit=False,uv=None):
    point = [x,y,z]
    def corner(s):
        return [round(a+s*b/2,5) for a,b in zip(point,(w,h,d))]
    u,v = 4*(color%4)+.65,4*(color//4)+.65
    rect = uv or [u,v,u+2.7,v+2.7]
    e={'from':corner(-1),'to':corner(1),'faces':{k:{'uv':rect,'texture':'#0'} for k in faces}}
    if angle:
        e['rotation']={'axis':axis,'angle':angle,'origin':[round(a,5) for a in point]}
    if lit:
        e.update(shade=False,light_emission=15)
    elements.append(e)
    labels.append(name)

def finish():
    model['elements']=elements
    path.write_text(json.dumps(model,separators=(',',':'))+'\n')
    print(path.stem,len(elements))
    if not bb:return
    keep=len(elements)-len(labels)
    bb['elements']=bb['elements'][:keep]
    old={e['uuid'] for e in bb['elements']}
    bb['outliner']=[g for g in bb['outliner'] if g['children'][0] in old]
    def uid(n):return str(uuid.uuid5(uuid.NAMESPACE_URL,'funnel/'+path.stem+'/'+str(n)))
    group={'name':'Detailed assembly','uuid':uid('root'),'origin':[8,8,8],'rotation':[0,0,0],'children':[]}
    for i,(name,e) in enumerate(zip(labels,elements[keep:])):
        rot=e.get('rotation',{})
        part=dict(name=name,uuid=uid(i),type='cube',origin=rot.get('origin',[8,8,8]),
                  rotation=[rot.get('angle',0) if rot.get('axis')==a else 0 for a in 'xyz'],
                  faces={k:dict(texture=0,uv=[round(n*4,6) for n in f['uv']]) for k,f in e['faces'].items()})
        for k in ('from','to','shade','light_emission'):
            if k in e:part[k]=e[k]
        group['children'].append(part['uuid'])
        bb['elements'].append(part)
    bb['outliner'].append(group)
    if path.stem.startswith('beam_saber'):
        bb['textures'][0]['source']='data:image/png;base64,'+base64.b64encode(saber.read_bytes()).decode()
    source.write_text(json.dumps(bb,ensure_ascii=False,separators=(',',':'))+'\n')

# The chain follows local Z. Successive displays roll 90 degrees about Z.
start('hyper_hammer_link')
for s in [-1,1]:
    box('Side',8+s*1.54,8,8,.79,.84,3.25,gun)
    box('End',8,8,8+s*2,2.19,.86,.78,edge)
    for t in [-1,1]:
        box('Chamfer',8+s*1.27,8,8+t*1.74,.81,.85,1.07,gun,'y',-45*s*t)
finish()

start('hyper_hammer_handle')
box('Reinforced grip',8,7,8,2.14,11.4,2.14,dark)
for i in range(7):
    box('Grip ribs',8,2.84+i*1.27,8,2.29,.22,2.29,gun)
for y in [1.24,11.84]:
    box('End cap',8,y,8,2.89,1.09,2.89,gun)
    box('Brass collar',8,y+.18,8,2.95,.25,2.95,gold)
for s in [-1,1]:
    box('Clevis arm',8+s*1.51,13.66,8,.8,3.88,1.64,edge)
    box('Axle',8+s*1.94,14.46,8,.42,.89,.89,black,'x',45)
box('Axle',8,14.46,8,3.5,.72,.72,dark)
for s in [-1,1]:
    box('Eye',8,15.65,8+s*.91,.67,2.81,.59,gun)
box('Eye cap',8,16.88,8,.7,.6,2.33,edge)
finish()

start('hyper_hammer_ball')
# Three overlapping rectangles per latitude make a rounded, dodecagonal shell.
for i in range(-6,7):
    y=i*.82
    r=math.sqrt(5.45**2-y*y)
    for layer,(a,b) in enumerate([(1,.42),(.42,1),(.8,.8)]):
        box('Shell',8,8+y,8,2*r*a,.84+.007*layer,2*r*b,dark if abs(i)==1 else gun)
# Six straight and twelve diagonal spike sockets. Each is a stepped cone.
for axis in range(3):
    for sign in (-1,1):
        for angle in (0,-45,45):
            theta=math.radians(angle)
            for dist,size,length,c in [(5.14,2.62,.7,black),(5.51,2.16,.36,edge),
                                        (5.83,1.83,.35,bronze),(6.34,1.54,.72,gun),
                                        (7.03,1.16,.7,edge),(7.68,.8,.62,pearl),(8.33,.41,.7,white)]:
                pos=[8.,8.,8.]
                pos[axis]+=sign*math.cos(theta)*dist
                pos[(axis+1)%3]+=sign*math.sin(theta)*dist
                dims=[size]*3
                dims[axis]=length
                box('Spike',*pos,*dims,c,'zxy'[axis],angle)
finish()

# Solid grip swatches in the upper half, a feathered full-bright blade below.
saber=assets/'textures/item/beam_saber.png'
im=Image.new('RGBA',(64,64))
for i,color in enumerate(['#162032','#455469','#899aad','#c7d4df','#f5f8ff','#e04c65','#63ffed','#fff6fe']):
    x,y=i%4*16,i//4*16
    im.paste(color,(x,y,x+16,y+16))
for y in range(32,64):
    for x in range(64):
        t=(y-32)/31
        r=abs(x-31.5)/32/(.24+.76*min(1,(t*5)**.55))
        core=math.exp(-(r/.29)**4)
        alpha=min(1,1.32*math.exp(-(r/.48)**2)+.32*math.exp(-(r/.79)**2))
        im.putpixel((x,y),(255,round(39+213*core),round(139+116*core),round(255*alpha)))
im.save(saber)
for stage,tip in enumerate([0,14.48,19.93,25.43,31.18]):
    start(f'beam_saber_{stage}')
    def ring(name,y,r,h,c):
        for angle in (0,45):box(name,8,y,8,r,h+.008*(angle!=0),r,c,'y',angle)
    ring('Ceramic grip',5.14,1.94,8.23,4)
    for y,w,h,c in [(.55,2.17,.71,2),(.99,2.29,.29,0),(1.42,2.19,.48,3),
                    (2,1.99,.14,1),(7.77,2,.16,1),(8.55,2.28,1.23,3),
                    (9.26,2.44,.22,0),(9.61,2.58,.49,4),(10.08,2.28,.44,2),
                    (10.54,2.03,.52,4),(10.88,1.74,.19,0),(11.02,1.22,.16,7 if stage else 1)]:
        ring('Emitter collar',y,w,h,c)
    for s in (-1,1):
        box('Inset',8+s*1.07,5.14,8,.21,4.68,.63,2)
        box('Switch',8+s*1.25,8.45,8,.46,.72,.76,1)
        box('Switch light',8+s*1.5,8.45,8,.11,.42,.47,6 if stage else 5)
    if stage:
        h=tip-11.04
        for a in (0,45,-45):
            box('Plasma veil',8,11.04+h/2,8,3.55,h,.015,7,'y',a,True,[.125,8.125,15.875,15.875])
            elements[-1]['faces']={k:elements[-1]['faces'][k] for k in ['north','south']}
        box('Axial light',8,11.04+.445*h,8,.61,.89*h,.61,7,lit=True)
        for i in range(4):
            box('Tip',8,11.04+h*(.89+.0275*(i+.5)),8,.5-.115*i,h*.0275,.5-.115*i,7,lit=True)
    finish()

# Retain the authored hinges, deployment origin, focus and sight on both barrels.
start('gx_satellite_barrel',84)
for s in (-1,1):
    box('Ceramic cheek',8+s*1.71,8.66,30.05,.41,2.75,2.93,pearl)
    box('Port lip',8+s*1.31,8.57,31.61,.38,2.8,.48,white)
    box('Horizontal lip',8,8.57+s*1.29,31.62,2.39,.34,.48,pearl)
    box('Focus mask',8+s*.8,8.57,31.63,.53,2.14,.12,black)
    box('Focus mask',8,8.57+s*.82,31.63,1.14,.51,.12,black)
    box('Emitter rail',8+s*.59,8.57,31.72,.1,1.15,.11,cyan,lit=True)
    box('Muzzle notch',8+s*1.93,8.54,30.01,.11,.59,1.93,navy)
    box('Muzzle running light',8+s*2,8.54,30.48,.06,.21,.76,cyan,lit=True)
    box('Spine trim',8+s*1.18,10.58,18.12,.17,.25,17.57,edge)
    box('Breech lock',8+s*1.78,8.62,7.69,.51,2.83,4.86,navy)
    box('Breech pivot',8+s*2.04,8.62,7.69,.18,1.75,1.75,gun,'x',45)
    box('Pivot hub',8+s*2.18,8.62,7.69,.14,1.14,1.14,pearl)
    box('Pivot lock',8+s*2.27,8.62,7.69,.08,.55,.55,gold,'x',45)
    box('Long split casing',8+s*1.91,8.88,19.96,.12,.38,13.42,gun)
    box('Charge channel',8+s*1.99,8.88,19.96,.05,.11,12.95,cyan,lit=True)
    for z in [14.5,22.2,26.12]:
        box('Casing clasp',8+s*1.98,8.89,z,.15,1.52,.21,pearl)
    for j in range(5):
        box('Cooling louvers',8+s*1.78,8.57,10.46+j*.43,.18,1.15,.21,black,'x',22.5)
box('Long sight recess',8,10.74,19.1,.78,.12,15,navy)
box('Optical spine',8,10.83,19.1,.17,.08,14.72,cyan,lit=True)
box('Emitter vertical slit',8,8.57,31.72,.23,.83,.09,white,lit=True)
finish()

start('gx_satellite_reflector',150)
# Bridge the changes in width of the collector with slanted gold and silver trim.
for s in (-1,1):
    for y,x,angle,w,h in [(11.21,1.59,-22.5,1.02,4.25),
                          (13.69,2.37,-22.5,.79,2.24),
                          (25.36,2.25,22.5,1.19,3.11),
                          (28.02,1.29,22.5,.83,3.16)]:
        box('Gold shoulder',8+s*x,y,8.57,w,h,.36,gold,'z',s*angle)
        box('Silver bevel',8+s*(x+w*.44),y,8.74,.17,h,.28,pearl,'z',s*angle)
    box('Collector outer rail',8+s*2.97,19.36,8.56,.25,10.94,.59,white)
    box('Golden edge glint',8+s*2.73,19.36,8.98,.07,10.83,.09,sun,lit=True)
    box('Rear armor strut',8+s*2.42,19.38,8.17,.54,10.76,.91,navy)
    box('Rear silver inlay',8+s*2.42,19.38,7.65,.19,10.23,.14,pearl)
    box('Root brace',8+s*.69,10.44,8.17,.47,4.6,.98,gun)
    box('Receiver spar',8+s*.73,26.97,8.16,.39,4.56,1.08,edge)
    for j in range(4):
        box('Solar cell divider',8+s*1.38,14.85+j*2.89,9.02,2.55,.052,.055,bronze)
        box('Rear gold latch',8+s*2.43,14.85+j*2.89,7.54,.5,.34,.14,gold)
    box('Cell bus',8+s*1.33,19.41,9.03,.046,10.74,.05,bronze)
box('Collector spine',8,19.33,9.06,.15,16.64,.09,sun,lit=True)
box('Base pivot',8,9.43,8.04,1.85,1.85,1.21,dark,'z',45)
box('Pivot lens',8,9.43,9.07,.78,.78,.18,cyan,'z',45,True)
finish()

start('gx_twin_satellite_controller',31)
for s in (-1,1):
    x=8+s*6.1
    box('Docking rail',x,9.35,10.64,3,8.53,.36,navy)
    box('Armored latch',x,12.38,11.02,2.68,2.62,.47,pearl,'z',45)
    box('Lock',x,12.38,11.31,1.22,1.22,.28,dark,'z',45)
    box('Lock lens',x,12.38,11.51,.7,.7,.17,cyan,'z',45,True)
    for i in range(5):
        box('Rear radiator',x,5.8+i*.81,10.97,2.3,.29,.34,gold,'x',22.5)
    box('Pack stay',8+s*3.33,8.22,11.06,.73,8.87,.51,edge)
box('Reactor socket',8,8.14,11.08,4.61,4.61,.39,gun,'z',45)
box('Reactor rim',8,8.14,11.39,3.48,3.48,.35,bronze,'z',45)
box('Reactor window',8,8.14,11.66,2.72,2.72,.29,black,'z',45)
box('Microwave receiver',8,8.14,11.87,1.86,1.86,.25,cyan,'z',45,True)
finish()

# RX-style shield. Matching geometry, two hand poses for native shield use.
for blocking in (False, True):
    name='hyper_hammer_shield'+('_blocking' if blocking else '')
    path=assets/f'models/item/{name}.json'
    pose=json.loads((assets/('models/item/aerial_v2_escutcheon'+('_blocking' if blocking else '')+'.json')).read_text())['display']
    for key,view in pose.items():
        if 'hand' in key:
            view['scale']=[1.28 if blocking else 1.18]*3
    # Keep the top rim in front of the near plane and lift the shield on guard.
    for hand,sign in [('lefthand',1),('righthand',-1)]:
        pose['firstperson_'+hand]=dict(
            rotation=[9 if blocking else 23,sign*(171 if blocking else 152),0],
            translation=[-2.8,-.4,-5.8] if blocking else [.3,-2.6,-5.0],
            scale=[.94 if blocking else .81]*3)
    model={'parent':'minecraft:block/block','ambientocclusion':False,'display':pose,
           'textures':{'0':'funnel:item/heavy_weapon_palette','particle':'funnel:item/heavy_weapon_palette'}}
    elements,labels,bb=[],[],None
    # Surround the sight slot with a continuous faceted rim.
    for y,h,w in [(6.6,16.4,12.6),(17.25,1.7,12.6),(-2.2,1.2,11.4),
                  (-3.25,.9,9.6),(18.7,1.2,11.4),(19.6,.6,9.6)]:
        box('Backing',8,y,8,w,h,1.42,pearl)
        box('Red plate',8,y,8.82,w-1.48,h,.34,red)
    for s in (-1,1):
        box('Sight surround',8+s*4.57,15.6,8,3.46,1.6,1.42,pearl)
        box('Sight cheek',8+s*4.19,15.6,8.82,2.74,1.6,.34,red)
        box('Sight frame',8+s*2.96,15.6,9.08,.38,2.1,.24,white)
        box('White rail',8+s*5.93,8.25,8.79,.86,19.7,.6,white)
        for y in (-1.22,17.7):
            box('Fastener',8+s*5.91,y,9.14,.32,.32,.17,gun,'z',45)
        box('Edge chamfer',8+s*5.27,18.88,8.78,.75,2.59,.64,white,'z',45*s)
        box('Toe chamfer',8+s*5.27,-2.43,8.78,.75,2.56,.64,white,'z',-45*s)
        box('Rear stiffener',8+s*4.52,6.4,7.09,.58,14.7,.56,gun)
        box('Forearm bracket',8+s*1.56,8,6.65,1.07,4.16,1.48,dark)
        box('Latch',8+s*1.56,8,5.86,.62,2.53,.31,edge)
    for y in (14.72,16.48):
        box('Sight lip',8,y,9.11,6.31,.39,.34,white)
    for y in (-3.43,19.58):
        box('End rail',8,y,8.86,9.43,.72,.53,white)
    box('Center spine',8,6.31,7.06,2.21,15.67,.68,gun)
    box('Handle',8,8,5.66,3.34,.82,.84,black)
    box('Cross shadow',8,6.28,9.04,1.03,13.92,.19,bronze)
    box('Cross',8,6.28,9.21,.78,13.85,.24,gold)
    box('Crossbar',8,7.58,9.25,8.56,.78,.26,gold)
    for i in range(5):
        w=3.46-.54*i
        box('Tapered insignia',8,7.58,9.4+i*.025,w,1.12+.49*i,.11,sun)
    finish()
(assets/'items/hyper_hammer_shield.json').write_text(json.dumps({'model':{
    'type':'minecraft:condition','property':'minecraft:using_item',
    'on_false':{'type':'minecraft:model','model':'funnel:item/hyper_hammer_shield'},
    'on_true':{'type':'minecraft:model','model':'funnel:item/hyper_hammer_shield_blocking'}
}},indent=2)+'\n')
