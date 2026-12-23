package android.graphics;

/** Preview-only android.graphics.RadialGradient (Canvas.apply draws it). */
public class RadialGradient extends Shader {
    final float x,y,r;final int[] colors;final float[] pos;
    public RadialGradient(float x,float y,float r,int[] colors,float[] pos,TileMode mode){this.x=x;this.y=y;this.r=r;this.colors=colors;this.pos=pos;}
    public RadialGradient(float x,float y,float r,int c0,int c1,TileMode mode){this(x,y,r,new int[]{c0,c1},new float[]{0,1},mode);}
}
