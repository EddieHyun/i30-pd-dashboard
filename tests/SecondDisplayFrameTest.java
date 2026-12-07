import com.i30pd.seconddisplay.Frame;

/** apps/seconddisplay: the outlet's lines (a recording's "<ms> " prefix too) become values by label. */
public final class SecondDisplayFrameTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        Frame f=new Frame();
        check(!f.feed("{\"seq\":1,\"v\":[1.0]}")&&f.values==null,"state before labels is ignored");
        check(f.feed("1796636697380 {\"labels\":[\"엔진 회전수\",\"유온\",\"차량 속도\",\"a \\\"q\\\"\"]}"),"labels");
        check(f.feed("{\"seq\":8883,\"at\":3777759,\"fuel\":\"PETROL\",\"trans\":\"DCT\",\"shift\":true,\"leds\":3,\"downs\":0,\"v\":[705.0,null,-1.5E-4,2]}"),"state");
        check(f.values.get("엔진 회전수")==705.0&&!f.values.containsKey("유온")&&f.values.get("차량 속도")==-1.5E-4&&f.values.get("a \"q\"")==2.0,"values: "+f.values);
        check("true".equals(f.fields.get("shift"))&&"3".equals(f.fields.get("leds"))&&"DCT".equals(f.fields.get("trans"))&&"8883".equals(f.fields.get("seq")),"fields: "+f.fields);
        check(!f.feed("garbage")&&!f.feed(null)&&f.values.get("엔진 회전수")==705.0,"garbage keeps the last values");
        System.out.println("PASS: SecondDisplayFrameTest");
    }
}
