package com.i30pd.seconddisplay;

/** Report 12-10: a long press on a selected empty line crashed the phone app (Drag shadow dimensions must be positive). */
public final class TextDragTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] a){
        check(TextDrag.blank("\n"),"an empty line's \n: held");
        check(TextDrag.blank("\r\n \t"),"line breaks, blanks: held");
        check(TextDrag.blank("\uFEFF\u200B"),"zero-width marks (a single-line field shows \r as \uFEFF): held");
        check(TextDrag.blank(""),"nothing: held");
        check(!TextDrag.blank("부스트"),"a word: drags as before");
        check(!TextDrag.blank("\n1.2 bar\n"),"text with line breaks around it: drags");
        check(!TextDrag.blank("😀"),"an emoji (surrogates): drags");
        String sheet=new String(read("apps/seconddisplay/src/com/i30pd/seconddisplay/Sheet.java"),java.nio.charset.StandardCharsets.UTF_8);
        check(sheet.contains("TextDrag.blank("),"Sheet.style holds the blank drag for every dialog's text");
        System.out.println("PASS TextDragTest");
    }
    static byte[] read(String p){try{return java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(p));}catch(java.io.IOException e){throw new RuntimeException(e);}}
}
