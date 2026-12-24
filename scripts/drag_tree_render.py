"""Render 드래그's start tree (Blender 4.2, Cycles): our own shapes and lights, no outside model, picture or logo.

    blender -b --factory-startup -P scripts/drag_tree_render.py -- <out dir> [scale 2] [samples 64]
    python scripts/drag_tree_pack.py <out dir>          # bakes apps/dashboard/assets/drag and apps/seconddisplay/drag

The screen's left panel (268 x 428, y 52..480) lies 1:1 on the plane y = 0, 100 px = 1 unit, seen from below with a shifted lens,
so the lenses stay round. One light group each: base (the outside lights) and r0..r6 (a lamp row, pre-stage to red), written
linear to <out dir>/tree.npz. About two minutes on 8 threads.
"""
import bpy, sys, math, os
import numpy as np
from mathutils import Vector, Matrix
A=sys.argv[sys.argv.index('--')+1:]; OUT=os.path.abspath(A[0]); SC=float(A[1]) if len(A)>1 else 2; SPP=int(A[2]) if len(A)>2 else 64
W,H=268,428
bpy.ops.wm.read_factory_settings(use_empty=True); S=bpy.context.scene
def P(px,py,y=0): return Vector(((px-134)/100,y,(266-py)/100))
# ---------- 자리 (화면 px) ----------
ROWS=[(72,10,55),(99,10,55),(153,22,53),(204.5,22,53),(256,22,53),(307.5,22,53),(359,22,53)]   # y, radius, x from the post
PLATE=(80,19)
COL=['w','w','y','y','y','g','r']
# ---------- 재질 ----------
def mat(name,base,metal=0,rough=.5,coat=0,noise=0,aniso=0):
    m=bpy.data.materials.new(name); m.use_nodes=True; b=m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value=(*base,1); b.inputs['Metallic'].default_value=metal; b.inputs['Roughness'].default_value=rough; b.inputs['Coat Weight'].default_value=coat; b.inputs['Coat Roughness'].default_value=.12
    if noise:
        n=m.node_tree.nodes; l=m.node_tree.links; t=n.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value=noise; t.inputs['Detail'].default_value=6
        c=n.new('ShaderNodeTexCoord'); l.new(c.outputs['Object'],t.inputs['Vector']); r=n.new('ShaderNodeMapRange'); r.inputs['To Min'].default_value=rough-.12; r.inputs['To Max'].default_value=rough+.12
        l.new(t.outputs['Fac'],r.inputs['Value']); l.new(r.outputs[0],b.inputs['Roughness']); u=n.new('ShaderNodeBump'); u.inputs['Strength'].default_value=.12; u.inputs['Distance'].default_value=.004; l.new(t.outputs['Fac'],u.inputs['Height']); l.new(u.outputs[0],b.inputs['Normal'])
    return m
BLACK=mat('black',(.046,.047,.050),.55,.40,noise=60); HOOD=mat('hood',(.040,.041,.043),.3,.55,noise=45); INNER=mat('inner',(.055,.054,.052),.0,.62)
ALU=mat('alu',(.46,.47,.48),1,.33,noise=30); RING=mat('ring',(.10,.10,.105),.6,.5); DARK=mat('dark',(.008,.008,.009),.0,.6); LABEL=mat('label',(.007,.007,.008),.0,.6)
def lens(kind):
    base={'w':(.028,.025,.021),'y':(.078,.021,.002),'g':(.003,.050,.019),'r':(.110,.004,.004)}[kind]; em={'w':(1,.74,.40),'y':(1,.185,.002),'g':(.006,1,.13),'r':(1,.010,.014)}[kind]; st={'w':8,'y':9,'g':7.5,'r':11}[kind]
    m=mat('lens_'+kind,base,0,.60); n=m.node_tree.nodes; l=m.node_tree.links; b=n['Principled BSDF']; b.inputs['Specular IOR Level'].default_value=.12   # a dark lamp keeps its colour, not a white sheen
    c=n.new('ShaderNodeTexCoord'); ln=n.new('ShaderNodeVectorMath'); ln.operation='LENGTH'; sp=n.new('ShaderNodeVectorMath'); sp.operation='MULTIPLY'; sp.inputs[1].default_value=(1,1,0); l.new(c.outputs['Object'],sp.inputs[0]); l.new(sp.outputs[0],ln.inputs[0])   # 0 center .. 1 rim
    e=n.new('ShaderNodeValToRGB'); cr=e.color_ramp; cr.interpolation='EASE'; cr.elements[0].position=0; cr.elements[0].color=(1,1,1,1); cr.elements[1].position=1; cr.elements[1].color=(.14,)*3+(1,)
    for p,v in((.18,.80),(.44,.46),(.80,.32)): x=cr.elements.new(p); x.color=(v,v,v,1)
    l.new(ln.outputs['Value'],e.inputs[0]); mu=n.new('ShaderNodeMath'); mu.operation='MULTIPLY'; mu.inputs[1].default_value=st; w1=n.new('ShaderNodeMath'); w1.operation='MULTIPLY'; w1.inputs[1].default_value=2*math.pi*5; w2=n.new('ShaderNodeMath'); w2.operation='SINE'; w3=n.new('ShaderNodeMath'); w3.operation='MULTIPLY_ADD'; w3.inputs[1].default_value=.26; w3.inputs[2].default_value=.80
    w4=n.new('ShaderNodeMath'); w4.operation='MULTIPLY'; l.new(ln.outputs['Value'],w1.inputs[0]); l.new(w1.outputs[0],w2.inputs[0]); l.new(w2.outputs[0],w3.inputs[0]); l.new(w3.outputs[0],w4.inputs[0]); l.new(e.outputs[0],w4.inputs[1]); l.new(w4.outputs[0],mu.inputs[0]); l.new(mu.outputs[0],b.inputs['Emission Strength']); b.inputs['Emission Color'].default_value=(*em,1)
    # 꺼졌을 때: 가장자리는 어둡고 가운데는 안쪽 반사경이 비침
    d=n.new('ShaderNodeValToRGB'); d.color_ramp.elements[0].color=(*[v*1.25 for v in base],1); d.color_ramp.elements[1].color=(*[v*.18 for v in base],1); d.color_ramp.elements[1].position=1
    x=d.color_ramp.elements.new(.55); x.color=(*[v*.55 for v in base],1); l.new(ln.outputs['Value'],d.inputs[0]); l.new(d.outputs[0],b.inputs['Base Color']); return m
LENS={k:lens(k) for k in 'wygr'}
def glass():   # 겉유리: 굴절 없이 비침 + 프레넬 반사
    m=bpy.data.materials.new('glass'); m.use_nodes=True; n=m.node_tree.nodes; l=m.node_tree.links; n.clear(); o=n.new('ShaderNodeOutputMaterial'); t=n.new('ShaderNodeBsdfTransparent'); g=n.new('ShaderNodeBsdfGlossy'); g.inputs['Roughness'].default_value=.05
    f=n.new('ShaderNodeFresnel'); f.inputs['IOR'].default_value=1.55; x=n.new('ShaderNodeMixShader'); fm=n.new('ShaderNodeMath'); fm.operation='MULTIPLY'; fm.inputs[1].default_value=.10; l.new(f.outputs[0],fm.inputs[0]); l.new(fm.outputs[0],x.inputs[0]); l.new(t.outputs[0],x.inputs[1]); l.new(g.outputs[0],x.inputs[2]); l.new(x.outputs[0],o.inputs[0]); return m
GLASS=glass()
# ---------- 형상 ----------
ROOT=bpy.data.objects.new('tree',None); S.collection.objects.link(ROOT)
def add(name,vs,fs,m,smooth=True,parent=True):
    me=bpy.data.meshes.new(name); me.from_pydata(vs,[],fs); me.update(); o=bpy.data.objects.new(name,me); S.collection.objects.link(o); me.materials.append(m)
    if smooth: me.polygons.foreach_set('use_smooth',[True]*len(me.polygons))
    if parent: o.parent=ROOT
    return o
def bevel(o,w,seg=3):
    b=o.modifiers.new('b','BEVEL'); b.width=w; b.segments=seg; b.limit_method='ANGLE'; b.angle_limit=.6; b.harden_normals=True; return o
def box(x0,x1,y0,y1,z0,z1,m,bev=.01,parent=True):
    v=[(x,y,z) for x in(x0,x1) for y in(y0,y1) for z in(z0,z1)]; f=[(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]
    return bevel(add('box',v,f,m,parent=parent),bev) if bev else add('box',v,f,m,False,parent)
def rrect(cx,cz,w,h,rad,y0,y1,m,bev=.02):   # 둥근 판, 앞면 y0
    pts=[]
    for a0,sx,sz in((0,1,1),(90,-1,1),(180,-1,-1),(270,1,-1)):
        for i in range(9): t=math.radians(a0+i*11.25); pts.append((cx+sx*(w/2-rad)+rad*math.cos(t),cz+sz*(h/2-rad)+rad*math.sin(t)))
    n=len(pts); v=[(x,y0,z) for x,z in pts]+[(x,y1,z) for x,z in pts]; f=[tuple(range(n)),tuple(range(2*n-1,n-1,-1))]+[(i,i+n,(i+1)%n+n,(i+1)%n) for i in range(n)]
    o=add('rr',v,f,m); bm=__import__('bmesh').new(); bm.from_mesh(o.data); __import__('bmesh').ops.recalc_face_normals(bm,faces=bm.faces); bm.to_mesh(o.data); bm.free(); return bevel(o,bev)
def lathe(c,prof,m,N=96,a0=0,a1=360,name='lathe'):   # prof: (반지름, y) 목록, 축은 y
    full=a1-a0>=360; K=N if full else N+1; v=[];f=[]
    for i in range(K):
        t=math.radians(a0+(a1-a0)*i/N)
        for r,y in prof: v.append((c[0]+r*math.cos(t),c[1]+y,c[2]+r*math.sin(t)))
    n=len(prof)
    for i in range(N):
        j=(i+1)%K
        for k in range(n-1): f.append((i*n+k,i*n+k+1,j*n+k+1,j*n+k))
    return add(name,v,f,m)
def dome(c,r,sag,m,grp,ribs):   # 단위 원에서 만든 렌즈(물체 좌표 0~1), 골이 있는 안쪽 렌즈 / 매끈한 겉유리
    NR,NA=(90,144) if ribs else (24,96); v=[(0,0,-sag)];f=[]
    for i in range(1,NR+1):
        q=i/NR; h=sag*(1-q*q)
        for j in range(NA):
            a=2*math.pi*j/NA; d=0
            if ribs and q<.97:
                ph=(q*ribs)%1; d=.036*(1-ph)*min(1,(1-q)*8)+.004*abs(math.sin(a*12))*min(1,q*2)
            v.append((q*math.cos(a),q*math.sin(a),-(h+d)))
    for j in range(NA): f.append((0,1+j,1+(j+1)%NA))
    for i in range(NR-1):
        for j in range(NA): a=1+i*NA+j;b=1+i*NA+(j+1)%NA; f.append((a,a+NA,b+NA,b))
    o=add('dome',v,f,m); o.matrix_local=Matrix.Translation(c)@Matrix.Rotation(math.radians(-90),4,'X')@Matrix.Scale(r,4)   # 물체 -z -> 화면 앞(-y)
    if grp: o.lightgroup=grp
    return o
def visor(c,r,ln,th=.022,a0=-14,a1=194):   # 터널형 갓: 위가 길고 옆으로 갈수록 짧게 깎음, 두께 있는 앞 테
    N=72;v=[];f=[]
    for i in range(N+1):
        t=math.radians(a0+(a1-a0)*i/N); s=max(0,(math.sin(t)+.26)/1.26); d=ln*(.16+.84*s**.75)
        for rr,y in((r,.03),(r*1.035,-d),(r*1.035+th*.5,-d-.007),(r*1.035+th,-d),(r+th,.03)): v.append((c[0]+rr*math.cos(t),c[1]+y,c[2]+rr*math.sin(t)))
    for i in range(N):
        for k in range(4): f.append((i*5+k,i*5+k+1,i*5+k+6,i*5+k+5))
    o=add('visor',v,f,HOOD); o.data.materials.append(INNER)
    for i,p in enumerate(o.data.polygons):
        if i%4==0: p.material_index=1
    return o
def lamp(px,py,r,grp,kind,big):
    c=P(px,py); R=r/100
    lathe(c,[(R*1.30,.34),(R*1.30,.05),(R*1.27,.02),(R*1.13,.012)],HOOD)                      # 등 통
    lathe(c,[(R*1.15,.02),(R*1.13,-.022),(R*1.07,-.034),(R*1.01,-.022),(R*.99,.03)],RING)   # 유리 테
    lathe(c,[(R*1.0,.0),(R*.97,.05),(0,.06)],DARK)
    dome(c+Vector((0,.012,0)),R*.985,.24,LENS[kind],grp,5 if big else 3); dome(c+Vector((0,-.012,0)),R*.99,.40,GLASS,None,0)
    visor(c,R*1.16,.26 if big else .07,.024 if big else .016)
def tree():
    rows=ROWS; c=134; big=rows[2:]
    x0=big[0][2]; r=big[0][1]; top=big[0][0]-r*1.75; bot=big[-1][0]+r*1.55
    # 가운데 기둥: 홈이 난 알루미늄 압출재
    pw=.10; zt=P(0,57).z; zb=-3.2
    box(-pw,pw,.08,.34,zb,zt,ALU,.012)
    for s in(-1,1): box(s*pw*.50-.011,s*pw*.50+.011,.070,.10,zb,zt-.03,DARK,0)
    box(-.012,.012,.068,.1,zb,zt-.03,BLACK,.004); box(-pw-.02,pw+.02,.05,.37,zt-.005,zt+.03,BLACK,.012)
    for s in(-1,1):   # 줄마다 뒤판 하나씩, 이음매
        for i,(py,rr,xx) in enumerate(big):
            pc=P(c+s*xx,py); pitch=(big[1][0]-big[0][0])/100; w=2*rr*1.30/100+.10
            rrect(pc.x,pc.z,w,pitch-.018,.07,.11,.33,BLACK,.016)
            a,b=sorted((s*pw,pc.x-s*w/2)); 
            if b-a>.005 and i in(0,4): box(a-.02,b+.02,.15,.27,pc.z-.05,pc.z+.05,ALU,.01)
    for i,(py,rr,xx) in enumerate(rows):
        for s in(-1,1): lamp(c+s*xx,py,rr,'r%d'%i,COL[i],i>1)
    for py,rr,xx in rows[:2]:   # PRE-STAGE / STAGE: the app writes the words on the plates
        q=P(134,py); w=2*(xx+rr*1.3)/100+.10; pl=PLATE
        rrect(q.x,q.z,w,(rr*2+7)/100,.06,.11,.30,BLACK,.016); rrect(q.x,q.z,pl[0]/100,pl[1]/100,.025,.035,.12,LABEL,.010)
        rrect(q.x,q.z,(pl[0]+3)/100,(pl[1]+3)/100,.03,.05,.12,ALU,.008)
tree()
# ---------- 빛 ----------
def area(loc,at,sx,sy,power,col=(1,1,1),cam=False):
    d=bpy.data.lights.new('a','AREA'); d.shape='RECTANGLE'; d.size=sx; d.size_y=sy; d.energy=power; d.color=col; o=bpy.data.objects.new('a',d); S.collection.objects.link(o); o.location=loc; o.rotation_euler=(Vector(at)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); o.lightgroup='base'; o.visible_camera=cam; return o
w=bpy.data.worlds.new('w'); S.world=w; w.use_nodes=True; w.lightgroup='base'; w.node_tree.nodes['Background'].inputs[0].default_value=(.55,.75,1,1); w.node_tree.nodes['Background'].inputs[1].default_value=.012
cam=bpy.data.cameras.new('c'); co=bpy.data.objects.new('c',cam); S.collection.objects.link(co); S.camera=co; cam.sensor_fit='HORIZONTAL'; cam.sensor_width=36
def frame(D,dx,dz):   # y=0 평면이 칸에 꼭 맞고, 아래에서 올려다본 원근만 남김(렌즈 시프트): 렌즈는 늘 정원
    co.location=(dx,-D,dz); co.rotation_euler=(math.pi/2,0,0); cam.lens=36*D/(W/100); cam.shift_x=-dx/(W/100); cam.shift_y=-dz/(W/100); cam.clip_end=400
# 화면 px 중심(134,266)이 원점이라 dz는 그대로 px*0.01
wall=mat('wall',(.009,.0094,.0100),0,.78,noise=6); box(-6,6,1.05,1.15,-6,6,wall,0,False)
frame(9.5,.0,-2.3)
area((-3.4,-4.6,4.2),(0,0,.2),2.2,2.6,300,(1,.965,.91)); area((3.6,-1.4,1.6),(0,.1,0),.7,4.2,26,(.80,.88,1)).visible_glossy=False   # key; a soft fill that leaves no glint on the glass
area((-3.0,.5,-1),(0,.2,-.5),.5,4,12,(1,.94,.88)); area((0,-.2,3.4),(0,1.05,.6),2.4,.5,34,(.85,.92,1))
# ---------- 렌더 ----------
R=S.render; R.engine='CYCLES'; C=S.cycles; C.device='CPU'; C.samples=SPP; C.use_adaptive_sampling=True; C.adaptive_threshold=.015; C.max_bounces=7; C.transparent_max_bounces=12; C.caustics_reflective=False; C.caustics_refractive=False; C.sample_clamp_indirect=6; C.use_denoising=False
R.resolution_x=round(W*SC); R.resolution_y=round(H*SC); R.resolution_percentage=100; R.threads_mode='FIXED'; R.threads=8; S.view_settings.view_transform='Raw'
vl=S.view_layers[0]; vl.use_pass_normal=False; LG=['base']+['r%d'%i for i in range(7)]
for g in LG: bpy.ops.scene.view_layer_add_lightgroup(); vl.lightgroups[-1].name=g
vl.cycles.denoising_store_passes=True
S.use_nodes=True; nt=S.node_tree; nt.nodes.clear(); rl=nt.nodes.new('CompositorNodeRLayers'); fo=nt.nodes.new('CompositorNodeOutputFile'); tmp=os.path.join(OUT,'exr'); os.makedirs(tmp,exist_ok=True); fo.base_path=tmp; fo.format.file_format='OPEN_EXR'; fo.format.color_depth='32'; fo.file_slots.clear()
for g in LG:
    d=nt.nodes.new('CompositorNodeDenoise'); nt.links.new(rl.outputs['Combined_'+g],d.inputs['Image']); nt.links.new(rl.outputs['Denoising Normal'],d.inputs['Normal']); nt.links.new(rl.outputs['Denoising Albedo'],d.inputs['Albedo']); fo.file_slots.new(g); nt.links.new(d.outputs[0],fo.inputs[g])
cc=nt.nodes.new('CompositorNodeComposite'); nt.links.new(rl.outputs['Image'],cc.inputs[0])
bpy.ops.render.render()
data={}
for g in LG:
    im=bpy.data.images.load(os.path.join(tmp,g+'%04d.exr'%S.frame_current)); im.colorspace_settings.name='Non-Color'; a=np.empty(len(im.pixels),np.float32); im.pixels.foreach_get(a); data[g]=a.reshape(R.resolution_y,R.resolution_x,4)[::-1,:,:3].astype(np.float16)
np.savez(os.path.join(OUT,'tree.npz'),**data); print('DONE')
