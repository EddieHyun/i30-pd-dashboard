package com.veloster.vehicle;

import android.graphics.Paint;
import android.graphics.Typeface;

/** 가사 배치 (LyricLayout, the 음악 screen and the floating 가사): wrap (titles) in at most two lines inside the width, the rest cut
 *  with …; a lyric line (fit) never cut: two rows, else smaller down to FLOOR, then more rows (owner 12-10); the placed lines
 *  inside top..bottom, in time order, not on top of each other. */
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
            lay.place(l,now,top,bottom,w,26,18,12,Typeface.DEFAULT_BOLD,f);
            check(lay.n>0&&lay.n<=LyricLayout.MAX,"something placed at "+now);
            int centre=0;Integer[] at=new Integer[lay.n];
            for(int k=0;k<lay.n;k++){float y=lay.y[k];at[k]=k;
                check(y-lay.size[k]*.95f>=top-0.5f&&y<=bottom+0.5f,"line "+k+" inside top..bottom at "+now+": y "+y);
                if(lay.tier[k]==0)centre++;}
            final LyricLayout ll=lay;java.util.Arrays.sort(at,(x,z)->Float.compare(ll.y[x],ll.y[z]));   // put: the line now, then above (nearest first), then below
            for(int k=1;k<at.length;k++)check(lay.y[at[k]]-lay.y[at[k-1]]>=lay.size[at[k]]*1.2f-0.5f,"lines not on top of each other at "+now+": "+lay.text[at[k-1]]+" / "+lay.text[at[k]]);
            float sn=0;for(int k=0;k<lay.n;k++)if(lay.tier[k]==0)sn=lay.size[k];
            check(centre>=1&&(centre<=2||Math.abs(sn-26*LyricLayout.FLOOR)<.01f),"the line now: one or two lines, more only at the floor, at "+now+": "+centre+" at "+sn);
            for(int k=0;k<lay.n;k++)check(!lay.text[k].endsWith("…"),"nothing cut at "+now+": "+lay.text[k]);
        }
        // owner 12-10: a line too long for two rows is not cut: smaller (down to FLOOR, not under min), then more rows at the floor
        {float[] used=new float[1];String rap="Started from the bottom now we here, 밤새 달려온 이 길 위에서 멈추지 않아 we keep it moving, 한 번 더 크게 소리쳐 every single night";
         String[] r=LyricLayout.fit(rap,26,26*LyricLayout.FLOOR,Typeface.DEFAULT_BOLD,w,p,used);
         check(String.join("",r).replace(" ","").equals(rap.replace(" ","")),"every word kept: "+String.join("|",r));
         p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(used[0]);for(String x:r)check(NumText.width(x,p)<=w+.5f,"each row inside the width: "+x);
         check(used[0]<26&&used[0]>=26*LyricLayout.FLOOR-.01f&&(r.length<=2||Math.abs(used[0]-26*LyricLayout.FLOOR)<.01f),"smaller first, more rows only at the floor: "+used[0]+" in "+r.length);
         String[] mid=LyricLayout.fit(spaced,26,18.2f,Typeface.DEFAULT_BOLD,280,p,used);check(mid.length<=2&&used[0]<26&&used[0]>18.2f,"a line a little long: two rows, a little smaller: "+mid.length+" at "+used[0]);
         String[] whole=LyricLayout.fit("짧은 줄",26,18.2f,Typeface.DEFAULT_BOLD,w,p,used);check(whole.length==1&&used[0]==26,"a short line as it was");}
        // 12-19 car: a 7 s stall in a frame measuring lyrics (LyricLayout.rows): a long line is broken with one breakText a row,
        // not a binary search over substrings (2,863 measures for 1,600 characters before)
        {StringBuilder b=new StringBuilder();for(int i=0;i<40;i++)b.append("밤새 달려온 이 길 위에서 멈추지 않아 we keep it moving ");
         String verse=b.toString().trim();float[] used=new float[1];Paint.measures=0;
         String[] r=LyricLayout.fit(verse,24,24*LyricLayout.FLOOR,Typeface.DEFAULT_BOLD,500,p,used);long m=Paint.measures;
         check(String.join("",r).replace(" ","").equals(verse.replace(" ","")),"a 1,600-character line: every word kept");
         p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(used[0]);for(String x:r)check(NumText.width(x,p)<=500+.5f,"each row inside the width: "+x);
         check(m<400,"a 1,600-character line measured a few times a row, not thousands: "+m+" for "+r.length+" rows");}
        lay.place(l,14,top,bottom,w,26,18,12,Typeface.DEFAULT_BOLD,f);int n=lay.n;String first=lay.text[0];
        lay.place(l,14,top,bottom,w,26,18,12,Typeface.DEFAULT_BOLD,f);
        check(lay.n==n&&lay.text[0]==first,"the same arguments: kept as placed");
        // 한자 가사 (12-19): Han or kana lines get the one CJK font; Hangul, Latin and a missing font keep the face asked for
        check(LyricLayout.cjk("\u559c\u6b61\u904e\u6211 \u7238\u7238")&&LyricLayout.cjk("\u3042\u308a\u304c\u3068\u3046")&&!LyricLayout.cjk("\uc0ac\ub791\ud574 love")&&!LyricLayout.cjk(""),"Han / kana lines found, Hangul and Latin not");
        check(LyricLayout.face("\uc0ac\ub791",android.graphics.Typeface.DEFAULT_BOLD,true)==android.graphics.Typeface.DEFAULT_BOLD,"a Hangul line keeps its face");
        check(LyricLayout.face("\u7238",android.graphics.Typeface.DEFAULT,false)==(LyricLayout.cjk!=null?LyricLayout.cjk:android.graphics.Typeface.DEFAULT),"a Han line: the CJK font where the head unit has it, else its face");
        System.out.println("PASS LyricLayoutTest: two lines, a long line smaller (never cut), inside the width, the placed lines apart inside the room");
    }
}
