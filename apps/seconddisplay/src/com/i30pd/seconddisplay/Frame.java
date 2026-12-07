package com.i30pd.seconddisplay;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The dashboard's outlet lines (CarOutlet): {"labels":[..]} once, then {"seq":..,"shift":..,"v":[..]} with the values in
 *  labels order (null when not valid). Plain Java so the host tests run it. Not thread-safe: one reader thread feeds it. */
public final class Frame {
    private static final Pattern STR=Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\""),
        FIELD=Pattern.compile("\"(\\w+)\":(\"[^\"]*\"|true|false|-?[0-9.eE+-]+)");
    private String[] labels;
    /** Values by label of the last state line; null until labels and a state line came. */
    public Map<String,Double> values;
    /** seq, at, fuel, trans, shift, leds, downs of the last state line, as text. */
    public final Map<String,String> fields=new HashMap<String,String>();

    /** One line; false when it is neither (garbage, or a state line before any labels). A recording's "<ms> " prefix is skipped. */
    public boolean feed(String line){
        if(line==null)return false;int b=line.indexOf('{');if(b<0)return false;line=line.substring(b).trim();
        if(line.startsWith("{\"labels\":[")){
            java.util.ArrayList<String> l=new java.util.ArrayList<String>();Matcher m=STR.matcher(line.substring(10));
            while(m.find())l.add(m.group(1).replace("\\\"","\"").replace("\\\\","\\"));
            labels=l.toArray(new String[0]);return true;
        }
        int v=line.indexOf("\"v\":[");
        if(labels==null||v<0)return false;
        int e=line.indexOf(']',v);if(e<0)return false;
        String[] p=line.substring(v+5,e).split(",");
        Map<String,Double> out=new HashMap<String,Double>();
        for(int i=0;i<p.length&&i<labels.length;i++){
            String s=p[i].trim();if(s.isEmpty()||s.equals("null"))continue;
            try{out.put(labels[i],Double.valueOf(s));}catch(NumberFormatException x){/* skip one bad value */}
        }
        Matcher m=FIELD.matcher(line.substring(0,v));
        while(m.find())fields.put(m.group(1),m.group(2).replace("\"",""));
        values=out;return true;
    }
}
