package com.veloster.vehicle;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 커스텀 화면 (35, CustomLayout) captures and its drawing cost next to 클래식's: the whole dashboard frame from a real hscan log.
 * Layouts: the example the screen starts with, a track layout (bars, the gear, the several-value tiles), what the phone's
 * [차로 보내기] writes (a graph tile and an unknown value: "—"), and the heaviest file the checks let in (32 tiles).
 * Cost: frames drawn as on the car (still layer on), per frame: draw calls, measureText, PC ms (relative only).
 * Usage: CustomPreview <log> <out dir>
 */
public final class CustomPreview {
    static String track(){
        return "{\"format\":\"i30pd-layout\",\"v\":1,\"name\":\"트랙\",\"tiles\":["
            +"{\"kind\":\"bar\",\"sig\":\"rpm\",\"x\":0,\"y\":0,\"w\":12,\"h\":1,\"range\":[0,7000],\"warn\":{\"hi\":6500}},"
            +"{\"kind\":\"num\",\"sig\":\"speed\",\"x\":0,\"y\":1,\"w\":4,\"h\":3},"
            +"{\"kind\":\"gear\",\"x\":4,\"y\":1,\"w\":4,\"h\":3,\"color\":\"amber\"},"
            +"{\"kind\":\"bar\",\"sig\":\"boost\",\"x\":8,\"y\":1,\"w\":4,\"h\":1},"
            +"{\"kind\":\"bar\",\"sig\":\"accel\",\"x\":8,\"y\":2,\"w\":4,\"h\":1,\"color\":\"green\"},"
            +"{\"kind\":\"bar\",\"sig\":\"brake\",\"x\":8,\"y\":3,\"w\":4,\"h\":1,\"color\":\"danger\"},"
            +"{\"kind\":\"num\",\"sig\":\"coolant\",\"x\":0,\"y\":4,\"w\":2,\"h\":2},"
            +"{\"kind\":\"num\",\"sig\":\"oil\",\"x\":2,\"y\":4,\"w\":2,\"h\":2,\"label\":\"유온\"},"
            +"{\"kind\":\"num\",\"sig\":\"intake\",\"x\":4,\"y\":4,\"w\":2,\"h\":2},"
            +"{\"kind\":\"num\",\"sig\":\"tpms\",\"x\":6,\"y\":4,\"w\":3,\"h\":2},"
            +"{\"kind\":\"num\",\"sig\":\"clutch_dct\",\"x\":9,\"y\":4,\"w\":3,\"h\":2}]}";
    }
    /** As the phone's [차로 보내기] writes a 자유 page: Korean value names, a label, a graph tile. */
    static String phone(){
        StringBuilder b=CustomLayout.head("내 칸 배치");
        CustomLayout.tile(b,"num",null,"엔진 회전수","",0,0,6,3,Double.NaN,Double.NaN,6500,Double.NaN);
        CustomLayout.tile(b,"num",null,"차량 속도","",6,0,6,3,Double.NaN,Double.NaN,Double.NaN,Double.NaN);
        CustomLayout.tile(b,"bar",null,"부스트 (계산)","부스트",0,3,4,2,-1,2,1.6,Double.NaN);
        CustomLayout.tile(b,"graph",null,"냉각수 온도","",4,3,4,3,Double.NaN,Double.NaN,Double.NaN,Double.NaN);
        CustomLayout.tile(b,"gear",null,"","",8,3,4,3,Double.NaN,Double.NaN,Double.NaN,Double.NaN);
        CustomLayout.tile(b,"num",null,"외기 온도","",0,5,4,1,Double.NaN,Double.NaN,Double.NaN,Double.NaN);
        return b.append("]}").toString();
    }
    /** The heaviest a file may be: 32 one-cell tiles (weight 32). */
    static String heavy(){
        String[] s={"rpm","speed","coolant","oil","intake","boost","accel","brake","throttle","spark","load","battery","fuel_level","range","avg_fuel","ambient"};
        StringBuilder b=new StringBuilder("{\"format\":\"i30pd-layout\",\"v\":1,\"name\":\"32칸\",\"tiles\":[");
        for(int i=0;i<32;i++){if(i>0)b.append(',');b.append("{\"kind\":\"").append(i%3==1?"bar":"num").append("\",\"sig\":\"").append(s[i%s.length]).append("\",\"x\":").append(i%12).append(",\"y\":").append(i/12).append(",\"w\":1,\"h\":").append(i/12==2?2:1).append('}');}
        // the third row two cells tall so the screen is not half empty
        return b.append("]}").toString();
    }
    /** 2단계 shapes (12-11): the web editor's example (원형 RPM, 반원 boost, 세로 막대 pedals) and the gauges in every size. */
    static String shapes(){
        return "{\"format\":\"i30pd-layout\",\"v\":1,\"name\":\"트랙\",\"tiles\":["
            +"{\"kind\":\"bar\",\"style\":\"ring\",\"sig\":\"rpm\",\"x\":0,\"y\":0,\"w\":4,\"h\":4,\"warn\":{\"hi\":6500}},"
            +"{\"kind\":\"num\",\"sig\":\"speed\",\"x\":4,\"y\":0,\"w\":4,\"h\":2},"
            +"{\"kind\":\"gear\",\"x\":4,\"y\":2,\"w\":4,\"h\":2},"
            +"{\"kind\":\"bar\",\"style\":\"arc\",\"sig\":\"boost\",\"x\":8,\"y\":0,\"w\":4,\"h\":3},"
            +"{\"kind\":\"bar\",\"style\":\"vbar\",\"sig\":\"accel\",\"x\":8,\"y\":3,\"w\":2,\"h\":3,\"color\":\"green\"},"
            +"{\"kind\":\"bar\",\"style\":\"vbar\",\"sig\":\"brake\",\"x\":10,\"y\":3,\"w\":2,\"h\":3,\"color\":\"danger\"},"
            +"{\"kind\":\"bar\",\"style\":\"ring\",\"sig\":\"coolant\",\"x\":0,\"y\":4,\"w\":2,\"h\":2},"
            +"{\"kind\":\"bar\",\"style\":\"arc\",\"sig\":\"oil\",\"x\":2,\"y\":4,\"w\":2,\"h\":2},"
            +"{\"kind\":\"bar\",\"style\":\"ring\",\"sig\":\"intake\",\"x\":4,\"y\":4,\"w\":1,\"h\":1},"
            +"{\"kind\":\"bar\",\"style\":\"arc\",\"sig\":\"throttle\",\"x\":5,\"y\":4,\"w\":1,\"h\":1},"
            +"{\"kind\":\"bar\",\"style\":\"vbar\",\"sig\":\"load\",\"x\":4,\"y\":5,\"w\":2,\"h\":1},"
            +"{\"kind\":\"bar\",\"sig\":\"battery\",\"x\":6,\"y\":4,\"w\":2,\"h\":2}]}";
    }
    /** The heaviest with shapes: 32 tiles of rings, arcs and vertical bars (1 x 2 cells). */
    static String gauges32(){
        String[] s={"rpm","speed","coolant","oil","intake","boost","accel","brake","throttle","spark","load","battery","fuel_level","range","avg_fuel","ambient"},st={"ring","arc","vbar"};
        StringBuilder b=new StringBuilder("{\"format\":\"i30pd-layout\",\"v\":1,\"name\":\"게이지 32\",\"tiles\":[");
        for(int i=0;i<32;i++){if(i>0)b.append(',');b.append("{\"kind\":\"bar\",\"style\":\"").append(st[i%3]).append("\",\"sig\":\"").append(s[i%s.length]).append("\",\"x\":").append(i%12).append(",\"y\":").append(i/12*2).append(",\"w\":1,\"h\":2}");}
        return b.append("]}").toString();
    }
    public static void main(String[] a)throws Exception{
        List<String> raw=new ArrayList<>();
        for(String line:Files.readAllLines(new File(a[0]).toPath(),StandardCharsets.UTF_8))if(line.startsWith("RAW "))raw.add(line.substring(4).replace(" ","").trim());
        File out=new File(a[1]);out.mkdirs();
        Telemetry model=new Telemetry();int last=raw.size()*2/3;long now=1_000_000;
        for(int n=0;n<=last;n++){now=1_000_000+n*80L;TabsPreview.feed(model,raw.get(n),now);}
        String[][] lay={{"default",CustomLayout.EXAMPLE},{"track",track()},{"phone",phone()},{"heavy32",heavy()},{"shapes",shapes()},{"gauges32",gauges32()}};
        for(String[] l:lay){CustomCluster.layout=CustomLayout.parse(l[1]);
            for(String th:new String[]{"n","wine","mono","amber","bmw"}){Theme.select(th);shot(out,"custom_"+l[0]+"_"+th,model,now);}}
        // warnings: coolant 112 (red ring), the file's own boost warning, a low tyre (amber), a hot clutch
        Telemetry hot=new Telemetry();for(int n=0;n<=last;n++)TabsPreview.feed(hot,raw.get(n),1_000_000+n*80L);
        float[][] v={{2,112},{Telemetry.BOOST,1.7f},{Telemetry.TPMS_FL,27},{Telemetry.CLUTCH_ODD,210},{0,6700},{8,3}};for(float[] x:v)hot.tm((int)x[0],x[1],true,now);
        Theme.select("n");CustomCluster.layout=CustomLayout.parse(track());shot(out,"custom_track_warn_n",hot,now);
        CustomCluster.layout=CustomLayout.parse(phone());shot(out,"custom_phone_warn_n",hot,now);
        CustomCluster.layout=CustomLayout.parse(shapes());shot(out,"custom_shapes_warn_n",hot,now);
        // 냉간 한계: oil and coolant 30 °C, the rpm bar (0..7000) and the rpm ring
        Telemetry cold=new Telemetry();for(int n=0;n<=last;n++)TabsPreview.feed(cold,raw.get(n),1_000_000+n*80L);cold.tm(1,30,true,now);cold.tm(2,30,true,now);
        CustomCluster.layout=CustomLayout.parse(track());shot(out,"custom_track_cold_n",cold,now);CustomCluster.layout=CustomLayout.parse(shapes());shot(out,"custom_shapes_cold_n",cold,now);
        com.veloster.i18n.UiText.configure("en","en");CustomCluster.layout=CustomLayout.DEFAULT;shot(out,"custom_default_en",model,now);com.veloster.i18n.UiText.configure("ko","ko");
        // cost: 클래식 against each layout, as drawn on the car (still layer on), the same frames of the log
        System.out.println("cost per frame (300 frames, still layer on): draw calls · measureText · PC ms");
        cost("클래식 (8)",ClusterPicker.CLASSIC,null,raw);
        for(String[] l:lay)cost("커스텀 화면 "+l[0],ClusterPicker.CUSTOM,l[1],raw);
        CustomCluster.layout=CustomLayout.DEFAULT;
    }
    static void shot(File out,String name,Telemetry model,long now)throws Exception{
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);
        PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(ClusterPicker.CUSTOM));
        r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,null);
        ImageIO.write(img,"png",new File(out,name+".png"));
    }
    static void cost(String name,int screen,String layout,List<String> raw){
        if(layout!=null)CustomCluster.layout=CustomLayout.parse(layout);Theme.select("n");
        Telemetry model=new Telemetry();PitRenderer r=new PitRenderer();r.setSymmetric(true);r.setPage(ClusterPicker.page(screen));
        BufferedImage img=new BufferedImage(800,480,BufferedImage.TYPE_INT_RGB);int start=raw.size()/3,li=start;long now=2_000_000;
        long o0=0,m0=0,t0=0;int frames=300,warm=30;
        for(int f=0;f<warm+frames;f++){now+=66;for(int k=0;k<1&&li<raw.size()-1;k++,li++)TabsPreview.feed(model,raw.get(li),now);   // a frame every 66 ms (15 fps), a log line each
            if(f==warm){o0=android.graphics.Canvas.ops;m0=android.graphics.Paint.measures;t0=System.nanoTime();}
            r.draw(new android.graphics.Canvas(img.createGraphics()),800,480,false,model,now,0,false,null);}
        System.out.printf(java.util.Locale.US,"  %-16s %6.1f  %5.2f  %5.2f%n",name,(android.graphics.Canvas.ops-o0)/(float)frames,(android.graphics.Paint.measures-m0)/(float)frames,(System.nanoTime()-t0)/1e6/frames);
    }
}
