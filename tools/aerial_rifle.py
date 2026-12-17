"""Rebuild GUND-bit rifle in the existing hand coordinate system, muzzle along -X."""
import json
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parents[1]/'resourcepack/assets/funnel'
name='aerial_gunbit_rifle'
path=root/f'models/item/{name}.json'
model=json.loads(path.read_text())
snow,pearl,shadow,blue,cobalt,ink,iron,steel,glass,light,gold,red=range(12)
palette=Image.new('RGB',(64,64))
for i,c in enumerate(['#fafbff','#dde7f0','#a4b6c8','#2053b8','#152f76','#111c33',
                       '#354359','#71839b','#087c95','#53fff6','#ffc135','#cf343b']):
    x,y=i%4*16,i//4*16
    palette.paste(c,(x,y,x+16,y+16))
palette.save(root/f'textures/item/{name}.png')
parts=[]
def box(x,y,z,w,h,d,c,angle=0):
    u,v=(c%4)*4+1,(c//4)*4+1
    f={'uv':[u,v,u+2,v+2],'texture':'#0'}
    e={'from':[round(i-j/2,4) for i,j in zip((x,y,8+z),(w,h,d))],
       'to':[round(i+j/2,4) for i,j in zip((x,y,8+z),(w,h,d))],
       'faces':dict.fromkeys('north south up down east west'.split(),f)}
    if angle:e['rotation']=dict(origin=[x,y,8+z],axis='z',angle=angle)
    parts.append(e)

def core(x,y,w,h,d,c,a=0): box(x,y,0,w,h,d,c,a)
# Handle, armored stock, exposed breech, folded trigger guard.
core(12,8.28,16.8,1.92,1.55,iron)
core(9.31,6.08,1.17,3.49,1.1,ink,22.5)
core(9.85,4.63,1.47,.52,1.26,steel,22.5)
core(7.78,5.9,2.44,.23,.51,steel)
core(6.54,6.49,.26,1.62,.51,iron,-22.5)
core(8.1,6.84,.27,.88,.34,steel,22.5)
core(17.8,8.52,6.48,2.22,2.13,cobalt)
core(20.85,8.46,1.19,1.76,1.84,steel)
core(18.33,9.66,4.12,.58,1.83,blue)
core(18.95,10.19,.77,.56,1.16,gold)
core(14.51,9.44,2.1,.61,1.95,blue,22.5)
core(11.12,9.42,5.41,.45,1.11,steel)
core(11.86,9.92,3.06,.81,1.22,ink)
core(12,10.41,2.25,.22,.85,snow)
core(10.22,9.96,.28,.57,.81,light)
core(13.45,9.97,.2,.55,.75,glass)
core(13.57,9.99,.06,.35,.54,light)
# Energy channel between the two white fork tips.
core(1.36,8.23,13.71,.91,1.03,ink)
core(-4.36,8.23,1.79,.68,1.14,steel)
core(-5.31,8.23,.22,.53,.7,glass)
core(-5.45,8.23,.1,.33,.46,light)
for sign in (-1,1):
    def arm(x,y,w,h,d,c,a=0):core(x,8.23+sign*y,w,h,d,c,a*sign)
    arm(.61,1.11,13.78,.82,1.41,iron)
    arm(-3.86,1.35,5.76,1.09,1.64,pearl)
    arm(-6.52,1.23,1.19,.95,1.54,snow,22.5)
    arm(-3.61,1.96,5.51,.26,1.22,snow)
    arm(1.77,1.52,6.74,1.44,2.02,blue)
    arm(5.25,1.18,1.76,.9,1.8,cobalt,-22.5)
    arm(1.3,2.27,4.42,.24,1.46,snow)
    arm(4.31,2.04,1.65,.29,1.39,blue,-22.5)
    arm(6.12,1.12,1.65,.36,1.13,steel)
    for side in (-1,1):
        def skin(x,y,z,w,h,d,c,a=0):box(x,8.23+y*sign,z*side,w,h,d,c,sign*a)
        skin(-4.23,1.38,.84,3.84,.67,.13,snow)
        skin(-2.17,1.35,.85,.43,1.06,.11,shadow,22.5)
        skin(-5.65,1.38,.94,.71,.15,.09,iron)
        skin(-.69,1.51,1.03,1.37,.91,.15,snow)
        skin(.79,1.64,1.09,2.25,.64,.18,pearl)
        skin(2.21,1.69,1.11,1.14,.54,.13,snow,22.5)
        skin(.53,1.59,1.21,.91,.21,.13,ink)
        skin(.53,1.59,1.29,.62,.11,.06,light)
        skin(3.67,1.49,1.04,1.23,.74,.16,cobalt)
        for dx in (3.39,3.68,3.97):
            skin(dx,1.51,1.14,.1,.51,.08,shadow,22.5)
for side in (-1,1):
    def flank(x,y,z,w,h,d,c,a=0): box(x,y,z*side,w,h,d,c,a)
    flank(-.48,8.23,.54,7.18,.25,.13,glass)
    flank(-1.18,8.23,.62,5.35,.1,.05,light)
    flank(6.7,8.27,1.02,3.91,1.66,.87,pearl)
    flank(6.66,8.57,1.47,3.01,.94,.15,snow)
    flank(5.07,8.36,1.54,.58,1.42,.19,blue,-22.5)
    flank(6.9,8.57,1.61,1.94,.25,.16,iron)
    flank(6.76,8.57,1.71,1.21,.12,.07,light)
    flank(8.57,8.26,1.08,.81,1.42,.61,shadow,-22.5)
    flank(11.59,8.3,.89,4.41,1.38,.45,steel)
    flank(11.66,8.32,1.14,3.35,.96,.16,ink)
    for i in range(5):
        flank(10.61+i*.51,8.31,1.25,.21,.69,.13,steel,-22.5)
    flank(17.74,8.7,1.08,4.85,1.81,.46,blue)
    flank(17.99,8.71,1.34,3.37,1.1,.14,snow)
    flank(16.44,8.87,1.45,1.34,.53,.15,blue,22.5)
    flank(18.99,8.59,1.45,.69,.27,.1,gold)
    flank(15.31,7.65,.93,2.69,.48,.61,pearl,-22.5)
# Show more of the receiver behind the muzzle without stretching the barrel.
for hand in ('righthand','lefthand'):
    pose=model['display']['firstperson_'+hand]
    pose['rotation']=[4,277,0]
    pose['translation']=[-.25,-1.95,-2.4]
model['elements']=parts
path.write_text(json.dumps(model,separators=(',',':'))+'\n')
print(len(parts))
