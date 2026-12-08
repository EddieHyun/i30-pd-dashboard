package com.veloster.vehicle;

/** Plain Java: host-tested (SecondDisplayReviewTest). */
public final class PhoneText {
    private PhoneText(){}
    /** The phone app's words in the app language (UiText, translations/en.json): the whole text, else its parts: a mark in
     *  front, "name: value", " · " pieces, a number word before or after. Korean: unchanged. */
    public static String tr(String s){
        if(s==null||s.isEmpty()||"ko".equals(com.veloster.i18n.UiText.language()))return s;
        String w=com.veloster.i18n.UiText.t(s);if(!w.equals(s))return w;
        for(String p:MARKS)if(s.startsWith(p)&&s.length()>p.length())return p+tr(s.substring(p.length()));
        int i=s.indexOf(": ");if(i>0)return tr(s.substring(0,i))+": "+tr(s.substring(i+2));
        if(s.endsWith(":"))return tr(s.substring(0,s.length()-1))+":";
        i=s.indexOf(" · ");if(i>0)return tr(s.substring(0,i))+" · "+tr(s.substring(i+3));
        i=s.indexOf(' ');if(i>0&&!korean(s.substring(0,i)))return s.substring(0,i+1)+tr(s.substring(i+1));
        i=s.lastIndexOf(' ');if(i>0&&!korean(s.substring(i+1)))return tr(s.substring(0,i))+s.substring(i);
        return s;
    }
    private static final String[] MARKS={"## ","▶ ","· ","ⓘ ","＋ ","   ","\n"};
    private static boolean korean(String s){for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c>=0xac00&&c<=0xd7a3)return true;}return false;}
}
