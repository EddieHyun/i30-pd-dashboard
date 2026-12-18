package com.veloster.vehicle;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

/** 표준 접근성 (owner 12-18, docs/TEST_SHORTCUTS.md): a view that draws its buttons gives them to accessibility services
 *  (uiautomator dump, Mobile MCP) as virtual nodes from the same Taps list as adb's "ui": text = what is drawn, content
 *  description = the id and state, a click / long click / scroll = "press". Asked for only while a service reads the window
 *  (API 16+, the head unit's 4.2 too); nothing is made otherwise. */
public final class TapsNodes extends AccessibilityNodeProvider {
    /** The view's side: the list (made on demand), a press, and px per Taps unit. */
    public interface Host{Taps taps();void press(Taps.El e,String how);float sx();float sy();}
    private final View v;private final Host h;private final int[] at=new int[2];private final Rect r=new Rect();
    public TapsNodes(View v,Host h){this.v=v;this.h=h;}
    @Override public AccessibilityNodeInfo createAccessibilityNodeInfo(int id){
        Taps t=h.taps();
        if(id==View.NO_ID){AccessibilityNodeInfo n=AccessibilityNodeInfo.obtain(v);v.onInitializeAccessibilityNodeInfo(n);
            for(int i=0;i<t.list.size();i++)n.addChild(v,i);
            n.setContentDescription(t.head);return n;}
        if(id<0||id>=t.list.size())return null;
        Taps.El e=t.list.get(id);AccessibilityNodeInfo n=AccessibilityNodeInfo.obtain(v,id);
        n.setPackageName(v.getContext().getPackageName());n.setClassName("android.widget.Button");n.setParent(v);
        n.setText(e.label);n.setContentDescription(e.id+(e.state.length()>0?" ("+e.state+")":""));
        float sx=h.sx(),sy=h.sy();r.set(Math.round(e.l*sx),Math.round(e.t*sy),Math.round(e.r*sx),Math.round(e.b*sy));
        r.intersect(0,0,v.getWidth(),v.getHeight());n.setBoundsInParent(r);
        v.getLocationOnScreen(at);r.offset(at[0],at[1]);n.setBoundsInScreen(r);
        n.setEnabled(true);n.setVisibleToUser(!r.isEmpty());n.setFocusable(true);
        n.setSelected(e.state.startsWith("current")||e.state.startsWith("selected")||e.state.startsWith("open"));
        n.setCheckable(e.state.equals("on")||e.state.equals("off"));n.setChecked(e.state.equals("on"));
        if((e.acts&Taps.TAP)!=0){n.setClickable(true);n.addAction(AccessibilityNodeInfo.ACTION_CLICK);}
        if((e.acts&Taps.HOLD)!=0){n.setLongClickable(true);n.addAction(AccessibilityNodeInfo.ACTION_LONG_CLICK);}
        if((e.acts&Taps.SWIPE)!=0){n.setScrollable(true);n.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);n.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);}
        return n;
    }
    @Override public boolean performAction(int id,int action,Bundle args){
        if(id==View.NO_ID)return v.performAccessibilityAction(action,args);
        Taps t=h.taps();if(id<0||id>=t.list.size())return false;
        String how=action==AccessibilityNodeInfo.ACTION_CLICK?"tap":action==AccessibilityNodeInfo.ACTION_LONG_CLICK?"hold"
            :action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD?"left":action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD?"right":null;
        if(how==null)return false;
        Taps.El e=t.list.get(id);Runnable r=how.equals("hold")?e.holdAct:how.equals("tap")?e.act:null;
        if(r!=null)r.run();else h.press(e,how);return true;
    }
    /** The other windows of this app over v (a dialog: the tile list, 기록실, a sheet of the phone): their rows, buttons and
     *  clickable views as "dlg.N" elements in v's units (sx, sy px each), each pressed by its own click (Taps.El.act), and
     *  "dlg.close" (back). Found in WindowManagerGlobal's views (hidden: read only here, on request; the head unit's 4.2 and
     *  the 8.1 tablet check no hidden API); none when it is not there. */
    public static void windows(Taps t,View v,float sx,float sy){
        View top=v.getRootView();int n=0;
        for(View r:roots())if(r!=top&&r.isShown()&&r.getLayoutParams() instanceof android.view.WindowManager.LayoutParams
            &&((android.view.WindowManager.LayoutParams)r.getLayoutParams()).type<android.view.WindowManager.LayoutParams.FIRST_SYSTEM_WINDOW){   // not the floating window
            n=views(t,r,n,v,sx,sy);t.add("dlg.close","back","",0,0,0,0,Taps.TAP).act=back(r);}
    }
    @SuppressWarnings("unchecked") private static java.util.List<View> roots(){
        try{Class<?> c=Class.forName("android.view.WindowManagerGlobal");Object g=c.getMethod("getInstance").invoke(null);
            java.lang.reflect.Field f=c.getDeclaredField("mViews");f.setAccessible(true);Object o=f.get(g);
            if(o instanceof View[])return java.util.Arrays.asList(((View[])o).clone());
            if(o instanceof java.util.List)return new java.util.ArrayList<View>((java.util.List<View>)o);}
        catch(Exception e){/* not on this Android: no dialog list */}
        return java.util.Collections.emptyList();
    }
    /** The back key to a window's root view: its dialog cancels. */
    public static Runnable back(final View root){return new Runnable(){public void run(){long t=android.os.SystemClock.uptimeMillis();
        root.dispatchKeyEvent(new android.view.KeyEvent(t,t,android.view.KeyEvent.ACTION_DOWN,android.view.KeyEvent.KEYCODE_BACK,0));
        root.dispatchKeyEvent(new android.view.KeyEvent(t,t,android.view.KeyEvent.ACTION_UP,android.view.KeyEvent.KEYCODE_BACK,0));}};}
    /** root's list rows (every one, a row scrolled away too: its click needs no place) and its innermost clickable views with
     *  text, numbered from n on as "dlg.N"; boxes from ref's top left in its units (ref null: the screen's px). The next N. */
    public static int views(Taps t,View root,int n,View ref,float sx,float sy){
        int[] o=new int[2];if(ref!=null)ref.getLocationOnScreen(o);
        java.util.ArrayList<View> out=new java.util.ArrayList<View>();collect(root,out);int[] at=new int[2];
        for(final View w:out){
            if(w instanceof android.widget.AbsListView){final android.widget.AbsListView lv=(android.widget.AbsListView)w;android.widget.ListAdapter ad=lv.getAdapter();if(ad==null)continue;
                for(int p=0;p<ad.getCount();p++){final int pos=p;final View c=pos>=lv.getFirstVisiblePosition()&&pos<=lv.getLastVisiblePosition()?lv.getChildAt(pos-lv.getFirstVisiblePosition()):null;
                    View b=c!=null?c:lv;b.getLocationOnScreen(at);Object item=ad.getItem(pos);String s=c!=null?text(c):item==null?"":String.valueOf(item);
                    Taps.El e=t.add("dlg."+(n++),s.trim(),(lv.isItemChecked(pos)?"selected ":"")+(c==null?"(scrolled away: press works)":""),(at[0]-o[0])/sx,(at[1]-o[1])/sy,(at[0]-o[0]+b.getWidth())/sx,(at[1]-o[1]+b.getHeight())/sy,Taps.TAP);
                    final long id=ad.getItemId(pos);e.act=new Runnable(){public void run(){lv.performItemClick(c,pos,id);}};}
                continue;}
            w.getLocationOnScreen(at);
            Taps.El e=t.add("dlg."+(n++),text(w).trim(),w.isSelected()?"selected":"",(at[0]-o[0])/sx,(at[1]-o[1])/sy,(at[0]-o[0]+w.getWidth())/sx,(at[1]-o[1]+w.getHeight())/sy,Taps.TAP|(w.isLongClickable()?Taps.HOLD:0));
            e.act=new Runnable(){public void run(){w.performClick();}};if(w.isLongClickable())e.holdAct=new Runnable(){public void run(){w.performLongClick();}};}
        return n;
    }
    /** Lists, and the innermost clickable views with text (a row that takes touches is not a button when its parts are). */
    private static void collect(View v,java.util.List<View> out){
        if(!v.isShown())return;
        if(v instanceof android.widget.AbsListView){out.add(v);return;}
        int n=out.size();
        if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collect(g.getChildAt(i),out);}
        if(out.size()==n&&(v.isClickable()||v.isLongClickable())&&v.isEnabled()&&text(v).trim().length()>0)out.add(v);
    }
    /** What a view shows: its text, its children's, or its description. */
    public static String text(View v){
        if(v instanceof android.widget.TextView)return ((android.widget.TextView)v).getText().toString().replace('\n',' ');
        if(!(v instanceof android.view.ViewGroup))return v.getContentDescription()==null?"":v.getContentDescription().toString();
        StringBuilder b=new StringBuilder();android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){String s=text(g.getChildAt(i)).trim();if(s.length()>0)b.append(b.length()>0?" ":"").append(s);}
        return b.toString();
    }
}
