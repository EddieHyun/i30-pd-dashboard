package com.i30pd.seconddisplay;

import com.veloster.vehicle.SoundSettings;
import com.veloster.vehicle.SynthSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 폰 엔진음's own engine (owner 12-23): one of the owner's 17 synthesizer engines, kept on this phone (SoundSheet's phone page,
 *  a Draft over BASE) and never the car's 소리 종류. The names and the short words after them are the original pages'. The app's
 *  own 저음 row is left out: the phone plays the pages as they are. No Android: host-tested. */
public final class PhoneVoice {
    private PhoneVoice(){}
    /** By SynthSet's kind - 1, then its engine. */
    public static final String[][][] ENGINES={
        {{"직렬 4기통 터보","핫해치"},{"수평대향 4기통","부등장 헤더"},{"직렬 6기통","고회전 자연흡기"},{"V8 크로스플레인","머슬카"},{"V8 플랫플레인","미드십 스포츠카"},{"V10 레이스카","18,000rpm"},{"V12","그랜드 투어러"},{"V트윈 45°","크루저 바이크"}},
        {{"직렬 4기통","2.0L 자연흡기"},{"박서 4기통 터보","2.0L 터보"},{"직렬 6기통 터보","2.6L 트윈터보"},{"박서 6기통","4.0L 자연흡기"},{"V8 크로스플레인","7.0L 자연흡기"},{"V8 플랫플레인","4.5L 자연흡기"},{"V10 포뮬러","3.0L 자연흡기"},{"V12","6.5L 자연흡기"},{"2로터 로터리","1.3L 자연흡기"}}};
    static final SoundSettings.Row[] ROWS;
    static{List<SoundSettings.Row> l=new ArrayList<SoundSettings.Row>();for(SoundSettings.Row r:SynthSet.ROWS)if(plain(r))l.add(r);ROWS=l.toArray(new SoundSettings.Row[0]);}
    /** Before anything is chosen: 엔진음 합성기's 직렬 4기통 터보, every slider at the page's default. */
    static final Map<String,Object> BASE=new TreeMap<String,Object>();
    static{BASE.put(SynthSet.KIND.key,SynthSet.A);BASE.put(SynthSet.ENGINE_A.key,0);}
    private static boolean plain(SoundSettings.Row r){return !r.key.equals("engine_sound_synth_bass");}
    /** The chosen engine's sliders. */
    static List<SoundSettings.Row> shown(int[] v){List<SoundSettings.Row> l=new ArrayList<SoundSettings.Row>();for(SoundSettings.Row r:SynthSet.shown(v))if(plain(r))l.add(r);return l;}
    /** What 기본값으로 puts back. */
    static List<SoundSettings.Row> resets(int[] v){List<SoundSettings.Row> l=new ArrayList<SoundSettings.Row>();for(SoundSettings.Row r:SynthSet.resets(v))if(plain(r))l.add(r);return l;}
    static String name(int[] v){int k=v[SynthSet.KIND.at];return ENGINES[k-1][v[SynthSet.engine(k).at]][0];}
}
