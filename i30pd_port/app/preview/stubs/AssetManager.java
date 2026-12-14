package android.content.res;

import java.io.IOException;
import java.io.InputStream;

/** Preview-only android.content.res.AssetManager: the app's assets folder (vn.root, or the working directory). */
public final class AssetManager {
    public InputStream open(String path) throws IOException {
        return new java.io.FileInputStream(new java.io.File(System.getProperty("vn.root","."),"apps/dashboard/assets/"+path));
    }
}
