package com.veloster.vehicle;

/** 화면 설명 · 이름으로 누르기 (owner 12-18, docs/TEST_SHORTCUTS.md "ui" · "press"): what a finger can take on the screen now,
 *  each with a stable id, the text drawn on it, its box and its state. Made only on request (adb "ui" / "press", an
 *  accessibility service asking), never per frame. The boxes come from the layout functions the touch code hit-tests with
 *  (SettingsLayout, HeaderTabs, ClusterPicker, the phone's PageGrid.hits), and a press is a touch at the box's centre through
 *  the view's own onTouchEvent: no second table of places. Plain Java: host-tested. */
public final class Taps {
    public static final int TAP=1,HOLD=2,SWIPE=4;
    public static final class El {
        public final String id,label,state;public final float l,t,r,b;public final int acts;
        El(String id,String label,String state,float l,float t,float r,float b,int acts){this.id=id;this.label=label==null?"":label;this.state=state==null?"":state;this.l=l;this.t=t;this.r=r;this.b=b;this.acts=acts;}
        public float cx(){return (l+r)/2;}
        public float cy(){return (t+b)/2;}
    }
    public final java.util.ArrayList<El> list=new java.util.ArrayList<El>();
    /** One line on the screen and what is over it; the values shown. */
    public String head="",values="";
    public El add(String id,String label,String state,float l,float t,float r,float b,int acts){El e=new El(id,label,state,l,t,r,b,acts);list.add(e);return e;}
    /** By id (case aside), else by the text on it (spaces aside; a row "name: value" by its name too) when only one has it. */
    public El find(String id){
        for(El e:list)if(e.id.equalsIgnoreCase(id))return e;
        String k=id.replace(" ","");El f=null;
        for(El e:list){String l=e.label.replace(" ","");int c=l.indexOf(':');if(l.equalsIgnoreCase(k)||c>0&&l.substring(0,c).equalsIgnoreCase(k)){if(f!=null)return null;f=e;}}
        if(f!=null||k.isEmpty())return f;
        k=k.toLowerCase(java.util.Locale.ROOT);   // else the start of it: "폰화면전환효과" for the row "폰 화면 전환 효과 끔"
        for(El e:list)if(e.label.replace(" ","").toLowerCase(java.util.Locale.ROOT).startsWith(k)){if(f!=null)return null;f=e;}
        return f;
    }
    /** The values that are in (Telemetry's names and units, the engine's last state), "" when none: what the screens show. */
    public static String values(Telemetry.Sample[] q){
        StringBuilder b=new StringBuilder();
        if(q!=null)for(int i=0;i<q.length&&i<Telemetry.LABELS.length;i++){Telemetry.Sample s=q[i];if(s==null||!s.valid)continue;
            b.append(b.length()>0?", ":"").append(Telemetry.LABELS[i]).append(' ').append(s.value==Math.rint(s.value)?String.valueOf((long)s.value):String.format(java.util.Locale.US,"%.2f",s.value));
            if(Telemetry.UNITS[i].length()>0)b.append(' ').append(Telemetry.UNITS[i]);}
        return b.toString();
    }
    private static String n(float v){return String.valueOf(Math.round(v));}
    public static String acts(int a){return (((a&TAP)!=0?"tap ":"")+((a&HOLD)!=0?"hold ":"")+((a&SWIPE)!=0?"swipe ":"")).trim();}
    /** The dump: head, values, then an element a line: id "text" [l,t r,b] state acts. */
    public String text(){
        StringBuilder s=new StringBuilder("UI ").append(head).append('\n');
        if(values.length()>0)s.append("UI values ").append(values).append('\n');
        for(El e:list){s.append("UI ").append(e.id).append(" \"").append(e.label.replace('\n',' ')).append("\" [").append(n(e.l)).append(',').append(n(e.t)).append(' ').append(n(e.r)).append(',').append(n(e.b)).append(']');
            if(e.state.length()>0)s.append(' ').append(e.state);
            s.append(' ').append(acts(e.acts)).append('\n');}
        return s.append("UI end ").append(list.size()).append(" elements").toString();
    }
    /** The touch for a press: {x, y, ms after the finger went down}, the first point down, the last up. how: tap (default),
     *  hold (holdMs), left / right / up / down (a swipe that way from the centre, span long; the moves 16 ms apart). */
    public static float[][] gesture(El e,String how,float holdMs,float span){
        float x=e.cx(),y=e.cy();
        if(how==null||how.equals("tap"))return new float[][]{{x,y,0},{x,y,60}};
        if(how.equals("hold"))return new float[][]{{x,y,0},{x,y,holdMs}};
        float dx=how.equals("left")?-1:how.equals("right")?1:0,dy=how.equals("up")?-1:how.equals("down")?1:0;
        if(dx==0&&dy==0)return null;
        float[][] g=new float[8][];for(int k=0;k<8;k++){float f=k/7f;g[k]=new float[]{x+dx*span*f,y+dy*span*f,k*16};}
        return g;
    }
}
