package com.i30pd.seconddisplay;

import android.app.Dialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.List;

/** 내비 목적지 (from upstream 7c68a868, its N Web destination page): ⚙ → 내비 목적지. Online: 찾기 asks Photon and lists the
 *  places; always: 내비에서 검색 sends the words for the stock navigation to search itself, and 최근 · 즐겨찾기 (kept on the phone)
 *  go again without a network. A pick → 보내기 → the car (CarOutlet "dest" → NaviDest), stopped only; its answer as a toast. */
final class Dest {
    private Dest(){}
    static final String RECENT="dest_recent",STARS="dest_stars";
    private static volatile String waiting;   // the id sent, until the car answers

    static void open(final MainActivity a){
        final boolean online=a.online();
        final EditText q=new EditText(a);q.setSingleLine();q.setInputType(InputType.TYPE_CLASS_TEXT);q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        q.setHint(online?"장소 · 주소":"검색어");
        final Sheet s=a.dlg("내비 목적지");final Dialog[] d=new Dialog[1];
        LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);box.addView(q);
        list(a,s,box,d,"즐겨찾기",Places.load(a.prefs.getString(STARS,null),Places.STARS));
        list(a,s,box,d,"최근",Places.load(a.prefs.getString(RECENT,null),Places.RECENT));
        s.setView(box).setNegativeButton("닫기",null)
            .setNeutralButton("내비에서 검색",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){
                Places.Place p=Places.words(q.getText().toString());if(p==null)a.toast("검색어 입력");else confirm(a,p);}});
        if(online)s.setPositiveButton("찾기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){search(a,q.getText().toString());}});   // offline: no 찾기, quietly
        d[0]=s.show();
    }
    private static void list(final MainActivity a,Sheet s,LinearLayout box,final Dialog[] d,String head,List<Places.Place> l){
        if(l.isEmpty())return;
        box.addView(s.row("## "+head,null,false));
        for(final Places.Place p:l)box.addView(s.row(row(p),new View.OnClickListener(){public void onClick(View v){if(d[0]!=null)d[0].dismiss();confirm(a,p);}},false));
    }
    /** A row: the name, under it the address (or what a search is). */
    private static String row(Places.Place p){return p.name+"\n"+(p.route?(p.addr.isEmpty()?p.lat+", "+p.lon:p.addr):"내비에서 검색");}

    private static void search(final MainActivity a,String text){
        final Places.Place w=Places.words(text);if(w==null){a.toast("검색어 입력");return;}
        new Thread("dest-search"){public void run(){
            List<Places.Place> found=null;
            try{found=Places.photon(get(a,Places.url(w.name)));}catch(java.io.IOException|RuntimeException e){android.util.Log.i(MainActivity.TAG,"dest search: "+e);}
            final List<Places.Place> f=found;
            a.runOnUiThread(new Runnable(){public void run(){results(a,w,f);}});}}.start();
    }
    private static String get(MainActivity a,String url)throws java.io.IOException{
        java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
        try{String v="";try{v=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception e){/* none */}
            c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setUseCaches(false);c.setRequestProperty("User-Agent",Polite.ua(v));c.setRequestProperty("Accept-Language","ko");
            if(c.getResponseCode()!=200)throw new java.io.IOException("HTTP "+c.getResponseCode());
            java.io.InputStream in=c.getInputStream();java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int n;
            try{while((n=in.read(b))>0){o.write(b,0,n);if(o.size()>512*1024)throw new java.io.IOException("too big");}}finally{in.close();}
            return new String(o.toByteArray(),"UTF-8");}
        finally{c.disconnect();}
    }
    /** Photon's places; none or no answer: the words to the navi instead. */
    private static void results(final MainActivity a,final Places.Place w,final List<Places.Place> l){
        Sheet s=a.dlg(w.name);
        if(l==null||l.isEmpty()){s.setMessage(l==null?"검색 실패":"결과 없음");
            s.setNegativeButton("닫기",null).setPositiveButton("내비에서 검색",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int k){confirm(a,w);}}).show();return;}
        String[] it=new String[l.size()];for(int i=0;i<it.length;i++)it[i]=row(l.get(i));
        s.setItems(it,new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int k){confirm(a,l.get(k));}}).setNegativeButton("닫기",null).show();
    }
    /** The place, then 보내기 (to the car), ☆ (kept on the phone). */
    static void confirm(final MainActivity a,final Places.Place p){
        final List<Places.Place> stars=Places.load(a.prefs.getString(STARS,null),Places.STARS);final int at=Places.find(stars,p);
        a.dlg(p.name).setMessage((p.route?(p.addr.isEmpty()?p.lat+", "+p.lon:p.addr):"내비에서 검색")+"\n정차 중에만")
            .setNeutralButton(at>=0?"★ 해제":"☆ 즐겨찾기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){
                if(at>=0)stars.remove(at);else stars.add(0,p);
                while(stars.size()>Places.STARS)stars.remove(stars.size()-1);
                a.prefs.edit().putString(STARS,Places.save(stars)).apply();a.toast(at>=0?"즐겨찾기 해제":"즐겨찾기 추가");}})
            .setNegativeButton("닫기",null)
            .setPositiveButton("보내기",new DialogInterface.OnClickListener(){public void onClick(DialogInterface x,int w){send(a,p);}}).show();
    }
    private static final java.util.Map<String,Places.Place> sent=new java.util.HashMap<String,Places.Place>();
    static void send(final MainActivity a,Places.Place p){
        if(a.link==null){a.toast("연결 끊김 · 전송 안 됨");return;}
        final String id=Long.toHexString(new java.security.SecureRandom().nextLong()|Long.MIN_VALUE);
        synchronized(sent){sent.clear();sent.put(id,p);}waiting=id;
        a.send(Places.line(p,id));
        a.board.postDelayed(new Runnable(){public void run(){if(id.equals(waiting)){waiting=null;a.toast("차 응답 없음");}}},4000);   // an older car answers nothing
    }
    /** {"ack":"dest","id","r"} from the car (the reader thread). */
    static void ack(final MainActivity a,java.util.Map<String,Object> v){
        Object id=v.get("id"),r=v.get("r");if(!(id instanceof String)||!id.equals(waiting))return;
        waiting=null;final Places.Place p;synchronized(sent){p=sent.remove(id);}
        final String said=Places.result(r instanceof String?(String)r:"");
        a.runOnUiThread(new Runnable(){public void run(){
            if(p!=null&&"내비로 보냄".equals(said))a.prefs.edit().putString(RECENT,Places.save(Places.front(Places.load(a.prefs.getString(RECENT,null),Places.RECENT),p,Places.RECENT))).apply();
            if(said!=null)a.toast(said);}});
    }
}
