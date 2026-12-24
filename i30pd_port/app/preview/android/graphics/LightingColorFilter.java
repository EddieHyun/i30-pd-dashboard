package android.graphics;

/** Preview-only android.graphics.LightingColorFilter: a drawn bitmap's colours times mul (add is not used). */
public class LightingColorFilter extends ColorFilter {
    final int mul;
    public LightingColorFilter(int mul,int add){this.mul=mul;}
}
