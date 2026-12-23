// The app's final sound (cli page: the car's values, the app's own stage and all) against the owner's pages given the same crank speed,
// pedal and gear: third-octave levels. Writes tests/native/page_levels.txt, which test_native.py holds the C to without the pages.
// Beside the head unit's, the phone's own (I30_FULL: the reverb at the whole rate). ALL=1: every engine, page_levels.txt left alone.
//   node tests/native/page.mjs <folder with synth_a.html and synth_b/> <cli> [keep the sounds in this folder]
import fs from 'fs';import os from 'os';import path from 'path';import vm from 'vm';import {spawnSync} from 'child_process';import {createRequire} from 'module';
const [dir,cli,keep]=process.argv.slice(2),SR=44100,BL=128,VOL=.4,CEIL=.9,tmp=keep||fs.mkdtempSync(path.join(os.tmpdir(),'page-')),require=createRequire(import.meta.url);
let seed=1234567;Math.random=()=>{seed^=seed<<13;seed^=seed>>>17;seed^=seed<<5;return seed/2147483648*.5+.5;};
const html=fs.readFileSync(path.join(dir,'synth_a.html'),'utf8').split(/\r?\n/),i0=html.findIndex(l=>/^class Bang /.test(l)),i1=html.findIndex((l,i)=>i>i0&&l.startsWith('</script>'));
const A=vm.runInThisContext('(()=>{'+html.slice(i0,i1).join('\n')+'\nreturn {EngineCore,ENGINES}})()'),D=require(path.resolve(dir,'synth_b/engine-dsp.js'));
const run=(...a)=>{const r=spawnSync(cli,a.map(String),{encoding:'utf8'});if(r.status)throw Error(a.join(' ')+': '+r.status+r.stderr);return r.stdout.trim();};
const f32=f=>{const b=fs.readFileSync(f);return new Float32Array(b.buffer.slice(b.byteOffset,b.byteOffset+b.length));};
export function levels(x){   // dB of 30 third octaves from 25 Hz, both channels, from the 2nd second on
  const N=8192,o=new Float64Array(30);for(let c=0;c<2;c++)for(let p=2*SR;p+N<=x.length/2;p+=N/2){const re=new Float64Array(N),im=new Float64Array(N);for(let i=0;i<N;i++)re[i]=x[(p+i)*2+c]*(.5-.5*Math.cos(2*Math.PI*i/N));fft(re,im);
    for(let i=1;i<N/2;i++){const b=Math.round(3*Math.log2(i*SR/N/25));if(b>=0&&b<30)o[b]+=re[i]*re[i]+im[i]*im[i];}}
  return [...o].map(v=>10*Math.log10(v+1e-9));}
function fft(re,im){const n=re.length;for(let i=1,j=0;i<n;i++){let b=n>>1;for(;j&b;b>>=1)j^=b;j^=b;if(i<j){[re[i],re[j]]=[re[j],re[i]];}}
  for(let l=2;l<=n;l<<=1){const w=-2*Math.PI/l;for(let k=0;k<l/2;k++){const c=Math.cos(w*k),s=Math.sin(w*k);for(let i=k;i<n;i+=l){const j=i+l/2,r=re[j]*c-im[j]*s,m=re[j]*s+im[j]*c;re[j]=re[i]-r;im[j]=im[i]-m;re[i]+=r;im[i]+=m;}}}}
function page(kind,k,frames){   // the page's core on those frames, then its graph (cli fx, checked against a browser: fx.mjs)
  const b=fs.readFileSync(frames),q=new Float64Array(b.buffer.slice(b.byteOffset,b.byteOffset+b.length)),n=q.length/20,ch=[...Array(kind==='a'?4:2)].map(()=>new Float32Array(n*BL));let i=0;
  const f=()=>q.subarray(20*i,20*++i),block=j=>ch.map(x=>x.subarray(j*BL,j*BL+BL));
  if(kind==='a'){const e=A.ENGINES[k],{def,...plain}=e,c=new A.EngineCore(SR);c.load(plain,{...def});c.on=true;c.mode='A';
    c.physics=function(dt){const r=f();if(r[17]&1)this.bang.when('up',this.amt,r[7]);if(r[17]&4)this.bang.when('lim',this.amt);this.cut=r[13];this.cold=r[8];this.over=!!r[14];this.gear=r[15];this.rpm=r[0];this.thr=r[1];this.spool=r[3];this.bov=r[9];this.bang.when('',this.amt,r[6],dt,this.thr,this.over,this.cut);};
    for(let j=0;j<n;j++)c.render(...block(j));}
  else{const id=Object.keys(D.ENGINES)[k],rig=new D.EngineRig(SR);
    rig.car={e:D.ENGINES.v8x,ev:[],state:'run',tState:9,fuel:0,load(x){this.e=D.ENGINES[x];},step(){const r=f();this.rpm=r[0];this.thr=r[1];this.load_=r[2];this.boost=r[3];this.v=r[4];this.torque=r[5]*this.e.tq;this.fired=!!r[11];this.cutFuel=!!r[12];this.gear=r[15];this.fuel=r[18];
      for(const [bit,ev] of [[1,'up'],[2,'down'],[8,'bov'],[4,'lim']])if(r[17]&bit)this.ev.push(ev);this.bovB=r[10];}};
    rig.rpm0=0;if(id!=='v8x')rig.msg({t:'engine',id});rig.msg({t:'mode',v:'phys'});rig.msg({t:'vol',v:VOL});for(let j=0;j<n;j++)rig.block(...block(j));}
  const x=new Float32Array(n*BL*ch.length);ch.forEach((c,p)=>c.forEach((v,t)=>x[t*ch.length+p]=v));const core=path.join(tmp,'core'),out=path.join(tmp,`${kind}${k}_page_${path.basename(frames,'.frames')}`);
  fs.writeFileSync(core,Buffer.from(x.buffer));run('fx',kind,SR,core,out,0,1,VOL);return f32(out);}
const lines=[],all=process.env.ALL,every=(kind,n)=>[...Array(n).keys()].map(k=>[kind,k]);let worst=0;
for(const [kind,k] of all?[...every('a',8),...every('b',9)]:[['b',0],['b',5],['a',0],['a',4]])for(const drive of ['idle','pull']){
  const out=path.join(tmp,`${kind}${k}_${drive}`),said=run('page',kind,k,drive,out,0,VOL),now=levels(f32(out)),ref=levels(page(kind,k,out+'.frames').map(v=>v*CEIL)),top=Math.max(...ref),off=now.map((v,i)=>ref[i]>top-50?Math.abs(v-ref[i]):0);
  run('page',kind,k,drive,out+'_cut',150,VOL);const cut=levels(f32(out+'_cut')),was=cut.map((v,i)=>ref[i]>top-50?Math.abs(v-ref[i]):0),m=Math.max(...off);worst=Math.max(worst,m);
  process.env.I30_FULL='1';run('page',kind,k,drive,out+'_phone',0,VOL);delete process.env.I30_FULL;const ph=levels(f32(out+'_phone')).map((v,i)=>ref[i]>top-50?Math.abs(v-ref[i]):0),pm=Math.max(...ph);worst=Math.max(worst,pm);
  console.log(`${kind}${k} ${drive}: ${said}; third octaves off by at most ${m.toFixed(2)} dB, the phone's ${pm.toFixed(2)} dB, with the old sounds' 150 Hz cut ${Math.max(...was).toFixed(1)} dB`);
  lines.push([kind,k,drive,...ref.map(v=>v.toFixed(1))].join(' '));}
if(!all)fs.writeFileSync(new URL('page_levels.txt',import.meta.url),lines.join('\n')+'\n');process.exitCode=worst>1.5?1:0;
