import com.veloster.vehicle.CustomLayout;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.Tiles;

/** 커스텀 화면 (사용자 레이아웃 1단계, 2026-12-11): the file is data only and every limit holds; the signal ids never change. */
public final class CustomLayoutTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    private static String refused(String text){try{CustomLayout.parse(text);return null;}catch(IllegalArgumentException e){return e.getMessage();}}
    private static String file(String tiles){return "{\"format\":\"i30pd-layout\",\"v\":1,\"name\":\"t\",\"grid\":{\"cols\":12,\"rows\":6},\"tiles\":["+tiles+"]}";}
    private static String tile(String kind,String sig,int x,int y,int w,int h){return "{\"kind\":\""+kind+"\""+(sig==null?"":",\"sig\":\""+sig+"\"")+",\"x\":"+x+",\"y\":"+y+",\"w\":"+w+",\"h\":"+h+"}";}
    public static void main(String[] a){
        // ---- ids: frozen. A new Telemetry value needs an id here (added at the end); an id is never renamed or reused.
        String[] frozen={"rpm","oil","coolant","wheel_fl","wheel_fr","wheel_rl","wheel_rr","speed","gear_ems","accel","brake","lat_g","lon_g","steer","ambient","power","torque","boost",
            "tire_fl","tire_fr","tire_rl","tire_rr","tcs","esc","abs","soc","battery","steer_rate","elsd","intake","selector","odo","load","yaw","drive_mode","park_brake","throttle",
            "fuel_flow","range","avg_fuel","torque_corr","torque_friction","spark","brake_switch","steer_torque","door_driver","wiper","door_passenger","trunk","hood","turn_left",
            "turn_right","shift_hint","headlamp","tail_lamp","high_beam","clutch_pedal","fuel_level","cat_temp","abs_load","dpf_dp","dpf_temp","dpf_regen","dpf_trigger",
            "dpf_since_km","dpf_avg_km","clutch_odd","clutch_even","dpf_soot","egt_cat","tire_temp_fl","tire_temp_fr","tire_temp_rl","tire_temp_rr","dct_life_odd","dct_life_even",
            "dct_life_low","","mil","run_time","idle_time","drive_time","oil_ecu","dct_shaft_odd","dct_shaft_even","dct_slip_odd","dct_slip_even"};
        for(int i=0;i<frozen.length;i++)check(CustomLayout.id(i).equals(frozen[i]),"id "+i+" stays "+frozen[i]+" (was renamed to "+CustomLayout.id(i)+")");
        check(Telemetry.LABELS.length==frozen.length||CustomLayout.id(Telemetry.LABELS.length-1).length()>0,"every Telemetry value has an id: add the new one to CustomLayout.IDS (and here)");
        for(int i=0;i<Telemetry.LABELS.length;i++)if(i!=Telemetry.RETIRED_77){String id=CustomLayout.id(i);
            check(id.matches("[a-z0-9_]{2,24}"),"id "+i+" is ascii: "+id);check(CustomLayout.signal(id)==i,"id "+id+" reads back as "+i);}
        String[] bundles={"tpms","clutch_dct","dpf","corner_min_speed","corner_max_lat","exhaust"};
        for(int i=0;i<bundles.length;i++){check(CustomLayout.id(Tiles.TIRES+i).equals(bundles[i])&&CustomLayout.signal(bundles[i])==Tiles.TIRES+i,"bundle id "+bundles[i]);}
        java.util.Set<String> seen=new java.util.HashSet<String>();for(int i=0;i<Telemetry.LABELS.length;i++)if(i!=Telemetry.RETIRED_77)check(seen.add(CustomLayout.id(i)),"ids are unique: "+CustomLayout.id(i));
        for(String b:bundles)check(seen.add(b),"bundle ids unique: "+b);
        check(CustomLayout.signal("엔진 회전수")==0&&CustomLayout.signal("부스트 (계산)")==Telemetry.BOOST,"the phone's v2 names (Korean labels) are read too");
        check(CustomLayout.signal("(빈 자리)")==-1&&CustomLayout.signal("")==-1&&CustomLayout.signal("nope")==-1,"no value for the retired slot, nothing, an unknown id");

        // ---- the example the screen starts with
        CustomLayout d=CustomLayout.DEFAULT;check(d.n==13&&d.dropped==0&&d.unknown==0&&d.name.equals("커스텀 화면"),"the example: 13 tiles, all known");
        check(d.kind[1]==CustomLayout.GEAR&&d.sig[1]==8&&d.sig[0]==7&&d.color[7]==CustomLayout.GREEN&&d.color[0]==-1,"example: speed, the gear, colours by role (-1: the kind's own)");

        // ---- refused, with the reason
        check("빈 파일".equals(refused(""))&&"빈 파일".equals(refused(null)),"empty");
        check("JSON 아님".equals(refused("{nope")),"not JSON");
        check("레이아웃 파일 아님".equals(refused("{\"app\":\"i30pd-seconddisplay\",\"v\":2}")),"another file (the phone's pages)");
        check("레이아웃 파일 아님".equals(refused("{\"format\":\"i30pd-layout\",\"v\":\"1\",\"tiles\":[]}")),"v must be a number");
        check("앱 업데이트 필요".equals(refused("{\"format\":\"i30pd-layout\",\"v\":2,\"tiles\":[]}")),"a later format");
        check("격자는 12×6만".equals(refused("{\"format\":\"i30pd-layout\",\"v\":1,\"grid\":{\"cols\":24,\"rows\":12},\"tiles\":["+tile("num","rpm",0,0,1,1)+"]}")),"v1 on the car: 12 x 6 only");
        check("칸 없음".equals(refused(file(""))),"no tiles");
        StringBuilder many=new StringBuilder();for(int i=0;i<49;i++){if(i>0)many.append(',');many.append(tile("num","rpm",i%12,i/12,1,1));}
        check("칸 48개 초과".equals(refused(file(many.toString()))),"more than 48 tiles");
        StringBuilder heavy=new StringBuilder();for(int i=0;i<33;i++){if(i>0)heavy.append(',');heavy.append(tile("num","rpm",i%12,i/12,1,1));}
        check("칸 무게 32 초과".equals(refused(file(heavy.toString()))),"33 tiles weigh more than 32 (no heavier than 클래식)");
        StringBuilder big=new StringBuilder(file(tile("num","rpm",0,0,1,1)));big.insert(1,"\"pad\":\""+new String(new char[12300]).replace('\0','x')+"\",");
        check("12 KB 초과".equals(refused(big.toString())),"a file over 12 KB");
        StringBuilder deep=new StringBuilder();for(int i=0;i<5000;i++)deep.append('[');
        check("JSON 아님".equals(refused("{\"format\":\"i30pd-layout\",\"v\":1,\"tiles\":"+deep+"}")),"deep nesting is refused, not a crash");
        String hangul=new String(new char[4100]).replace('\0','가');   // 3 bytes each in UTF-8: 12.3 KB in 4100 characters
        check("12 KB 초과".equals(refused("{\"name\":\""+hangul+"\"}")),"the limit is bytes, not characters");

        // ---- kept, pulled in, dropped, shown as "—"
        CustomLayout l=CustomLayout.parse(file(tile("num","rpm",0,0,3,2)+","+tile("bar","boost",2,0,3,2)+","+tile("gauge","rpm",6,0,3,2)+","+tile("num","nope",9,0,3,2)
            +","+tile("bar","coolant",11,5,4,4)+","+tile("gear",null,-5,-5,2,2)+",{\"kind\":\"num\",\"sig\":\"oil\"}"));
        check(l.n==4&&l.dropped==3,"overlapping tiles are dropped (boost over rpm; the gear and oil pulled to 0,0 over rpm): "+l.n+" kept, "+l.dropped+" dropped");
        check(l.kind[1]==CustomLayout.OTHER&&l.unknown==2&&l.sig[2]==-1,"a later kind (gauge) and an unknown value: drawn as —, counted for the phone");
        check(l.x[3]==8&&l.y[3]==2&&l.w[3]==4&&l.h[3]==4,"out of the grid: pulled in (11,5 4x4 -> 8,2)");
        // a gear tile pulled to 0,0 would overlap rpm: here it lands at 0,0 only if free. Check that order decides
        CustomLayout g=CustomLayout.parse(file(tile("gear",null,-5,-5,2,2)+","+tile("num","rpm",0,0,3,2)));
        check(g.n==1&&g.dropped==1&&g.kind[0]==CustomLayout.GEAR&&g.x[0]==0&&g.y[0]==0,"first come keeps the place");

        // ---- options
        l=CustomLayout.parse(file("{\"kind\":\"bar\",\"sig\":\"boost\",\"x\":0,\"y\":0,\"w\":4,\"h\":2,\"label\":\"부스트\\u0007 압력 아주 긴 이름입니다\",\"range\":[-1,2],\"warn\":{\"hi\":1.6,\"lo\":null},\"color\":\"amber\"}"
            +",{\"kind\":\"num\",\"sig\":\"rpm\",\"x\":4,\"y\":0,\"w\":2,\"h\":2,\"range\":[5,1],\"warn\":{\"hi\":1e9},\"color\":\"#ff0000\",\"label\":\"  \"}"));
        check(l.label[0].equals("부스트 압력 아주 긴 이름입니")&&l.label[0].length()<=CustomLayout.LABEL_MAX,"label: control characters out, 16 characters at most: ["+l.label[0]+"]");
        check(l.min[0]==-1&&l.max[0]==2&&Math.abs(l.hi[0]-1.6f)<1e-6&&Float.isNaN(l.lo[0])&&l.color[0]==CustomLayout.AMBER,"range, warn, role colour");
        check(Float.isNaN(l.min[1])&&Float.isNaN(l.hi[1])&&l.color[1]==-1&&l.label[1]==null,"a reversed range, a number past ±100000, #hex and a blank label: ignored");
        check(CustomLayout.parse(file(tile("num","rpm",0,0,1,1))).hash!=CustomLayout.parse(file(tile("num","rpm",1,0,1,1))).hash,"the still key changes with a tile's place");
        check(CustomLayout.parse("{\"$comment\":\"x\",\"format\":\"i30pd-layout\",\"v\":1,\"id\":\"abc\",\"author\":\"a\",\"future\":[1,2],\"tiles\":["+tile("num","rpm",0,0,1,1)+"]}").n==1,"unknown keys and no grid: fine");

        // ---- what the phone writes (head + tile) reads back
        StringBuilder b=CustomLayout.head("내 \"화면\"");
        CustomLayout.tile(b,"num",null,"엔진 회전수","",0,0,4,2,Double.NaN,Double.NaN,6500,Double.NaN);
        CustomLayout.tile(b,"bar",null,"부스트 (계산)","부스트",4,0,4,2,-1,2,Double.NaN,Double.NaN);
        CustomLayout.tile(b,"graph",null,"냉각수 온도","",8,0,4,2,Double.NaN,Double.NaN,Double.NaN,Double.NaN);
        CustomLayout.tile(b,"gear",null,"","",0,2,2,2,Double.NaN,Double.NaN,Double.NaN,Double.NaN);
        CustomLayout.tile(b,"num",null,"미래의 값","",2,2,2,2,Double.NaN,Double.NaN,Double.NaN,Double.NaN);
        String out=b.append("]}").toString();CustomLayout p=CustomLayout.parse(out);
        check(out.contains("\"sig\":\"rpm\"")&&out.contains("\"sig\":\"boost\"")&&out.contains("\"sig\":\"미래의 값\""),"the phone writes ids, a name it has no id for as it is: "+out);
        check(p.n==5&&p.name.equals("내 \"화면\"")&&p.sig[0]==0&&Math.abs(p.hi[0]-6500)<1e-3&&p.min[1]==-1&&p.label[1].equals("부스트")&&p.kind[2]==CustomLayout.OTHER&&p.kind[3]==CustomLayout.GEAR&&p.sig[4]==-1&&p.unknown==2,"the phone's file reads back (graph and the unknown value as —)");
        // ---- the phone's 칸 배치 page (landscape 12 x 6) as sent by [차로 보내기]
        {com.i30pd.seconddisplay.Pages.Page pg=new com.i30pd.seconddisplay.Pages.Page();pg.type=com.i30pd.seconddisplay.Pages.FREE;pg.name="새 화면 100%";
         String[][] t={{"엔진 회전수","0"},{"부스트 (계산)","1"},{"냉각수 온도","2"},{"","3"}};
         for(int i=0;i<t.length;i++){com.i30pd.seconddisplay.Pages.Tile x=new com.i30pd.seconddisplay.Pages.Tile();x.key=t[i][0];x.kind=Integer.parseInt(t[i][1]);x.x=i*3;x.y=0;x.w=3;x.h=2;pg.tiles.add(x);}
         pg.tiles.get(1).name="부스트 %";pg.tiles.get(1).hi=1.6;
         CustomLayout r=CustomLayout.parse(com.i30pd.seconddisplay.Pages.carLayout(pg));
         check(r.n==3&&r.sig[0]==0&&r.kind[1]==CustomLayout.BAR&&r.label[1].equals("부스트 %")&&Math.abs(r.hi[1]-1.6f)<1e-6&&r.kind[2]==CustomLayout.GEAR&&r.unknown==0&&r.name.equals("새 화면 100%")
             &&com.i30pd.seconddisplay.Pages.graphs(pg)==1,"a phone page reads on the car: number, bar with its name and warning, the gear; the graph left out (owner 12-11), counted for the window");
         com.i30pd.seconddisplay.Edits e=new com.i30pd.seconddisplay.Edits();String line=e.setting("custom_layout",com.i30pd.seconddisplay.Pages.carLayout(pg),5,"커스텀 화면").line;
         Object v=com.veloster.vehicle.SettingsBackup.parseJson(line).get("v");
         check(v instanceof String&&CustomLayout.parse((String)v).n==3&&line.length()<16384,"the edit line carries the file whole (a % in a name too), under the car's 16 KB line");}
        // ---- 2단계 shapes (owner 12-11): "style" on a bar; a build without it (and an unknown style) draws the plain bar
        {CustomLayout st=CustomLayout.parse(file("{\"kind\":\"bar\",\"style\":\"ring\",\"sig\":\"rpm\",\"x\":0,\"y\":0,\"w\":3,\"h\":3},{\"kind\":\"bar\",\"style\":\"arc\",\"sig\":\"boost\",\"x\":3,\"y\":0,\"w\":3,\"h\":3}"
            +",{\"kind\":\"bar\",\"style\":\"vbar\",\"sig\":\"accel\",\"x\":6,\"y\":0,\"w\":2,\"h\":4},{\"kind\":\"bar\",\"style\":\"needle9\",\"sig\":\"oil\",\"x\":8,\"y\":0,\"w\":2,\"h\":2},{\"kind\":\"num\",\"style\":\"ring\",\"sig\":\"oil\",\"x\":10,\"y\":0,\"w\":2,\"h\":2}"));
         check(st.n==5&&st.unknown==0&&st.kind[0]==CustomLayout.BAR&&st.style[0]==CustomLayout.RING&&st.style[1]==CustomLayout.ARC&&st.style[2]==CustomLayout.VBAR,"ring, arc, vbar on bars");
         check(st.style[3]==CustomLayout.PLAIN&&st.style[4]==CustomLayout.PLAIN&&st.kind[4]==CustomLayout.NUM,"an unknown style: the plain bar; a style on a number: ignored");
         check(CustomLayout.parse(file("{\"kind\":\"bar\",\"style\":\"ring\",\"sig\":\"rpm\",\"x\":0,\"y\":0,\"w\":3,\"h\":3}")).hash!=CustomLayout.parse(file(tile("bar","rpm",0,0,3,3))).hash,"the still key changes with the shape");
         // the phone's shapes go as bars with their style, and come back from a file (QR) as the same shapes
         com.i30pd.seconddisplay.Pages.Page pg=new com.i30pd.seconddisplay.Pages.Page();pg.type=com.i30pd.seconddisplay.Pages.FREE;pg.name="게이지";
         int[] kinds={com.i30pd.seconddisplay.Pages.RING,com.i30pd.seconddisplay.Pages.ARC,com.i30pd.seconddisplay.Pages.VBAR,com.i30pd.seconddisplay.Pages.NUM,com.i30pd.seconddisplay.Pages.GEAR};
         for(int i=0;i<kinds.length;i++){com.i30pd.seconddisplay.Pages.Tile x=new com.i30pd.seconddisplay.Pages.Tile();x.key=i==4?"":Telemetry.LABELS[i==3?Telemetry.BOOST:i];x.kind=kinds[i];x.x=i*2;x.w=2;x.h=3;pg.tiles.add(x);}
         pg.tiles.get(0).hi=6500;pg.tiles.get(0).min=0;pg.tiles.get(0).max=7000;pg.tiles.get(1).name="유온";
         String sent=com.i30pd.seconddisplay.Pages.carLayout(pg);CustomLayout c=CustomLayout.parse(sent);
         check(sent.contains("\"kind\":\"bar\",\"style\":\"ring\"")&&c.style[0]==CustomLayout.RING&&c.style[1]==CustomLayout.ARC&&c.style[2]==CustomLayout.VBAR&&c.kind[3]==CustomLayout.NUM,"sent: bars with their style");
         com.i30pd.seconddisplay.Pages.Page back=com.i30pd.seconddisplay.Pages.fromLayout(c);
         check(back.type==com.i30pd.seconddisplay.Pages.FREE&&back.name.equals("게이지")&&back.tiles.size()==5,"read back: a 칸 배치 page, every tile");
         for(int i=0;i<5;i++){com.i30pd.seconddisplay.Pages.Tile x=back.tiles.get(i),o=pg.tiles.get(i);
             check(x.kind==o.kind&&x.key.equals(o.key)&&x.x==o.x&&x.w==o.w&&x.h==o.h&&x.name.equals(o.name),"tile "+i+" comes back the same: "+x.kind+" "+x.key);}
         check(back.tiles.get(0).hi==6500&&back.tiles.get(0).max==7000,"its scale and warning too");
         // a several-value tile and a value the phone has no name for keep their id (the same tile when sent back)
         com.i30pd.seconddisplay.Pages.Page tp=com.i30pd.seconddisplay.Pages.fromLayout(CustomLayout.parse(file(tile("num","tpms",0,0,4,2)+","+tile("gauge","rpm",4,0,2,2))));
         check(tp.tiles.size()==1&&tp.tiles.get(0).key.equals("tpms")&&CustomLayout.parse(com.i30pd.seconddisplay.Pages.carLayout(tp)).sig[0]==Tiles.TIRES,"tpms kept by its id, a later kind left out");}
        // ---- a QR link: the file deflated and base64url after d= (the web editor's codec.js; LayoutQrTest goes through a real QR code)
        {String json=CustomLayout.EXAMPLE;java.util.zip.Deflater z=new java.util.zip.Deflater(9,true);z.setInput(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));z.finish();
         byte[] buf=new byte[8192];int n=z.deflate(buf);z.end();String dd=java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(buf,n));
         check(CustomLayout.unpack(CustomLayout.LINK+dd).equals(json)&&CustomLayout.unpack("i30pd://layout?d="+dd+"&x=1").equals(json),"the link and the app link read back the file");
         for(String bad:new String[]{null,"","https://example.com/","https://x/#d=!!!!","https://x/#d=AAAA"}){String why=null;try{CustomLayout.unpack(bad);}catch(IllegalArgumentException e){why=e.getMessage();}
             check("QR 형식 아님".equals(why),"not a layout code: "+bad+" -> "+why);}
         byte[] zeros=new byte[200000];z=new java.util.zip.Deflater(9,true);z.setInput(zeros);z.finish();n=z.deflate(buf);z.end();String why=null;
         try{CustomLayout.unpack("#d="+java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(java.util.Arrays.copyOf(buf,n)));}catch(IllegalArgumentException e){why=e.getMessage();}
         check("12 KB 초과".equals(why),"a code that would inflate past 12 KB stops there: "+why);}
        System.out.println("PASS CustomLayoutTest ("+checks+" checks)");
    }
}
