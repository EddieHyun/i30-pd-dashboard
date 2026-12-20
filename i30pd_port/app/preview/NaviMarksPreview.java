package com.veloster.vehicle;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 안내 표시(NaviMarks, owner 12-16) 캡처: 실제 PitRenderer(레이스 화면)의 상단바 칩 · 300 m 띠 · 크게 보기, 차로 칸을
 * N · 레드 테마로 잘라 모은다. 끝에 반투명 한 번 칠하기 검사(겹친 곳이 진해지면 FAIL).
 * Usage: navi_marks_preview.sh <repo root> <out dir>
 */
public final class NaviMarksPreview {
    static final Telemetry MODEL=new Telemetry();static final long NOW=1_000_000;
    static String dump(String type,float dir){
        return String.join("\n","Navigation Cluster:","  TBT SubInfo:","    distance      = 12.4 METER","    minutes       = 21","",
            "  TBT Info:","    Display Type  = "+type,"    Direction     = "+dir,"    Distance      = 120.0 METER","");}
    static String code(int c){return "Unknown display type(0x"+Integer.toHexString(c)+")";}
    /** 레이스 화면 한 장. */
    static BufferedImage page(){
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(PitRenderer.PAGE_RACE);
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,MODEL,NOW,0,false,null);return img;}
    static BufferedImage chip(BufferedImage pg){int l=(int)HeaderTabs.RIGHT+2,r=(int)HeaderTabs.END+2;return pg.getSubimage(l,6,r-l,(int)HeaderTabs.H+4);}
    static BufferedImage band(BufferedImage pg){return pg.getSubimage(18,56,330,52);}
    static BufferedImage zoom(BufferedImage s,int k){BufferedImage o=new BufferedImage(s.getWidth()*k,s.getHeight()*k,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=o.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);g.drawImage(s,0,0,o.getWidth(),o.getHeight(),null);g.dispose();return o;}
    static void tbt(String type,float dir){Tbt.set(Tbt.parse(dump(type,dir)),NOW);}

    // ---- 비교표 ----
    static final class Row{final String label,note;final List<BufferedImage> cells=new ArrayList<>();final List<String> heads=new ArrayList<>();Row(String l,String n){label=l;note=n;}
        Row add(String h,BufferedImage i){heads.add(h);cells.add(i);return this;}}
    static void sheet(File f,String title,String sub,List<Row> rows) throws Exception{
        int lw=280,pad=14,w=lw,h=90;int[] colW=new int[20];
        for(Row r:rows){for(int i=0;i<r.cells.size();i++)colW[i]=Math.max(colW[i],r.cells.get(i).getWidth());}
        for(int x:colW)w+=x>0?x+pad:0;w+=pad;
        for(Row r:rows){int rh=noteH(r);for(BufferedImage i:r.cells)rh=Math.max(rh,i.getHeight());h+=rh+34;}
        BufferedImage o=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);Graphics2D g=o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x1b1f22));g.fillRect(0,0,w,h);
        g.setColor(Color.WHITE);g.setFont(new Font("Malgun Gothic",Font.BOLD,24));g.drawString(title,pad,34);
        g.setColor(new Color(0x9aa5ab));g.setFont(new Font("Malgun Gothic",Font.PLAIN,14));g.drawString(sub,pad,60);
        int y=84;
        for(Row r:rows){int rh=noteH(r);for(BufferedImage i:r.cells)rh=Math.max(rh,i.getHeight());
            g.setColor(new Color(0x2a3136));g.fillRect(0,y-4,w,1);
            g.setColor(Color.WHITE);g.setFont(new Font("Malgun Gothic",Font.BOLD,15));g.drawString(r.label,pad,y+22);
            g.setColor(new Color(0x9aa5ab));g.setFont(new Font("Malgun Gothic",Font.PLAIN,12));
            int ly=y+42;for(String para:r.note.split("\n"))for(String line:wrap(para,24).split("\n")){g.drawString(line,pad,ly);ly+=16;}
            int x=lw;g.setFont(new Font("Malgun Gothic",Font.PLAIN,11));
            for(int i=0;i<r.cells.size();i++){g.setColor(new Color(0x7f8a90));g.drawString(r.heads.get(i),x,y+12);g.drawImage(r.cells.get(i),x,y+18,null);x+=colW[i]+pad;}
            y+=rh+34;}
        g.dispose();ImageIO.write(o,"png",f);System.out.println(f);
    }

    public static void main(String[] a) throws Exception{
        File out=new File(a[0]);out.mkdirs();
        Theme.select("n");com.veloster.i18n.UiText.configure("ko","ko");
        // 고른 안(owner 12-16): 회전교차로 B, 출구 A, 갈림길 A, 목적지 B(핀), 고가 · 지하차도 B, 페리 A
        Object[][] marks={
            {"99 회전교차로 90°",code(99),0f},{"96 회전교차로 0°",code(96),0f},{"105 회전교차로 270°",code(105),0f},{"102 회전교차로 180°",code(102),0f},
            {"84 오른쪽 진출 (실차)",code(84),0f},{"91 지하차도 진입 (실차)",code(91),0f},{"86 출구",code(86),0f},
            {"173 오른쪽 갈림길",code(173),0f},{"174 왼쪽 갈림길",code(174),0f},{"172 갈림길",code(172),0f},
            {"112 목적지",code(112),0f},{"113 목적지 오른쪽",code(113),0f},{"114 목적지 왼쪽",code(114),0f},
            {"OVERPASS RIGHT","OVERPASS RIGHT",0f},{"UNDERPASS LEFT (실차)","UNDERPASS LEFT",90f},
            {"176 페리",code(176),0f},{"67 우회전 (그대로)",code(67),0f}};
        List<Row> rows=new ArrayList<>();
        for(Object[] m:marks){tbt((String)m[1],(Float)m[2]);
            BufferedImage pg=page(),ch=chip(pg),bd=band(pg);
            PitRenderer bg=new PitRenderer();bg.setSymmetric(true);bg.setPage(PitRenderer.PAGE_RACE);bg.tbtBig=true;
            BufferedImage big=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);bg.draw(new android.graphics.Canvas(big.createGraphics()),800,480,false,MODEL,NOW,0,false,null);
            Theme.select("red");BufferedImage rp=page();Theme.select("n");
            rows.add(new Row((String)m[0],"").add("칩 1×",ch).add("칩 3×",zoom(ch,3)).add("300 m 띠 1×",bd).add("크게 보기 ½",half(big.getSubimage(90,120,260,260)))
                .add("레드 칩 3×",zoom(chip(rp),3)).add("레드 띠 1×",band(rp)));}
        Tbt.set(Tbt.NONE,NOW);
        sheet(new File(out,"marks.png"),"안내 표시 — 적용 후 (N · 레드 테마)","상단바 칩 · 300 m 띠 · 크게 보기. 같은 색 한 번 칠(arrowOutline 방식)",rows);
        // 차로 줄: 실제 차로 바이트(NaviGuidanceTest 3차로, 12-13 사진 줄) + 하이패스 · 고가 · 지하 마스크(실차 미확인, 넣은 값)
        byte[] test=new byte[NaviLanes.SIZE];test[1]=3;test[2]=0x11;test[3]=3;test[19]=7;test[4]=2|(1<<2);test[22]=0x10;test[23]=0x12;test[5]=0;test[25]=3;
        byte[] photo=new byte[NaviLanes.SIZE];photo[1]=7;photo[2]=0x30;int[] pi={5,7,7,1,1,2,2};for(int i=0;i<7;i++){photo[19+3*i]=(byte)pi[i];photo[3+i]=1;}
        byte[] toll=new byte[NaviLanes.SIZE];toll[1]=5;for(int i=0;i<5;i++){toll[19+3*i]=1;toll[3+i]=(byte)(i==1||i==2?1:3);}
        Object[][] lanes={{"하이패스 — 요금소 5차로","[75]=0x06",toll,75,0x06},{"하이패스 — 테스트 3차로","[75]=0x02",test,75,0x02},
            {"고가 — 테스트 3차로","[67]=0x06 (Π 위로 올림)",test,67,0x06},{"고가 — 12-13 사진 줄","[67]=0x60 (꺾인 화살표 옆)",photo,67,0x60},
            {"지하차도 — 12-13 사진 줄","[69]=0x18 (∩ 그대로)",photo,69,0x18}};
        List<Row> lr=new ArrayList<>();
        for(Object[] L:lanes){byte[] d=((byte[])L[2]).clone();d[(Integer)L[3]]=(byte)(int)(Integer)L[4];PitRenderer.naviLanes=NaviLanes.from(d);
            BufferedImage ch=chip(page());Theme.select("red");BufferedImage rc=chip(page());Theme.select("n");
            lr.add(new Row((String)L[0],(String)L[1]).add("칩 1×",ch).add("칩 3×",zoom(ch,3)).add("레드 칩 3×",zoom(rc,3)));}
        PitRenderer.naviLanes=null;
        sheet(new File(out,"lanes.png"),"차로 칸 — 적용 후 (하이패스 H 칩 · 고가 Π · 지하차도 ∩)","상단바 칩(차로 17 px). 고가 Π는 화살표보다 위로 올려 꺾인 화살표와 떨어지게",lr);
        System.out.println(seamCheck());
    }
    static BufferedImage half(BufferedImage s){BufferedImage o=new BufferedImage(s.getWidth()/2,s.getHeight()/2,BufferedImage.TYPE_INT_RGB);Graphics2D g=o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(s,0,0,o.getWidth(),o.getHeight(),null);g.dispose();return o;}

    /** 반투명 한 색으로 칠했을 때 어느 픽셀도 한 번 칠한 값(알파)보다 밝지 않아야 한다. ink만 / dim만 따로. */
    static String seamCheck(){
        String[][] cases={{code(99),"0"},{code(96),"0"},{code(105),"0"},{code(102),"0"},{code(195),"0"},{code(84),"0"},{code(91),"0"},{code(86),"0"},{code(173),"0"},{code(174),"0"},{code(172),"0"},
            {code(112),"0"},{code(113),"0"},{code(114),"0"},{"OVERPASS RIGHT","0"},{"UNDERPASS LEFT","90"},{code(176),"0"}};
        int fails=0,checked=0;StringBuilder bad=new StringBuilder();
        for(String[] cs:cases){Tbt.State s=Tbt.parse(dump(cs[0],Float.parseFloat(cs[1])));
            for(float size:new float[]{13,17,110})for(int pass=0;pass<2;pass++){
                int dim=(int)(size*2.6f)+4;BufferedImage img=new BufferedImage(dim,dim,BufferedImage.TYPE_INT_RGB);
                android.graphics.Canvas c=new android.graphics.Canvas(img.createGraphics());android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                int ink=pass==0?0x80ffffff:0,dm=pass==1?0x50ffffff:0,cap=pass==0?0x80:0x50;
                if(!NaviMarks.draw(c,p,new KeyPath(),new float[PitRenderer.ARROW_PTS],dim/2f,dim/2f,size,s.mark,Tbt.arrow(s),ink,dm))continue;checked++;
                int max=0;for(int y=0;y<dim;y++)for(int x=0;x<dim;x++)max=Math.max(max,img.getRGB(x,y)&0xff);
                if(max>cap+2){fails++;bad.append(" ").append(cs[0]).append(" size ").append(size).append(pass==0?" ink ":" dim ").append(Integer.toHexString(max));}}}
        for(int m=0;m<2;m++){byte[] d=new byte[NaviLanes.SIZE];d[1]=1;d[19]=1;d[m==0?67:69]=1;   // 고가 Π · 지하 ∩
            BufferedImage img=new BufferedImage(40,40,BufferedImage.TYPE_INT_RGB);android.graphics.Canvas c=new android.graphics.Canvas(img.createGraphics());
            NaviMarks.lane(c,new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG),new KeyPath(),NaviLanes.from(d),0,10,27,12,1,0x80ffffff,0);checked++;
            int max=0;for(int y=0;y<40;y++)for(int x=0;x<40;x++)max=Math.max(max,img.getRGB(x,y)&0xff);
            if(max>0x82){fails++;bad.append(" lane ").append(m).append(" ").append(Integer.toHexString(max));}}
        return (fails==0?"PASS":"FAIL")+" 한 번 칠하기: "+checked+"개 그림, 겹쳐 진해진 곳 "+fails+bad;
    }
    static int noteH(Row r){int n=0;for(String p:r.note.split("\n"))n+=wrap(p,24).split("\n").length;return n*16+30;}
    static String wrap(String s,int n){StringBuilder b=new StringBuilder();int c=0;for(String w:s.split(" ")){if(c+w.length()>n&&c>0){b.append('\n');c=0;}else if(c>0){b.append(' ');c++;}b.append(w);c+=w.length();}return b.toString();}

}
