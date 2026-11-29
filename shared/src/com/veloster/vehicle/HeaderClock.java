package com.veloster.vehicle;

/**
 * The header's clock, at the bar's left end (where the logo was), left of the tab strip: "16:52", or "4:52 PM" (no
 * leading zero; the mark much smaller than the digits, on their baseline). Holding it changes between the two
 * (VehicleDash keeps the choice). Its cell runs from the bar's left end and is as wide as the form needs, and the tab
 * strip gives way to it (HeaderTabs.clockCell, set by PitRenderer each frame); PitRenderer draws the 24-hour text
 * centred in the cell and the 12-hour text against its right end (textLeft), shrinking it when a wide font would not
 * fit. No Android: host-tested.
 */
public final class HeaderClock {
    /** Left edge: the bar's (the screen's) own. Free space kept either side of the text, whatever the font. */
    public static final float L=0,PAD=6;
    /** Digits and the AM / PM mark, in px of the 800 x 480 layout, and the space between them. */
    public static final float SIZE=27,MARK_SIZE=14,GAP=5;
    private HeaderClock(){}
    /** The cell's width: "00:00" is about 70 px and "12:52 PM" about 96 px in the default bold face (66 and 92 px in
     *  the host preview with Android 4.2's Roboto Bold). The 24-hour cell leaves 15 to 17 px free on either side: on the
     *  left that is the screen's edge (the bar's rule and its last button stop 18 px short of the edges), on the right
     *  the first tab. The 12-hour cell is wider than it was between the gear and 돌아가기 (110): there a two-digit hour
     *  came to about 8 px from the buttons, too close for the screen's edge; here the text ends RIGHT12 short of the
     *  strip (textLeft) and a two-digit hour keeps about as much on the left, a one-digit hour a digit's width more.
     *  Never less than PAD. */
    public static float cell(boolean twelve){return twelve?120:100;}
    /** Where the text's baseline goes so that digits of this size stand in the middle of the header's buttons (their
     *  centre, TOP + H / 2): digits and capitals are about 0.71 of the size tall in the unit's bold face, so half of that
     *  below the centre, on a whole pixel. The button labels follow the same rule (14 px: centre + 5). */
    public static float baseline(float size){return Math.round(HeaderTabs.TOP+HeaderTabs.H/2+size*0.356f);}
    /** The cell's right edge, the tab strip's left one (as HeaderTabs.clockCell last placed it), and its centre. */
    public static float right(){return HeaderTabs.LEFT;}
    public static float cx(){return (L+right())/2;}
    /** Free space kept between the 12-hour text and the tab strip. */
    public static final float RIGHT12=14;
    /** The left edge of a text this wide (digits, gap and the mark's slot). 24-hour: centred in the cell. 12-hour: its
     *  right end RIGHT12 short of the strip, so the colon, the minutes and the mark stay where they are and the hour's
     *  first digit comes and goes on the left (centred, everything moved at 10 and at 1 o'clock); never closer than PAD
     *  to the left edge (a face too wide for the cell was shrunk by fit, and then has PAD on both sides). */
    public static float textLeft(float width,boolean twelve){return twelve?Math.max(L+PAD,right()-RIGHT12-width):cx()-width/2;}
    public static boolean hit(float x,float y){return x>=L&&x<right()&&y>=HeaderTabs.TOP&&y<=HeaderTabs.TOP+HeaderTabs.H;}
    /** "16:52" / "04:52" on the 24-hour clock (as before); "4:52" / "12:05" on the 12-hour one. */
    public static String digits(int hour,int minute,boolean twelve){
        int h=twelve?(hour%12==0?12:hour%12):hour;
        return (twelve||h>=10?"":"0")+h+":"+(minute<10?"0":"")+minute;
    }
    /** "AM" / "PM" on the 12-hour clock (midnight is 12 AM, noon 12 PM); nothing on the 24-hour one. */
    public static String mark(int hour,boolean twelve){return !twelve?"":hour<12?"AM":"PM";}
    /** How much to shrink both texts so that digits + GAP + mark fit a cell less PAD on either side; 1 when they fit. */
    public static float fit(float digitsWidth,float markWidth,float cell){
        float want=digitsWidth+(markWidth>0?GAP+markWidth:0),room=cell-2*PAD;
        return want>room&&want>0?room/want:1;
    }
}
