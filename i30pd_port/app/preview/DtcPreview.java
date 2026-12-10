package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 고장코드 조회 dialog (DtcDialog) captures from Dtc.report: the 800x480 screen with the dialog as it opens (Holo dark
 * AlertDialog, 65 % wide, mdpi) and the whole scrolled list, Korean and English. Sample codes only; no car.
 * Usage: DtcPreview <out dir> <font .ttf>
 */
public final class DtcPreview {
    static final int W=800,H=480,DW=520,PAD=16,TITLE=56,BUTTONS=48;
    static Font base;

    public static void main(String[] a)throws Exception{
        File out=new File(a[0]);out.mkdirs();
        base=Font.createFont(Font.TRUETYPE_FONT,new File(a[1]));
        for(String lang:new String[]{"ko","en"}){
            UiText.configure(lang,null);
            shots(out,lang+"_codes",sample(true));
            shots(out,lang+"_clean",sample(false));
        }
    }

    static List<Dtc.Ecu> sample(boolean codes){
        List<Dtc.Ecu> r=new ArrayList<Dtc.Ecu>();
        List<Dtc> eng=new ArrayList<Dtc>();
        if(codes){
            eng.add(new Dtc("P0301",0x00,0x89));eng.add(new Dtc("P0171",0x00,0x04));eng.add(new Dtc("P2261",0x00,0x08));
            eng.add(new Dtc("P1A23",0x00,0x00));eng.add(new Dtc("P0351",0x13,0x09));
            List<Dtc> perm=new ArrayList<Dtc>();perm.add(new Dtc("P2261",-1,-1));Dtc.markPermanent(eng,perm);
        }
        Dtc.Ecu e=new Dtc.Ecu("엔진 (EMS)",eng,null,null);e.obd=new Dtc.Obd();
        e.obd.mil=codes?1:0;e.obd.milKm=codes?12:0;e.obd.milMin=codes?35:0;e.obd.clearKm=codes?1234:8;e.obd.clearMin=codes?4567:22;
        r.add(e);
        r.add(new Dtc.Ecu("변속기 (TCU)",new ArrayList<Dtc>(),null,null));
        List<Dtc> abs=new ArrayList<Dtc>();if(codes)abs.add(new Dtc("C1611",0x87,0x08));
        r.add(new Dtc.Ecu("제동 (ABS/ESC)",abs,null,null));
        r.add(new Dtc.Ecu("조향 (MDPS)",null,"응답 없음 (미장착일 수 있음)",null));
        List<Dtc> acu=new ArrayList<Dtc>();if(codes)acu.add(new Dtc("B1650",-1,-1));
        r.add(new Dtc.Ecu("에어백 (ACU)",acu,null,null));
        r.add(new Dtc.Ecu("바디 (BCM)",null,"읽기 거부","7F 19 11"));
        return r;
    }

    /** Laid-out rows: each wraps at the content width like a TextView. */
    static final class Laid{List<TextLayout> lines=new ArrayList<TextLayout>();int color,gap;}
    static List<Laid> lay(Graphics2D g,List<Dtc.Row> rows){
        List<Laid> out=new ArrayList<Laid>();
        for(Dtc.Row r:rows){
            Laid l=new Laid();l.color=r.color;l.gap=r.gap;
            AttributedString s=new AttributedString(r.text);
            s.addAttribute(TextAttribute.FONT,base.deriveFont(r.bold?Font.BOLD:Font.PLAIN,(float)r.sp));
            LineBreakMeasurer m=new LineBreakMeasurer(s.getIterator(),g.getFontRenderContext());
            while(m.getPosition()<r.text.length())l.lines.add(m.nextLayout(DW-2*PAD));
            out.add(l);
        }
        return out;
    }
    static int height(List<Laid> ls){int h=0;for(Laid l:ls){h+=l.gap;for(TextLayout t:l.lines)h+=(int)Math.ceil(t.getAscent()+t.getDescent()+t.getLeading());}return h;}
    static void draw(Graphics2D g,List<Laid> ls,int x,int y){
        for(Laid l:ls){y+=l.gap;g.setColor(new Color(l.color,true));
            for(TextLayout t:l.lines){y+=(int)Math.ceil(t.getAscent());t.draw(g,x,y);y+=(int)Math.ceil(t.getDescent()+t.getLeading());}}
    }

    static void shots(File dir,String tag,List<Dtc.Ecu> data)throws Exception{
        List<Dtc.Row> rows=Dtc.report(data);
        BufferedImage probe=new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB);Graphics2D pg=probe.createGraphics();aa(pg);
        List<Laid> ls=lay(pg,rows);int content=height(ls)+PAD/2+PAD;
        // the whole list (what scrolling shows)
        BufferedImage all=new BufferedImage(DW,TITLE+content+BUTTONS,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=all.createGraphics();aa(g);dialog(g,0,0,DW,all.getHeight());draw(g,ls,PAD,TITLE+PAD/2);g.dispose();
        ImageIO.write(all,"png",new File(dir,"dtc_"+tag+"_all.png"));
        // the screen as it opens: the dialog is as tall as its content, up to the screen less a margin; the list scrolls
        int dh=Math.min(H-32,TITLE+content+BUTTONS),dy=(H-dh)/2,dx=(W-DW)/2;
        BufferedImage scr=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        g=scr.createGraphics();aa(g);g.setColor(new Color(0x101418));g.fillRect(0,0,W,H);
        dialog(g,dx,dy,DW,dh);
        g.setClip(dx,dy+TITLE,DW,dh-TITLE-BUTTONS);draw(g,ls,dx+PAD,dy+TITLE+PAD/2);g.setClip(null);
        g.dispose();
        ImageIO.write(scr,"png",new File(dir,"dtc_"+tag+"_screen.png"));
    }
    static void dialog(Graphics2D g,int x,int y,int w,int h){
        g.setColor(new Color(0x282828));g.fillRect(x,y,w,h);
        g.setColor(new Color(0x33b5e5));g.fillRect(x,y+TITLE-2,w,2);
        g.setColor(Color.WHITE);g.setFont(base.deriveFont(Font.PLAIN,22f));g.drawString(UiText.t("고장코드 조회"),x+PAD,y+36);
        g.setColor(new Color(0x444444));g.fillRect(x,y+h-BUTTONS,w,1);g.fillRect(x+w/2,y+h-BUTTONS,1,BUTTONS);
        g.setColor(Color.WHITE);g.setFont(base.deriveFont(Font.PLAIN,17f));
        center(g,UiText.t("닫기"),x,y+h-BUTTONS,w/2);center(g,UiText.t("다시 조회"),x+w/2,y+h-BUTTONS,w/2);
    }
    static void center(Graphics2D g,String s,int x,int y,int w){g.drawString(s,x+(w-g.getFontMetrics().stringWidth(s))/2,y+BUTTONS/2+6);}
    static void aa(Graphics2D g){g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);}
}
