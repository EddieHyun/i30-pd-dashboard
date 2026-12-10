package com.veloster.vehicle;

import java.awt.image.BufferedImage;

/** 테마 미리보기 (ThemeSample, owner 12-10): every theme drawn into boxes of the phone dialog's shapes (upright, lying, cut short
 *  in height): nothing drawn outside the box, the picked theme's own colours (not the current theme's, not the drive mode's
 *  accent), the current theme untouched, and the cells' text inside them in the repo's font. -Dtheme.out=<dir> keeps the
 *  pictures (all themes on one sheet per shape). */
public final class ThemeSampleTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static final int SENTINEL=0xff00ff00;
    public static void main(String[] a)throws Exception{
        System.setProperty("preview.base","apps/dashboard/assets/fonts/Pretendard-Regular.ttf");
        String out=System.getProperty("theme.out");
        Theme.select("n");Theme.mode(1);   // SPORT's accent on: the preview still shows each theme's own
        ThemeSample s=new ThemeSample();
        // the dialog's preview at 2.75 px per dp: upright 304 dp wide, lying 268 dp beside the list, lying and short (100 dp high)
        int[][] boxes={{836,470},{737,415},{737,275},{400,225}};
        for(int[] bx:boxes){int pw=bx[0],ph=bx[1];
            BufferedImage sheet=out==null?null:new BufferedImage(pw*3+40,(ph+10)*7+10,BufferedImage.TYPE_INT_RGB);
            for(int i=0;i<Theme.IDS.length;i++){Theme t=Theme.of(Theme.IDS[i]);
                BufferedImage img=new BufferedImage(pw+20,ph+20,BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D g=img.createGraphics();g.setColor(new java.awt.Color(SENTINEL,true));g.fillRect(0,0,pw+20,ph+20);
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                s.draw(new android.graphics.Canvas(g),10,10,10+pw,10+ph,t);
                String at=t.id+" "+pw+"x"+ph;
                for(int y=0;y<ph+20;y++)for(int x=0;x<pw+20;x++){boolean in=x>=10&&x<10+pw&&y>=10&&y<10+ph;
                    if(!in)check(img.getRGB(x,y)==SENTINEL,at+": drawn outside the box at "+x+","+y);}
                // where the sample sits in the box (centred, ThemeSample's shape)
                float k=Math.min(pw/ThemeSample.W,ph/ThemeSample.H),ox=10+(pw-ThemeSample.W*k)/2,oy=10+(ph-ThemeSample.H*k)/2;
                int head=img.getRGB(Math.round(ox+300*k),Math.round(oy+15*k)),body=img.getRGB(Math.round(ox+150*k),Math.round(oy+215*k));
                check(head==t.own(0xff090b0c),at+": header in the theme's own colour "+Integer.toHexString(head));
                check(body==t.own(0xff040506),at+": background in the theme's own colour");
                // the accent arc at the gauge's left (angle 180: inside the 135..302 sweep)
                int arc=img.getRGB(Math.round(ox+(98-62)*k),Math.round(oy+134*k));
                check(arc==t.own(0xff5bc8f5),at+": the arc in the theme's own accent, not the mode's "+Integer.toHexString(arc)+" want "+Integer.toHexString(t.own(0xff5bc8f5)));
                check(Theme.current().id.equals("n"),at+": the current theme untouched");
                if(sheet!=null){java.awt.Graphics2D sg=sheet.createGraphics();sg.drawImage(img.getSubimage(10,10,pw,ph),10+(i%3)*(pw+10),10+(i/3)*(ph+10),null);sg.dispose();}
            }
            if(sheet!=null){new java.io.File(out).mkdirs();javax.imageio.ImageIO.write(sheet,"png",new java.io.File(out,"themes_"+pw+"x"+ph+".png"));}
        }
        Theme.mode(-1);
        // the cells' text inside them (cell 196..388, text from 208, 12 inside the right edge), in the repo's font
        android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        java.util.function.BiFunction<String,Float,Float> bold=(str,sz)->{p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setTextSize(sz);return p.measureText(str);};
        java.util.function.BiFunction<String,Float,Float> plain=(str,sz)->{p.setTypeface(android.graphics.Typeface.DEFAULT);p.setTextSize(sz);return p.measureText(str);};
        check(208+bold.apply("+0.84",26f)+4+plain.apply("bar",11f)<=376,"BOOST's value fits its cell");
        check(208+bold.apply("128",26f)+4+plain.apply("°C",11f)<=376,"OIL's value fits its cell");
        check(12+bold.apply("i30 PD",15f)<=88,"the logo before the first tab");
        check(bold.apply("RACE",12f)<=64&&bold.apply("GAUGE",12f)<=64,"tab names inside their tabs");
        check(388-bold.apply("12:34",15f)>=250,"the clock after the tabs");
        check(bold.apply("87",38f)<=2*(62-10),"the speed inside the gauge");
        System.out.println("PASS: ThemeSample, "+Theme.IDS.length+" themes x "+boxes.length+" boxes");
    }
}
