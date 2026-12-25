
package me.ramazanenescik04.diken.tools;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

public final class WebBridge {

    private WebBridge() {}

    public static native String fetchText(String uri);

    public static native byte[] fetchBytes(String uri);

    public static native void openPage(String uri);

    public static native int[] getDisplaySize();

    private static native String[] requestNative(
            String method,
            String uri,
            String body,
            String headers
    );

    public static HttpResponse request(
            String method,
            String uri,
            String body,
            Map<String, String> headers) {

        StringBuilder requestHeaders = new StringBuilder();

        headers.forEach((name, value) ->
                requestHeaders.append(name)
                        .append('\n')
                        .append(value)
                        .append('\n'));

        String[] result = requestNative(
                method, uri, body, requestHeaders.toString());

        if (result == null || result.length < 4)
            throw new RuntimeException("HTTP isteği başarısız.");

        int status = Integer.parseInt(result[0]);

        Map<String, String> responseHeaders = new LinkedHashMap<>();

        String[] headerLines = result[2].split("\n");

        for (int i = 0; i + 1 < headerLines.length; i += 2) {
            responseHeaders.put(headerLines[i], headerLines[i + 1]);
        }

        byte[] responseBody = Base64.getDecoder().decode(result[3]);

        return new HttpResponse(
                status,
                result[1],
                responseHeaders,
                responseBody
        );
    }

    public static InputStream fetchStream(String uri) {
        byte[] data = fetchBytes(uri);

        return data == null ? null : new ByteArrayInputStream(data);
    }

    public record HttpResponse(
            int statusCode,
            String statusText,
            Map<String, String> headers,
            byte[] bytes) {

        public boolean isSuccessful() {
            return statusCode >= 200 && statusCode < 300;
        }

        public String text() {
            return new String(bytes, StandardCharsets.UTF_8);
        }

        public InputStream stream() {
            return new ByteArrayInputStream(bytes);
        }

        public String header(String name) {
            return headers.entrySet().stream()
                    .filter(e -> e.getKey().equalsIgnoreCase(name))
                    .map(Map.Entry::getValue)
                    .findFirst()
                    .orElse(null);
        }
    }
}
