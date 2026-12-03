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

    static boolean isSimpleHost(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || c == '-'
                    || c == '.';
            if (!ok) {
                return false;
            }
        }
        return !host.startsWith(".") && !host.endsWith(".") && !host.contains("..");
    }

    /**
     * 将单线地方缓存节点（如 {@code cn-*-*.bilivideo.com/upgcxcode/...}）归一化到指定多线官方镜像。
     * <p>
     * 仅对非 {@code mcdn}、路径以 {@code /upgcxcode/} 开头且查询参数不是 {@code os=mcdn} 的地址生效，
     * 避免破坏 {@code /v1/resource/} 路径或 {@code mcdn} 签名而引发 403；
     * 已经是 {@code upos-*} 的官方云镜像地址原样保留。拼接时直接使用原始编码后的 path/query，
     * 防止 {@link URI} 多参构造器对 {@code %3D} 等参数二次编码。
     *
     * @param url        待下发的播放地址
     * @param targetHost 目标官方镜像主机名；为空时不改写
     * @return 归一化后的地址，或原地址
     */
    static String rewriteBackupCdn(String url, String targetHost) {
        if (url == null || targetHost == null) {
            return url;
        }
        String replacement = targetHost.trim().toLowerCase(Locale.ROOT);
        if (replacement.isEmpty() || !isSimpleHost(replacement)
                || !isAllowedHost(replacement) || replacement.contains("mcdn.")) {
            return url;
        }
        URI parsed;
        try {
            parsed = new URI(url.trim());
        } catch (URISyntaxException e) {
            return url;
        }
        String scheme = parsed.getScheme();
        String host = parsed.getHost();
        if (scheme == null || !"https".equalsIgnoreCase(scheme) || host == null) {
            return url;
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (!lowerHost.startsWith("cn-") || lowerHost.contains("mcdn.") || !isAllowedHost(lowerHost)) {
            return url;
        }
        String rawPath = parsed.getRawPath();
        if (rawPath == null || !rawPath.startsWith("/upgcxcode/")) {
            return url;
        }
        String rawQuery = parsed.getRawQuery();
        if (hasQueryParam(rawQuery, "os", "mcdn")) {
            return url;
        }
        StringBuilder rebuilt = new StringBuilder();
        rebuilt.append("https://").append(replacement).append(rawPath);
        if (rawQuery != null && !rawQuery.isEmpty()) {
            rebuilt.append('?').append(rawQuery);
        }
        return rebuilt.toString();
    }

    private static boolean hasQueryParam(String rawQuery, String key, String expectedValue) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return false;
        }
        String prefix = key + "=";
        for (String pair : rawQuery.split("&")) {
            if (pair.startsWith(prefix)) {
                return expectedValue.equalsIgnoreCase(pair.substring(prefix.length()));
            }
        }
        return false;
    }
}
