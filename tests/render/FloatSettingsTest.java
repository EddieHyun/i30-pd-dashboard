package com.veloster.vehicle;

import java.util.Arrays;

/** FloatSettings' plain copies (the phone's 플로팅 sheet, the car's edit checks) = FloatPanel's and FloatSkin's own. */
public final class FloatSettingsTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a)throws Exception{
        check(Arrays.equals(FloatSettings.row("float_shape").names,FloatPanel.SHAPE_NAMES)&&FloatPanel.SHAPE_NAMES.length==FloatPanel.LAST_SHAPE+1,"shapes");
        check(Arrays.equals(FloatSettings.row("float_size").names,FloatPanel.SIZE_NAMES),"sizes");
        check(Arrays.equals(FloatSettings.row("float_alpha").names,FloatPanel.ALPHA_NAMES),"alpha");
        check(Arrays.equals(FloatSettings.row("float_graph_0").names,FloatPanel.GRAPH_NAMES),"graphs");
        check(Arrays.equals(FloatSettings.row("float_dn").names,SettingsLayout.F_DN_NAMES),"day / night");
        check(FloatSettings.MAX_CELLS==FloatPanel.MAX_CELLS&&FloatSettings.row("float_count").max==FloatPanel.MAX_CELLS,"cells");
        check(Arrays.equals(FloatSettings.row("float_skin_day").names,FloatSkin.NAMES),"skins");
        check(FloatSettings.WHITE==FloatSkin.WHITE&&FloatSettings.row("float_skin_day").def==FloatSettings.WHITE,"the day look");
        SoundSettings.Row c=FloatSettings.row("float_cell_0");
        check(c.vals.length==FloatPanel.CHOICES.length+4&&c.vals[0]==-1,"cell choices: 자동, the list, three pseudo");
        for(int i=0;i<FloatPanel.CHOICES.length;i++)check(c.vals[i+1]==FloatPanel.CHOICES[i]&&c.names[i+1].equals(FloatPanel.CHOICE_NAMES[i]),"cell "+i);
        check(c.vals[c.vals.length-3]==FloatPanel.QUAD_P&&c.vals[c.vals.length-2]==FloatPanel.QUAD_T&&c.vals[c.vals.length-1]==FloatPanel.DCT2,"pseudo");
        for(int i=c.vals.length-3;i<c.vals.length;i++)check(c.names[i].equals(FloatPanel.name(c.vals[i])),"pseudo names");
        check(FloatSettings.row("float_hide_button").def==1&&FloatSettings.row("float_count").def==4&&FloatSettings.row("float_size").def==1&&FloatSettings.row("float_dn").def==2,"defaults = loadFloat's");
        check((FloatSettings.row("float_power_strip")!=null)==SettingsLayout.POWER_ON,"power strip row with POWER_ON");
        System.out.println("PASS FloatSettingsTest: the phone's floating rows = FloatPanel / FloatSkin / SettingsLayout");
    }
}
