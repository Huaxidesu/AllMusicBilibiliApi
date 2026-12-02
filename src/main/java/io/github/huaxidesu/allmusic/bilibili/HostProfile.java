package io.github.huaxidesu.allmusic.bilibili;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * 判断 CDN 主机是否需要站内来源请求头。
 * <p>
 * 实测 B 站的部分镜像主机（如 upos-sz-*）在缺少 Referer 时返回 403，
 * 而 mcdn 主机不需要。这里按主机名归类，供选轨优先使用免来源头的地址。
 */
final class HostProfile {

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
