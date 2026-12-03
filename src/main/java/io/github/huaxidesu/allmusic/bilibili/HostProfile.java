package io.github.huaxidesu.allmusic.bilibili;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 判断 CDN 主机是否需要站内来源请求头。
 * <p>
 * 实测 B 站官方镜像主机（如 {@code upos-sz-*}、{@code cn-*}）在缺少 Referer 时返回 403，
 * 而 {@code mcdn} 节点易限速或传输卡死；这里按主机名归类，供选轨优先官方 CDN、
 * 避开 {@code mcdn} 节点，并向宿主声明需要附加的站内来源请求头。
 */
final class HostProfile {

    private static final Map<String, String> BILIBILI_HEADERS;

    static {
        Map<String, String> map = new LinkedHashMap<String, String>();
        map.put("Referer", BiliHttp.REFERER);
        map.put("Origin", "https://www.bilibili.com");
        BILIBILI_HEADERS = Collections.unmodifiableMap(map);
    }

    private HostProfile() {
    }

    /**
     * 判断地址是否需要 Referer。
     *
     * @param url 地址
     * @return 需要时返回 true
     */
    static boolean needsReferer(String url) {
        String host = hostOf(url);
        if (host == null) {
            return true;
        }
        // mcdn 与 upos 的 p2p 镜像不校验来源；其余镜像需要站内来源。
        return !host.contains("mcdn.");
    }

    /**
     * 计算播放地址所需附加的 HTTP 请求头。
     *
     * @param url 播放地址
     * @return 命中 B 站需校验来源的 CDN 域时返回不可变请求头映射；否则返回空映射
     */
    static Map<String, String> headersFor(String url) {
        String host = hostOf(url);
        if (host == null || !CdnUrl.isAllowedHost(host) || host.contains("mcdn.")) {
            return Collections.emptyMap();
        }
        return BILIBILI_HEADERS;
    }

    private static String hostOf(String url) {
        if (url == null) {
            return null;
        }
        try {
            String host = new URI(url.trim()).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
