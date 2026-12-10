import com.i30pd.seconddisplay.Frame;
import com.i30pd.seconddisplay.Pages;
import com.i30pd.seconddisplay.Recorder;
import com.i30pd.seconddisplay.Trace;
import com.veloster.vehicle.CarEngine;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.RemoteState;
import com.veloster.vehicle.Telemetry;
import com.veloster.vehicle.VehicleProfile;
import java.io.File;
import java.util.List;

/** apps/seconddisplay: the adapter (sender's JSON -> Telemetry + CarEngine.state), the pages' editing and JSON, the drive
 *  recordings (prune, CSV). */
public final class SecondDisplayTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        adapter();pages();recorder();
        System.out.println("PASS: SecondDisplayTest");
    }

    /** The head unit's own lines (CarOutlet) through Frame into RemoteState give back the same values and profile. */
    static void adapter(){
        Telemetry car=new Telemetry();long t=5000;
        car.tm(0,3210,true,t);car.tm(7,88,true,t);car.tm(Telemetry.STEERING,12.5f,true,t);car.tm(Telemetry.TORQUE,200,true,t);car.tm(2,96,true,t);car.tm(1,0,false,t);
        Telemetry.setTorqueUnit(1);   // the head unit shows kgf·m
        CarEngine.CarState s=CarEngine.tick(car,t,0);
        String labels=CarOutlet.labels().replace("]}",",\"새 값\"]}"),state=CarOutlet.json(s).replace("]}",",7.5]}");
        float sentTorque=Telemetry.displayValue(Telemetry.TORQUE,200);
        Telemetry.setTorqueUnit(0);CarEngine.state=null;   // the phone starts in N·m; the hello tells it
        Frame f=new Frame();RemoteState r=new RemoteState();
        f.feed(CarOutlet.hello().replace("\"torque\":0","\"torque\":1"));check(f.torque==1,"hello torque");RemoteState.torque(f.torque);
        f.feed(labels);r.labels(f.labels());check(r.unknown.size()==1&&r.unknown.get(0).equals("새 값"),"unknown key listed: "+r.unknown);
        check(f.feed(state),"state");
        long now=900000;CarEngine.CarState got=r.apply(f.values,f.fields.get("fuel"),f.fields.get("trans"),now);
        check(CarEngine.state==got&&CarEngine.fresh(now)&&got.seq==1,"published as the engine's state");
        check(got.samples[0].valid&&got.samples[0].value==3210&&got.samples[7].value==88&&got.samples[2].value==96,"rpm, speed, coolant");
        check(got.samples[Telemetry.STEERING].value==12.5f,"steering back to the stored sign: "+got.samples[Telemetry.STEERING].value);
        check(Math.abs(Telemetry.displayValue(Telemetry.TORQUE,got.samples[Telemetry.TORQUE].value)-sentTorque)<1e-3,"torque shows as sent");
        check(!got.samples[1].valid&&!got.samples[3].valid,"null and never-sent values are not valid");
        check(got.profile==s.profile&&f.values.get("새 값")==7.5,"profile from the line; the unknown value kept");
        java.util.Map<String,Double> none=new java.util.HashMap<String,Double>();
        check(!r.apply(none,"DIESEL","MT",now+100).samples[0].valid&&CarEngine.state.profile.fuel==VehicleProfile.Fuel.DIESEL,"a value gone is not valid; diesel MT");
        check(r.apply(none,null,"X",now+200).profile==VehicleProfile.PETROL_DCT,"an unknown profile falls back");
        Telemetry.setTorqueUnit(0);
    }

    /** owner 2026-12-10: the same screen twice. Every way in (＋ 추가's 계기판 화면 · 폰 화면 · 빈 페이지, ☷'s 페이지로 추가,
     *  화면 바꾸기) asks Pages.find first (MainActivity.add); a set saved with copies is cleaned when read, order kept. */
    static void dedup(){
        for(boolean port:new boolean[]{false,true}){List<Pages.Page> set=Pages.defaults().of(port);
            for(Pages.Page x:set)check(Pages.find(set,x)<0,"a page is not its own copy");
            for(int i=0;i<set.size();i++){Pages.Page x=set.get(i),c;List<Pages.Page> cs=Pages.parse("{\"land\":["+Pages.key(x).substring(1)+",\"port\":["+Pages.key(x).substring(1)+"}").of(port);c=cs.get(cs.size()-1);   // a set without a phone page gets them first (redo): the copy is last
                check(c!=x&&Pages.find(set,c)==i,"the same page again is found where it is: "+i+" "+Pages.key(c));}
            Pages.Page d=new Pages.Page();d.type=Pages.DASH;d.screen=5;d.rows=Pages.rowsFor(5,port);check(Pages.find(set,d)>=0,"계기판 화면 · 클래식 again (＋ 추가): found");
            check(Pages.find(set,Pages.phone(1))==1,"폰 화면 again: found");
            for(Pages.Page o:Pages.others(set)){if(o.type==Pages.DASH)o.rows=Pages.rowsFor(o.screen,port);check(Pages.find(set,o)<0,"☷'s 다른 화면 are never pages already: "+o.screen);}
            Pages.Page g=new Pages.Page();g.type=Pages.DASH;g.screen=com.veloster.vehicle.ClusterPicker.GAUGES;g.rows=Pages.rowsFor(g.screen,port);
            List<Pages.Page> s2=new java.util.ArrayList<Pages.Page>(set);s2.add(g);
            Pages.Page g2=new Pages.Page();g2.type=g.type;g2.screen=g.screen;g2.rows=g.rows;g2.vals[0]=7;check(Pages.find(s2,g2)<0,"게이지 with other cards is another page");
            Pages.Page n=new Pages.Page();n.type=Pages.DASH;n.screen=5;n.rows=Pages.rowsFor(5,port);n.name="내 클래식";check(Pages.find(set,n)<0,"renamed: another page");
            Pages.Page b1=new Pages.Page(),b2=new Pages.Page();b1.type=b2.type=Pages.FREE;b1.name=b2.name="새 페이지";s2.add(b1);
            check(Pages.find(s2,b2)==s2.size()-1,"빈 페이지 twice: the blank one already there");
            Pages.place(b2.tiles,6,6,3,2).key="차량 속도";check(Pages.find(s2,b2)<0,"a tile page edited differently is another page");}
        // a saved set with copies: later copies go, the first stays where it was, edits that differ stay
        String cls="{\"type\":\"dash\",\"name\":\"\",\"screen\":5}",gau="{\"type\":\"dash\",\"name\":\"\",\"screen\":"+com.veloster.vehicle.ClusterPicker.GAUGES;
        Pages s=Pages.parse("{\"land\":[{\"type\":\"phone\",\"screen\":0},"+cls+",{\"type\":\"phone\",\"screen\":1},"+cls+",{\"type\":\"phone\",\"screen\":0},"
            +gau+",\"vals\":[\"차량 속도\"]},"+gau+",\"vals\":[\"엔진 회전수\"]},"+gau+",\"vals\":[\"차량 속도\"]},"+cls+"],\"port\":[{\"type\":\"phone\",\"screen\":2}]}");
        check(s.dropped==4&&s.land.size()==5,"4 copies dropped: "+s.dropped+" / "+s.land.size());
        int[] want={0,5,1,com.veloster.vehicle.ClusterPicker.GAUGES,com.veloster.vehicle.ClusterPicker.GAUGES};
        for(int i=0;i<want.length;i++)check(s.land.get(i).screen==want[i],"order kept: "+i+" "+s.land.get(i).screen);
        check(s.land.get(3).vals[0]==7&&s.land.get(4).vals[0]==0,"two 게이지 with other cards both kept, in order");
        check(Pages.parse(s.toJson()).dropped==0&&Pages.parse(Pages.defaults().toJson()).dropped==0,"a clean set: nothing dropped");
        List<Pages.Page> one=new java.util.ArrayList<Pages.Page>();one.add(Pages.phone(0));one.add(Pages.phone(0));check(Pages.dedup(one)==1&&one.size()==1,"never empties a set");
    }

    /** ☷ 편집 (owner 2026-12-10): the order dragged is the turns' order and is saved; an off page stays in the list but the
     *  turns skip it; the last page on cannot go off; both survive a restart (toJson → parse); 켬 · 끔 is not an edit (find). */
    static void order(){
        Pages p=Pages.defaults();List<Pages.Page> l=p.land;Pages.Page a=l.get(1),b=l.get(4);
        Pages.move(l,4,1);check(l.get(1)==b&&l.get(2)==a,"dragged to 2nd: the rest make room");
        check(Pages.toggle(l,2)&&a.off&&Pages.onCount(l)==l.size()-1,"off");
        check(Pages.step(l,1,1)==3&&Pages.step(l,3,-1)==1,"the turns skip an off page, both ways");
        check(Pages.step(l,l.size()-1,1)==0&&Pages.step(l,0,-1)==l.size()-1,"wrapping");
        check(Pages.step(l,2,1)==3,"from an off page on show: the next on");
        Pages q=Pages.parse(p.toJson());
        for(int i=0;i<l.size();i++)check(Pages.key(q.land.get(i)).equals(Pages.key(l.get(i)))&&q.land.get(i).off==l.get(i).off,"order and 끔 kept after a restart: "+i);
        check(q.dropped==0&&Pages.find(q.land,Pages.phone(1))==2,"an off page is still the same page (Pages.find: 이미 있음, turned on by MainActivity.add)");
        check(p.toJson().split("\"off\"",-1).length==2&&!Pages.key(a).contains("off"),"only the off page carries off, never in its key");
        List<Pages.Page> two=new java.util.ArrayList<Pages.Page>();two.add(Pages.phone(0));two.add(Pages.phone(1));
        check(Pages.toggle(two,0)&&!Pages.toggle(two,1)&&!two.get(1).off,"the last page on cannot go off");
        check(Pages.toggle(two,0)&&!two.get(0).off,"and back on");
        check(Pages.step(two,0,1)==1&&Pages.step(two,1,1)==0,"two on: both");
        two.get(1).off=true;check(Pages.step(two,0,1)==0&&Pages.step(two,0,-1)==0,"one on: stays");
        Pages all=Pages.parse("{\"land\":[{\"type\":\"phone\",\"screen\":0,\"off\":true},{\"type\":\"phone\",\"screen\":1,\"off\":true}],\"port\":[]}");
        check(!all.land.get(0).off&&all.land.get(1).off,"a file with every page off: the first one on");
    }

    static void pages(){
        Pages p=Pages.defaults();
        check(p.land.size()==9&&p.port.size()==9,"defaults: 9 landscape, 9 portrait");
        for(int k=0;k<4;k++)check(p.land.get(k).type==Pages.PHONE&&p.land.get(k).screen==k&&p.port.get(k).type==Pages.PHONE&&p.port.get(k).screen==k,"주행 · 성능 · 상태 · 리포트 first");
        check(p.land.get(4).screen==5&&p.land.get(4).type==Pages.DASH,"then the dashboard's");
        for(boolean port:new boolean[]{false,true})for(Pages.Page pg:p.of(port))check(pg.type!=Pages.FLOAT,"no floating page (owner 2026-12-08)");
        // a set saved with a floating page: dropped quietly when read, the rest kept; 리포트 added once after the phone's pages
        Pages flo=Pages.parse("{\"land\":[{\"type\":\"phone\",\"screen\":0},{\"type\":\"float\",\"shape\":1},{\"type\":\"dash\",\"screen\":5}],\"port\":[{\"type\":\"float\",\"shape\":2}]}");
        check(flo.land.size()==2&&flo.land.get(1).type==Pages.DASH,"floating dropped from a saved set: "+flo.land.size());
        check(!flo.port.isEmpty()&&flo.port.get(0).type!=Pages.FLOAT,"a set of only a floating page falls back to the defaults");
        // the games left the app (owner 2026-12-09): a set saved with game pages reads without them, and is written without
        Pages gm=Pages.parse("{\"land\":[{\"type\":\"game\",\"name\":\"\",\"screen\":0},{\"type\":\"phone\",\"screen\":0},{\"type\":\"game\",\"screen\":4},{\"type\":\"dash\",\"screen\":5}],\"port\":[{\"type\":\"game\",\"screen\":2}]}");
        check(gm.land.size()==2&&gm.land.get(0).type==Pages.PHONE&&gm.land.get(1).type==Pages.DASH&&gm.land.get(1).screen==5,"game pages dropped from a saved set: "+gm.land.size());
        check(gm.port.size()==Pages.defaults().port.size()&&!gm.toJson().contains("game"),"a set of only game pages falls back to the defaults");
        check(Pages.addReport(flo.land)&&flo.land.get(1).type==Pages.PHONE&&flo.land.get(1).screen==Pages.REPORT&&!Pages.addReport(flo.land),"리포트 added once, after the phone pages");
        for(boolean port:new boolean[]{false,true})for(Pages.Page pg:p.of(port))check(pg.type!=Pages.FREE,"no tile page by default");
        cuts(p);
        for(int s:Pages.dashScreens())check(s!=31,"no empty number: "+s);
        check(Pages.dashScreens().containsAll(java.util.Arrays.asList(1,2,28,29,34))&&Pages.dashScreens().size()==com.veloster.vehicle.ClusterPicker.COUNT-1,"every dashboard screen can be a page (2026-12-09: 게이지 · 그래프 · 내 차 · 네온 드라이브 too)");
        {List<Pages.Page> set=Pages.defaults().land,o=Pages.others(set);   // ☷'s 다른 화면 (owner 2026-12-09: every layout one tap away)
            check(o.size()==Pages.dashScreens().size()-5,"다른 화면 = every screen the set has no page of: "+o.size());
            for(Pages.Page x:o)check(x.type==Pages.DASH&&x.screen!=5&&x.screen!=0&&x.screen!=31,"no page twice, no empty number: "+x.screen);
            check(Pages.others(new java.util.ArrayList<Pages.Page>()).size()==Pages.PHONE_PAGES+Pages.dashScreens().size(),"an empty set: every phone page and screen");
            check(Pages.others(new java.util.ArrayList<Pages.Page>()).get(0).type==Pages.PHONE,"phone pages first");}
        dedup();
        order();
        // the tile pages a user makes
        Pages u=Pages.parse("{\"land\":[{\"type\":\"free\",\"name\":\"내 칸\",\"tiles\":[{\"key\":\"차량 속도\",\"x\":0,\"y\":0,\"w\":3,\"h\":3},{\"key\":\"엔진 회전수\",\"x\":3,\"y\":0,\"w\":3,\"h\":3},"
            +"{\"key\":\"부스트 (계산)\",\"kind\":\"graph\",\"x\":6,\"y\":0,\"w\":6,\"h\":3},{\"key\":\"냉각수 온도\",\"x\":0,\"y\":3,\"w\":6,\"h\":3,\"hi\":110},{\"key\":\"배터리 전압\",\"x\":6,\"y\":3,\"w\":6,\"h\":3,\"lo\":11.8}]},"
            +"{\"type\":\"phone\",\"screen\":1}],\"port\":[{\"type\":\"free\",\"tiles\":[{\"key\":\"엔진 회전수\",\"kind\":\"bar\",\"x\":0,\"y\":0,\"w\":6,\"h\":1}]}]}");
        check(u.land.size()==2&&u.land.get(1).type==Pages.PHONE&&u.land.get(1).screen==1,"a set with a new page is kept as it is");
        check(u.port.size()==4&&u.port.get(0).type==Pages.PHONE&&u.port.get(3).type==Pages.FREE,"a set without: the three first, the user's tile page kept");
        check(u.graphKeys().contains("부스트 (계산)"),"graph keys");
        Pages.Page f=u.land.get(0);List<Pages.Tile> ts=f.tiles;int n=ts.size();
        Pages.Tile t=ts.get(0);
        check(!Pages.set(ts,t,3,0,3,3,12,6),"moving onto another tile is refused");
        check(t.x==0&&t.y==0,"refused leaves it");
        check(Pages.set(ts,t,0,0,2,3,12,6)&&t.w==2,"shrink");
        check(Pages.set(ts,t,-5,-9,2,2,12,6)&&t.x==0&&t.y==0&&t.h==2,"clamped into the grid");
        Pages.set(ts,t,0,0,3,3,12,6);
        check(Pages.place(ts,12,6,3,3)==null&&ts.size()==n,"full grid: nowhere");
        check(t.warn(null)==0&&f.tiles.get(3).warn(111.0)==1&&f.tiles.get(3).warn(90.0)==0&&f.tiles.get(4).warn(11.5)==-1,"warn above / below");
        Pages.Tile bar=u.port.get(3).tiles.get(0);check(bar.kind==Pages.BAR&&bar.scale()[1]==7000,"rpm bar 0..7000");
        bar.max=6500;check(bar.scale()[1]==6500,"own scale");
        Pages.move(p.land,0,2);check(p.land.get(2).screen==0&&p.land.get(2).type==Pages.PHONE,"reorder");
        f.tiles.get(1).name="이름 \"따옴표\"";
        Pages q=Pages.parse(u.toJson());
        check(q.toJson().equals(u.toJson()),"JSON round trip:\n"+u.toJson()+"\n"+q.toJson());
        Pages tx=Pages.parse("{\"land\":[{\"type\":\"dash\",\"screen\":"+com.veloster.vehicle.ClusterPicker.TAXI+",\"rows\":[[1,0,52,530,244,530,52,270,236],[1,0,296,530,184,530,288,270,184]]}]}");
        Pages.Page txp=null;for(Pages.Page pp:tx.land)if(pp.type==Pages.DASH)txp=pp;
        check(txp!=null&&java.util.Arrays.deepEquals(txp.rows,Pages.rowsFor(com.veloster.vehicle.ClusterPicker.TAXI,false)),"old taxi cut migrated: "+(txp==null?"none":java.util.Arrays.deepToString(txp.rows)));
        check(q.port.get(3).tiles.get(0).max==6500&&q.land.get(0).tiles.get(2).kind==Pages.GRAPH&&Math.abs(q.land.get(0).tiles.get(4).lo-11.8)<1e-4,"kinds, scales and limits kept");
        Pages old=Pages.parse("{\"land\":[{\"type\":\"free\",\"name\":\"주행\",\"tiles\":[]},{\"type\":\"free\",\"name\":\"그래프\",\"tiles\":[]},{\"type\":\"dash\",\"screen\":5}]}");
        check(old.land.size()==4&&old.land.get(0).type==Pages.PHONE&&old.land.get(3).screen==5,"the old first-run 주행 · 그래프 tile pages replaced by the new three");
        boolean bad=false;try{Pages.parse("{\"x\":1}");}catch(IllegalArgumentException e){bad=true;}check(bad,"not ours: refused");
        bad=false;try{Pages.parse("not json");}catch(IllegalArgumentException e){bad=true;}check(bad,"not JSON: refused");
        Pages o=Pages.parse("{\"port\":[{\"type\":\"free\",\"tiles\":[{\"key\":\"a\",\"x\":0,\"y\":0,\"w\":4,\"h\":4},{\"key\":\"b\",\"x\":1,\"y\":1,\"w\":2,\"h\":2},{\"key\":\"c\",\"kind\":\"what\",\"x\":0,\"y\":11,\"w\":9,\"h\":1}]}]}");
        check(o.port.get(3).tiles.size()==2&&o.port.get(3).tiles.get(1).w==6&&o.land.size()==9,"overlap dropped, too wide clamped to the portrait grid, unknown kind a number, missing landscape set = default");
        Trace tr=new Trace();long[] tt=new long[Trace.N];float[] tv=new float[Trace.N];
        for(int i=0;i<1500;i++)tr.add(i*100L,i);
        int k=tr.copy(149900,tt,tv);check(k==601&&tt[0]==89900&&tv[k-1]==1499,"trace: the last minute, oldest first ("+k+")");
        tr.add(150000,Double.NaN);k=tr.copy(150000,tt,tv);check(Float.isNaN(tv[k-1]),"a gap stays a gap");
    }
    /** 계기판 pages on any phone shape: every piece from inside the car screen, inside the phone, not stretched, none over
     *  another; with two rows or more the pieces reach every edge on the set's own way round (the rest is even gaps over filled bands); JSON keeps them. */
    static void cuts(Pages p){
        int n=0;float[][] shapes={{1080,1920},{1080,2160},{1080,2400},{720,1100},{1920,1080},{2160,1080},{2400,1080},{1080,700}};
        for(boolean port:new boolean[]{false,true})for(Pages.Page pg:p.of(port))if(pg.type==Pages.DASH){
            check(pg.rows==Pages.rowsFor(pg.screen,port)||java.util.Arrays.deepEquals(pg.rows,Pages.rowsFor(pg.screen,port)),"placement by screen "+pg.screen);
            if(pg.rows!=null)n++;
            for(float[] wh:shapes){List<float[]> ps=Pages.cut(pg.rows,wh[0],wh[1]);String at=pg.screen+(port?" port ":" land ")+(int)wh[0]+"x"+(int)wh[1];
                float l=1e9f,r=-1,t=1e9f,bt=-1;int pc=0;
                check(ps.get(0)[8]==0&&ps.get(0)[6]==wh[0]&&ps.get(0)[7]==wh[1],at+": the background under all");
                for(int i=0;i<ps.size();i++){float[] o=ps.get(i);
                    check(o[0]>=0&&o[1]>=0&&o[0]+o[2]<=800&&o[1]+o[3]<=480,at+": inside the car screen "+java.util.Arrays.toString(o));
                    check(o[4]>=-.5f&&o[5]>=-.5f&&o[4]+o[6]<=wh[0]+.5f&&o[5]+o[7]<=wh[1]+.5f,at+": inside the phone "+java.util.Arrays.toString(o));
                    if(o[8]==0)continue;pc++;
                    check(Math.abs(o[6]/o[2]-o[7]/o[3])<1e-3,at+": not stretched");
                    l=Math.min(l,o[4]);r=Math.max(r,o[4]+o[6]);t=Math.min(t,o[5]);bt=Math.max(bt,o[5]+o[7]);
                    for(int j=0;j<i;j++){float[] q=ps.get(j);if(q[8]==0)continue;check(!(o[4]+.5f<q[4]+q[6]&&q[4]+.5f<o[4]+o[6]&&o[5]+.5f<q[5]+q[7]&&q[5]+.5f<o[5]+o[7]),at+": pieces "+i+","+j+" overlap");}}
                if(pg.rows!=null&&(wh[1]>wh[0])==port)check(l<1&&r>wh[0]-1&&t<1&&bt>wh[1]-1,at+": edge to edge "+l+" "+r+" "+t+" "+bt);}}
        check(n==10&&Pages.rowsFor(25,true)==null&&Pages.rowsFor(25,false)==null,"전체 조망 · F1 · 레이스 · 클래식 · 택시 placed both ways; others whole");
        List<float[]> w=Pages.cut(null,1600,856);check(w.size()==3&&w.get(2)[4]==0&&w.get(2)[5]==0&&Math.abs(w.get(2)[7]-856)<.01,"whole at 800:428: exactly the screen");
        w=Pages.cut(null,2400,1080);check(Math.abs(w.get(2)[7]-1080)<.01&&Math.abs(w.get(2)[4]-(2400-1080*800/428f)/2)<.01&&w.get(1)[6]==2400,"whole on 20:9: full height, the sides from its own edge band");
        { Pages.Page nd=new Pages.Page();nd.type=Pages.DASH;nd.screen=com.veloster.vehicle.ClusterPicker.NEON_DRIVE;
          check(Pages.fit(nd,2400,950)[0][2]==0,"네온 드라이브 whole from y 0: its own clock at the top, no car header"); }
        // the car's header (tabs, clock, its buttons: y 0-52) never on the phone, under its own 상단바 (owner 2026-12-09: two bars)
        for(int s:Pages.dashScreens())for(boolean port:new boolean[]{false,true})for(float[] o:Pages.cut(s==com.veloster.vehicle.ClusterPicker.NEON_DRIVE?null:Pages.rowsFor(s,port),port?1080:2400,port?2000:950,150,Pages.tileSize(Pages.tileLayout(s))))
            check(o[8]==0||o[1]>=Pages.HEADER,"screen "+s+(port?" portrait":" landscape")+": no car header, a piece from y "+o[1]);   // fills: a 1 px column at x 0 (the background)
        Pages q=Pages.parse(p.toJson());check(q.port.get(5).rows.length==7&&q.port.get(5).rows[1][0]==.7f,"rows kept in JSON");
        Pages o=Pages.parse("{\"port\":[{\"type\":\"dash\",\"screen\":3,\"rows\":[[1,0,0,\"x\",10,5],[0,1,1,1,1],[1,2]]}]}");
        check(o.port.get(3).rows.length==1&&o.port.get(3).rows[0].length==5&&o.port.get(3).rows[0][3]==0,"bad rows: a stray number dropped, share 0 or too short skipped");
    }
    static void recorder()throws Exception{
        File dir=java.nio.file.Files.createTempDirectory("sd-rec").toFile();
        Recorder r=new Recorder(dir);long t0=1796636480000L;
        r.start(t0);File first=r.current();
        r.line(t0,CarOutlet.hello());r.line(t0+1,"{\"labels\":[\"엔진 회전수\",\"차량 속도\",\"a,b\"]}");
        r.line(t0+100,"{\"seq\":1,\"shift\":false,\"v\":[700.0,null,1]}");r.line(t0+1100,"{\"hb\":5}");r.line(t0+1600,"{\"seq\":2,\"shift\":true,\"v\":[6500.5,12.0,2]}");
        r.stop();
        check(first.getName().endsWith(".jsonl")&&first.getName().startsWith("drive_"),"name: "+first.getName());
        long[] sp=Recorder.span(first);check(sp[1]-sp[0]==1600&&sp[2]==5,"span "+java.util.Arrays.toString(sp));
        check(Recorder.describe(first).contains("1초"),"describe: "+Recorder.describe(first));
        {long[] e=Recorder.ends(first);check(e[0]==sp[0]&&e[1]==sp[1],"ends from head and tail = span: "+java.util.Arrays.toString(e));}
        java.io.StringWriter w=new java.io.StringWriter();int rows=Recorder.toCsv(first,w);
        String[] l=w.toString().split("\r\n");
        check(rows==2&&l.length==3,"CSV rows: "+w);
        check(l[0].equals("time_ms,t_s,shift,엔진 회전수,차량 속도,\"a,b\""),"header: "+l[0]);
        check(l[1].equals((t0+100)+",0.000,0,700.0,,1.0")&&l[2].equals((t0+1600)+",1.500,1,6500.5,12.0,2.0"),"rows: "+l[1]+" | "+l[2]);
        r.start(t0+86400000L);File second=r.current();r.line(t0,"{\"hb\":1}");r.stop();
        check(Recorder.list(dir).get(0).equals(second),"newest first");
        check(first.setLastModified(System.currentTimeMillis()-40L*86400000L),"age the first");
        check(Recorder.prune(dir,0,30L*86400000L,System.currentTimeMillis(),null)==1&&!first.exists()&&second.exists(),"older than 30 days goes");
        r.start(t0+2*86400000L);File third=r.current();for(int i=0;i<200;i++)r.line(t0,"{\"hb\":1234567890}");r.stop();
        check(Recorder.prune(dir,third.length(),0,System.currentTimeMillis(),null)==1&&third.exists()&&!second.exists(),"over the size: the oldest goes");
        check(Recorder.prune(dir,1,0,System.currentTimeMillis(),third)==0&&third.exists(),"never the one being written");
        r.start(t0+3*86400000L);File empty=r.current();r.stop();check(!empty.exists()&&third.exists(),"a link that dropped at once leaves no 0-byte file");
        File zero=new File(dir,"drive_20200101_000000.jsonl");zero.createNewFile();check(Recorder.prune(dir,0,0,System.currentTimeMillis(),null)==1&&!zero.exists()&&third.exists(),"old 0-byte files go at the next prune");
    }
}
