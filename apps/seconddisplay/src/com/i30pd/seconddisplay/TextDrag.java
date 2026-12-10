package com.i30pd.seconddisplay;

/** A long press inside selected text drags it, the shadow a copy of the text: only line breaks or zero-width marks
 *  (a long press on an empty line selects its "\n") make it 0 px wide, and since targetSdk 28 (ours 36 from 0.18)
 *  View.startDragAndDrop throws "Drag shadow dimensions must be positive" on the main thread (report 12-10, Android 11,
 *  모든 값). Sheet holds such a long press. Plain Java: host-tested (TextDragTest). */
final class TextDrag {
    private TextDrag(){}
    /** Nothing visible in the selection: blank, line breaks, zero-width marks (nothing to drag anyway). */
    static boolean blank(CharSequence s){
        for(int i=0;i<s.length();i++){char c=s.charAt(i);
            if(!Character.isWhitespace(c)&&!Character.isSpaceChar(c)&&!Character.isISOControl(c)&&Character.getType(c)!=Character.FORMAT)return false;}
        return true;
    }
}
