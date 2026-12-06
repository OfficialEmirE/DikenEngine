
package me.ramazanenescik04.diken.tools;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

public final class WebBridge {

    private WebBridge() {}

    public static native String fetchText(String uri);

    public static native byte[] fetchBytes(String uri);

    public static native void openPage(String uri);

    public static InputStream fetchStream(String uri) {
        byte[] data = fetchBytes(uri);
        return data == null ? null : new ByteArrayInputStream(data);
    }
}
