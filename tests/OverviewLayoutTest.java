import com.i30pd.seconddisplay.Pages;
import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.OverviewLayout;
import com.veloster.vehicle.Telemetry;

/** 전체 조망 사용자 맞춤 (owner 12-13): the layout's own checks (order, 켬 · 끔, sizes, first fit, the saved string), the setting
 *  synced with the phone, and the phone's placements made from it (landscape bands of grid rows, portrait three cells a row). */
public final class OverviewLayoutTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        OverviewLayout.main(a);
        check(CarOutlet.synced(OverviewLayout.KEY),"synced with the phone");
        Pages.Page pg=new Pages.Page();pg.type=Pages.DASH;pg.screen=0;
        OverviewLayout o=new OverviewLayout();Pages.ov=o;
        java.util.List<float[]> land=Pages.placeOwn(pg,1920,1000,0);
        check(land.size()==21,"default landscape at the car's shape: its twenty cards");
        for(int i=0;i<20;i++){float[] q=land.get(i+1);check(q[0]==14+155*(i%5)&&q[1]==55+104*(i/5)&&q[2]==155&&q[3]==104,"card "+i+": the car's place");}
        java.util.List<float[]> port=Pages.placeOwn(pg,1080,1900,0);
        check(port.get(1)[0]==14&&port.get(2)[0]==169&&port.get(3)[0]==324&&port.get(1)[5]==port.get(3)[5]&&Math.abs(port.get(3)[4]+port.get(3)[6]-1080)<.5f,"default portrait: the car's first three cards, a row edge to edge");
        o.size(7,OverviewLayout.S12);
        land=Pages.placeOwn(pg,1920,1000,0);
        check(land.get(1)[3]==208&&land.get(1)[2]==155,"landscape: a 1 x 2 card its own size");
        o.size(0,OverviewLayout.S21);land=Pages.placeOwn(pg,1920,1000,0);
        check(land.get(2)[2]==310&&land.get(2)[3]==104,"landscape: a 2 x 1 card one piece");o.size(0,OverviewLayout.S11);
        port=Pages.placeOwn(pg,1080,1900,0);float[] t=port.get(1),c2=port.get(2),c4=port.get(4);
        check(t[3]==208&&t[2]==155&&c4[4]==c2[4]&&Math.abs(c4[5]-(c2[5]+c2[7]))<.5f,"portrait: the tall card its own size, the cards beside it two high (no hole)");
        o.reset();for(int k=0;k<o.all();k++)o.on(o.item(k),false);o.on(7,true);o.size(7,OverviewLayout.S22);
        port=Pages.placeOwn(pg,1080,1900,0);
        check(port.get(1)[2]==310&&Math.abs(port.get(1)[6]-720)<.5f&&port.get(2)[0]<0,"portrait: a 2 x 2 two of three columns, value cards beside it");
        land=Pages.placeOwn(pg,1920,1000,0);
        check(land.get(1)[3]==208&&land.get(1)[2]==310,"landscape: a 2 x 2 card its own size");
        for(java.util.List<float[]> l:java.util.Arrays.asList(land,port))for(float[] q:l)if(Pages.cardSig(q)>=0)check(!OverviewLayout.offered(Pages.cardSig(q)),"a card turned off does not come back as a value card");
        grids(pg);
        Pages.ov=new OverviewLayout();
        System.out.println("PASS OverviewLayoutTest");
    }
    /** Every card on one grid (owner 12-23: a strip of smaller cards at the right, its last row cut): phones 16:9 to 21:9 and
     *  tablets, both ways up, 상단바 켬 · 끔, a hole at the left, the default layout and edited ones. */
    static void grids(Pages.Page pg){
        String[] saved={"","7:3,0,8:1,9:2","7:3","0:1,7:2,8!,9!,10!,2!,1!","17:3,7,0,8,9,10,2,1,29!,14!,13!,11!,12!,18!,22!,26!,27!,66!,74!,15!"};
        float[][] dps={{360,640},{360,720},{360,780},{360,800},{360,840},{411,960},{600,1024},{800,1280},{768,1024}};int n=0;
        for(String v:saved){OverviewLayout o=new OverviewLayout();o.load(v);Pages.ov=o;
            for(float[] z:dps)for(boolean port:new boolean[]{false,true})for(boolean hide:new boolean[]{false,true})for(float hole:new float[]{0,32}){
                float d=2.625f,W=(port?z[0]:z[1])*d,H=((port?z[1]:z[0])-(hide?0:Pages.barDp(z[0])))*d,l=port?0:hole*d,t=port&&hide?hole*d:0;n++;
                String at="["+v+"] "+(int)(W/d)+"x"+(int)(H/d)+" dp"+(hole>0?" hole":"")+": ";
                java.util.List<float[]> ps=Pages.moved(Pages.placeOwn(pg,W-l,H-t,0),l,t,W,H);
                check(ps.get(0)[8]==0&&ps.get(0)[4]==0&&ps.get(0)[5]==0&&ps.get(0)[6]==W&&ps.get(0)[7]==H,at+"the ground under all");
                float k=ps.get(1)[6]/ps.get(1)[2];int cards=0,own=0;java.util.Set<Integer> sig=new java.util.HashSet<Integer>(),cols=new java.util.TreeSet<Integer>(),rows=new java.util.TreeSet<Integer>();
                for(int i=1;i<ps.size();i++){float[] q=ps.get(i);boolean card=q[0]<0;
                    check(Math.abs(q[6]/q[2]-k)<1e-3&&Math.abs(q[7]/q[3]-k)<1e-3,at+"one size, one text size");
                    float x=q[4]+(card?3:4)*k,y=q[5]+3*k,x1=x+(card?Pages.CARD_W:q[2]-8)*k,y1=y+(card?Pages.CARD_H:q[3]-6)*k;   // the card's face
                    check(x>=l&&y>=t&&x1<=W+.5f&&y1<=H+.5f,at+"card "+i+" whole on the screen, clear of the hole");
                    cols.add(Math.round(x));rows.add(Math.round(y));
                    if(card){int s=Pages.cardSig(q);cards++;check(sig.add(s)&&!Pages.shown(0,s),at+"value "+s+" once");check(s!=Telemetry.TORQUE&&(s<Telemetry.TPMS_FL||s>Telemetry.TPMS_RR),at+"no torque beside power, no single tyre");
                        check(!OverviewLayout.offered(s)||o.on(s),at+"nothing turned off");}
                    else own++;
                    for(int j=1;j<i;j++){float[] p=ps.get(j);check(!(q[4]+.5f<p[4]+p[6]&&p[4]+.5f<q[4]+q[6]&&q[5]+.5f<p[5]+p[7]&&p[5]+.5f<q[5]+q[7]),at+"cards "+i+" and "+j+" overlap");}}
                check(own==o.count(),at+"every card of the layout");
                for(int i=1;i<=own;i++){int s=o.signalAt(i-1);float[] q=ps.get(i);check(q[2]==o.cols(s)*155&&q[3]==o.rows(s)*104,at+"card "+s+" its size, in order");}
                if(v.isEmpty()){int c=cols.size(),r=rows.size();
                    check(c*r==own+cards,at+c+" columns x "+r+" rows, no hole: "+(own+cards));
                    if(!port&&z[1]/z[0]>1.7f)check(r==4,at+"the car's four rows");
                    float k0=Math.min((W-l)/775,(H-t)/416);check(port||k>=k0*.88f,at+"cards no smaller than 88 %");
                    if(Boolean.getBoolean("ov.table"))System.out.println(at+c+" x "+r+", card "+Math.round(155*k/d)+" dp, caption "+Math.round(130*k/d)/10f+" dp, fill "+Math.round(100*c*r*155*104*k*k/((W-l)*(H-t)))+" %");}
            }}
        check(n==360,"shapes "+n);
    }
}
