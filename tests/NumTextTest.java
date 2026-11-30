import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.vehicle.NumText;
import java.util.ArrayList;

/** NumText: digits and signs in fixed cells, wherever the number is aligned, and no wobble when a "1" or a sign changes. */
public final class NumTextTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    /** A face whose "1" is narrow and "-" differs from "+" (like the unit's Mobis Bold). */
    private static Paint face(){return new Paint(0){@Override public float measureText(String s){float w=0;for(char c:s.toCharArray())w+=c=='1'?5:c=='-'?6:c=='+'?9:c=='−'?8:c==' '?4:c=='.'||c==':'?4:c>='0'&&c<='9'?10:12;return w;}};}
    private static final class Rec extends Canvas{
        final ArrayList<String> text=new ArrayList<String>();final ArrayList<Float> xs=new ArrayList<Float>();final ArrayList<Paint.Align> al=new ArrayList<Paint.Align>();
        Rec(){super(new java.awt.image.BufferedImage(4,4,java.awt.image.BufferedImage.TYPE_INT_ARGB).createGraphics());}
        @Override public void drawText(String s,float x,float y,Paint p){text.add(s);xs.add(x);al.add(p.getTextAlign());}
    }
    /** Centre x of every char of s (spaces included) when drawn with this align at x=100, from the drawText chunks. */
    private static float[] centres(String s,Paint.Align a,int[] calls){Paint p=face();p.setTextAlign(a);Rec r=new Rec();NumText.draw(r,s,100,0,p);check(p.getTextAlign()==a,"align restored");
        float[] o=new float[s.length()];int at=0;
        for(int k=0;k<r.text.size();k++){String t=r.text.get(k);float x=r.xs.get(k),tw=p.measureText(t);x=r.al.get(k)==Paint.Align.CENTER?x-tw/2:r.al.get(k)==Paint.Align.RIGHT?x-tw:x;
            int from=s.indexOf(t,at);check(from>=0,"chunks are in order and cover the text: "+t);
            for(int i=0;i<t.length();i++){float w=p.measureText(t.substring(i,i+1));o[from+i]=x+w/2;x+=w;}at=from+t.length();}
        check(at==s.length()||s.substring(at).trim().isEmpty(),"all of the text drawn");
        if(calls!=null)calls[0]=r.text.size();return o;}
    public static void main(String[] args){
        Paint p=face();
        // every digit takes the widest digit's cell, so 1111 and 8888 are as wide
        check(NumText.width("1111",p)==NumText.width("8888",p)&&NumText.width("1111",p)==40,"digit cells");
        // the sign cell is as wide as the wider of + and - 
        check(NumText.width("-1",p)==NumText.width("+8",p)&&NumText.width("-1",p)==19,"sign cell");
        // the space before a unit stays with the unit
        check(NumText.width("12 km",p)==20+p.measureText(" km"),"the rest after the number");
        // text that does not start with a number is not touched
        check(NumText.width("km 12",p)==p.measureText("km 12")&&NumText.width("—",p)==p.measureText("—"),"other text as measured");
        Rec r=new Rec();NumText.draw(r,"Eco",5,0,p);check(r.text.size()==1&&r.text.get(0).equals("Eco")&&r.xs.get(0)==5f,"plain text is one drawText");
        // no narrow glyph: exactly the drawText it always was (same string, same x)
        r=new Rec();NumText.draw(r,"6808",7,0,p);check(r.text.size()==1&&r.text.get(0).equals("6808")&&r.xs.get(0)==7f,"a number whose glyphs fill their cells is one call");
        r=new Rec();Paint cp=face();cp.setTextAlign(Paint.Align.CENTER);NumText.draw(r,"6808",7,0,cp);check(r.text.size()==1&&cp.getTextAlign()==Paint.Align.CENTER,"and keeps its align");
        // the cost: "1" glyphs alone are drawn apart, what lies between in one piece
        int[] n=new int[1];centres("6118",Paint.Align.LEFT,n);check(n[0]==4,"6, 1, 1, 8: "+n[0]);centres("6881",Paint.Align.LEFT,n);check(n[0]==2,"688 in one piece, then 1: "+n[0]);
        centres("1:23.4",Paint.Align.LEFT,n);check(n[0]==2,"1 then :23.4 in one piece: "+n[0]);
        // LEFT aligned: the colon (and every glyph but the narrow ones) stands still whatever the digits
        float[] a=centres("11:11",Paint.Align.LEFT,null),b=centres("88:88",Paint.Align.LEFT,null),c0=centres("81:18",Paint.Align.LEFT,null);
        for(int i=0;i<5;i++)check(Math.abs(a[i]-b[i])<0.01f&&Math.abs(c0[i]-b[i])<0.01f,"glyph "+i+" stands in its cell: "+a[i]+" "+b[i]+" "+c0[i]);
        // RIGHT aligned: the last digit's cell ends at x, whatever the digits
        check(Math.abs(centres("1",Paint.Align.RIGHT,null)[0]-95)<0.01f&&Math.abs(centres("8",Paint.Align.RIGHT,null)[0]-95)<0.01f,"right: the cell ends at x");
        // CENTER: a number's centre is x for any digits
        check(Math.abs(centres("111",Paint.Align.CENTER,null)[1]-100)<0.01f&&Math.abs(centres("888",Paint.Align.CENTER,null)[1]-100)<0.01f,"centre");
        // + and - centre in the same cell
        float[] g=centres("-1",Paint.Align.LEFT,null),h=centres("+1",Paint.Align.LEFT,null);
        check(Math.abs(g[0]-h[0])<0.01f&&Math.abs(g[1]-h[1])<0.01f,"signs share a cell: "+g[0]+" "+h[0]);
        // with a unit: the number is in cells, the unit follows it in one piece
        Paint q=face();q.setTextAlign(Paint.Align.LEFT);Rec u=new Rec();NumText.draw(u,"11 km/h",0,0,q);
        check(u.text.get(u.text.size()-1).equals(" km/h")&&u.xs.get(u.xs.size()-1)==20f,"unit after the number");
        // a text size change is a different cell set
        Paint s=new Paint(0){float z=10;@Override public void setTextSize(float v){z=v;}@Override public float getTextSize(){return z;}@Override public float measureText(String t){return t.length()*z;}};
        s.setTextSize(10);float w10=NumText.width("12",s);s.setTextSize(20);check(NumText.width("12",s)==2*w10,"cached per size");
        System.out.println("NumTextTest OK");
    }
}
