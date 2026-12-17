package com.veloster.carplayhub;

import java.util.ArrayList;
import java.util.List;

/** USB 디버깅 A/B 시험 (docs/USB_DEBUG_AB_ko.md): which watched values changed between two reads, timed in ms from the
 *  last button. Pure; UsbAbPanel reads the values every 100 ms and keeps the lines (logcat tag VNCarPlayHub, `USBAB`). */
public final class UsbWatch {
    private String[] last;
    private long pressAt=-1;
    private String press="";
    /** A button (or one step of it) at ms: later changes are timed from here. */
    public String press(String what,long ms){pressAt=ms;press=what;return "USBAB press "+what;}
    /** Something the test did, timed from the last press (a Factory Test line sent, setSystem's answer). */
    public String step(String what,long ms){return "USBAB +"+(ms-pressAt)+" ms "+what;}
    /** 상태 다시 읽기: the next read prints every value again. */
    public void reset(){last=null;}
    /** One read, values in names' order: the first gives all values, later ones a line per value that changed. */
    public List<String> read(String[] names,String[] values,long ms){
        List<String> out=new ArrayList<String>();
        if(last==null){
            StringBuilder b=new StringBuilder("USBAB now");
            for(int i=0;i<names.length;i++)b.append(' ').append(names[i]).append('=').append(values[i]);
            out.add(b.toString());
        }else for(int i=0;i<names.length;i++)if(!values[i].equals(last[i]))
            out.add("USBAB "+(pressAt<0?"":"+"+(ms-pressAt)+" ms after "+press+": ")+names[i]+" "+last[i]+" -> "+values[i]);
        last=values.clone();
        return out;
    }
}
