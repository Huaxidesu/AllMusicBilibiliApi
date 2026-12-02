package io.github.huaxidesu.allmusic.bilibili;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 访问 B 站公开接口并给出本子源需要的数据。
 * <p>
 * 视图结果走有界缓存；音轨地址每次播放都会重新请求，避免下发临期地址。
 */
public final class CatalogGateway {

    static final String VIEW_API = "https://api.bilibili.com/x/web-interface/view";
    static final String PLAYURL_API = "https://api.bilibili.com/x/player/playurl";
    static final String SEARCH_API = "https://api.bilibili.com/x/web-interface/wbi/search/type";
    static final String NAV_API = "https://api.bilibili.com/x/web-interface/nav";

    /**
     * 混淆键缓存时长，单位毫秒。
     */
    private static final long KEY_TTL_MILLIS = 60L * 60L * 1000L;

    private volatile String mixinKey;
    private volatile long mixinExpireAt;

    private final BiliHttp http;
    private final OutlineCache outlines;
    private final CookieJar cookies;

    public CatalogGateway(BiliHttp http, OutlineCache outlines, CookieJar cookies) {
        this.http = http;
        this.outlines = outlines;
        this.cookies = cookies;
    }

    /**
     * 丢弃混淆键缓存，供 Cookie 变更后重新获取。
     */
    void invalidateSearchKey() {
        synchronized (this) {
            mixinKey = null;
            mixinExpireAt = 0L;
        }
    }

    /**
     * 取稿件概况。
     *
     * @param videoId 规范的 BV 或 av 编号
     * @param now     当前时刻
     * @return 概况；查询失败时返回 null
     */
    public VideoOutline outline(final String videoId, long now) {
        return outlines.get(videoId, now, new OutlineCache.Loader() {
            @Override
            public VideoOutline load(String id) {
                Map<String, String> query = new LinkedHashMap<>();
                if (id.startsWith("av")) {
                    query.put("aid", id.substring(2));
                } else {
                    query.put("bvid", id);
                }
                return CatalogParser.parseView(http.getJson(VIEW_API, query));
            }
        });
    }

    /**
     * 取指定分 P 的音轨。
     *
     * @param bvid 规范化的稿件编号
     * @param cid  分 P 的 CID
     * @return 候选音轨；失败时返回空列表
     */
    public List<AudioTrack> audio(String bvid, long cid) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("bvid", bvid);
        query.put("cid", Long.toString(cid));
        query.put("fnval", "16");
        query.put("fnver", "0");
        query.put("fourk", "0");
        return CatalogParser.parseAudio(http.getJson(PLAYURL_API, query));
    }

    /**
     * 搜索公开视频。
     *
     * @param keyword 关键词
     * @return 搜索结果；失败时返回空列表
     */
    public List<SearchHit> search(String keyword) {
        // 搜索接口对匿名请求只返回风控凭证（v_voucher），取得登录态前不做无谓的重试。
        String key = mixinKey();
        if (key == null) {
            return new ArrayList<>();
        }
        Map<String, String> query = new LinkedHashMap<>();
        query.put("search_type", "video");
        query.put("keyword", keyword == null ? "" : keyword);
        query.put("page", "1");
        long timestamp = System.currentTimeMillis() / 1000L;
        query.put("wts", Long.toString(timestamp));
        query.put("w_rid", WbiSigner.signature(query, key, timestamp));
        return CatalogParser.parseSearch(http.getJsonWithCookie(SEARCH_API, query, cookies.header()));
    }

    /**
     * 取搜索签名用的混淆键。
     *
     * @return 混淆键；无法取得时返回 null
     */
    private String mixinKey() {
        long now = System.currentTimeMillis();
        String cached = mixinKey;
        if (cached != null && now < mixinExpireAt) {
            return cached;
        }
        synchronized (this) {
            if (mixinKey != null && now < mixinExpireAt) {
                return mixinKey;
            }
            String body = http.getJsonWithCookie(NAV_API,
                    new LinkedHashMap<String, String>(), cookies.header());
            String image = CatalogParser.navField(body, "img_url");
            String sub = CatalogParser.navField(body, "sub_url");
            String derived = WbiSigner.mixinKey(image, sub);
            if (derived == null) {
                return null;
            }
            mixinKey = derived;
            mixinExpireAt = now + KEY_TTL_MILLIS;
            return derived;
        }
    }

    /**
     * 把音轨地址展开成候选。
     *
     * @param tracks     音轨
     * @param now        当前时刻
     * @param chooser    地址校验器
     * @return 候选列表
     */
    static List<AudioCandidate> candidates(List<AudioTrack> tracks, long now) {
        List<AudioCandidate> candidates = new ArrayList<>();
        if (tracks == null) {
            return candidates;
        }
        int order = 0;
        for (AudioTrack track : tracks) {
            for (String raw : track.urls()) {
                CdnUrl url = CdnUrl.parse(raw, now);
                if (url == null) {
                    order++;
                    continue;
                }
                String secure = url.secureUrl();
                if (secure == null) {
                    order++;
                    continue;
                }
                candidates.add(new AudioCandidate(track.bandwidth(), secure, url.https(),
                        url.trustedHost(), url.port(), url.usableUntil(), order,
                        HostProfile.needsReferer(secure)));
                order++;
            }
        }
        return candidates;
    }
}