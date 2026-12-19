import com.veloster.vehicle.CarOutlet;
import com.veloster.vehicle.NaviSearch;

/** 내비 검색 (from upstream 3a23e795): the navi's result lines read like upstream's NaviRows (commas inside names, km / m,
 *  coordinates inside Korea, fuel price), the words checked, one search at a time and one a second. */
public final class NaviSearchTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static long clock=10000;static volatile String out="";static boolean present=true;
    public static void main(String[] args)throws Exception{
        String raw="[ROW header]\nRow: 0 Info_Name=GS칼텍스, 서울역점, Info_Address=서울 중구 한강대로 405, Info_Distance=570 m, Info_Latitude=37.5547, Info_Longitude=126.9706, Info_Oilprice=1689\n"
            +"Row: 1 Info_Name=서울역, Info_Address=NULL, Info_Distance=1.1 km, Info_Latitude=37.556, Info_Longitude=126.972, Info_Oilprice=0\n"
            +"Row: 2 Info_Name=먼 곳, Info_Address=x, Info_Distance=?, Info_Latitude=0, Info_Longitude=0, Info_Oilprice=\n";
        String l=NaviSearch.rows(raw);
        check(l.startsWith("[[\"GS칼텍스, 서울역점\",\"서울 중구 한강대로 405\",570,\"37.554700\",\"126.970600\",\"1689\"]"),"comma in a name, metres, fuel: "+l);
        check(l.contains("[\"서울역\",\"\",1100,")&&l.contains("\"126.972000\",\"\"]"),"NULL address, km, no fuel: "+l);
        check(!l.contains("먼 곳"),"outside Korea: dropped");
        check(NaviSearch.rows("No result found.").equals("[]"),"nothing: empty list");
        StringBuilder many=new StringBuilder();for(int i=0;i<70;i++)many.append("Row: ").append(i).append(" Info_Name=p").append(i).append(", Info_Address=a, Info_Distance=1 m, Info_Latitude=37.5, Info_Longitude=127.0, Info_Oilprice=\n");
        check(NaviSearch.rows(many.toString()).split("\\],\\[").length==50,"at most 50");
        check(NaviSearch.keyword("서울역")&&!NaviSearch.keyword(" 서울역")&&!NaviSearch.keyword("a\nb")&&!NaviSearch.keyword("")&&!NaviSearch.keyword(new String(new char[61]).replace('\0','가')),"the words");

        final java.util.concurrent.CountDownLatch go=new java.util.concurrent.CountDownLatch(1);
        NaviSearch.finder=new NaviSearch.Finder(){public boolean present(){return present;}public long now(){return clock;}
            public String find(String q){try{go.await();}catch(InterruptedException e){}return out;}};
        // no client queue (an older path): refused
        check(CarOutlet.command("{\"cmd\":\"navsearch\",\"id\":\"ab\",\"q\":\"서울역\"}").contains("\"r\":\"bad\""),"no client: bad");
        java.util.concurrent.ConcurrentLinkedQueue<String> q=new java.util.concurrent.ConcurrentLinkedQueue<String>();
        java.lang.reflect.Method cmd=NaviSearch.class.getDeclaredMethod("command",String.class,java.util.Queue.class);cmd.setAccessible(true);
        check(String.valueOf(cmd.invoke(null,"{\"cmd\":\"navsearch\",\"id\":\"ab\",\"q\":\" x\"}",q)).contains("\"r\":\"bad\""),"bad words");
        present=false;
        check(String.valueOf(cmd.invoke(null,"{\"cmd\":\"navsearch\",\"id\":\"ab\",\"q\":\"서울역\"}",q)).contains("\"r\":\"unavailable\""),"no navi: unavailable");
        present=true;out=raw;
        check(cmd.invoke(null,"{\"cmd\":\"navsearch\",\"id\":\"ab\",\"q\":\"서울역\"}",q)==null,"started: answered later");
        check(String.valueOf(cmd.invoke(null,"{\"cmd\":\"navsearch\",\"id\":\"ac\",\"q\":\"서울역\"}",q)).contains("\"r\":\"busy\""),"one at a time");
        go.countDown();
        for(int i=0;i<100&&q.isEmpty();i++)Thread.sleep(20);
        String a=q.poll();
        check(a!=null&&a.startsWith("{\"ack\":\"navsearch\",\"id\":\"ab\",\"r\":\"ok\",\"l\":[[")&&a.contains("GS칼텍스"),"the list: "+a);
        check(String.valueOf(cmd.invoke(null,"{\"cmd\":\"navsearch\",\"id\":\"ad\",\"q\":\"서울역\"}",q)).contains("\"r\":\"slow\""),"under 1 s: slow");
        clock+=1500;out="TIMEOUT";
        check(cmd.invoke(null,"{\"cmd\":\"navsearch\",\"id\":\"ae\",\"q\":\"서울역\"}",q)==null,"again after 1 s");
        for(int i=0;i<100&&q.isEmpty();i++)Thread.sleep(20);
        check(String.valueOf(q.poll()).contains("\"r\":\"timeout\""),"the navi's status word");
        System.out.println("NaviSearchTest OK");
    }
}
