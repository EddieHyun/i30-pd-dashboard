package android.graphics;

import java.awt.Font;

/** Preview-only subset of android.graphics.Paint. */
public class Paint {
    public enum Style{FILL,STROKE,FILL_AND_STROKE}
    public enum Cap{BUTT,ROUND}
    public enum Align{LEFT,CENTER,RIGHT}
    private static final Font BASE=Canvas.base();
    int color=0xff000000;float width,size=12;Style style=Style.FILL;Cap cap=Cap.BUTT;Align align=Align.LEFT;
    Shader shader;boolean bold,mono;float scaleX=1,skewX=0;
    int flags;
    public static final int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2,DITHER_FLAG=4;
    public Paint(int flags){this.flags=flags;}
    public void setFilterBitmap(boolean f){flags=f?flags|FILTER_BITMAP_FLAG:flags&~FILTER_BITMAP_FLAG;}
    public void setAntiAlias(boolean a){flags=a?flags|ANTI_ALIAS_FLAG:flags&~ANTI_ALIAS_FLAG;}
    public void setColor(int c){color=c;}
    public int getColor(){return color;}
    public Style getStyle(){return style;}
    public void setAlpha(int a){color=(color&0xffffff)|((a&255)<<24);}
    public void setStyle(Style s){style=s;}
    public void setStrokeWidth(float w){width=w;}
    public float getStrokeWidth(){return width;}
    public void setStrokeCap(Cap c){cap=c;}
    public Cap getStrokeCap(){return cap;}
    public enum Join{MITER,ROUND,BEVEL}
    public void setStrokeJoin(Join j){}   // the preview strokes are always round-joined (Canvas.stroke)
    public void setTextSize(float s){size=s;}
    public void setTextAlign(Align a){align=a;}
    public Shader setShader(Shader s){shader=s;return s;}
    public Shader getShader(){return shader;}
    public ColorFilter setColorFilter(ColorFilter f){light=f instanceof LightingColorFilter?(LightingColorFilter)f:null;return f;}   // preview: a colour matrix is not drawn
    LightingColorFilter light;
    float shR,shX,shY;int shC;public void setShadowLayer(float r,float x,float y,int c){shR=r;shX=x;shY=y;shC=c;}public void clearShadowLayer(){shR=0;}
    Font file;
    Typeface face;public Typeface getTypeface(){return face;}public float getTextSize(){return size;}public Align getTextAlign(){return align;}public float getTextScaleX(){return scaleX;}
    public Typeface setTypeface(Typeface t){face=t;bold=t!=null&&t.bold;mono=t!=null&&t.mono;file=t==null?null:t.file;return t;}
    public void setFakeBoldText(boolean v){}   // the 글꼴 preview's bold for a font without one: not drawn here
    public void setTextScaleX(float v){scaleX=v;}
    public void setTextSkewX(float v){skewX=v;}
    public float measureText(String s,int start,int end){return measureText(s.substring(start,end));}
    /** Test hook: measureText calls so far (FloatCostTest: text measured per frame). */
    public static long measures;
    public float measureText(String s){measures++;return Canvas.measure(this,s);}
    /** Android's: how many of s's first characters fit in max (forwards only here); one measure for the cost count. */
    public int breakText(String s,boolean forwards,float max,float[] measured){measures++;
        int lo=0,hi=s.length();while(lo<hi){int m=(lo+hi+1)/2;if(Canvas.measure(this,s.substring(0,m))<=max)lo=m;else hi=m-1;}
        if(measured!=null)measured[0]=Canvas.measure(this,s.substring(0,lo));return lo;}
    Font font(){return shaped(mono?new Font(Font.MONOSPACED,bold?Font.BOLD:Font.PLAIN,1).deriveFont(size):BASE.deriveFont(bold?Font.BOLD:Font.PLAIN,size));}
    /** Android's textScaleX / textSkewX as a glyph transform (negative skew leans right, as on Android). */
    private Font shaped(Font f){return scaleX==1&&skewX==0?f:f.deriveFont(new java.awt.geom.AffineTransform(scaleX,0,skewX,1,0,0));}
    /** Android 4.2 Roboto when -Dpreview.fonts points at it, else null (Hangul always falls back to font()). */
    Font latin(){if(file!=null)return shaped(file.deriveFont(size));return Canvas.ROBOTO==null||mono?null:shaped(Canvas.ROBOTO[bold?1:0].deriveFont(size));}
}
