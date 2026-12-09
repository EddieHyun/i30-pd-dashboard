package com.veloster.vehicle;

import android.graphics.Paint;
import android.graphics.Typeface;

/** 가사 배치 (LyricLayout, the 음악 screen and the floating 가사): a line in at most two lines inside the width, broken at a
 *  space when one fits, the rest cut with …; the placed lines inside top..bottom, in time order, not on top of each other. */
public final class LyricLayoutTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);Typeface f=Typeface.DEFAULT;float w=200,size=20;
        String[] one=LyricLayout.wrap("짧은 줄",size,f,w,p);
        check(one.length==1&&one[0].equals("짧은 줄"),"a short line stays whole");
        String spaced="비 그친 해안도로 위로 가로등 불빛이 하나둘 켜지면";
        String[] two=LyricLayout.wrap(spaced,size,f,w,p);
        check(two.length==2,"a long line takes two lines: "+two.length);
        for(String s:two)check(NumText.width(s,p)<=w,"each line inside the width: "+s);
        check(spaced.startsWith(two[0]+" ")&&!two[0].endsWith(" "),"broken at a space: ["+two[0]+"]");
        String longer=spaced+" 우리는 창문을 내리고 바람을 맞으며 아무 말 없이 끝없는 길을 따라 달린다";
        String[] cut=LyricLayout.wrap(longer,size,f,w,p);
        check(cut.length==2&&cut[1].endsWith("…")&&NumText.width(cut[1],p)<=w,"a third line's worth is cut with …: "+cut[1]);
        String[] solid=LyricLayout.wrap("가나다라마바사아자차카타파하가나다라마바사아자차카타파하",size,f,w,p);
        check(solid.length==2&&NumText.width(solid[0],p)<=w&&solid[0].length()>1,"no space: broken between characters");

        StringBuilder lrc=new StringBuilder();
        for(int i=0;i<30;i++)lrc.append(String.format("[00:%02d.00] %s\n",i*2,i%3==0?"":i%3==1?"짧은 줄 "+i:spaced+" "+i));
        Lrc l=Lrc.parse(lrc.toString());check(l!=null,"parsed");
        LyricLayout lay=new LyricLayout();float top=60,bottom=420;
        for(int now:new int[]{-1,0,1,5,14,29}){
            lay.place(l,now,top,bottom,w,26,18,Typeface.DEFAULT_BOLD,f);
            check(lay.n>0&&lay.n<=LyricLayout.MAX,"something placed at "+now);
            int centre=0;Integer[] at=new Integer[lay.n];
            for(int k=0;k<lay.n;k++){float y=lay.y[k];at[k]=k;
                check(y-lay.size[k]*.95f>=top-0.5f&&y<=bottom+0.5f,"line "+k+" inside top..bottom at "+now+": y "+y);
                if(lay.tier[k]==0)centre++;}
            final LyricLayout ll=lay;java.util.Arrays.sort(at,(x,z)->Float.compare(ll.y[x],ll.y[z]));   // put: the line now, then above (nearest first), then below
            for(int k=1;k<at.length;k++)check(lay.y[at[k]]-lay.y[at[k-1]]>=lay.size[at[k]]*1.2f-0.5f,"lines not on top of each other at "+now+": "+lay.text[at[k-1]]+" / "+lay.text[at[k]]);
            check(centre>=1&&centre<=2,"the line now: one or two lines, at "+now);
        }
        lay.place(l,14,top,bottom,w,26,18,Typeface.DEFAULT_BOLD,f);int n=lay.n;String first=lay.text[0];
        lay.place(l,14,top,bottom,w,26,18,Typeface.DEFAULT_BOLD,f);
        check(lay.n==n&&lay.text[0]==first,"the same arguments: kept as placed");
        System.out.println("PASS LyricLayoutTest: two lines at most, inside the width, the placed lines apart inside the room");
    }
}
