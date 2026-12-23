(function(root,factory){const api=factory();if(typeof module==='object')module.exports=api;else root.RR=api})(typeof globalThis!=='undefined'?globalThis:this,function(){
'use strict';
const W=960,H=480, TAU=Math.PI*2;
const COLORS=['#fbc83b','#ee454b','#4a8dff','#76d34a'];
const NAMES=['gialla','rossa','blu','verde'];
const mix=(a,b,t)=>a+(b-a)*t, mod=(n,m)=>((n%m)+m)%m, clamp=(n,a,b)=>Math.max(a,Math.min(b,n));
const point=(x,y)=>({x,y});const lerp=(a,b,t)=>point(mix(a.x,b.x,t),mix(a.y,b.y,t));
const angle=(a,b)=>Math.atan2(b.y-a.y,b.x-a.x);
const dist=(a,b)=>Math.hypot(a.x-b.x,a.y-b.y);
const angleMix=(a,b,t)=>a+Math.atan2(Math.sin(b-a),Math.cos(b-a))*t;
function line(a,b,n,breaks){const t=breaks||Array.from({length:n+1},(_,i)=>i/n);return Array.from({length:n},(_,i)=>({fn:u=>lerp(a,b,mix(t[i],t[i+1],u)),type:'straight'}));}
function arc(x,y,r,a,b,n){return Array.from({length:n},(_,i)=>({fn:u=>{const t=mix(a,b,(i+u)/n);return point(x+r*Math.cos(t),y+r*Math.sin(t))},type:'curve'}));}
function bezier(a,b,c,d,t){const u=1-t;return point(u*u*u*a.x+3*u*u*t*b.x+3*u*t*t*c.x+t*t*t*d.x,u*u*u*a.y+3*u*u*t*b.y+3*u*t*t*c.y+t*t*t*d.y)}
function curve(a,b,c,d,n){let samples=Array.from({length:101},(_,i)=>bezier(a,b,c,d,i/100));let lengths=[0];for(let i=1;i<samples.length;i++)lengths.push(lengths[i-1]+dist(samples[i],samples[i-1]));
function at(t){let l=t*lengths[100],i=1;while(i<100&&lengths[i]<l)i++;return lerp(samples[i-1],samples[i],(l-lengths[i-1])/(lengths[i]-lengths[i-1]||1))}
return Array.from({length:n},(_,i)=>({fn:u=>at((i+u)/n),type:'curve'}))}
function fromCenters(points){const n=points.length;
function at(i,t){let a=points[mod(i-1,n)],b=points[mod(i,n)],c=points[mod(i+1,n)],d=points[mod(i+2,n)];const q=(p0,p1,p2,p3)=>.5*((2*p1)+(-p0+p2)*t+(2*p0-5*p1+4*p2-p3)*t*t+(-p0+3*p1-3*p2+p3)*t*t*t);return point(q(a.x,b.x,c.x,d.x),q(a.y,b.y,c.y,d.y))}
return points.map((p,i)=>{const a=points[mod(i-1,n)],b=points[mod(i+1,n)];const straight=Math.abs(Math.sin(angle(a,p)-angle(p,b)))<.05;return{fn:u=>u<.5?at(i-1,u+.5):at(i,u-.5),type:straight?'straight':'curve',key:'p'+p.x+'_'+p.y}})}
function makeTrack(id,sections,opts){const n=sections.length;const cells=sections.map((s,i)=>{const p=s.fn(.5),heading=angle(s.fn(.47),s.fn(.53));return {i,x:p.x,y:p.y,heading,type:s.type,key:s.key||String(i),fn:s.fn}});const sharedKeys=new Set(cells.filter((c,i)=>cells.some((v,j)=>j!==i&&v.key===c.key)).map(c=>c.key));return {id,name:id.toUpperCase(),cells,n,sharedKeys, ...opts}}
const ponza=makeTrack('ponza',[
...line(point(258,132),point(702,132),6),...arc(702,240,108,-Math.PI/2,Math.PI/2,4),
...line(point(702,348),point(258,348),6),...arc(258,240,108,Math.PI/2,Math.PI*1.5,4)
],{width:71,oil:2,birds:1,gas:2,subtitle:'COUNTRY DERBY',code:'PZ',carW:39,carH:17});
const A=point(227,124),B=point(733,356),C=point(733,124),D=point(227,356);
const eight=[0,.12,.24,.36,.44,.56,.68,.82,1];
const g1=line(A,B,8,eight),g2=line(C,D,8,eight);g1[4].key=g2[4].key='cross';
const goldstone=makeTrack('goldstone',[...g1,...curve(B,point(855,412),point(855,68),C,5),...g2,...curve(D,point(105,412),point(105,68),A,5)],{width:63,oil:3,birds:2,gas:3,subtitle:'ENGLISH GARDEN',code:'GS',carW:31,carH:14});
const sp=[[180,90],[250,90],[320,90],[390,90],[390,155],[390,220],[390,285],[390,350],[460,350],[530,350],[600,350],[670,350],[670,285],[670,220],[670,155],[670,90],[740,90],[810,90],[850,125],[850,190],[850,250],[810,285],[740,285],[670,285],[600,285],[530,285],[460,285],[390,285],[320,285],[250,285],[250,350],[180,350],[110,350],[110,285],[110,220],[110,155],[110,90]].map(p=>point(...p));
const suora=makeTrack('suora',fromCenters(sp),{width:48,oil:4,birds:3,gas:4,subtitle:'RIVIERA GRAND PRIX',code:'SU',carW:29,carH:11.5});
const TRACKS={ponza,goldstone,suora};
function cellAt(track,p){return track.cells[mod(p,track.n)]}
function physicalKey(track,p){return cellAt(track,p).key}
function regularLanePoint(track,p,id){let c=cellAt(track,p),off=(id-1.5)*(track.width*.21);return {x:c.x-Math.sin(c.heading)*off,y:c.y+Math.cos(c.heading)*off,a:c.heading}}
function lanePoint(track,p,id){const c=cellAt(track,p);if(track.sharedKeys.has(c.key)){const off=track.width*.18;return {x:c.x+(id%2?off:-off),y:c.y+(id>=2?off:-off),a:c.heading}}return regularLanePoint(track,p,id)}
function uniqueCells(track){return track.cells.filter((c,i,a)=>a.findIndex(v=>v.key===c.key)===i)}
function rngInt(rng,n){return Math.floor(rng()*n)}
function createState(trackId,laps,drivers,rng=Math.random){
 const track=TRACKS[trackId];if(!track)throw Error('track');const state={track,laps:clamp(Number(laps)||1,1,3),cars:COLORS.map((color,id)=>({id,color,name:drivers[id]?.name||('CPU '+(id+1)),human:!!drivers[id]?.human,pos:0,cooldown:0,turns:0})),turn:0,round:0,objects:new Map,lapSpawn:0,finish:null,serial:0,rng};spawn(state,'oil',track.oil);spawn(state,'gas',track.gas);spawn(state,'bird',track.birds);return state}
function freeCells(s){return uniqueCells(s.track).filter(c=>c.key!==s.track.cells[0].key&&!s.objects.has(c.key))}
function place(s,type,id=null){const cells=freeCells(s);if(!cells.length)return null;const c=cells[rngInt(s.rng,cells.length)];const o={id:id??++s.serial,type,key:c.key,cell:c.i};s.objects.set(c.key,o);return o}
function spawn(s,type,n){const o=[];for(let i=0;i<n;i++){let p=place(s,type);if(p)o.push(p)}return o}
function beginTurn(s){const c=s.cars[s.turn];c.turns++;if(c.cooldown>0)c.cooldown--;return c}
function ready(c){return c.cooldown===0}
function useTurbo(c){if(!ready(c))return false;c.cooldown=3;return true}
function roll(rng=Math.random){return 1+rngInt(rng,6)}
function objectAt(s,p){return s.objects.get(physicalKey(s.track,p))}
function takeObject(s,p,type){const o=objectAt(s,p);if(o&&(!type||o.type===type)){s.objects.delete(o.key);return o}return null}
function moveStep(s,id,dir){
 const c=s.cars[id],old=c.pos;c.pos+=dir;const crossed=dir>0&&mod(c.pos,s.track.n)===0;const backCross=dir<0&&mod(old,s.track.n)===0;
 let spawned=[],lastLap=false,win=false;
 if(crossed||backCross)c.cooldown=0;
 if(crossed){
   const laps=Math.floor(c.pos/s.track.n);
   if(laps>=s.laps&&s.finish===null){s.finish=id;win=true}
   else if(laps>s.lapSpawn&&laps>0&&s.finish===null){s.lapSpawn=laps;lastLap=laps===s.laps-1;spawned=[...spawn(s,'oil',s.track.oil),...spawn(s,'gas',1)]}
 }
 return {car:c,old,crossed,backCross,lastLap,win,spawned,cell:cellAt(s.track,c.pos),others:s.cars.filter(v=>v.id!==id&&physicalKey(s.track,v.pos)===physicalKey(s.track,c.pos))}
}
function rank(s){return [...s.cars].sort((a,b)=>{if(a.id===s.finish)return -1;if(b.id===s.finish)return 1;return b.pos-a.pos||a.id-b.id})}
function advanceTurn(s){s.turn=(s.turn+1)%4;if(s.turn===0)s.round++;return s.turn}
return {W,H,TAU,COLORS,NAMES,TRACKS,mod,clamp,mix,lerp,angle,angleMix,dist,cellAt,physicalKey,lanePoint,regularLanePoint,uniqueCells,createState,place,spawn,beginTurn,ready,useTurbo,roll,objectAt,takeObject,moveStep,rank,advanceTurn};
});
