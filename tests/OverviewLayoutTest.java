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
        float[][] land=Pages.fit(pg,1920,1000);
        check(land.length==4,"default landscape: a band per grid row");
        for(int r=0;r<4;r++)for(int c=0;c<5;c++)check(land[r].length==21&&land[r][1+4*c]==14+155*c&&land[r][2+4*c]==56+104*r&&land[r][3+4*c]==155&&land[r][4+4*c]==104,"band "+r+": the car's cards");
        java.util.List<float[]> port=Pages.placeOwn(pg,1080,1900,0);
        check(port.get(1)[0]==14&&port.get(2)[0]==169&&port.get(3)[0]==324&&port.get(1)[5]==port.get(3)[5]&&Math.abs(port.get(3)[4]+port.get(3)[6]-1080)<.5f,"default portrait: the car's first three cards, a row edge to edge");
        o.size(7,OverviewLayout.S12);
        land=Pages.fit(pg,1920,1000);
        check(land.length==3&&land[0][4]==208&&land[0].length==21,"a 1 x 2 card joins the first two grid rows into one band (five columns: none crossed)");
        o.size(0,OverviewLayout.S21);land=Pages.fit(pg,1920,1000);
        check(land[0].length==17&&land[0][7]==310,"a 2 x 1 card's columns stay one piece");o.size(0,OverviewLayout.S11);
        port=Pages.placeOwn(pg,1080,1900,0);float[] t=port.get(1),c2=port.get(2),c4=port.get(4);
        check(t[3]==208&&t[2]==155&&c4[4]==c2[4]&&Math.abs(c4[5]-(c2[5]+c2[7]))<.5f,"portrait: the tall card its own size, the cards beside it two high (no hole)");
        o.reset();for(int k=0;k<o.all();k++)o.on(o.item(k),false);o.on(7,true);o.size(7,OverviewLayout.S22);
        port=Pages.placeOwn(pg,1080,1900,0);
        check(port.get(1)[2]==310&&Math.abs(port.get(1)[6]-720)<.5f&&port.get(2)[0]<0,"portrait: a 2 x 2 two of three columns, value cards beside it");
        land=Pages.fit(pg,1920,1000);
        check(land.length==1&&land[0][4]==208&&land[0][3]==310,"landscape: only the used rows");
        check(Pages.shown(0,7)&&!Pages.shown(0,0),"spare tiles skip what the overview shows, not what it hides");
        Pages.ov=new OverviewLayout();
        System.out.println("PASS OverviewLayoutTest");
    }
}
