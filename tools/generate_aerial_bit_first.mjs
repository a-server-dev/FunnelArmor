// Imported V3 shield is the canonical source. Detached models use the exact
// offsets and five-decimal rounding corrections from the supplied archive.
// Run with --check to validate generated detached geometry and blocking pose.
import fs from 'node:fs';
import path from 'node:path';
const dir='resourcepack/assets/funnel/models/item/';
const shield=JSON.parse(fs.readFileSync(dir+'aerial_v2_escutcheon.json','utf8'));
const counts=[45,20,20,54,22,22,96,96,65,23,23];
const shifts=[[0,12.4,1.045],[-1.85369,12.8,.295],[1.85369,12.8,.295],[0,7.595,1.11],[-2.76575,8.52962,1.14],[2.76575,8.52962,1.14],[-2.86893,.46,.2],[2.86893,.46,.2],[0,3.25,.8225],[-1.17767,-1.95,-.165],[1.17767,-1.95,-.165]];
const scales=[1.93548,1.82371,1.82371,2.48447,2.6,2.6,.80645,.80645,2.6,1.43885,1.43885];
const corrections=[{}, {27:1,36:1},{30:-1,39:-1},{},{},{},{48:1,102:1,153:1,162:1,165:1,660:1},{45:-1,99:-1,102:-1,108:-1,111:-1,156:-1,162:-1,165:-1,387:-1,390:-1,396:-1,399:-1,657:-1},{},{},{}];
const round=n=>Math.round(n*1e5)/1e5;
if(shield.elements.length!==491)throw Error('V3 must have 486 bit cubes and 5 grip cubes');
// Flight shells reuse shield panel UVs but have a slimmer cross-section.
// Short shoulder pieces receive the greatest depth correction because the
// plugin scales every orbiting bit to the same height.
function flightShell(elements,index) {
 const rows=[12,15,15,44,8,8,0,0,41,19,19][index];
 const depth=[.58,.68,.68,.58,.46,.46,.84,.84,.51,.74,.74][index];
 const width=[.88,.94,.94,.9,.82,.82,.98,.98,.9,.94,.94][index];
 const shell=[];
 for(const [j,e] of elements.entries()){
  const body=j<rows;
  const steps=body ? Math.max(1,Math.ceil((e.to[1]-e.from[1])/.12)) : 1;
  for(let k=0;k<steps;k++){
   const piece=structuredClone(e);
   const mix=(a,b,t)=>round(a+(b-a)*t);
   const t=(k+.5)/steps;
   piece.from[1]=mix(e.from[1],e.to[1],k/steps);
   piece.to[1]=mix(e.from[1],e.to[1],(k+1)/steps);
   if(body){
    const neighbor=elements[Math.max(0,Math.min(rows-1,j+(t<.5?-1:1)))];
    const y=(piece.from[1]+piece.to[1])/2;
    const bottom=elements[0].from[1],top=elements[rows-1].to[1];
    const edge=Math.min(y-bottom,top-y);
    const inset=Math.max(0,1-edge/.48)**2;
    const mid=(e.from[0]+e.to[0])/2;
    for(const end of ['from','to']){
     const x=mix(e[end][0],neighbor[end][0],Math.abs(t-.5));
     piece[end][0]=mix(x,mid,.32*inset);
    }
    // Crown the visible skin while retaining a flat mounting surface.
    const radius=(2*y-top-bottom)/(top-bottom);
    piece.from[2]=round(e.from[2]+.21*radius**2+.12*inset);
    for(const side of ['north','south','west','east']){
     const uv=piece.faces[side].uv;
     const [u,v,w,h]=uv;
     piece.faces[side].uv=[u,mix(v,h,1-(k+1)/steps),w,mix(v,h,1-k/steps)];
    }
   }
   for(const point of [piece.from,piece.to,piece.rotation?.origin].filter(Boolean)){
    point[0]=round(8+(point[0]-8)*width);
    point[2]=round(8+(point[2]-8)*depth);
   }
   if(piece.from.some((v,a)=>v>=piece.to[a]))throw Error('Invalid flight slice '+index+'/'+j);
   shell.push(piece);
  }
 }
 return shell;
}
const outputs={};let offset=0;
for(let i=0;i<counts.length;i++){
 const elements=shield.elements.slice(offset,offset+=counts[i]).map((e,j)=>{
  const shift=(v,k)=>v.map((n,a)=>round(round(n-shifts[i][a])+(corrections[i][j*9+k*3+a]||0)/1e5));
  return {...e,from:shift(e.from,0),to:shift(e.to,1),...(e.rotation?{rotation:{...e.rotation,origin:shift(e.rotation.origin,2)}}:{})};
 });
 const display={gui:{rotation:[15,205,0],translation:[0,0,0],scale:Array(3).fill(scales[i])},fixed:{rotation:[0,180,0],translation:[0,0,0],scale:[1,1,1]}};
 const name='aerial_v2_bit_'+String(i+1).padStart(2,'0');
 outputs[dir+name+'.json']={...shield,elements,display};
 outputs['resourcepack/assets/funnel/models/flight/'+name+'.json']={
  ...shield,elements:flightShell(elements,i),display
 };
 const ref=folder=>({type:'minecraft:model',model:'funnel:'+folder+'/'+name});
 outputs['resourcepack/assets/funnel/items/'+name+'.json']={model:{
  type:'minecraft:select',property:'minecraft:display_context',
  cases:[{when:'fixed',model:ref('flight')}],fallback:ref('item')
 }};
}
const blocking={...shield,display:structuredClone(shield.display)};
for(const key of ['firstperson_lefthand','firstperson_righthand','thirdperson_lefthand','thirdperson_righthand']){
 const d=blocking.display[key],first=key.startsWith('first');
 d.translation=first?[1,-.5,1.5]:[1,2.2,-6.8];d.scale=Array(3).fill(first?1.695:1.5);
}
outputs[dir+'aerial_v2_escutcheon_blocking.json']=blocking;
const check=process.argv.includes('--check');
for(const [file,model] of Object.entries(outputs)){
 const contents=JSON.stringify(model)+'\n';
 if(check){if(!fs.existsSync(file)||JSON.stringify(JSON.parse(fs.readFileSync(file,'utf8')))!==JSON.stringify(model)){console.error('STALE '+file);process.exitCode=1;}}
 else {fs.mkdirSync(path.dirname(file),{recursive:true});fs.writeFileSync(file,contents);}
}
if(!process.exitCode)console.log('V3 Escutcheon: 11 detached parts, 486 bit cubes + 5 handle cubes.');
