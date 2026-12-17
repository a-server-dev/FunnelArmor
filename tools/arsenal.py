"""Rebuild display geometry while retaining the live item transforms and atlas paths."""
import json,math,uuid
from pathlib import Path
from math import sin,cos,pi
root=Path(__file__).resolve().parents[1]
sides=(-1,1)
def start(key):
 global name,file,model,parts,groups
 name=key
 file=root/f'resourcepack/assets/funnel/models/item/{key}.json'
 model=json.loads(file.read_text())
 parts=[]
 groups={}
def box(x,y,z,w,h,d,c,label='Armor',axis='z',angle=0,lit=False):
 def end(sign):
  return [round(a+sign*b*.5,5) for a,b in zip((x,y,z),(w,h,d))]
 lo,hi=end(-1),end(1)
 assert all(-16<=a<b<=32 for a,b in zip(lo,hi)),(name,label,lo,hi)
 tile=str(c) if name.startswith('destiny_wing') else '0'
 assert tile in model['textures']
 u,v=c%4*4+1,c//4*4+1
 uv=[u,v,u+2,v+2] if name!='funnel_drone_4' else [u+.92,v+.92,u+1.08,v+1.08]
 e={'from':lo,'to':hi,'faces':{k:{'texture':'#'+tile,'uv':uv} for k in 'north south east west up down'.split()}}
 if angle:e['rotation']=dict(axis=axis,angle=angle,origin=[round(a,5) for a in (x,y,z)])
 if lit:e.update(shade=False,light_emission=15)
 groups.setdefault(label.split(':')[0],[]).append(len(parts))
 parts.append(e)
def save():
 model['elements']=parts
 def write(path,obj):path.write_text(json.dumps(obj,ensure_ascii=False,separators=(',',':'))+'\n')
 write(file,model)
 print(name,len(parts))
 path=root/f'models/{name}.bbmodel'
 if not path.exists():return
 bb=json.loads(path.read_text())
 def uid(i):return str(uuid.uuid5(uuid.NAMESPACE_URL,name+'/'+str(i)))
 bb['elements']=[];bb['outliner']=[]
 if 'groups' in bb:bb['groups']=[]
 labels={}
 for label,ids in groups.items():
  g=dict(name=label,uuid=uid(label),origin=[8,8,8],rotation=[0,0,0],children=[uid(i) for i in ids])
  if 'groups' in bb:bb['groups'].append({k:v for k,v in g.items() if k!='children'})
  bb['outliner'].append(g)
  labels.update(dict.fromkeys(ids,label))
 for i,e in enumerate(parts):
  r=e.get('rotation',{})
  b=dict(name=labels[i],uuid=uid(i),type='cube',origin=r.get('origin',[8,8,8]),faces={k:dict(texture=0,uv=[round(v*bb['resolution']['width']/16,6) for v in f['uv']]) for k,f in e['faces'].items()})
  if r:b['rotation']=[r['angle'] if r['axis']==a else 0 for a in 'xyz']
  for k in ('from','to','shade','light_emission'):
   if k in e:b[k]=e[k]
  bb['elements'].append(b)
 write(path,bb)
def tube(x,y,z,r,length,c,label='Barrel',axis='z',lit=False):
 # Octagonal section made of three interlocking rectangular prisms
 for a,b in [(1,.414),(.707,.707),(.414,1)]:
  dims=[r*2*a,r*2*b,length]
  i='xyz'.index(axis);dims[i],dims[2]=dims[2],dims[i]
  box(x,y,z,*dims,c,label,lit=lit)
def wing(key,tip,width,sweep,blue):
 start('freedom_wing_'+key)
 box(8,8,8,3.1,3.4,2.2,12,'Pivot')
 tube(8,8,8,1.11,2.44,13)
 tube(8,8,8,.7,2.6,1)
 for i in range(34):
  t=(i+.5)/34;y=9+t*(tip-9);h=(tip-9)/34
  w=width*min(.64+2*t,1,1.65*(1-t)+.028)
  x=8+sweep*(t*t-.18)+.25*sin(4*t)
  box(x,y,8,w,h,1.41-.76*t,1,'navy silhouette')
  if i<32:
   box(x-w*.12,y,8,w*.63,h,1.54-.76*t,blue if i not in (9,24) else 2,'Laminate')
   box(x-w*.43,y,8,w*.085,h,1.61-.76*t,7 if i<10 else 6,'Leading edge')
  if 4<i<21:box(x+w*.25,y,8,.19,h,1.45-.76*t,10,'Spine')
 for i in range(3):box(7.8,10+i*.48,8,1.4,.2,1.66,14,'Intake','z',22.5)
 save()
for args in [('navy',31,4.4,-1.52,4),('blue',30,5.1,1.38,6),('middle',31,4.7,2.05,5),('lower',28,4.28,-1.04,10),('auxiliary',23,3.4,.78,4)]:wing(*args)
start('freedom_backpack')
box(8,8,8,10,12,5,1)
for s in sides:
 x=8+3*s
 box(x,9,7,4.5,11,5,6)
 box(x,12,6,3,4,4,7,'Cowl','x',22.5)
 box(8+7*s,9,8,5,3,3,2)
 tube(8+8*s,9,8,2,5,1)
 for i in range(5):box(x,7+i*.74,4.4,3,.37,1,3,'Vents','x',22.5)
 for r,y,c in [(1.7,3,2),(1.93,2,0),(1.42,1.8,8),(.89,1.6,14)]:tube(x,y,8,r,.8,c,'Jet','y',c==14)
save()
def gun(key):
 start(key)
 baz='bazooka' in key;sn='sniper' in key;rail='railgun' in key;bal='balaena' in key
 end=31.94 if sn else 31.8 if baz else 28.95 if bal else 28.5 if rail else 26.5
 y=9.85 if baz else 8
 aft=-5.7 if sn else 2.5 if baz else .26
 nose=13 if sn else 16 if baz else 12
 w=3.65 if baz else 2.36 if sn else 2.78
 main=2 if sn else 6 if bal else 4 if rail else 1
 box(8,y,(aft+nose)/2,w,2.8,nose-aft,main,'Receiver')
 for s in sides:
  x=8+s*w*.46
  box(x,y+.11,8,.46,2.62,7.4,2 if sn else 5,'Cheek')
  box(x,y-.83,11.94,.45,1.26,2.4,main,'Chamfer','x',-22.5)
  for i in range(5):box(x+s*.24,y+.39,6+i*.73,.09,.88,.32,0,'Extractor','x',-22.5)
  box(x+s*.26,y-.6,7.6,.1,.24,3.52,3 if sn else 12)
 if not rail and not bal:
  box(8,y-3.1,6,1.14,4.65,1.56,2,'Grip','x',-22.5 if not sn else 0)
  box(8,y-2.26,7.66,.66,.32,2.65,0)
  box(8,y-1.85,8.92,.69,1.18,.31,0)
 if sn:
  box(8,7,-4.2,2.72,5.7,3.25,1,'Stock')
  box(8,7,-5.91,1.89,4.8,.26,15,'Butt pad')
  box(8,5.71,10.2,1.61,2.6,2.5,1,'Magazine','x',22.5)
  box(6.45,6.62,10.2,3.65,.72,1.16,1,'Side handle')
  for s in sides:box(8+s*1.46,4.34,16.8,.46,7,.59,1,'Bipod','z',22.5*s)
  for z,r,l,c in [(4,.48,1,3),(6,.79,3.1,0),(9,1.06,3.1,1),(10.7,1.1,.53,3),(11,.86,.26,14)]:
   tube(8,10.59,z,r,l,c,'Scope',lit=c==14)
  tube(8,8,15.6,.86,5.48,3)
  for i in range(5):box(8,8.25,13.7+i*.96,1.82,.51,.52,0)
 elif baz:
  tube(8,y,10,2.33,12,2)
  for s in sides:
   for i in range(7):box(8+s*2.31,y,6.4+i*.85,.16,1.25,.36,0,"Pressure vents")
  for z in (5,13,15):tube(8,y,z,2.49,.64,4)
  box(9.95,y+1.51,11,1.5,1.72,5,1)
  tube(10,y+1.52,13.57,.59,.25,12,lit=True)
  for i in range(7):box(8,y-2.25,8+i*.88,2,.5,.3,0)
 elif rail or bal:
  for s in sides:
   box(8+s*.95,y,18,.74,2.4,16,6 if bal else 3)
   box(8+s*1.31,y+.49,19,.12,.36,11,8 if bal else 5)
  box(8,y,19,1.19,1.65,15,0)
  box(8,y+.9,20,.38,.18,12,14 if bal else 12,lit=True)
 else:
  box(8,9.71,8,1.22,1.2,5,6)
  box(8,9.7,10.6,.89,.71,.24,14,lit=True)
  box(8,6,13,1.61,1.21,6,5)
 r=1.68 if baz else .36 if sn else .81 if bal else .58
 tube(8,y,(nose+end-1)/2,r,end-1-nose,9 if sn else 2)
 for z in (nose+.36,end-3,end-2.45):tube(8,y,z,r*1.14,.26,3)
 tube(8,y,end-1.09,r*1.47,2,1)
 tube(8,y,end-.08,r*.96,.16,0)
 save()
for key in ['sniper_controller','gp02_atomic_bazooka','freedom_lupus_rifle','freedom_balaena','freedom_railgun']:gun(key)

def shields():
 start('gp02_atomic_shield')
 for i in range(37):
  y=.45+(i+.5)*.83
  w=min(15.6,6+.96*y,5.2+1.42*(31.2-y))
  box(8,y,7,w,.83,3.4,5,'Hexagonal white main shield plate '+str(i))
  box(8,y,8.7,w*.88,.83,.86,3,'Backing')
  box(8,y,5.02,w*.4,.83,.73,4,'Keel')
 box(8,15,9.71,3.2,25,1.8,1,'Rear bazooka integrated stowage rail')
 for i in range(11):box(8,4+i*2.17,10.66,3.84,.51,.79,3,'Removable barrel securing clamp '+str(i))
 for s in sides:
  x=8+s*4.85
  for y in (11.8,21.34):
   box(x,y,4.89,3.8,7.96,1.16,4)
   box(x,y,4.37,3.16,7.16,.86,0)
   for i in range(7):
    box(x,y-2.8+.93*i,3.91,2.71,.57,.54,10,('Port' if s<0 else 'Starboard')+' amber cooling shutter '+str(i),'x',22.5)
  for i in range(8):
   box(8+s*(.21+i*.42),24.81+i*.46,4.34,.42,1.55,.73,12,'GP02 red V emblem '+('left' if s<0 else 'right')+' swept wing '+str(i))
  box(8+s*1.7,10,4.39,.25,10,.64,2)
 save()
 start('epyon_shield')
 for i in range(32):
  t=(i+.5)/32;y=-5.25+25.6*t
  w=min(.4+12*t,8.42,3+23*(1-t))
  box(8,y,8,w,.8,2.72,1,'Kite')
  for s in sides:box(8+s*w*.28,y,6.49,w*.41,.8,1.12,12 if i not in (13,26) else 0)
  box(8,y,5.97,.16*w,.8,1.33,2 if i<23 else 10)
 for s in sides:
  box(8+s*3.7,15.7,7,1.21,7.17,2.05,12,'Horn','z',-s*22.5)
  for i in range(3):box(8+s*2.12,10+i*.61,5.8,1.61,.26,.3,0,'Grille','z',s*22.5)
 tube(8,4,9.81,1.33,2.85,2)
 save()
 start('funnel_drone_4')
 for i in range(40):
  t=(i+.5)/40;y=-6.2+26*t
  w=min(.94+18*t,9.21,4.3+21*(1-t))
  box(8,y,7.3,w,.65,1.68,0,'Backing')
  box(8,y,6.39,w*.77,.65,.58,12,'Inner shell')
  for s in sides:
   box(8+s*w*.34,y,6.04,w*.32,.65,.92,2 if i not in (13,31) else 8)
   a=abs(t-.48)
   if a<.345:
    x=8+s*(.59+12*a)
    box(x,y,5.2,1.32,.65,.79,6,'Psycho frame',lit=True)
    box(x+s*.91,y,5.28,.65,.65,1.1,3,'Frame rail')
 tube(8,6.33,4.53,1.67,.99,12)
 tube(8,6.33,3.97,1.18,.36,6,lit=True)
 for s in sides:
  x=8+s*1.48
  box(x,8,9.48,2.22,12,2.66,1)
  for j in range(3):
   tube(x+(j-1)*.61,1.04,9.91,.28,11.83,12,'Gatling','y')
  for y in (-3.51,1.1,5.6):box(x,y,9.91,2.11,.62,1.1,0)
 save()
shields()
start('epyon_beam_sword')
for y,r,l,c in [(3,.72,5.48,1),(.43,.93,.69,4),(5.7,1.16,1.23,4),(6.54,.85,.69,5)]:
 tube(8,y,8,r,l,c,'Emitter','y')
for i in range(6):box(8,1.26+i*.65,8,1.53,.26,1.54,2)
for s in sides:box(8+s*1.23,6.36,8,.5,2.43,1.05,4,'Claw','z',-s*22.5)
for i in range(25):
 t=(i+.5)/25;r=min(.8+t*2,1.04,4.4*(1-t))
 for w,d,c in [(2,.65,6),(1.28,1,9),(.58,1.15,10)]:
  box(8,7.22+i,8,r*w,1,r*d,c,'Plasma',lit=True)
save()
for tip in (False,True):
 start('epyon_rod_'+('tip' if tip else 'link'))
 tube(8,8,7.95,.57,7.38,0)
 for i in range(9):
  r=1.4*(1-i/10) if tip else 1.24-i*.073
  box(8,8,5.59+i*.62,2*r,r*1.18,.62,12 if i!=2 else 10)
  box(8,8.52,5.59+i*.62,r*.89,.58,.62,1)
 for s in sides:
  box(8+s*1.05,8,6.55,.61,.68,3.4,3 if tip else 12,'Barb','y',-22.5*s)
 tube(8,8,5.1,.97,.61,2)
 save()
for hot in (False,True):
 start('heat_hawk_'+('on' if hot else 'off'))
 tube(8,11.85,8,1.13,22.74,1,'Shaft','y')
 for i in range(14):tube(8,1.26+i*1.06,8,1.31,.56,2,'Grip','y')
 for y in (1,16,19,21):tube(8,y,8,1.59,.73,8,'Ferrule','y')
 box(7.88,24.84,8,6.9,5.21,3.15,12)
 for i in range(63):
  y=17.79+i*.215;t=(y-24.78)/6.84
  edge=18.75-6.95*t*t
  inner=9.44+1.5*abs(t)
  for a,b,d,c in [(0,.56,2.45,2),(.56,.79,1.72,4 if hot else 3),(.79,.93,1,6 if hot else 2),(.93,1,.43,7 if hot else 3)]:
   box(inner+(edge-inner)*(a+b)/2,y,8,(edge-inner)*(b-a),.215,d,c,'Crescent heat blade',lit=hot and a>.55)
 for i in range(32):
  a=i*pi/16
  box(8+2.42*cos(a),24.8+2.42*sin(a),8,.51,.51,4,8,'Circular GN hinge')
  box(8-3.24*sin(a/2),20.6-3.91*cos(a/2),8,.63,.63,.83,0 if i%3 else 8,'External hose loop')
 tube(8,24.8,8,1.87,4.28,1)
 tube(8,24.8,8,1.12,4.57,9)
 save()

for active in (False,True):
 start('barbatos_ultra_mace'+('_pile' if active else ''))
 box(8,-1.85,8,.88,26.62,.88,2,'Continuous forged shaft')
 box(8,-6,8,1.16,10,1.16,1,'Grip sleeve')
 for i in range(12):box(8,-10.7+i*.83,8,1.27,.35,1.27,0,'Binding')
 for y,r,h,c in [(-15.19,.88,1.45,2),(-14,.74,.91,3),(5,.69,.42,4),(9,.91,1.6,1),(19,1.03,16,1),(26,.74,3,2)]:
  tube(8,y,8,r,h,c,'Shaft assembly','y')
 box(8,10.81,8,2.44,1.65,2.44,3,'Root coupling')
 box(8,13.24,8,2.7,3.25,2.7,2,'Thick forged proximal head core')
 box(8,15,8,2.56,.9,2.56,0,'Actuated six-sided reinforcing collar' if active else 'Lock collar','y',45)
 for side,s,ew in [('East',1,True),('West',-1,True),('North',-1,False),('South',1,False)]:
  def blade(label,r,y,w,h,t,c,a=0):
   x,z=(s*r,0) if ew else (0,s*r)
   box(8+x,y,8+z,w if ew else t,h,t if ew else w,c,side+' '+label,'z' if ew else 'x',a*s*(1 if ew else -1))
  blade('long continuous main plate',1.71,21.04,1.77,15.24,.32,2)
  blade('long straight cutting edge',2.55,21.41,.27,12.66,.21,3)
  blade('proximal thick armor plate',1.74,12.89,1.64,3.5,1.38,1)
  blade('proximal middle armor plate',1.78,15.82,1.3,2.39,1.07,2)
  blade('proximal forward armor plate',1.76,18.22,1.1,2.44,.77,1)
  blade('proximal bevel',1.89,11.39,1.34,1.13,1.2,2,-22.5)
  blade('root guard outer swept edge',2.63,12.47,.74,3.16,.54,2,22.5)
  blade('root guard outer tip',3.15,10.73,.35,1.23,.39,3)
  blade('fork diagonal outer edge',2.12,28.09,.61,2.43,.28,3,22.5)
  for i in range(3):
   blade(f'tooth {i+1} flat face',2.8,17.86+3.2*i,.91,1.13,.31,2)
   blade('carbide point',3.17,18.59+3.2*i,.26,.85,.24,3)
   blade('inset',1.56,20+i*2,.46,1.38,.38,0)
  blade('Latch',1.97,13.4,.61,.55,1.48,10)
 tube(8,28.01,8,.48,2.26,4,'Driven pile' if active else 'Silver retracted central pile rod','y')
 if active:
  for i in range(6):tube(8,29.26+i*.45,8,.55-.09*i,.48,3,'Piled penetrating tungsten sharp tip '+str(i),'y')
 save()

for kind in ['single_cannon','twin_cannon','controller']:
 start('brau_bro_'+kind)
 box(8,8.54,9.66,9.42,4.53,8.78,1,'Core')
 box(8,10.53,9.41,8.8,1.37,7.93,6,'Top broad blue-violet armor')
 box(8,6.36,9.98,7.74,1.36,7.65,7,'Belly armor')
 for i in range(7):
  box(8,12.05+1.87*sin(i*pi/12),9.24-i*.55,1.25,.98,.71,0,'Arched black upward cable segment '+str(i))
 box(8,11.64,9.42,3,.91,2.82,7,'Top violet elevated cable swivel')
 box(8,14,5.74,1.74,1.3,1.07,3,'Upper cable attachment terminal')
 for j,s in enumerate(sides):
  x=8+s*2.33
  base='Emitter '+str(j+1)
  for i in range(6):
   box(8+s*4.68,8.42,6.45+i*1.22,1.1,4.35,1.19,6 if i<4 else 7,'Side casing')
   box(8+s*5.22,8.86,6.38+i*1.22,.19,2.33,.49,0,('Port' if s<0 else 'Starboard')+' black deep cooling slot '+str(i),'x',-22.5)
   box(x,11.27,6.42+i*.65,2.86,.19,.27,1,'Dorsal louvers')
  tube(x,8.52,13.64,2.28,2.56,2,base+' wide metal ring drum')
  tube(x,8.52,14.72,2.11,.79,0,base+' throat')
  tube(x,8.52,15.16,1.88,.56,5,base+' ivory ceramic base collar')
  for i in range(11):
   tube(x,8.52,15.61+i*.45,1.74-.143*i,.45,9 if i!=2 else 4,base+' white ceramic conical section '+str(i))
  tube(x,8.52,20.49,.22,.56,9,base+' final ceramic pinpoint')
  for i in range(18):
   a=i*pi/9
   box(x+2.07*cos(a),8.52+2.07*sin(a),14.91,.35,.35,.4,10 if i%3==0 else 3,'Ring teeth')
  for r,z,c in [(1.87,5.52,2),(1.54,5.18,0),(.86,5.02,11)]:tube(x,8.52,z,r,.48,c,'Socket')
 if kind=='controller':
  for e in parts:
   for k in ['from','to']:e[k]=[round(8+(a-b)*.52,5) for a,b in zip(e[k],(8,9,12))]
   if 'rotation' in e:e['rotation']['origin']=[(a+b)/2 for a,b in zip(e['from'],e['to'])]
  box(8,5.45,7,1.14,3,2.24,1,'Handle')
 save()

for key in ('inner','outer','root','controller'):
 start('destiny_'+('wing_' if key!='controller' else '')+key)
 if key in ('inner','outer'):
  outer=key=='outer'
  for i in range(46):
   t=(i+.5)/46
   y=-4+t*24
   x=8+(4.31 if outer else -3.78)*t*t
   w=(6.72 if outer else 5.48)*min(.41+2.1*t,1,1.58*(1-t))
   for offset,ratio,c,d in [(0,1,3,.37),(-.05,.79,0,.48),(-.12,.48,1,.59),(-.21,.11,2,.71)]:
    box(x+w*offset,y,8,w*ratio,24/46,d*(1-.76*t),c,'Light sail',lit=True)
   if 10<i<34 and i%6<4:box(x+w*.57,y,8,w*.13,24/46,.19,0,'Trailing sparks',lit=True)
 elif key=='root':
  for i in range(20):
   t=(i+.5)/20
   w=min(6.85,11*(1-t))
   box(7+3*t,2.5+i,8,w,1,4-2*t,0)
   box(7+3*t-w*.21,2.5+i,8,w*.48,1,4.48-2*t,1)
  tube(8,6,8,1.87,5.47,2)
  tube(8,6,8,1.39,5.79,0)
 else:
  box(8,8,8,4,7,4,6)
  for s in sides:
   for i in range(4):box(8+s*(2+i*.88),9+i*.33,8,.87,7-i*.71,2.58,12 if i%2 else 1,'Fin','z',-s*22.5)
  tube(8,8,8,1.44,4.34,10)
 save()
