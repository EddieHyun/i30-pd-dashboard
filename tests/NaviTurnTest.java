package com.veloster.vehicle;

/** The navigation's next turn from both cluster paths (NaviTurn). */
public class NaviTurnTest {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 static String dump(String type,String dir,String dist){String n=String.valueOf((char)10);return "Navigation Cluster:"+n+"  TBT Info:"+n+"    Display Type = "+type+n+"    Direction = "+dir+n+"    Distance = "+dist+n+"  TBT SubInfo:"+n+"    distance = 3.4"+n;}
 public static void main(String[] args){
  // 0x4E: right turn 0x43, side streets 0x0001, direction 12 (90 deg), 300 m, unit m, bar 3, no decimal
  NaviTurn r=NaviTurn.fromIl(new byte[]{0x43,0x01,0x00,0x0c,0x2c,0x01,0x00,0x3f});
  check(r.active()&&r.kind==NaviTurn.TURN&&r.angle==90&&r.distanceInt==300&&r.unit==NaviTurn.M&&r.sideStreets==1&&r.bar==3,"0x4E right turn");
  check(r.distanceText().equals("300 m"),"metres without a decimal: "+r.distanceText());
  // int path: left turn, 1.2 km
  NaviTurn l=NaviTurn.fromInts(new int[]{0x46,0,0,1,NaviTurn.KM,0,15,2});
  check(l.kind==NaviTurn.TURN&&l.angle==-90&&l.distanceText().equals("1.2 km"),"int path left turn in km: "+l.distanceText());
  check(NaviTurn.fromInts(new int[]{0x46,0,0,1,NaviTurn.KM,0,15,15}).distanceText().equals("1 km"),"km with an invalid decimal");
  check(NaviTurn.fromIl(new byte[]{0x48,0,0,0,10,0,0,0x0f}).kind==NaviTurn.UTURN,"U-turn");
  check(NaviTurn.fromInts(new int[]{0x64,0,0,50,0,0,15,15}).kind==NaviTurn.ROUNDABOUT&&NaviTurn.fromInts(new int[]{0x64,0,0,50,0,0,15,15}).angle==135,"roundabout exit");
  NaviTurn exit=NaviTurn.fromInts(new int[]{0xa4,0,0,700,0,0,15,15});
  check(exit.kind==NaviTurn.RAMP_OUT&&exit.side()==1,"IC exit right");
  check(NaviTurn.fromInts(new int[]{0xa2,0,0,700,0,0,15,15}).kind==NaviTurn.RAMP_IN&&NaviTurn.fromInts(new int[]{0xa2,0,0,700,0,0,15,15}).side()==-1,"IC entry left");
  check(NaviTurn.fromInts(new int[]{0x72,0,0,20,0,0,15,15}).kind==NaviTurn.ARRIVE,"arrival");
  check(NaviTurn.fromInts(new int[]{0xb2,0,0,900,0,0,15,15}).kind==NaviTurn.TOLL&&NaviTurn.fromInts(new int[]{0xb7,0,0,900,0,0,15,15}).kind==NaviTurn.REST,"toll, rest area");
  check(NaviTurn.fromInts(new int[]{0x55,0,0,300,0,0,15,15}).kind==NaviTurn.UNDERPASS&&NaviTurn.fromInts(new int[]{0x55,0,0,300,0,0,15,15}).sideRoad(),"underpass side road");
  // a code outside the table (e.g. a merge): the arrow follows the direction value, 300 deg -> -60
  NaviTurn u=NaviTurn.fromInts(new int[]{0x99,0,40,300,0,0,15,15});
  check(u.kind==NaviTurn.UNKNOWN&&u.angle==-60&&u.active(),"unknown code drawn from its direction: "+u.angle);
  check(!NaviTurn.fromInts(new int[]{0,0,0,300,0,0,15,15}).active(),"type 0: no guidance");
  check(!NaviTurn.fromInts(new int[]{0x43,0,0,0xffff,0,0,15,15}).active(),"invalid distance: no card");
  check(NaviTurn.fromIl(new byte[3])==null&&NaviTurn.fromInts(new int[2])==null,"short messages ignored");
  // values from the car's drive log (2026-11-29, sendClusterData type 0)
  NaviTurn left=NaviTurn.fromInts(new int[]{13,4128,39,220,0,0,6,0});
  check(left.active()&&left.kind==NaviTurn.TURN&&left.angle==-67.5f&&left.distanceText().equals("220 m")&&left.bar==6,"car: direction-drawn left turn 220 m");
  check(!NaviTurn.fromInts(new int[]{2,0,42,0,0,0,15,0}).active()&&!NaviTurn.fromInts(new int[]{8,0,30,0,0,0,15,0}).active(),"car: heading after the turn shows no card (the 0 m that stayed)");
  check(!NaviTurn.fromInts(new int[]{9,65535,0,65535,15,15,15,15}).active(),"car: guidance off");
  NaviTurn station=NaviTurn.fromInts(new int[]{70,0,255,600,0,0,15,0});
  check(station.active()&&station.angle==-90&&station.distanceText().equals("600 m"),"car: icon code 0x46 with no direction");
  check(NaviTurn.fromInts(new int[]{0x99,0,255,300,0,0,15,15}).angle==0,"an unknown code without a direction points ahead");
  // i30 PD: from the cluster dump (Tbt) — a projection icon, a named turn, a U-turn, an exit, km, no maneuver
  NaviTurn ic=NaviTurn.ofTbt(Tbt.parse(dump("Unknown display type(0x43)","0","600")));
  check(ic!=null&&ic.active()&&ic.kind==NaviTurn.TURN&&ic.angle==90&&ic.distanceText().equals("600 m"),"dump: icon 0x43 right, 600 m");
  NaviTurn tl=NaviTurn.ofTbt(Tbt.parse(dump("TURN","270","250")));
  check(tl!=null&&tl.kind==NaviTurn.TURN&&tl.angle==-90&&tl.distanceText().equals("250 m"),"dump: TURN at 270 deg is a left turn: "+(tl==null?null:tl.angle));
  NaviTurn ut=NaviTurn.ofTbt(Tbt.parse(dump("U TURN","180","80")));
  check(ut!=null&&ut.kind==NaviTurn.UTURN,"dump: U TURN");
  NaviTurn ex=NaviTurn.ofTbt(Tbt.parse(dump("EXIT RIGHT","0","1234")));
  check(ex!=null&&ex.kind==NaviTurn.RAMP_OUT&&ex.side()==1&&ex.distanceText().equals("1.2 km"),"dump: right exit in km: "+(ex==null?null:ex.distanceText()));
  check(NaviTurn.ofTbt(Tbt.parse(dump("NO ROUTE GUIDANCE(COMPASS)","0","0")))==null&&NaviTurn.ofTbt(Tbt.NONE)==null&&NaviTurn.ofTbt(null)==null,"dump: no guidance, no card");
  // 안내 표시 (NaviMarks, owner 12-16): roundabout / exit / fork / destination / over- and underpass / ferry, not a turned arrow
  check(Tbt.markKind(Tbt.parse(dump("Unknown display type(0x63)","0","300")).mark)==Tbt.MARK_ROUND&&!Tbt.markClockwise(Tbt.parse(dump("Unknown display type(0x63)","0","300")).mark)
      &&Tbt.markClockwise(Tbt.parse(dump("Unknown display type(0xc3)","0","300")).mark),"marks: roundabouts, clockwise twins");
  int m84=Tbt.parse(dump("Unknown display type(0x54)","0","300")).mark,m91=Tbt.parse(dump("Unknown display type(0x5b)","0","300")).mark;
  check(Tbt.markKind(m84)==Tbt.MARK_EXIT&&Tbt.markSide(m84)==1&&Tbt.markKind(m91)==Tbt.MARK_UNDER&&Tbt.markSide(m91)==0,"marks: 84 exit right (11-27), 91 straight into an underpass (12-05 ico 40)");
  check(Tbt.markKind(Tbt.parse(dump("Unknown display type(0xad)","0","300")).mark)==Tbt.MARK_FORK&&Tbt.markKind(Tbt.parse(dump("Unknown display type(0x71)","0","300")).mark)==Tbt.MARK_DEST
      &&Tbt.markKind(Tbt.parse(dump("Unknown display type(0xb0)","0","300")).mark)==Tbt.MARK_FERRY,"marks: fork, destination, ferry");
  check(Tbt.markKind(Tbt.parse(dump("UNDERPASS LEFT","90","300")).mark)==Tbt.MARK_UNDER&&Tbt.markSide(Tbt.parse(dump("OVERPASS RIGHT","0","300")).mark)==1
      &&Tbt.parse(dump("TURN","90","300")).mark==0&&Tbt.parse(dump("Unknown display type(0x55)","0","300")).mark==0,"marks: names; a turn and an unknown number stay arrows");
  check(NaviTurn.ofTbt(Tbt.parse(dump("Unknown display type(0x54)","0","300"))).mark==m84,"card: the chip's mark for a Tbt turn");
  check(Tbt.markKind(NaviTurn.fromInts(new int[]{0x62,0,0,300,0,0,15,15}).mark)==Tbt.MARK_ROUND&&Tbt.markKind(NaviTurn.fromInts(new int[]{0x5b,0,0,300,0,0,15,15}).mark)==Tbt.MARK_UNDER
      &&Tbt.markKind(NaviTurn.fromInts(new int[]{0x55,0,0,300,0,0,15,15}).mark)==Tbt.MARK_EXIT&&NaviTurn.fromInts(new int[]{0x43,0,0,300,0,0,15,15}).mark==0,"patch codes: roundabout, underpass, side road = exit, a turn stays an arrow");
 }
}
