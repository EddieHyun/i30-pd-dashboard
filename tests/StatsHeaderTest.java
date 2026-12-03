import com.veloster.carplayhub.StatsHeader;

public final class StatsHeaderTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static byte[] inflate(String b64)throws Exception{
        java.util.zip.Inflater z=new java.util.zip.Inflater();z.setInput(java.util.Base64.getDecoder().decode(b64));
        java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] b=new byte[4096];
        while(!z.finished()){int n=z.inflate(b);if(n==0&&z.needsInput())break;o.write(b,0,n);}
        return o.toByteArray();
    }
    // The owner's car, 2026-12-03: the 43 MB file's first 1,460 bytes (sNumSpeedSteps 0x3FFFD at 1456) and the 1,124 B file after it was deleted and the car rebooted
    static final String BAD="eNrlVEtLAlEUPupYmhZaKWHQQqSICDRCCCQkKIheA61aic/yNYpPymVQLaJd+Cf6B237Ce5q1a6FixZBBVHfHEcbx8qWQedy7507M993zvnOmVkmolplkmQLYL69G+g24+KzDkM2N5HtxCqITyZBrA8J4oVJsF0GPOIC7jusgu3F5bHJ78jvTuRPzer9yPd6Mz3lCY7WnhtNnRCkP2LSul7JEYHPUOf6P9uIooGDay5SjqoUpwJtUZgkzH0+7fJaoSRFcYW6kz+p73DU6leptpbtOch8YcpgFijLmAeVX+fYJu8rKswwY7IYUfJSiGLwVcKMYnVr4r5PmUnr06LxGcJaAlqLzSlFN6qwTsaWqUgR4KLQQaIE8t3HqQq+NOIIgTmHZ2mFUa3B3tm2XRuPnTkLQMfAlKN5rBJnVAB3uKPlteUztmbtTpB38RtdfH10cTUMPbqMM15GZRRk7Musij1s3dat8wawh7SKrohzVi20pPqgHs9bNdoxavuiBI9l+Dz40WMbM6DkH2b9erWfO15La3O2Mibeic4L9RdpifwKPqBX9ZJ5lneTUVu7IndEnjlkzSJctTSiT2D8Jna70lcSUBJ/XZJK+zK4i3155P/zB7ytcRU=";
    static final String GOOD="eNqzY0AFjAyY4AI7Kj0KBi/ggsahCBArMaQwpDLkAHEJEKcwxDOUMyQyZAPZ8UDRfIZkILsYqAofYIRiUbB5AUBd5UD9RQy+QJPygDgdzAsGk2UMmUAzUzFMVAhHNQuE2cHmJQLdkQjUmYvXFTA9vGA9uUCYzGAA9EMK1GfJQBJdv183Jw47S4B+KAXqySDKTm40d8YDyRKgbmL0skHdmwgMlzwsOkwmzMJwoyBYTzHQhcUMBUC/5YHjLQloBii28hnSgJDUsDIkEFaH/zPjcEcp0P5sIAbFeh5S+ikFuq2YoDtgAABq9jdb";
    public static void main(String[] args)throws Exception{
        byte[] bad=inflate(BAD),good=inflate(GOOD);
        check(bad.length==1460&&good.length==1124,"fixtures");
        StatsHeader.Result r=StatsHeader.judge(bad);
        check(r.state==StatsHeader.CORRUPT&&r.steps==262141&&r.offset==1456,"car's 43 MB file: bad, 262141 at 1456: "+r);
        r=StatsHeader.judge(good);
        check(r.state==StatsHeader.OK&&r.steps==0&&r.offset==1116,"fresh file after the delete: 0 is normal: "+r);
        // the same header with PowerProfile's 1 (the car's power_profile: one CPU speed), and the edges
        byte[] one=good.clone();one[1116]=1;
        check(StatsHeader.judge(one).state==StatsHeader.OK,"1 is normal");
        one[1116]=(byte)StatsHeader.MAX_STEPS;check(StatsHeader.judge(one).state==StatsHeader.OK,"64 still normal");
        one[1116]=(byte)(StatsHeader.MAX_STEPS+1);check(StatsHeader.judge(one).state==StatsHeader.CORRUPT,"65 bad");
        one[1116]=one[1117]=one[1118]=one[1119]=(byte)0xff;check(StatsHeader.judge(one).state==StatsHeader.CORRUPT,"negative bad (stock would throw)");
        // short file: ends before the field, or after only part of it
        check(StatsHeader.judge(java.util.Arrays.copyOf(bad,1456)).state==StatsHeader.SHORT,"cut before the field: short");
        check(StatsHeader.judge(java.util.Arrays.copyOf(bad,1458)).state==StatsHeader.SHORT,"cut in the field: short");
        check(StatsHeader.judge(java.util.Arrays.copyOf(bad,10)).state==StatsHeader.SHORT&&StatsHeader.judge(new byte[0]).state==StatsHeader.SHORT,"tiny / empty: short");
        // read failure (no amossu, no root, dd failed)
        check(StatsHeader.judge(null).state==StatsHeader.UNREADABLE,"null: unreadable");
        // a version the stock code does not read ("erasing old stats": its static stays 0) is left alone
        byte[] v=good.clone();v[0]=61;check(StatsHeader.judge(v).state==StatsHeader.OTHER,"other version");
        // the history is skipped by its size: the same header with 4 more history bytes moves the field by 4
        byte[] g=new byte[good.length+4];System.arraycopy(good,0,g,0,16);System.arraycopy(good,16,g,20,good.length-16);g[12]=(byte)(good[12]+4);
        r=StatsHeader.judge(g);check(r.state==StatsHeader.OK&&r.offset==1120,"history size moves the field: "+r);
        System.out.println("PASS: StatsHeaderTest");
    }
}
