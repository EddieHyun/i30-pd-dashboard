package android.graphics;

/** Preview-only subset of android.graphics.Typeface. */
public class Typeface {
    final boolean bold,mono;final java.awt.Font file;
    private Typeface(boolean bold,boolean mono){this(bold,mono,null);}
    private Typeface(boolean bold,boolean mono,java.awt.Font f){this.bold=bold;this.mono=mono;file=f;}
    public static Typeface createFromFile(java.io.File f){try{return new Typeface(false,false,java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT,f));}catch(Exception e){throw new RuntimeException(e);}}
    public static Typeface createFromFile(String path){return createFromFile(new java.io.File(path));}
    public static final int NORMAL=0,BOLD=1;
    /** A system family: sans-serif-light is Roboto-Light.ttf from -Dpreview.fonts when it is there (B 숫자), else the regular face. */
    public static Typeface create(String family,int style){
        if(style!=BOLD&&"sans-serif-light".equals(family)){java.io.File f=new java.io.File(System.getProperty("preview.fonts","."),"Roboto-Light.ttf");if(f.isFile())return createFromFile(f);}
        return style==BOLD?DEFAULT_BOLD:DEFAULT;}
    public static final Typeface DEFAULT=new Typeface(false,false),DEFAULT_BOLD=new Typeface(true,false),MONOSPACE=new Typeface(false,true);
}
