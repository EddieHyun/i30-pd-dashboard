// The owner's pages against the C port: the same frames and seeds into both, waveform and third-octave levels compared.
//   node tests/native/compare.mjs <folder with synth_a.html and synth_b/> <cli> [json out] [only: a|b] [48000]
import fs from 'fs';import os from 'os';import path from 'path';import vm from 'vm';import {spawnSync} from 'child_process';import {createRequire} from 'module';
const [dir,cli,json,only,srA]=process.argv.slice(2),SR=+srA||44100,BLOCK=128,dt=BLOCK/SR,tmp=fs.mkdtempSync(path.join(os.tmpdir(),'synth-'));
const require=createRequire(import.meta.url);
const xs=s=>{s^=s<<13;s^=s>>>17;s^=s<<5;return s;};let seed=1;Math.random=()=>{seed=xs(seed);return seed/2147483648*.5+.5;};
const html=fs.readFileSync(path.join(dir,'synth_a.html'),'utf8').split(/\r?\n/);
const i0=html.findIndex(l=>/^class Bang /.test(l)),i1=html.findIndex((l,i)=>i>i0&&l.startsWith('</script>'));
const A=vm.runInThisContext('(()=>{'+html.slice(i0,i1).join('\n')+'\nreturn {EngineCore,ENGINES}})()');
const D=require(path.resolve(dir,'synth_b/engine-dsp.js'));
const clamp=(x,a,b)=>x<a?a:x>b?b:x;
// a drive: idle, a pull to the limiter, an upshift, overrun, a blip, a cruise
export function drive(idle,red){
  const f=[];let rpm=idle,thr=0,load=.05,boost=0,bov=0,over=0,armed=1,prev=rpm,lim=0;const T=5.6;
  for(let i=0;i*dt<T;i++){
    const t=i*dt;let tr=0,ev=0,cut=0,cold=1,want=0;
    if(t<.6)tr=idle*(1+.01*Math.sin(t*9));
    else if(t<2.6){tr=idle+(red-idle)*(t-.6)/2;want=1;}
    else if(t<2.9){const k=((t-2.6)/.08)%1;tr=red*(1.0-.01*k);want=1;cut=k<.5?1:0;cold=.12;if(cut&&!lim)ev|=4;lim=cut;}
    else if(t<3.05){tr=red*(1-.3*(t-2.9)/.15);want=.4;cut=1;cold=.85;if(f.length&&f[f.length-1][20]<2.9)ev|=1;}
    else if(t<3.6){tr=red*(.7+.1*(t-3.05));want=.6;}
    else if(t<4.6){tr=red*(.755-.35*(t-3.6));want=0;}
    else if(t<4.8){tr=red*(.405+.8*(t-4.6));want=1;if(f[f.length-1][20]<4.6)ev|=2;}
    else{tr=red*.5;want=.25;}
    const n0=prev/red;rpm+=(tr-rpm)*Math.min(1,dt/.02);thr+=(want-thr)*Math.min(1,dt/.03);if(thr<1e-9)thr=0;
    const n=rpm/red;over=thr<.02&&rpm>idle*(over?1.45:1.9)?1:0;const fired=cut||over?0:1;
    load+=((fired?Math.max(.05,thr):0)-load)*Math.min(1,dt/.03);
    boost+=(thr*Math.min(1,n*1.7)-boost)*(1-Math.exp(-dt/.3));let bv=0;
    if(boost>.34&&thr<.25&&armed){ev|=8;bv=boost;bov=boost;boost*=.45;armed=0;}if(thr>.5)armed=1;bov*=Math.exp(-dt/.16);
    f.push([rpm,thr,load,boost,rpm/red*50,.8*thr-.1,n0,n0,cold,bov,bv,fired,over,cut,over,t<.6?0:3,1,ev,dt*(fired?1.6*thr*n:-.55),0,t]);prev=rpm;
  }
  return f;
}
const pack=f=>{const b=new Float64Array(f.length*20);f.forEach((r,i)=>b.set(r.slice(0,20),i*20));return Buffer.from(b.buffer);};
function run(k,e,frames,par){
  const fi=path.join(tmp,'f'),fo=path.join(tmp,'o');fs.writeFileSync(fi,pack(frames));
  const r=spawnSync(cli,['core',k,e,SR,fi,fo,...par].map(String),{encoding:'utf8'});if(r.status)throw Error('cli '+r.status+r.stderr);
  const b=fs.readFileSync(fo);return {x:new Float32Array(b.buffer.slice(b.byteOffset,b.byteOffset+b.length)),log:r.stderr};
}
function fft(re,im){const n=re.length;for(let i=1,j=0;i<n;i++){let b=n>>1;for(;j&b;b>>=1)j^=b;j^=b;if(i<j){[re[i],re[j]]=[re[j],re[i]];[im[i],im[j]]=[im[j],im[i]];}}
  for(let l=2;l<=n;l<<=1){const w=-2*Math.PI/l;for(let k=0;k<l/2;k++){const c=Math.cos(w*k),s=Math.sin(w*k);for(let i=k;i<n;i+=l){const j=i+l/2,r=re[j]*c-im[j]*s,m=re[j]*s+im[j]*c;re[j]=re[i]-r;im[j]=im[i]-m;re[i]+=r;im[i]+=m;}}}}
export function bands(x){const N=8192,o=new Float64Array(30);for(let p=0;p+N<=x.length;p+=N/2){const re=new Float64Array(N),im=new Float64Array(N);for(let i=0;i<N;i++)re[i]=x[p+i]*(.5-.5*Math.cos(2*Math.PI*i/N));fft(re,im);
    for(let i=1;i<N/2;i++){const b=Math.round(3*Math.log2(i*SR/N/25));if(b>=0&&b<30)o[b]+=re[i]*re[i]+im[i]*im[i];}}return o;}
const rms=x=>{let s=0;for(const v of x)s+=v*v;return Math.sqrt(s/x.length);};
function compare(name,ref,x){
  if(ref.length!==x.length)throw Error(name+' length '+ref.length+' '+x.length);
  let d=0,s=0,m=0,nan=0;for(let i=0;i<x.length;i++){const e=x[i]-ref[i];d+=e*e;s+=ref[i]*ref[i];m=Math.max(m,Math.abs(e));if(!Number.isFinite(x[i]))nan++;}
  const a=bands(ref),b=bands(x),top=Math.max(...a);let bd=0;for(let i=0;i<30;i++)if(a[i]>top*1e-6)bd=Math.max(bd,Math.abs(10*Math.log10(b[i]/a[i])));
  return {name,err:s?10*Math.log10(d/s+1e-30):0,max:m,band:bd,rms:rms(ref),nan};
}
const pick=(x,n,c)=>x.filter((_,i)=>i%n===c);
const rows=[];
if(only!=='b')for(const [k,e] of A.ENGINES.entries()){
  const fr=drive(e.idle,e.limit),{def,...plain}=e,t={...e.def,pops:2,turbo:e.def.turbo||.5},c=new A.EngineCore(SR);c.load(plain,t);c.seed=1;c.bang.seed=0x3c6ef35;c.on=true;c.mode='A';let i=0;
  c.physics=function(){const f=fr[i++];
    if(f[17]&1)this.bang.when('up',this.amt,f[7]);if(f[17]&4)this.bang.when('lim',this.amt);this.cut=f[13];this.cold=f[8];this.over=!!f[14];this.gear=f[15];this.rpm=f[0];this.thr=f[1];this.spool=f[3];this.bov=f[9];
    this.bang.when('',this.amt,f[6],dt,this.thr,this.over,this.cut);};
  const o=[[],[],[],[]].map(()=>new Float32Array(fr.length*BLOCK)),t0=performance.now();
  for(let b=0;b<fr.length;b++)c.render(...o.map(x=>x.subarray(b*BLOCK,b*BLOCK+BLOCK)));
  const js=(performance.now()-t0)/1e3/(fr.length*dt),r=run('a',k,fr,['pipe','muffler','uneven','rough','pops','turbo','exhaust','intake','mech'].map(q=>t[q]));
  for(const [n,c0] of [['main',0],['pops',2]]){const q=compare('A '+e.id+' '+n,Float32Array.from([...o[c0],...o[c0+1]]),Float32Array.from([...pick(r.x,4,c0),...pick(r.x,4,c0+1)]));q.js=js;q.cpu=+r.log.match(/cpu ([\d.]+)/)[1];rows.push(q);}
}
if(only!=='a')for(const [k,id] of Object.keys(D.ENGINES).entries())for(const [mi,mode] of [[2,'phys'],[0,'loop'],[1,'grain']]){
  const e=D.ENGINES[id],fr=drive(e.idle,e.red),view=['chase','cabin','tail','track'][mi===2?k%4:0],rig=new D.EngineRig(SR);let i=0;
  const car={e:D.ENGINES.v8x,ev:[],state:'run',tState:9,fuel:0,load(q){this.e=D.ENGINES[q];},step(){const f=fr[i++];this.rpm=f[0];this.thr=f[1];this.load_=f[2];this.boost=f[3];this.v=f[4];this.torque=f[5]*this.e.tq;this.fired=!!f[11];this.cutFuel=!!f[12];this.gear=f[15];
    if(f[17]&1)this.ev.push('up');if(f[17]&2)this.ev.push('down');if(f[17]&8){this.ev.push('bov');this.bovB=f[10];}if(f[17]&4)this.ev.push('lim');this.fuel=clamp(this.fuel+f[18],0,1);}};
  rig.car=car;rig.rpm0=0;if(id!=='v8x')rig.msg({t:'engine',id});rig.msg({t:'mode',v:mode});rig.msg({t:'view',v:view});rig.msg({t:'pipe',v:1.1});rig.msg({t:'muff',v:.3});
  if(mode!=='phys'){seed=0x51f15e;rig.msg({t:'bank',bank:D.recordBank(id,SR,{muff:.3,pipe:1.1})});}
  seed=0x1234567;const L=new Float32Array(fr.length*BLOCK),R=new Float32Array(fr.length*BLOCK),t0=performance.now();
  for(let b=0;b<fr.length;b++)rig.block(L.subarray(b*BLOCK,b*BLOCK+BLOCK),R.subarray(b*BLOCK,b*BLOCK+BLOCK));
  const js=(performance.now()-t0)/1e3/(fr.length*dt),r=run('b',k,fr,[mi,6,4,['chase','cabin','tail','track'].indexOf(view),1,1,1,1,1.1,.3,1]);
  const q=compare('B '+id+' '+mode+' '+view,Float32Array.from([...L,...R]),Float32Array.from([...pick(r.x,2,0),...pick(r.x,2,1)]));q.js=js;q.cpu=+r.log.match(/cpu ([\d.]+)/)[1];q.bake=+(r.log.match(/bake ([\d.]+)/)||[])[1]||0;rows.push(q);
}
for(const q of rows)console.log(q.name.padEnd(22),'err',q.err.toFixed(1).padStart(7),'dB  max',q.max.toExponential(1),' band',q.band.toFixed(3),'dB  rms',q.rms.toFixed(4),' nan',q.nan,' js',q.js.toFixed(3),' c',q.cpu.toFixed(4),q.bake?'bake '+q.bake.toFixed(2):'');
if(json&&json!=='-')fs.writeFileSync(json,JSON.stringify(rows));
fs.rmSync(tmp,{recursive:true});
process.exitCode=rows.some(q=>q.nan||q.err>-40)?1:0;
