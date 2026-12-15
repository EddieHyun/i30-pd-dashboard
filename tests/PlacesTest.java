package com.i30pd.seconddisplay;

import java.util.List;

/** 내비 목적지 on the phone (from upstream 7c68a868): Photon's answer as places in Korea, the car's dest line (which the car's
 *  NaviDest takes), and the kept lists. */
public final class PlacesTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        String json="{\"features\":["
            +"{\"geometry\":{\"type\":\"Point\",\"coordinates\":[126.9706,37.5547]},\"properties\":{\"countrycode\":\"KR\",\"name\":\"서울역\",\"city\":\"서울\",\"district\":\"중구\",\"street\":\"한강대로\",\"housenumber\":\"405\"}},"
            +"{\"geometry\":{\"type\":\"Point\",\"coordinates\":[126.9706,37.5547]},\"properties\":{\"countrycode\":\"KR\",\"name\":\"서울역\"}},"
            +"{\"geometry\":{\"type\":\"Point\",\"coordinates\":[139.69,35.68]},\"properties\":{\"countrycode\":\"JP\",\"name\":\"東京\"}},"
            +"{\"geometry\":{\"type\":\"Point\",\"coordinates\":[129.04,35.11]},\"properties\":{\"countrycode\":\"KR\",\"city\":\"부산\",\"street\":\"중앙대로\",\"housenumber\":\"206\"}}]}";
        List<Places.Place> l=Places.photon(json);
        check(l.size()==2,"Korea only, each place once: "+l.size());
        check(l.get(0).name.equals("서울역")&&l.get(0).addr.equals("서울 중구 한강대로 405")&&l.get(0).lat.equals("37.554699"),"name and address: "+l.get(0).addr+" "+l.get(0).lat);
        check(l.get(1).name.equals("부산 중앙대로 206")&&l.get(1).addr.isEmpty(),"no name: the address is the name");
        String line=Places.line(l.get(0),"0123456789abcdef");
        check(line.startsWith("{\"cmd\":\"dest\",\"id\":\"0123456789abcdef\",\"t\":\"route\",\"n\":\"서울역\"")&&line.contains("\"lo\":\"126.970596\""),line);
        check(com.veloster.vehicle.CarOutlet.command(line).contains("\"r\":\"wait\""),"the car takes the line (no car data here: wait, not bad)");
        check(com.veloster.vehicle.CarOutlet.command(Places.line(Places.words("서울역"),"00000000000000aa")).contains("\"r\":\"wait\""),"words only too");
        check(Places.words("  서울\u0007  역\n ")!=null&&Places.words("  서울\u0007  역\n ").name.equals("서울 역")&&Places.words(" \n")==null,"typed words cleaned");
        List<Places.Place> kept=Places.load(Places.save(l),10);
        check(kept.size()==2&&kept.get(0).key().equals(l.get(0).key())&&kept.get(1).name.equals(l.get(1).name),"kept and read back");
        List<Places.Place> r=Places.front(kept,l.get(1),10);
        check(r.size()==2&&r.get(0).name.equals(l.get(1).name),"the newest first, once");
        check(Places.load("broken",10).isEmpty(),"a broken list: empty");
        List<Places.Place> m=Places.move(kept,1,0);
        check(m.get(0).key().equals(kept.get(1).key())&&m.get(1).key().equals(kept.get(0).key())&&kept.get(0).key().equals(l.get(0).key()),"moved to the top, the old list kept");
        check(Places.move(kept,0,99).get(1).key().equals(kept.get(0).key())&&Places.move(kept,5,0).size()==2,"moves past the end clamp");
        Places.Place home=Places.named(kept.get(0),"  home ");
        check(home!=null&&home.name.equals("home")&&home.key().equals(kept.get(0).key())&&Places.named(kept.get(0)," ")==null,"renamed: same place, blank refused");
        check(Places.RECENT==20,"recent keeps 20");
        check("내비로 보냄".equals(Places.result("sent"))&&Places.result("dup")==null&&"정차 중에만".equals(Places.result("moving"))&&"보내기 실패".equals(Places.result("bad")),"answers");
        System.out.println("PASS: PlacesTest");
    }
}
