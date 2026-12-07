package io.github.huaxidesu.allmusic.bilibili;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 把一次取流请求变成可下发的地址。
 * <p>
 * 负责组合网关与选轨规则，自身不保存状态，便于逐次验证请求次数。
 */
public final class PlaybackService {

    /**
     * 单次解析最多保留的候选播放地址数量，避免随包下发过大载荷。
     */
    static final int MAX_CANDIDATES = 6;

    private final CatalogGateway gateway;
    private final PlaybackPolicy policy;
    private final String backupCdnHost;

    public PlaybackService(CatalogGateway gateway, PlaybackPolicy policy) {
        this(gateway, policy, SourceConfig.DEFAULT_BACKUP_CDN_HOST);
    }

    public PlaybackService(CatalogGateway gateway, PlaybackPolicy policy, String backupCdnHost) {
        this.gateway = gateway;
        this.policy = policy;
        this.backupCdnHost = backupCdnHost;
    }

    /**
     * 为指定分 P 取一个可用地址。
     *
     * @param bvid     规范化的稿件编号
     * @param page     分 P
     * @param quality  音质档位
     * @param now      当前时刻
     * @return 可直接下发的地址；没有合格地址时返回 null
     */
    public String resolve(String bvid, VideoPage page, Quality quality, long now) {
        List<String> urls = resolveCandidates(bvid, page, quality, now);
        return urls.isEmpty() ? null : urls.get(0);
    }

    /**
     * 为指定分 P 解析按优先级排序的可用播放地址列表（主地址在前，备用镜像随后，末尾保留原 cn-* 与 mcdn）。
     *
     * @param bvid    规范化的稿件编号
     * @param page    分 P
     * @param quality 音质档位
     * @param now     当前时刻
     * @return 有序且去重的候选地址列表
     */
    public List<String> resolveCandidates(String bvid, VideoPage page, Quality quality, long now) {
        if (bvid == null || page == null) {
            return Collections.emptyList();
        }
        List<AudioTrack> tracks = gateway.audio(bvid, page.cid());
        return resolveFromTracks(tracks, page.durationMillis(), quality, now);
    }

    List<String> resolveFromTracks(List<AudioTrack> tracks, long durationMillis, Quality quality, long now) {
        if (tracks == null || tracks.isEmpty()) {
            return Collections.emptyList();
        }
        List<AudioCandidate> candidates = CatalogGateway.candidates(tracks, now);
        List<AudioCandidate> ranked = policy.chooseAll(candidates, quality, now, durationMillis);
        if (ranked.isEmpty()) {
            return Collections.emptyList();
        }
        return expandAndDeduplicate(ranked);
    }

    private List<String> expandAndDeduplicate(List<AudioCandidate> ranked) {
        List<String> primaryAndOfficial = new ArrayList<>();
        List<String> originalCnNodes = new ArrayList<>();
        List<String> mcdnNodes = new ArrayList<>();
        for (AudioCandidate candidate : ranked) {
            String original = candidate.url();
            String rewritten = CdnUrl.rewriteBackupCdn(original, backupCdnHost);
            if (!candidate.needsReferer()) {
                mcdnNodes.add(rewritten);
                continue;
            }
            primaryAndOfficial.add(rewritten);
            if (!rewritten.equals(original)) {
                originalCnNodes.add(original);
            }
        }
        LinkedHashSet<String> deduped = new LinkedHashSet<>();
        addDistinctHostsFirst(deduped, primaryAndOfficial);
        addDistinctHostsFirst(deduped, originalCnNodes);
        addDistinctHostsFirst(deduped, mcdnNodes);
        addRemaining(deduped, primaryAndOfficial);
        addRemaining(deduped, originalCnNodes);
        addRemaining(deduped, mcdnNodes);
        List<String> limited = new ArrayList<>(Math.min(deduped.size(), MAX_CANDIDATES));
        for (String url : deduped) {
            if (limited.size() >= MAX_CANDIDATES) {
                break;
            }
            limited.add(url);
        }
        return Collections.unmodifiableList(limited);
    }

    private static void addDistinctHostsFirst(Set<String> target, List<String> urls) {
        Set<String> seenHosts = new LinkedHashSet<>();
        for (String existing : target) {
            seenHosts.add(hostOf(existing));
        }
        for (String url : urls) {
            String host = hostOf(url);
            if (seenHosts.add(host)) {
                target.add(url);
            }
        }
    }

    private static void addRemaining(Set<String> target, List<String> urls) {
        for (String url : urls) {
            if (target.size() >= MAX_CANDIDATES) {
                return;
            }
            target.add(url);
        }
    }

    private static String hostOf(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? url : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return url;
        }
    }
}
