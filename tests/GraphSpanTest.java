package com.veloster.vehicle;

/** GraphSpan: the "min … / max … unit" caption of a graph card, same decimals as the axis, rebuilt (a new String) only on a change. */
public final class GraphSpanTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        GraphSpan g=new GraphSpan();
        String a=g.text(10,-0.04f,1.234f,"bar");   // boost: one decimal like its axis labels
        check(a.equals("min 0.0 / max 1.2 bar"),a);   // -0.04 rounds to 0.0, never "-0.0" (Telemetry.format)
        check(g.text(10,-0.04f,1.234f,"bar")==a,"same inputs, same String object (nothing rebuilt in a frame)");
        check(g.text(10,-0.04f,1.5f,"bar")!=a,"a new maximum rebuilds");
        check(g.text(0,780f,6120.4f,"rpm").equals("min 780 / max 6120 rpm"),"rpm has no decimals");
        check(g.text(11,-0.52f,0.31f,"G").equals("min -0.52 / max +0.31 G"),"lateral G: two decimals, signed (as its axis: the minus sign is the format's, the plus too)");
        String t=g.text(16,0,300,"N·m"),k=g.text(16,0,30.6f,"kgf·m");
        check(t.endsWith("N·m")&&k.equals("min 0.0 / max 30.6 kgf·m"),"the unit follows the torque setting: "+k);
        check(g.text(8,1,5,"").equals("min 1 / max 5"),"no unit, no trailing space");
        System.out.println("GraphSpanTest OK");
    }
}
