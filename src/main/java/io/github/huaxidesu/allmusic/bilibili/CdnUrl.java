package io.github.huaxidesu.allmusic.bilibili;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 一条已解析的 CDN 地址。
 * <p>
 * 只负责解析与判断，不发起请求。主机名按域边界匹配，避免相似域名被误认。
 */
public final class CdnUrl {

    /**
     * 允许的 CDN 根域。
     */
    private static final List<String> ROOTS = Arrays.asList(
            "bilivideo.com", "bilivideo.cn", "hdslb.com", "bilibili.com");

    private static final int DEFAULT_PORT = 443;

    private final URI uri;
    private final int port;
    private final boolean https;
    private final boolean trustedHost;
    private final long usableUntil;

    private CdnUrl(URI uri, int port, boolean https, boolean trustedHost, long usableUntil) {
        this.uri = uri;
        this.port = port;
        this.https = https;
        this.trustedHost = trustedHost;
        this.usableUntil = usableUntil;
    }

    /**
     * 解析地址。
     *
     * @param raw       原始地址
     * @param nowMillis 当前时刻，用于判断有效期字段
     * @return 解析结果；不是 HTTP(S) 地址时返回 null
     */
    public static CdnUrl parse(String raw, long nowMillis) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        URI uri;
        try {
            uri = new URI(text);
        } catch (URISyntaxException e) {
            return null;
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            return null;
        }
        String lower = scheme.toLowerCase(Locale.ROOT);
        if (!"http".equals(lower) && !"https".equals(lower)) {
            return null;
        }
        String host = uri.getHost();
        if (host == null || host.isEmpty()) {
            return null;
        }
        int port = uri.getPort() < 0 ? DEFAULT_PORT : uri.getPort();
        boolean https = "https".equals(lower);
        return new CdnUrl(uri, port, https, isAllowedHost(host), deadline(uri.getRawQuery(), nowMillis));
    }

    static boolean isAllowedHost(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        String name = host.toLowerCase(Locale.ROOT);
        for (String root : ROOTS) {
            if (name.equals(root) || name.endsWith("." + root)) {
                return true;
            }
        }
        return false;
    }

    private static long deadline(String query, long nowMillis) {
        if (query == null) {
            return 0L;
        }
        for (String pair : query.split("&")) {
            if (!pair.startsWith("deadline=")) {
                continue;
            }
            try {
                long seconds = Long.parseLong(pair.substring("deadline=".length()));
                return seconds > 0L ? seconds * 1000L : 0L;
            } catch (NumberFormatException e) {
                return 0L;
            }
        }
        return 0L;
    }

    public int port() {
        return port;
    }

    public boolean https() {
        return https;
    }

    public boolean trustedHost() {
        return trustedHost;
    }

    /**
     * 地址可用到的时间。
     *
     * @return 毫秒时间戳；无法确认时返回 0
     */
    public long usableUntil() {
        return usableUntil;
    }

    /**
     * 可下发的地址。
     *
     * @return 仅 HTTPS 地址可用，其余返回 null
     */
    public String secureUrl() {
        return https ? uri.toString() : null;
    }
}
