package com.i30pd.seconddisplay;

import com.veloster.vehicle.VirtualDyno;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 휠 다이노 from the phone's 주행 기록 (12-11): the car's state lines (each with its "at") replayed through the same
 *  VirtualDyno the car runs, so a pull the car missed (app restarted, older version) still gives a result. Offline.
 *  Plain Java: host-tested. */
public final class DynoScan {
    private DynoScan(){}
    static double v(Map<String,Double> m,String k){Double d=m.get(k);return d==null?Double.NaN:d;}
    /** The car's 실제 속도로 표시 factor on the line ("ss", none = 1): the car's dyno runs on the raw speed, so this one does too (all_dup 11A). */
    static double scale(String ss){try{double k=ss==null?1:Double.parseDouble(ss);return k>0.5&&k<1.5?k:1;}catch(NumberFormatException e){return 1;}}
    /** The pulls that counted in one recording ("<wall ms> <line>" a line), oldest first. */
    public static List<VirtualDyno.Result> scan(File f)throws IOException{
        List<VirtualDyno.Result> out=new ArrayList<VirtualDyno.Result>();VirtualDyno d=new VirtualDyno();Frame fr=new Frame();long last=0;
        BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),"UTF-8"));
        try{String l;
            while((l=r.readLine())!=null){int sp=l.indexOf(' ');if(sp<0)continue;
                if(!fr.feed(l.substring(sp+1))||fr.values==null)continue;
                long at;try{at=Long.parseLong(fr.fields.get("at"));}catch(RuntimeException e){try{at=Long.parseLong(l.substring(0,sp));}catch(NumberFormatException x){continue;}}
                Map<String,Double> m=fr.values;last=at;
                VirtualDyno.Result x=d.feed(at,(float)(v(m,"차량 속도")/scale(fr.fields.get("ss"))),(float)v(m,"엔진 회전수"),(float)v(m,"EMS 기어"),(float)v(m,"가속 페달"),(float)v(m,"브레이크 스위치"),
                    (float)v(m,"종가속"),(float)v(m,"출력 (계산)"),(float)v(m,"외기 온도"),(float)v(m,"흡기 온도"));
                if(x!=null&&x.ok){x.wall=at;out.add(x);}
            }
            VirtualDyno.Result x=d.finish();if(x!=null&&x.ok){x.wall=last;out.add(x);}
        }finally{r.close();}
        return out;
    }
    /** A phone result the car also kept (its wall within a minute of the car's) is left out. */
    public static boolean dup(VirtualDyno.Result r,List<VirtualDyno.Result> car){for(VirtualDyno.Result c:car)if(Math.abs(c.wall-r.wall)<60000)return true;return false;}
}
