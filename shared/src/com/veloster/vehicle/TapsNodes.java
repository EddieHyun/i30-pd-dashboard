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
        h.press(t.list.get(id),how);return true;
    }
}
