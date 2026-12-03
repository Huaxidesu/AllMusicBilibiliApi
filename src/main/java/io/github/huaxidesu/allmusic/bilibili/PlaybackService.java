package io.github.huaxidesu.allmusic.bilibili;

import java.util.List;

/**
 * 把一次取流请求变成可下发的地址。
 * <p>
 * 负责组合网关与选轨规则，自身不保存状态，便于逐次验证请求次数。
 */
public final class PlaybackService {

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
        if (bvid == null || page == null) {
            return null;
        }
        List<AudioTrack> tracks = gateway.audio(bvid, page.cid());
        if (tracks.isEmpty()) {
            return null;
        }
        List<AudioCandidate> candidates = CatalogGateway.candidates(tracks, now);
        AudioCandidate chosen = policy.choose(candidates, quality, now, page.durationMillis());
        return chosen == null ? null : CdnUrl.rewriteBackupCdn(chosen.url(), backupCdnHost);
    }
}
