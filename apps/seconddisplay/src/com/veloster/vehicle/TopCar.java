package com.veloster.vehicle;

import com.veloster.car3d.CarModel;
import com.veloster.car3d.CarState;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** 내 차's 3D mesh (CarModel, the dashboard's 내 차 screen) seen straight from above, drawn once in software into a
 *  picture: nose to the right (+u), the car's left up. Each pixel keeps the nearest (highest) triangle, lit from above,
 *  the body in the chosen paint; doors, bonnet and tailgate at CarState's swing. The lamps' pixels keep their group so
 *  light() can glow them without drawing the mesh again. The wheels are left out (the game draws them steered).
 *  No Android: host-tested; the phone wraps argb in a Bitmap. */
public final class TopCar {
    public final int w,h;public final float ppm;
    /** The picture (ARGB, transparent around the car) and, per pixel, the lamp group (0 none). */
    public final int[] argb;public final byte[] group;
    /** The body's centre (half way along its length and across) in the picture. */
    public final float cu,cv;
    /** The four wheels (FL FR RL RR): centre u, v and half length, half width (px). */
    public final float[] wheels=new float[16];
    /** Lamp colours by CarState group when lit. */
    static final int[] LIT={0,0xfff4f6ff,0xffff5040,0xffff3020,0xffff1a10,0xffffa020,0xffffa020,0xfff4f6ff,0};
    private final int[] base;

    private TopCar(int w,int h,float ppm,float cu,float cv){this.w=w;this.h=h;this.ppm=ppm;this.cu=cu;this.cv=cv;argb=new int[w*h];base=new int[w*h];group=new byte[w*h];}

    /** Draw the mesh at ppm pixels a metre; paint 0 keeps the model's own colour, else ARGB; st (null: all shut). */
    public static TopCar bake(CarModel m,float ppm,int paint,CarState st){
        // body bounds from the fixed chunks (the doors shut), and everything (doors open) for the picture's size
        float[] body={1e9f,-1e9f,1e9f,-1e9f},all={1e9f,-1e9f,1e9f,-1e9f};
        float[][] hingeAt=new float[CarModel.HINGES][3];
        for(CarModel.Chunk c:m.chunks)if(c.motion==CarModel.HINGE){hingeAt[c.corner][0]=c.px;hingeAt[c.corner][1]=c.py;hingeAt[c.corner][2]=c.pz;}
        float[][] rot=new float[CarModel.HINGES][];
        for(int k=0;k<CarModel.HINGES;k++){float d=st==null?0:st.hingeDeg(k);float[] a=CarState.HINGE_AXIS[k];rot[k]=rotation(a[0],a[1],a[2],d);}
        float[] p=new float[3];
        for(int pass=0;pass<2;pass++)for(CarModel.Chunk c:m.chunks){
            if(c.motion==CarModel.WHEEL||c.motion==CarModel.CALLIPER)continue;
            ByteBuffer vb=c.vertexData.duplicate().order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<c.vertices;i++){place(c,vb,i,hingeAt,rot,p);float[] b=pass==0?all:body;
                if(pass==1&&c.motion!=CarModel.FIXED)continue;
                b[0]=Math.min(b[0],p[0]);b[1]=Math.max(b[1],p[0]);b[2]=Math.min(b[2],p[2]);b[3]=Math.max(b[3],p[2]);}
        }
        int pad=2,W=(int)Math.ceil((all[3]-all[2])*ppm)+pad*2,H=(int)Math.ceil((all[1]-all[0])*ppm)+pad*2;
        final float z0=all[2]-pad/ppm,x1=all[1]+pad/ppm;
        TopCar t=new TopCar(W,H,ppm,((body[2]+body[3])/2-z0)*ppm,(x1-(body[0]+body[1])/2)*ppm);
        float[] depth=new float[W*H];java.util.Arrays.fill(depth,-1e9f);
        // lit from above, a little from the front left
        float lx=.25f,ly=1f,lz=.35f,ll=(float)Math.sqrt(lx*lx+ly*ly+lz*lz);lx/=ll;ly/=ll;lz/=ll;
        int pr=(paint>>16)&255,pg=(paint>>8)&255,pb=paint&255;
        float[] u=new float[3],v=new float[3],y=new float[3];
        for(CarModel.Chunk c:m.chunks){
            if(c.motion==CarModel.WHEEL||c.motion==CarModel.CALLIPER){   // the wheels: where and how big
                if(c.motion==CarModel.WHEEL){float r=0,hw=0;ByteBuffer vb=c.vertexData.duplicate().order(ByteOrder.LITTLE_ENDIAN);
                    for(int i=0;i<c.vertices;i++){r=Math.max(r,Math.abs(vb.getFloat(i*CarModel.STRIDE+8)));hw=Math.max(hw,Math.abs(vb.getFloat(i*CarModel.STRIDE)));}
                    int o=c.corner*4;t.wheels[o]=(c.pz-z0)*ppm;t.wheels[o+1]=(x1-c.px)*ppm;t.wheels[o+2]=Math.max(t.wheels[o+2],r*ppm);t.wheels[o+3]=Math.max(t.wheels[o+3],hw*ppm);}
                continue;}
            ByteBuffer vb=c.vertexData.duplicate().order(ByteOrder.LITTLE_ENDIAN),ib=c.indexData.duplicate().order(ByteOrder.LITTLE_ENDIAN);
            float[] rm=c.motion==CarModel.HINGE?world(c.corner,rot):null;
            for(int k=0;k<c.indices;k+=3){
                int a=ib.getShort(k*2)&0xffff,b=ib.getShort(k*2+2)&0xffff,d=ib.getShort(k*2+4)&0xffff;int[] ix={a,b,d};
                for(int j=0;j<3;j++){place(c,vb,ix[j],hingeAt,rot,p);u[j]=(p[2]-z0)*ppm;v[j]=(x1-p[0])*ppm;y[j]=p[1];}
                int o=a*CarModel.STRIDE;
                float nx=vb.getShort(o+12)/32767f,ny=vb.getShort(o+14)/32767f,nz=vb.getShort(o+16)/32767f;
                if(rm!=null){float qx=rm[0]*nx+rm[1]*ny+rm[2]*nz,qy=rm[3]*nx+rm[4]*ny+rm[5]*nz,qz=rm[6]*nx+rm[7]*ny+rm[8]*nz;nx=qx;ny=qy;nz=qz;}
                int g=vb.getShort(o+18)&0xffff;
                int cr=vb.get(o+20)&255,cg=vb.get(o+21)&255,cb=vb.get(o+22)&255;
                if(g>=8&&paint!=0){cr=pr;cg=pg;cb=pb;}
                float lit=.42f+.58f*Math.max(0,nx*lx+ny*ly+nz*lz);
                int col=0xff000000|clamp(cr*lit)<<16|clamp(cg*lit)<<8|clamp(cb*lit);
                t.fill(u,v,y,depth,col,g>=1&&g<=7?g:0);
            }
        }
        System.arraycopy(t.base,0,t.argb,0,t.base.length);
        return t;
    }
    private static int clamp(float c){return c<0?0:c>255?255:(int)c;}
    /** Vertex i of chunk c in the car's frame (a hinged part swung; mirrors with their door). */
    private static void place(CarModel.Chunk c,ByteBuffer vb,int i,float[][] at,float[][] rot,float[] out){
        int o=i*CarModel.STRIDE;float x=vb.getFloat(o),y=vb.getFloat(o+4),z=vb.getFloat(o+8);
        if(c.motion!=CarModel.HINGE){out[0]=x+c.px;out[1]=y+c.py;out[2]=z+c.pz;return;}
        int h=c.corner;float[] r=rot[h];
        float qx=r[0]*x+r[1]*y+r[2]*z,qy=r[3]*x+r[4]*y+r[5]*z,qz=r[6]*x+r[7]*y+r[8]*z;
        int par=CarState.HINGE_PARENT[h];
        if(par<0){out[0]=qx+at[h][0];out[1]=qy+at[h][1];out[2]=qz+at[h][2];return;}
        qx+=at[h][0]-at[par][0];qy+=at[h][1]-at[par][1];qz+=at[h][2]-at[par][2];r=rot[par];
        out[0]=r[0]*qx+r[1]*qy+r[2]*qz+at[par][0];out[1]=r[3]*qx+r[4]*qy+r[5]*qz+at[par][1];out[2]=r[6]*qx+r[7]*qy+r[8]*qz+at[par][2];
    }
    /** A hinged part's whole turn (its parent's too), for its normals. */
    private static float[] world(int h,float[][] rot){int par=CarState.HINGE_PARENT[h];return par<0?rot[h]:mul(rot[par],rot[h]);}
    private static float[] mul(float[] a,float[] b){float[] r=new float[9];for(int i=0;i<3;i++)for(int j=0;j<3;j++)for(int k=0;k<3;k++)r[i*3+j]+=a[i*3+k]*b[k*3+j];return r;}
    /** Turn by deg about the axis (right-handed, like Matrix.rotateM). */
    static float[] rotation(float x,float y,float z,float deg){
        double a=Math.toRadians(deg),c=Math.cos(a),s=Math.sin(a),t=1-c;
        return new float[]{(float)(t*x*x+c),(float)(t*x*y-s*z),(float)(t*x*z+s*y),(float)(t*x*y+s*z),(float)(t*y*y+c),(float)(t*y*z-s*x),(float)(t*x*z-s*y),(float)(t*y*z+s*x),(float)(t*z*z+c)};
    }
    private void fill(float[] u,float[] v,float[] y,float[] depth,int col,int g){
        int x0=Math.max(0,(int)Math.floor(Math.min(u[0],Math.min(u[1],u[2])))),x1=Math.min(w-1,(int)Math.ceil(Math.max(u[0],Math.max(u[1],u[2]))));
        int y0=Math.max(0,(int)Math.floor(Math.min(v[0],Math.min(v[1],v[2])))),y1=Math.min(h-1,(int)Math.ceil(Math.max(v[0],Math.max(v[1],v[2]))));
        float area=(u[1]-u[0])*(v[2]-v[0])-(u[2]-u[0])*(v[1]-v[0]);if(Math.abs(area)<1e-6f)return;
        for(int py=y0;py<=y1;py++)for(int px=x0;px<=x1;px++){float sx=px+.5f,sy=py+.5f;
            float w0=((u[1]-sx)*(v[2]-sy)-(u[2]-sx)*(v[1]-sy))/area,w1=((u[2]-sx)*(v[0]-sy)-(u[0]-sx)*(v[2]-sy))/area,w2=1-w0-w1;
            if(w0<0||w1<0||w2<0)continue;
            float d=w0*y[0]+w1*y[1]+w2*y[2];int i=py*w+px;if(d<=depth[i])continue;depth[i]=d;base[i]=col;group[i]=(byte)g;}
    }
    private final float[] shown=new float[CarState.GROUPS];
    /** Glow the lamps (CarState.glow, 0..1 per group); false when nothing changed enough to show. */
    public boolean light(float[] glow){
        boolean change=false;for(int g=1;g<=7;g++)if(Math.abs(glow[g]-shown[g])>.05f||(glow[g]==0)!=(shown[g]==0)){change=true;}
        if(!change)return false;System.arraycopy(glow,0,shown,0,CarState.GROUPS);
        for(int i=0;i<argb.length;i++){int g=group[i];if(g==0)continue;float k=shown[g];int b=base[i],l=LIT[g];
            argb[i]=0xff000000|mix((b>>16)&255,(l>>16)&255,k)<<16|mix((b>>8)&255,(l>>8)&255,k)<<8|mix(b&255,l&255,k);}
        return true;
    }
    private static int mix(int a,int b,float k){return clamp(a+(b-a)*k);}
}
