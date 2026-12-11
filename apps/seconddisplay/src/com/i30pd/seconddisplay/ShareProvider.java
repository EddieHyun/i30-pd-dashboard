package com.i30pd.seconddisplay;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/** Hands one exported file (files/export/<name>) to the share sheet's target, or the downloaded update (files/update/<name>)
 *  to the package installer, read only, with the grant the intent gives. Nothing else is reachable through it. */
public final class ShareProvider extends ContentProvider {
    static final String AUTH="com.i30pd.seconddisplay.files";
    private File file(Uri u)throws FileNotFoundException{
        String n=u.getLastPathSegment();
        if(n==null||n.contains("/")||n.startsWith(".")||u.getPathSegments().size()!=2)throw new FileNotFoundException(String.valueOf(u));
        String dir=u.getPathSegments().get(0);if(!"export".equals(dir)&&!"update".equals(dir))throw new FileNotFoundException(String.valueOf(u));
        File f=new File(new File(getContext().getExternalFilesDir(null),dir),n);
        if(!f.isFile())throw new FileNotFoundException(f.getName());
        return f;
    }
    @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);}
    @Override public Cursor query(Uri u,String[] proj,String sel,String[] args,String sort){
        try{File f=file(u);MatrixCursor c=new MatrixCursor(new String[]{"_display_name","_size"});c.addRow(new Object[]{f.getName(),f.length()});return c;}
        catch(FileNotFoundException e){return null;}
    }
    @Override public String getType(Uri u){String n=u.getLastPathSegment();return n!=null&&n.endsWith(".csv")?"text/csv":n!=null&&n.endsWith(".txt")?"text/plain":n!=null&&n.endsWith(".json")?"application/json":n!=null&&n.endsWith(".apk")?APK:"application/octet-stream";}
    static final String APK="application/vnd.android.package-archive";
    @Override public boolean onCreate(){return true;}
    @Override public Uri insert(Uri u,ContentValues v){return null;}
    @Override public int delete(Uri u,String s,String[] a){return 0;}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
}
