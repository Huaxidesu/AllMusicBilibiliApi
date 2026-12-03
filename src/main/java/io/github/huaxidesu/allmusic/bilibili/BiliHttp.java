package io.github.huaxidesu.allmusic.bilibili;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

/**
 * 面向 B 站接口的最小 HTTP 客户端。
 * <p>
 * 只用 Java 8 自带能力，避免让宿主加载额外的网络库。响应体有上限，超限即中止。
 */
public final class BiliHttp {

    /**
     * 单份响应的上限，4 MiB 足以覆盖含大合集（ugc_season）或多分 P 的稿件响应，同时防止异常大包耗尽内存。
     */
    static final int MAX_BODY_BYTES = 4 * 1024 * 1024;

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/146.0.0.0 Safari/537.36";
    private static final String REFERER = "https://www.bilibili.com/";

    private final int connectTimeoutMillis;
    private final int readTimeoutMillis;

    public BiliHttp(int connectTimeoutMillis, int readTimeoutMillis) {
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.readTimeoutMillis = readTimeoutMillis;
    }

    /**
     * 请求一个 JSON 接口。
     *
     * @param base  接口地址，不含查询串
     * @param query 查询参数
     * @return 响应体；任何失败都返回 null
     */
    public String getJson(String base, Map<String, String> query) {
        return getJsonWithCookie(base, query, null);
    }

    /**
     * 请求一个 JSON 接口，并附带 Cookie。
     *
     * @param base   接口地址
     * @param query  查询参数
     * @param cookie Cookie 头；为 null 时不发送
     * @return 响应体；失败时返回 null
     */
    public String getJsonWithCookie(String base, Map<String, String> query, String cookie) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(base + "?" + encode(query));
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(connectTimeoutMillis);
            connection.setReadTimeout(readTimeoutMillis);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setRequestProperty("Referer", REFERER);
            connection.setRequestProperty("Accept", "application/json, text/plain, */*");
            connection.setRequestProperty("Accept-Encoding", "gzip");
            if (cookie != null && !cookie.isEmpty()) {
                connection.setRequestProperty("Cookie", cookie);
            }
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                return null;
            }
            return new String(readBody(connection), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static byte[] readBody(HttpURLConnection connection) throws IOException {
        InputStream stream = connection.getInputStream();
        String encoding = connection.getContentEncoding();
        if (encoding != null && encoding.toLowerCase(java.util.Locale.ROOT).contains("gzip")) {
            stream = new GZIPInputStream(stream);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        try {
            int read;
            while ((read = stream.read(buffer)) > 0) {
                out.write(buffer, 0, read);
                if (out.size() > MAX_BODY_BYTES) {
                    throw new IOException("response too large");
                }
            }
        } finally {
            stream.close();
        }
        return out.toByteArray();
    }

    static String encode(Map<String, String> query) throws UnsupportedEncodingException {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : new TreeMap<>(query).entrySet()) {
            if (builder.length() > 0) {
                builder.append('&');
            }
            builder.append(URLEncoder.encode(entry.getKey(), "UTF-8"));
            builder.append('=');
            builder.append(URLEncoder.encode(entry.getValue() == null ? "" : entry.getValue(), "UTF-8"));
        }
        return builder.toString();
    }
}