#!/usr/bin/env python3
"""Bake scripts/drag_tree_render.py's tree.npz into the 드래그 screen's pictures (DragCluster).

    python scripts/drag_tree_pack.py <dir with tree.npz>

A base (every lamp dark) and seven patches r0..r6 (pre-stage, stage, amber x3, green, red: what that lamp's light adds, glow
included, as the least alpha that gives it, so patches may overlap and fade), and tree.txt: each patch's x0 y0 x1 y1 on the
800 x 480 screen. The car gets them at 1x (PNG, Android 4.2), the phone at 2x (WebP, the dark base finer) in the same rects.
Prints each lamp's lit : dark contrast (WCAG, the mean over 80 % of the lens).
"""
import sys,numpy as np
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parent.parent;W,H,TOP=268,428,52
LIT=[1.35,1.35,1.75,1.75,1.75,1.65,1.75]   # each row's lit strength
ROWS=[(72,10,55),(99,10,55),(153,22,53),(204.5,22,53),(256,22,53),(307.5,22,53),(359,22,53)]   # drag_tree_render.py ROWS
def blur(a,sig):   # FFT gauss, zero outside
    p=int(sig*3)+1;b=np.pad(a,((p,p),(p,p),(0,0)));h,w=b.shape[:2];fy=np.fft.fftfreq(h)[:,None];fx=np.fft.rfftfreq(w)[None]
    g=np.exp(-2*(np.pi*sig)**2*(fy*fy+fx*fx))[...,None];return np.fft.irfft2(np.fft.rfft2(b,axes=(0,1))*g,s=(h,w),axes=(0,1))[p:-p,p:-p].clip(0).astype(np.float32)
def tone(x):   # a soft shoulder, the very bright towards white
    x=np.maximum(x,0);x=x+.10*np.maximum(x.mean(-1,keepdims=True)-.8,0);y=1-np.exp(-1.25*x);return np.where(y<=.0031308,12.92*y,1.055*np.maximum(y,1e-6)**(1/2.4)-.055)
def lum(p):return float((np.where(p<=.04045,p/12.92,((p+.055)/1.055)**2.4)@[.2126,.7152,.0722]).mean())
def pack(src):
    z=np.load(Path(src)/'tree.npz');base=z['base'].astype(np.float32);S=base.shape[1]/W;box=[]
    for K,dst,ext in ((1,ROOT/'apps/dashboard/assets/drag','png'),(2,ROOT/'apps/seconddisplay/drag','webp')):
        def down(a):return np.stack([np.asarray(Image.fromarray(a[...,i].astype(np.float32)).resize((W*K,H*K),Image.LANCZOS if S>K else Image.BICUBIC)) for i in range(a.shape[-1])],-1).clip(0,1)
        def save(a,mode,name):Image.fromarray((a*255+.5).astype(np.uint8),mode).save(dst/f'{name}.{ext}',**({'optimize':True} if ext=='png' else {'quality':98 if name=='base' else 90,'method':6}))
        dst.mkdir(parents=True,exist_ok=True);dark=down(tone(base));mem=W*H*4
        yy,xx=np.mgrid[0:H*K,0:W*K]/K;e=((1.12-np.hypot((xx-134)/150,(yy-160)/255))/.55).clip(0,1);e=np.minimum(e,((133.5-abs(xx+.5/K-134))/34).clip(0,1));e=(e*e*(3-2*e))[...,None]   # its edges melt into the screen's ground (the phone draws the side columns on outwards)
        bg=np.array([11,13,15])/255;b=(bg+(dark-bg)*e).astype(np.float32);save(b,'RGB','base')
        for i in range(7):
            L=z[f'r{i}'].astype(np.float32)*LIT[i];c=np.minimum(L,9);glow=.10*blur(c,2*S)+.075*blur(c,6*S)+.055*blur(c,17*S)
            d=np.clip(down(tone(base+L+glow))-dark,0,1);a=(d/np.maximum(1-b,.02)).max(-1).clip(0,1);a[a<.012]=0
            im=np.dstack([(b+d/np.maximum(a,1e-3)[...,None]).clip(0,1),a]);im[a==0]=0
            if K==1:ys,xs=np.where(a>0);box.append((int(xs.min()),int(ys.min()),int(xs.max())+1,int(ys.max())+1))
            x0,y0,x1,y1=box[i];mem+=(x1-x0)*(y1-y0)*4;save(im[y0*K:y1*K,x0*K:x1*K],'RGBA',f'r{i}')
            if K==1:
                y,r,x=ROWS[i];m=np.hypot(xx+.5-(134-x),yy+.5-(y-TOP))<r*.8;on=b*(1-a[...,None])+im[...,:3]*a[...,None]
                print(f'r{i} {(lum(on[m])+.05)/(lum(b[m])+.05):.1f} : 1   dark {lum(b[m]):.4f}  lit {lum(on[m]):.2f}')
        (dst/'tree.txt').write_text(''.join(f'{x0} {y0+TOP} {x1} {y1+TOP}\n' for x0,y0,x1,y1 in box),newline='\n')
        print(f'{K}x: {sum(f.stat().st_size for f in dst.iterdir())/1024:.0f} KB, {mem*K*K/1024:.0f} KB in memory')
if __name__=='__main__':pack(sys.argv[1])
