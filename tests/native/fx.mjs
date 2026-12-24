// The pages' Web Audio graph in Chrome (OfflineAudioContext, no sound) against rig.c's mix, on the cores' own output.
//   node tests/native/fx.mjs <folder with synth_a.html and synth_b/> <cli> [chrome.exe]
import fs from 'fs';import os from 'os';import path from 'path';import http from 'http';import {execFileSync,spawn} from 'child_process';
const [dir,cli,chrome='C:/Program Files/Google/Chrome/Application/chrome.exe']=process.argv.slice(2),SR=44100,tmp=fs.mkdtempSync(path.join(os.tmpdir(),'synthfx-'));
const a=fs.readFileSync(path.join(dir,'synth_a.html'),'utf8'),b=fs.readFileSync(path.join(dir,'synth_b/app.js'),'utf8');
const fn=(s,h)=>{const i=s.indexOf(h);let d=0,j=s.indexOf('{',i);for(let k=j;;k++){if(s[k]==='{')d++;if(s[k]==='}'&&!--d)return s.slice(i,k+1);}};
// a drive for the core: a pull, the limiter, an overrun with pops
const dt=128/SR,frames=[];let fuel=0;
for(let i=0;i*dt<3.2;i++){const t=i*dt,red=9000,cut=t>1.6&&t<1.9&&(t*12%1<.5),over=t>2,n=t<1.6?.2+.8*t/1.6:t<2?1:1-.4*(t-2),thr=over?0:1,ev=cut&&!(frames.length&&frames[frames.length-1][13])?4:0;
  frames.push([n*red,thr,thr,0,30,.7,n,n,.12,0,0,cut||over?0:1,over?1:0,cut?1:0,over?1:0,3,1,ev,dt*(over?-.55:1.6*thr*n),0]);}
const fi=path.join(tmp,'f');fs.writeFileSync(fi,Buffer.from(Float64Array.from(frames.flat()).buffer));
execFileSync(cli,['core','a',4,SR,fi,path.join(tmp,'a'),1.8,.25,.25,1,2,0,1,.8,.6].map(String));execFileSync(cli,['core','b',5,SR,fi,path.join(tmp,'b'),2,6,4,0,1,1,1,1,1,.35,1].map(String));
const cases=[['a',0,0,.6],['a',1,0,.6],['a',2,0,1],['b',0,1,1],['b',1,2,1],['b',2,0,1]],b64=f=>fs.readFileSync(f).toString('base64');
for(const [k,...c] of cases)execFileSync(cli,['fx',k,SR,path.join(tmp,k),path.join(tmp,'o'+k+c[0]),...c].map(String));
const page=`<body><script>
const f32=s=>new Float32Array(Uint8Array.from(atob(s),c=>c.charCodeAt(0)).buffer),IN={a:f32('${b64(path.join(tmp,'a'))}'),b:f32('${b64(path.join(tmp,'b'))}')};
const OUT={${cases.map(([k,v])=>`${k+v}:f32('${b64(path.join(tmp,'o'+k+v))}')`)}},SR=${SR},$=null;
let seed=1;Math.random=()=>{seed^=seed<<13;seed^=seed>>>17;seed^=seed<<5;return seed/2147483648*.5+.5;};
let ctx;${fn(a,'function tunnel()')}
${fn(a,'function echo()')}
${fn(b,'function impulse(ctx, kind)')}
const WET={dry:0,circuit:.30,tunnel:.62},VW=[1,.28,.7,1.25];
async function run(k,view,space,vol){
  const ch=k==='a'?4:2,x=IN[k],n=Math.floor(x.length/ch/2048)*2048;ctx=new OfflineAudioContext(2,n,SR);
  const src=[0,2].slice(0,ch/2).map(c=>{const b=ctx.createBuffer(2,n,SR);for(let q=0;q<2;q++){const d=b.getChannelData(q);for(let i=0;i<n;i++)d[i]=x[i*ch+c+q];}const s=ctx.createBufferSource();s.buffer=b;s.start();return s;});
  if(k==='a'){const cabin=view===1,tun=view===2;
    const cab=ctx.createBiquadFilter();cab.type='lowpass';cab.Q.value=.5;cab.frequency.value=cabin?850:18000;const wide=ctx.createBiquadFilter();wide.type='lowshelf';wide.frequency.value=160;wide.gain.value=cabin?5:0;
    const G=v=>{const g=ctx.createGain();g.gain.value=v;return g;},dry=G(tun?.7:cabin?.85:1),wet=G(tun?.75:cabin?.05:.07),cv=ctx.createConvolver();seed=0x2545f49;cv.buffer=tunnel();
    const cp=ctx.createDynamicsCompressor();cp.threshold.value=-16;cp.ratio.value=4;cp.attack.value=.004;cp.release.value=.18;const g=vol*vol*1.6,V=G(g);
    src[0].connect(cab);cab.connect(wide);wide.connect(dry);wide.connect(cv);cv.connect(wet);dry.connect(cp);wet.connect(cp);cp.connect(V);V.connect(ctx.destination);
    const lim=ctx.createDynamicsCompressor(),hp=ctx.createBiquadFilter(),ec=ctx.createConvolver();lim.threshold.value=-7;lim.knee.value=6;lim.ratio.value=14;lim.attack.value=.002;lim.release.value=.11;
    hp.type='highpass';hp.frequency.value=140;ec.normalize=false;seed=0x2545f49+1;ec.buffer=echo();const pLow=ctx.createBiquadFilter();pLow.type='lowpass';pLow.Q.value=.5;pLow.frequency.value=cabin?1100:18000;
    const pDry=G(cabin?.62:tun?.7:1),pWet=G(cabin?.08:tun?0:.3),pVol=G(Math.min(g,1));
    src[1].connect(pLow);pLow.connect(pDry);pLow.connect(cv);pLow.connect(hp);hp.connect(ec);ec.connect(pWet);pDry.connect(lim);pWet.connect(lim);lim.connect(pVol);pVol.connect(ctx.destination);
  }else{const mix=ctx.createGain(),wet=ctx.createGain(),conv=ctx.createConvolver(),cut=ctx.createBiquadFilter(),lim=ctx.createDynamicsCompressor(),sp=['dry','circuit','tunnel'][space];
    conv.normalize=false;wet.gain.value=WET[sp]*VW[view];cut.type='highpass';cut.frequency.value=140;lim.threshold.value=-7;lim.knee.value=6;lim.ratio.value=14;lim.attack.value=.002;lim.release.value=.11;
    if(sp!=='dry'){seed=0x2545f49+(sp==='tunnel'?1:0);conv.buffer=impulse(ctx,sp);}
    src[0].connect(mix);if(sp!=='dry')src[0].connect(cut).connect(conv).connect(wet).connect(mix);mix.connect(lim).connect(ctx.destination);}
  const r=await ctx.startRendering(),L=r.getChannelData(0),R=r.getChannelData(1),o=OUT[k+view];let d=0,s=0,m=0,best=0;
  for(let i=0;i<n;i++)for(const [c,y] of [[0,L],[1,R]]){const e=o[i*2+c]-y[i];d+=e*e;s+=y[i]*y[i];m=Math.max(m,Math.abs(e));best=Math.max(best,Math.abs(y[i]));}
  return 'FX '+k+' view '+view+' space '+space+' err '+(10*Math.log10(d/s)).toFixed(1)+' dB max '+m.toExponential(1)+' peak '+best.toFixed(3);
}
(async()=>{const o=[];for(const c of ${JSON.stringify(cases)})try{o.push(await run(...c));}catch(e){o.push('FX '+c+' '+e);}await fetch('/done',{method:'POST',body:o.join('\\n')});})();
</script></body>`;
let done;const got=new Promise(r=>done=r),srv=http.createServer((q,r)=>{if(q.method==='POST'){let t='';q.on('data',d=>t+=d);q.on('end',()=>{r.end();done(t);});}else{r.setHeader('content-type','text/html; charset=utf-8');r.end(page);}}).listen(0,'127.0.0.1');
await new Promise(r=>srv.on('listening',r));
const p=spawn(chrome,['--headless=new','--disable-gpu','--mute-audio','--no-first-run','--user-data-dir='+path.join(tmp,'prof'),'http://127.0.0.1:'+srv.address().port+'/'],{stdio:'ignore'});
const text=await Promise.race([got,new Promise(r=>setTimeout(()=>r('no answer in 60 s'),60000))]);p.kill();srv.close();srv.closeAllConnections();console.log(text);
const e=[...text.matchAll(/err (-?[\d.]+)/g)].map(x=>+x[1]);process.exitCode=e.length===cases.length&&e.every(x=>x<-40)?0:1;
try{fs.rmSync(tmp,{recursive:true,maxRetries:5,retryDelay:300});}catch{/* Chrome still lets go of its profile */}
