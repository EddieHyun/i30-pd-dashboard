import com.veloster.vehicle.Dtc;
import java.util.List;

/** Trouble-code parsing and descriptions. Synthetic replies only; no car. */
public final class DtcTest {
    static int checks;
    static void check(boolean ok,String m){checks++;if(!ok)throw new AssertionError(m);}
    static String rows(List<Dtc.Ecu> rs){StringBuilder s=new StringBuilder();for(Dtc.Row r:Dtc.report(rs))s.append(r.text).append('|');return s.toString();}
    static byte[] b(int... v){byte[] r=new byte[v.length];for(int i=0;i<v.length;i++)r[i]=(byte)v[i];return r;}
    public static void main(String[] a){
        com.veloster.i18n.UiText.configure("en",null);   // the texts go through UiText: English first, then Korean for the rest
        check(new Dtc("P0301",0x13,0x09).description().equals("Cylinder 1 misfire detected")&&new Dtc("P0301",0x13,0x09).failureText().equals("Open circuit")
            &&!new Dtc("P0301",0x13,0x09).statusText().matches(".*[가-힣].*")&&!new Dtc("P1A23",-1,-1).description().matches(".*[가-힣].*"),"English: "+new Dtc("P0301",0x13,0x09).description()+" / "+new Dtc("P1A23",-1,-1).description());
        com.veloster.i18n.UiText.configure("ko",null);
        check(Dtc.code(0x03,0x01).equals("P0301"),"P0301");
        check(Dtc.code(0x24,0x2f).equals("P242F"),"hex digits upper case");
        check(Dtc.code(0x41,0x23).equals("C0123"),"C");
        check(Dtc.code(0x91,0x23).equals("B1123"),"B");
        check(Dtc.code(0xc1,0x00).equals("U0100"),"U");

        // UDS 59 02 <mask> then code hi, mid, failure type, status
        List<Dtc> u=Dtc.parseUds(b(0x59,0x02,0xff, 0x03,0x01,0x00,0x09, 0x01,0x13,0x13,0x05, 0,0,0,0));
        check(u!=null&&u.size()==2,"two UDS codes, zero pad dropped");
        check(u.get(0).code.equals("P0301")&&u.get(0).description().contains("1번 실린더 실화"),"P0301 text");
        check(u.get(0).statusText().equals("현재 고장 · 확정"),"status 0x09 = current + confirmed: "+u.get(0).statusText());
        check(u.get(1).failureText().equals("단선"),"FTB 0x13 = open circuit");
        check(u.get(1).statusText().equals("현재 고장 · 대기(1회 감지)"),"status 0x05: "+u.get(1).statusText());
        check(Dtc.parseUds(b(0x59,0x02,0xff)).isEmpty(),"no codes");
        check(Dtc.parseUds(b(0x7f,0x19,0x11))==null,"negative reply is not a list");
        check(new Dtc("P0420",0,0x88).statusText().equals("확정 · 경고등 요청"),"lamp");
        check(new Dtc("P0420",0,0x28).statusText().equals("확정"),"stored, not current");
        check(new Dtc("P0420",0,0x00).statusText().equals("과거 기록"),"history only");
        check(new Dtc("P0420",0,0x88).severity()>new Dtc("P0300",0,0x08).severity(),"lamp sorts first");

        List<Dtc> k=Dtc.parseKwp(b(0x58,0x02, 0x01,0x71,0xe0, 0x04,0x20,0x60));
        check(k!=null&&k.size()==2&&k.get(0).code.equals("P0171")&&k.get(1).code.equals("P0420"),"KWP 58");
        check(k.get(0).failureText()==null,"KWP has no failure type");

        List<Dtc> o=Dtc.parseObd(b(0x43,0x02, 0x02,0x99, 0x01,0x28, 0,0));
        check(o!=null&&o.size()==2&&o.get(0).code.equals("P0299")&&o.get(0).description().contains("언더부스트"),"OBD 43");
        check(o.get(0).statusText().isEmpty(),"OBD mode 03 has no status");

        // codes without a table entry still say where they belong
        check(new Dtc("P1A23",-1,-1).description().contains("현대 전용"),"P1xxx is manufacturer: "+new Dtc("P1A23",-1,-1).description());
        check(new Dtc("P0A80",-1,-1).description().startsWith("하이브리드"),"P0Axx hybrid");
        check(new Dtc("P0999",-1,-1).description().startsWith("변속기"),"P09xx transmission");
        check(new Dtc("P3400",-1,-1).description().contains("실린더 휴지")&&new Dtc("P3400",-1,-1).description().contains("표준"),"P34xx generic");
        check(new Dtc("C1234",-1,-1).description().startsWith("섀시"),"C");
        check(new Dtc("B0001",-1,-1).description().contains("표준"),"B0 generic");
        check(new Dtc("U1100",-1,-1).description().contains("현대 전용"),"U1 manufacturer");
        // Hyundai codes carry their own text (brake, steering, airbag, immobilizer)
        check(new Dtc("C1611",-1,-1).description().equals("엔진 제어기(EMS) CAN 신호 끊김"),"C1611");
        check(new Dtc("C1603",-1,-1).description().contains("과열 보호"),"C1603 steering thermal protection");
        check(new Dtc("C1620",0x78,8).description().contains("전방 레이더")&&new Dtc("C1620",0x78,8).failureText().equals("정렬·조정 이상"),"C1620-78");
        check(new Dtc("C1211",-1,-1).description().equals("오른쪽 뒤 바퀴속도 센서 신호 없음·무효"),"C1211 last wheel code");
        check(new Dtc("B1346",-1,-1).description().equals("운전석 에어백(1단) 저항 높음")&&new Dtc("B1488",-1,-1).description().equals("동승석 에어백(2단) 회로 전원 단락"),"airbag runs");
        check(new Dtc("B1748",-1,-1).description().endsWith("통신 오류")&&new Dtc("B1743",-1,-1).description().contains("상세 설명 없음"),"B1743 is not in the list");
        check(new Dtc("P1690",-1,-1).description().startsWith("이모빌라이저"),"P1690");
        check(new Dtc("P0301",0x55,8).failureText().equals("구성(코딩) 안 됨"),"FTB table");
        check(new Dtc("P0301",0xee,8).failureText().equals("유형 EE"),"unknown FTB shows its byte");
        // 12-10: more generic codes, the engine's lamp and counters, permanent codes, the list rows
        check(new Dtc("P0351",-1,-1).description().equals("1번 점화 코일 회로 이상")&&new Dtc("P2261",-1,-1).description().equals("터보 바이패스 밸브 기계적 이상")
            &&new Dtc("U0184",-1,-1).description().startsWith("오디오"),"new generic codes");
        Dtc.Obd ob=Dtc.parseMode1(b(0x41, 0x01,0x82,0x07,0x65,0x00, 0x21,0x00,0x0c, 0x31,0x04,0xd2, 0x4d,0x00,0x23, 0x4e,0x11,0xd7));
        check(ob!=null&&ob.mil==1&&ob.milKm==12&&ob.clearKm==1234&&ob.milMin==35&&ob.clearMin==4567,"multi-PID 01 reply");
        Dtc.Obd only=Dtc.parseMode1(b(0x41,0x01,0x00,0x07,0x65,0x00));
        check(only!=null&&only.mil==0&&only.clearKm==-1&&only.clearMin==-1,"PID 01 alone: lamp off, no counters");
        check(Dtc.parseMode1(b(0x7f,0x01,0x11))==null&&Dtc.parseMode1(null)==null&&Dtc.parseMode1(b(0x41,0x31,0x04))==null,"refused / short");
        check(Dtc.duration(35).equals("35분")&&Dtc.duration(125).equals("2시간 5분")&&Dtc.duration(4567).equals("3일 4시간"),"durations "+Dtc.duration(4567));
        List<Dtc> eng=Dtc.parseUds(b(0x59,0x02,0xff, 0x03,0x01,0x00,0x89, 0x01,0x71,0x00,0x04, 0x22,0x61,0x00,0x08, 0x1a,0x23,0x00,0x00));
        Dtc.markPermanent(eng,Dtc.parseObd(b(0x4a,0x02, 0x22,0x61, 0x04,0x20)));
        check(eng.size()==5&&eng.get(2).permanent&&eng.get(2).statusText().equals("확정 · 영구")&&eng.get(4).code.equals("P0420")&&eng.get(4).statusText().equals("영구"),"mode 0A marks and adds");
        check(eng.get(0).color()==0xffff8a80&&eng.get(1).color()==0xffffd54f&&eng.get(3).color()==0xff90a4ae&&eng.get(4).color()==0xffffd54f&&new Dtc("B1650",-1,-1).color()==0xffffffff,"colours");
        java.util.List<Dtc.Ecu> rs=new java.util.ArrayList<Dtc.Ecu>();
        Dtc.Ecu e=new Dtc.Ecu("엔진 (EMS)",eng,null,null);e.obd=ob;rs.add(e);
        rs.add(new Dtc.Ecu("변속기 (TCU)",new java.util.ArrayList<Dtc>(),null,null));
        rs.add(new Dtc.Ecu("조향 (MDPS)",null,"읽기 거부","7F 19 11"));
        String t=rows(rs);
        check(t.startsWith("고장코드 5|엔진 (EMS) — 5|엔진 경고등 켜짐|경고등 켜진 뒤 12 km · 35분|코드 지운 뒤 1,234 km · 3일 4시간|P0301   현재 고장 · 확정 · 경고등 요청|"),t);
        check(t.contains("변속기 (TCU) — 없음")&&t.contains("조향 (MDPS) — 읽기 거부 (7F 19 11)")&&t.endsWith("읽기 전용 · 삭제는 정비소 진단기로|"),t);
        e.obd=Dtc.parseMode1(b(0x41,0x01,0x00,0x00,0x00,0x00, 0x31,0xff,0xff));
        t=rows(rs);
        check(t.contains("엔진 경고등 꺼짐|코드 지운 뒤 65,535 km+|")&&!t.contains("경고등 켜진 뒤"),"lamp off, capped counter: "+t);
        com.veloster.i18n.UiText.configure("en",null);
        t=rows(rs);
        check(!t.matches("(?s).*[가-힣].*")&&new Dtc("P2261",-1,-1).description().equals("Turbo bypass valve mechanical")&&Dtc.duration(4567).equals("3 d 4 h"),"English rows: "+t);
        com.veloster.i18n.UiText.configure("ko",null);
        System.out.println("PASS "+checks+" trouble code checks");
    }
}
