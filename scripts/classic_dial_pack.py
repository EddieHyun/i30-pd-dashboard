#!/usr/bin/env python3
"""scripts/classic_dial_render.py's renders (2x) into the pictures 클래식 입체 loads (Dial3d).

    python scripts/classic_dial_pack.py <render dir> [<png dir>]

The car gets them at 1x (PNG, the body JPEG), the phone at 2x (WebP) with the two bottom rows once more, cut in the middle
(foot). <png dir>: the phone's as PNG / JPEG instead, for the PC preview, which reads no WebP.
"""
import sys,numpy as np
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parent.parent
TILES=[(12,138),(141,138),(12,266),(141,266),(538,138),(667,138),(538,266),(667,266)]   # left, top (Tiles.RECTS)
def fit(i,w,h):return i if i.size==(w,h) else i.resize((w,h),Image.LANCZOS)
def light(p,w,h):   # a grey render of light alone -> white with that much alpha
    a=np.asarray(Image.open(p),dtype=float);a=a/(65535 if a.max()>255 else 255);a=np.where(a<.012,0,a)
    if w==h:y,x=np.mgrid[0:a.shape[0],0:a.shape[1]]/a.shape[0]*260-130;a=a*np.clip((115-np.hypot(x,y))/12,0,1)   # none of it on the rim: a coloured line there read as a second scale
    o=Image.new('RGBA',(w,h),(255,255,255,0));o.putalpha(fit(Image.fromarray((np.clip(a,0,1)*255).round().astype('uint8')),w,h));return o
def rgba(p,w,h):   # premultiplied while it shrinks: no dark or light fringe
    a=np.asarray(Image.open(p).convert('RGBA'),dtype=np.float32)/255;a=a.copy();a[...,:3]*=a[...,3:]
    a=np.clip(np.stack([np.asarray(fit(Image.fromarray(a[...,k]),w,h)) for k in range(4)],-1),0,1);al=np.where(a[...,3:]<.012,0,a[...,3:]);c=np.where(al>0,a[...,:3]/np.maximum(al,1e-4),0)
    return Image.fromarray((np.clip(np.concatenate([c,al],-1),0,1)*255).round().astype('uint8'),'RGBA')
def pack(src,dst,K,webp):
    dst.mkdir(parents=True,exist_ok=True);rgb=lambda n:Image.open(src/(n+'.png')).convert('RGB')
    def save(i,n):
        if webp:i.save(dst/(n+'.webp'),quality=97 if n in('body','foot','groove') else 92,method=6)   # dark slopes: no blocks
        elif n in('body','foot'):i.save(dst/(n+'.jpg'),quality=93,subsampling=0,optimize=True)
        else:i.save(dst/(n+'.png'),optimize=True)
    save(fit(rgb('body'),800*K,428*K),'body')
    if K>1:save(fit(rgb('foot'),800*K,92*K),'foot')
    s=Image.new('RGB',(8*110*K,14*K))   # the eight bars' grooves side by side
    for n,(l,t) in enumerate(TILES):g=rgb(f'groove_{int(t>200)}');q=g.width/776;s.paste(fit(g.crop((round((l-6)*q),0,round((l+104)*q),g.height)),110*K,14*K),(n*110*K,0))
    save(s,'groove')
    for n,o in(('ring','glow_ring'),('red','glow_wide'),('tickglow_p','glow_tickP'),('tickglow_d','glow_tickD')):save(light(src/(o+'.png'),260*K,260*K),n)
    save(light(src/'glow_seg.png',250*K,43*K),'seg')
    for n,o in(('tick_p','tickP'),('tick_d','tickD')):save(rgba(src/(o+'.png'),260*K,260*K),n)
    save(rgba(src/'cap.png',100*K,100*K).crop((14*K,14*K,86*K,86*K)),'cap');save(rgba(src/'cap_shadow.png',100*K,100*K),'capshadow')
    n=Image.new('RGBA',(184,16*24))   # 16 lights, 2 px a px at both sizes: it is turned, so drawn finer
    for i in range(16):n.paste(rgba(src/f'needle_{i:02d}.png',184,32).crop((0,4,184,28)),(0,i*24))
    a=np.asarray(n,dtype=float).copy();lit=a[...,:3][a[...,3]>250];a[...,:3]*=255/np.percentile(lit,97);save(Image.fromarray(np.clip(a,0,255).round().astype('uint8'),'RGBA'),'needle')   # the lit side at full brightness: it carries the tint
    a=np.asarray(rgba(src/'needle_shadow.png',104,28)).copy();a[...,3]=(a[...,3]*np.clip((99-(np.arange(104)+8))/8,0,1)).astype('uint8');save(Image.fromarray(a,'RGBA'),'shadow')   # gone before the numbers: at the scale's end it falls straight on the last one
    f=[p for p in dst.iterdir() if p.suffix in('.png','.jpg','.webp')];print(f'{K}x {dst}: {sum(p.stat().st_size for p in f)/1024:.0f} KB',{p.stem:p.stat().st_size//1024 for p in f})
if __name__=='__main__':
    src=Path(sys.argv[1])
    if len(sys.argv)>2:pack(src,Path(sys.argv[2]),2,False)
    else:pack(src,ROOT/'apps/dashboard/assets/dial3d',1,False);pack(src,ROOT/'apps/seconddisplay/dial3d',2,True)
