#!/usr/bin/env python3
"""클래식 입체 (owner 12-23): the whole page's body in 3D, baked by Blender's Cycles. Every shape is made here; nothing is loaded.

    blender -b --factory-startup -P scripts/classic_dial_render.py -- <out dir> [scale 2] [samples 96] [pass,pass.. | all]
    python scripts/classic_dial_pack.py <out dir>

1 px of the 800 x 480 screen = 0.01 units, origin = the dial's centre (400,262), y up, z toward the driver.
"""
import bpy, sys, math, os
from mathutils import Vector
A=sys.argv[sys.argv.index('--')+1:];OUT=os.path.abspath(A[0]);K=float((A+['2'])[1]);SPP=int((A+['','96'])[2]) if len(A)>2 else 96;WHAT=A[3] if len(A)>3 else 'all'
os.makedirs(OUT,exist_ok=True);U=.01;rad=math.radians
bpy.ops.wm.read_factory_settings(use_empty=True);S=bpy.context.scene
S.render.engine='CYCLES';C=S.cycles;C.samples=SPP;C.use_denoising=True;C.denoiser='OPENIMAGEDENOISE';C.max_bounces=6;C.sample_clamp_indirect=4;C.use_adaptive_sampling=True;C.adaptive_threshold=.015
S.view_settings.view_transform='Standard';S.render.dither_intensity=1;S.render.use_persistent_data=True

# ---- materials -------------------------------------------------------------------------------------------------
def mat(name,col,metal=0,rough=.5,aniso=0,coat=0,spec=.5,bump=None,emit=0):
    m=bpy.data.materials.new(name);m.use_nodes=True;n=m.node_tree;b=n.nodes['Principled BSDF'];I=b.inputs
    I['Base Color'].default_value=(*col,1) if isinstance(col,tuple) else (col,col,col,1)
    I['Metallic'].default_value=metal;I['Roughness'].default_value=rough;I['Anisotropic'].default_value=aniso;I['Coat Weight'].default_value=coat;I['Coat Roughness'].default_value=.06;I['Specular IOR Level'].default_value=spec
    I['Emission Color'].default_value=(1,1,1,1);I['Emission Strength'].default_value=emit
    if aniso:
        t=n.nodes.new('ShaderNodeTangent');t.direction_type='RADIAL';t.axis='Z';n.links.new(t.outputs[0],I['Tangent'])
    if bump:   # (noise scale xyz, strength): fine grain, or brushed when one axis is stretched
        g=n.nodes.new('ShaderNodeTexCoord');mp=n.nodes.new('ShaderNodeMapping');mp.inputs['Scale'].default_value=bump[0]
        t=n.nodes.new('ShaderNodeTexNoise');t.inputs['Scale'].default_value=1;t.inputs['Detail'].default_value=3;bp=n.nodes.new('ShaderNodeBump');bp.inputs['Strength'].default_value=bump[1];bp.inputs['Distance'].default_value=.004
        n.links.new(g.outputs['Object'],mp.inputs[0]);n.links.new(mp.outputs[0],t.inputs[0]);n.links.new(t.outputs[0],bp.inputs['Height']);n.links.new(bp.outputs[0],I['Normal'])
    return m
M=dict(plate=mat('plate',(.0030,.0036,.0045),0,.55,spec=.08),tile=mat('tile',(.0032,.0042,.0054),0,.46,spec=.10),lip=mat('lip',(.0105,.0125,.0150),0,.42,spec=.2),
    bezel=mat('bezel',(.50,.525,.55),1,.24),face=mat('face',(.0016,.0020,.0026),0,.46,spec=.04),ring=mat('ring',(.0024,.0031,.0040),0,.48,spec=.07),slot=mat('slot',.005,0,.5,spec=.2),
    tube=mat('tube',(.05,.055,.06),0,.3),tick=mat('tick',(.84,.86,.88),0,.45),needle=mat('needle',.9,0,.4,emit=.22),dome=mat('dome',(.0036,.0043,.0053),0,.40,spec=.16),collar=mat('collar',(.46,.48,.505),1,.24))

# ---- shapes ----------------------------------------------------------------------------------------------------
def obj(name,vs,fs,m,bevel=0,seg=3,angle=28):
    me=bpy.data.meshes.new(name);me.from_pydata([(x*U,y*U,z*U) for x,y,z in vs],[],fs);me.validate();me.update();o=bpy.data.objects.new(name,me);S.collection.objects.link(o);me.materials.append(m)
    import bmesh;bm=bmesh.new();bm.from_mesh(me);bmesh.ops.recalc_face_normals(bm,faces=bm.faces);bm.to_mesh(me);bm.free()
    for p in me.polygons:p.use_smooth=True
    if bevel:
        b=o.modifiers.new('b','BEVEL');b.width=bevel*U;b.segments=seg;b.limit_method='ANGLE';b.angle_limit=rad(angle);b.harden_normals=False
    bpy.context.view_layer.objects.active=o;o.select_set(True);bpy.ops.object.shade_smooth_by_angle(angle=rad(32));o.select_set(False)
    return o
def lathe(name,prof,m,a0=0,a1=360,n=360,**k):
    """prof: closed (r,z) outline; angles clockwise on screen from 3 o'clock, as Android's."""
    full=a1-a0>=360;n=max(2,round(n*(a1-a0)/360));q=len(prof);vs=[];fs=[]
    for i in range(n if full else n+1):
        a=-rad(a0+(a1-a0)*i/n);vs+=[(r*math.cos(a),r*math.sin(a),z) for r,z in prof]
    for i in range(n):
        j=(i+1)%n if full else i+1
        for t in range(q):fs.append((i*q+t,j*q+t,j*q+(t+1)%q,i*q+(t+1)%q))
    if not full:fs+=[tuple(range(q)),tuple(range(n*q,n*q+q))]
    return obj(name,vs,fs,m,**k)
def disc(name,prof,m,n=360,**k):
    """prof from the rim in to r = 0 (open below): domes and dishes."""
    vs=[];fs=[];q=len(prof)-1
    for i in range(n):
        a=rad(360*i/n);vs+=[(r*math.cos(a),r*math.sin(a),z) for r,z in prof[:-1]]
    vs.append((0,0,prof[-1][1]));top=len(vs)-1
    for i in range(n):
        j=(i+1)%n
        for t in range(q-1):fs.append((i*q+t,j*q+t,j*q+t+1,i*q+t+1))
        fs.append((i*q+q-1,j*q+q-1,top))
    return obj(name,vs,fs,m,**k)
def loop(l,t,r,b,R,d,z,n=10):
    l+=d;t+=d;r-=d;b-=d;R=max(.3,R-d);out=[]
    for cx,cy,s in((r-R,t+R,-90),(r-R,b-R,0),(l+R,b-R,90),(l+R,t+R,180)):
        for i in range(n+1):
            a=rad(s+90*i/n);out.append((cx+R*math.cos(a)-400,-(cy+R*math.sin(a)-262),z))
    return out
def well(name,box,R,steps,m,floor=None,bevel=.5):
    """A rounded-rectangle module: steps = (inset, z) from the outside in; the last loop is closed by its floor."""
    l,t,r,b=box;vs=[];fs=[];L=None
    for d,z in steps:
        p=loop(l,t,r,b,R,d,z);L=len(p);vs+=p
    for i in range(len(steps)-1):
        for j in range(L):fs.append((i*L+j,i*L+(j+1)%L,(i+1)*L+(j+1)%L,(i+1)*L+j))
    o=len(steps)-1
    if floor is None:fs.append(tuple(range(o*L,o*L+L)))
    r_=obj(name,vs,fs,m,bevel=bevel)
    if floor is not None:
        d,z=steps[-1];p=loop(l,t,r,b,R,d-.4,z+.01);return [r_,obj(name+'f',p,[tuple(range(len(p)))],floor)]
    return [r_]
def bar(name,r0,r1,w0,w1,z,h,ang,m,roof=0,**k):
    """A block along the radius at ang (Android degrees); roof: a ridge that much higher along the middle."""
    a=-rad(ang);c,s=math.cos(a),math.sin(a);P=lambda r,w,zz:(r*c-w*s,r*s+w*c,zz)
    if roof:
        vs=[P(r0,-w0/2,z),P(r0,w0/2,z),P(r1,w1/2,z),P(r1,-w1/2,z),P(r0,-w0/2,z+h),P(r0,w0/2,z+h),P(r1,w1/2,z+h),P(r1,-w1/2,z+h),P(r0,0,z+h+roof),P(r1-1.2,0,z+h+roof*.8)]
        fs=[(0,1,2,3),(0,1,5,8,4),(1,2,6,5),(2,3,7,6),(3,0,4,7),(5,6,9,8),(4,8,9,7),(6,7,9)]
    else:
        vs=[P(r0,-w0/2,z),P(r0,w0/2,z),P(r1,w1/2,z),P(r1,-w1/2,z),P(r0,-w0/2,z+h),P(r0,w0/2,z+h),P(r1,w1/2,z+h),P(r1,-w1/2,z+h)]
        fs=[(0,1,2,3),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)]
    return obj(name,vs,fs,m,**k)

TILES=[(12,138,133,258),(141,138,262,258),(12,266,133,386),(141,266,262,386),(538,138,659,258),(667,138,788,258),(538,266,659,386),(667,266,788,386)]
SEG=((86,238),(612,764));SEGY=(95,112)
G={k:[] for k in('body','groove','seg','tube','wide','tickP','tickD','needle','cap')}
def add(k,*o):
    for x in o:G[k]+=x if isinstance(x,list) else [x]
B=lambda *o:add('body',*o)
plate=obj('plate',[(-460,260,0),(460,260,0),(460,-260,0),(-460,-260,0)],[(0,1,2,3)],M['plate']);B(plate)
A0,A1=135,405;OPEN=8.5   # the scale's ends; the ring stops this many degrees past them, open below for the speed
lipw,liph,floor=1.3,1.8,.6
B(lathe('bezel',[(125.6,0),(125.6,4.2),(124.4,5.6),(122.6,5.6),(121.6,4.6),(121.6,0)],M['bezel'],bevel=.6))   # within the phone's upright cut (Pages: y 136 to 392)
B(disc('face',[(122,1.0),(84,1.0),(62,.7),(30,.5),(0,.5)],M['face']))
B(lathe('ring',[(121.8,0),(121.8,3.8),(89.2,3.0),(89.2,0)],M['ring'],A0-OPEN,A1+OPEN,bevel=.7))
add('tube',lathe('tube',[(89.4,0),(89.4,2.4),(85.6,2.2),(85.6,0)],M['tube'],A0-.8,A1+.8,bevel=.4))
TZ=lambda r:3.0+.8*(r-89.2)/32.6-.2;TH=1.0;NZ=5.4;NTIP=101;W=(3.2,1.7)
# past the redline the ring is 7 px wide, as the flat dial's red band; baked all the way round, the app shows the red part
add('wide',lathe('wide',[(89.5,0),(89.5,2.6),(82.5,2.4),(82.5,0)],M['tube'],A0-.8,A1+.8,bevel=.5))
def scale(key,top):
    for k in range(0,top+1,500):
        a=A0+270*k/top;big=k%1000==0;r1=100 if big else 97.5
        add(key,bar('t',91.4,r1,W[0]*.86 if big else W[1],W[0] if big else W[1],TZ(96),TH,a,M['tick'],bevel=.45,seg=2))
scale('tickP',8000);scale('tickD',5500)
# the other modules: lamps on top, two segment gauges and the mode plate, eight tiles, the bottom line, the warning lamps
SPLIT=WHAT=='foot'   # the phone's upright page cuts the two bottom rows in the middle: there each is two modules
lip=lambda d=0:[(d-1.0,0),(d,liph),(d+lipw,liph),(d+lipw+.9,floor)]
def module(n,box,R):B(well(n,box,R,lip(),M['lip'],M['tile'],bevel=.5))
for i,t in enumerate(TILES):
    module('tile%d'%i,t,9)
    l,tt,r,b=t;add('groove',well('gr%d'%i,(l+9,b-18.5,r-9,b-9.5),4.5,[(-.6,floor),(0,floor+1.2),(1.0,floor+1.2),(1.7,floor+.15)],M['lip'],M['slot'],bevel=.3))
for l in(12,538):module('gauge',(l,82,l+250,125),9)
module('mode',(290,82,510,125),9)
for n,top,h,cells in(('lamp',55.5,19,6),('warn',437,35,2 if SPLIT else 1)):
    w=(776-4*(cells-1))/cells
    for i in range(cells):
        x=12+i*(w+4);z=(1.4,.5) if n=='lamp' else (1.8,.6);d=1.2
        B(well(n,(x,top,x+w,top+h),5,[(-.6,0),(0,z[0]),(d,z[0]),(d+1,z[1])],M['lip'],M['tile'],bevel=.35))
for l,r in((12,397),(403,788)) if SPLIT else ((12,788),):module('line',(l,392.5,r,432.5),8)
for l,r in SEG:
    w=(r-l)/10
    for i in range(10):
        bx=(l+i*w+1.2,SEGY[0],l+(i+1)*w-1.2,SEGY[1]);B(well('sock',bx,2.6,[(-.5,floor),(0,floor+.9),(.7,floor+.9),(1.2,floor+.1)],M['lip'],M['slot'],bevel=.25))
        add('seg',well('seg',(bx[0]+1.1,bx[1]+1.1,bx[2]-1.1,bx[3]-1.1),1.8,[(0,floor),(.2,floor+.9),(1.2,floor+1.2)],M['tick'],bevel=.3))
# needle (at 0 degrees: pointing right) and the hub cap over it
add('needle',bar('needle',18,NTIP,8.2,3.3,NZ,.8,0,M['needle'],roof=1.0,bevel=.3,seg=2))
CR=27.4
add('cap',lathe('collar',[(CR,NZ-2),(CR,NZ+2.4),(CR-.9,NZ+3.4),(CR-2.1,NZ+3.4),(CR-3,NZ+2.4),(CR-3,NZ-2)],M['collar'],bevel=.5))
add('cap',disc('dome',[(CR-2.8,NZ+2.2),(CR-6,NZ+2.6),(CR-14,NZ+3),(0,NZ+3.2)],M['dome']))

# ---- light: one key (sun, upper left) every shadow follows, a soft box and a rim strip for the metal to mirror --------
rig=bpy.data.objects.new('rig',None);S.collection.objects.link(rig);LIGHTS=[]
KEY=Vector((.42,-.58,-1))   # shadow of height h falls (.42 h, .58 h down): the same figure the app moves the needle's shadow by
def light(kind,name,energy,loc=None,size=None,direction=None,col=(1,1,1)):
    d=bpy.data.lights.new(name,kind);d.energy=energy;d.color=col;o=bpy.data.objects.new(name,d);S.collection.objects.link(o);o.parent=rig
    if kind=='SUN':d.angle=rad(size);o.rotation_mode='QUATERNION';o.rotation_quaternion=direction.to_track_quat('-Z','Y')
    else:
        d.shape='RECTANGLE';d.size,d.size_y=size;o.location=loc;o.rotation_mode='QUATERNION';o.rotation_quaternion=(-Vector(loc)).to_track_quat('-Z','Y')
    LIGHTS.append(o);return o
light('SUN','key',2.3,size=22,direction=KEY,col=(1,.99,.97));light('AREA','box',300,(-5.0,6.5,8),(8,4));light('AREA','rim',60,(7.5,-6.5,6),(3,7),col=(.88,.94,1))
W0=.07
w=bpy.data.worlds.new('w');S.world=w;w.use_nodes=True;w.node_tree.nodes['Background'].inputs[0].default_value=(.8,.9,1,1);w.node_tree.nodes['Background'].inputs[1].default_value=W0
def lit(on):
    for o in LIGHTS:o.hide_render=not on
    w.node_tree.nodes['Background'].inputs[1].default_value=W0 if on else 0
cam=bpy.data.objects.new('cam',bpy.data.cameras.new('cam'));S.collection.objects.link(cam);S.camera=cam;cam.data.type='ORTHO';cam.location=(0,0,9);cam.data.clip_end=50
def frame(l,t,r,b,k=None):
    k=k or K;w_,h_=r-l,b-t;cam.location=(((l+r)/2-400)*U,-((t+b)/2-262)*U,9);S.render.resolution_x=round(w_*k);S.render.resolution_y=round(h_*k);S.render.resolution_percentage=100;cam.data.ortho_scale=max(w_,h_)*U
def show(*keys,catch=(),hold=(),ghost=()):
    for k,os_ in G.items():
        for o in os_:
            o.hide_render=k not in keys+tuple(catch)+tuple(hold)+tuple(ghost);o.is_shadow_catcher=k in catch;o.is_holdout=k in hold;o.visible_camera=k not in ghost
def shot(name,alpha=False,gray=False):
    S.render.film_transparent=alpha;i=S.render.image_settings;i.file_format='PNG';i.color_mode='RGBA' if alpha else 'BW' if gray else 'RGB';i.color_depth='16' if gray or not alpha else '8'
    S.render.filepath=os.path.join(OUT,name+'.png');bpy.ops.render.render(write_still=True);print('SHOT',name,flush=True)
def emit(m,x):M[m].node_tree.nodes['Principled BSDF'].inputs['Emission Strength'].default_value=x
want=lambda n:WHAT=='all' or n in WHAT.split(',')   # foot: on its own (its modules differ)
BODY=(0,52,800,480);DIAL=(270,132,530,392)
if want('body'):frame(*BODY);show('body','tube');shot('body')
if SPLIT:frame(0,388,800,480);show('body','tube');shot('foot')
if want('groove'):   # only the two rows the bars run in
    show('body','tube','groove')
    for i,y in enumerate((237,365)):frame(12,y,788,y+14);shot('groove_%d'%i)
if want('glow'):   # light of its own only: the ring's tube, and the segment gauges fully lit
    lit(False);frame(*DIAL);show('body','tube');emit('tube',9);shot('glow_ring',gray=True);emit('tube',0)
    frame(12,82,262,125);show('body','seg');emit('tick',1.15);shot('glow_seg',gray=True);emit('tick',9)
    frame(*DIAL)
    for k in('tickP','tickD'):show('body',k);shot('glow_'+k,gray=True)
    emit('tick',0);lit(True)
if want('wide'):lit(False);frame(*DIAL);show('body','wide');emit('tube',9);shot('glow_wide',gray=True);emit('tube',0);lit(True)
if want('tick'):
    frame(*DIAL)
    for k in('tickP','tickD'):show(k,catch=('body','tube'));shot(k,alpha=True)
if want('cap'):   # its own shadow on the face goes with it
    frame(350,212,450,312);show('cap');shot('cap',alpha=True);show(catch=('body',),ghost=('cap',));shot('cap_shadow',alpha=True)
if want('needle'):   # the needle stands still, the light goes round: 16 pictures, the app takes the two nearest its angle
    frame(414,254,506,270,4);show('needle')
    for i in range(16):rig.rotation_euler[2]=rad(360*i/16);bpy.context.view_layer.update();shot('needle_%02d'%i,alpha=True)
    rig.rotation_euler[2]=0
    # its shadow straight under it, soft by its height and the sun's size; the app moves it along KEY
    LIGHTS[0].rotation_quaternion=Vector((0,0,-1)).to_track_quat('-Z','Y')
    for o in LIGHTS[1:]:o.hide_render=True
    w.node_tree.nodes['Background'].inputs[1].default_value=0
    p=obj('catch',[(-460,260,1),(460,260,1),(460,-260,1),(-460,-260,1)],[(0,1,2,3)],M['face']);p.is_shadow_catcher=True
    frame(408,248,512,276,2);show(ghost=('needle',));shot('needle_shadow',alpha=True);p.hide_render=True
    lit(True);LIGHTS[0].rotation_quaternion=KEY.to_track_quat('-Z','Y')
