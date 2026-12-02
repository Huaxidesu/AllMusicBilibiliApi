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

    private final BiliHttp http;
    private final OutlineCache outlines;

    public CatalogGateway(BiliHttp http, OutlineCache outlines) {
        this.http = http;
        this.outlines = outlines;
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
        Map<String, String> query = new LinkedHashMap<>();
        query.put("search_type", "video");
        query.put("keyword", keyword == null ? "" : keyword);
        query.put("page", "1");
        return CatalogParser.parseSearch(http.getJson(SEARCH_API, query));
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
                        url.trustedHost(), url.port(), url.usableUntil(), order));
                order++;
            }
        }
        return candidates;
    }
}
