package io.github.huaxidesu.allmusic.bilibili;

/**
 * 子源配置。
 */
public final class SourceConfig {

    /**
     * 默认备用官方镜像域名，与 PiliPlus「备用URL」兜底策略一致。
     */
    static final String DEFAULT_BACKUP_CDN_HOST = "upos-sz-mirrorali.bilivideo.com";

    private final boolean enabled;
    private final Quality quality;
    private final boolean searchEnabled;
    private final int connectTimeoutMillis;
    private final int readTimeoutMillis;
    private final int outlineCacheEntries;
    private final long outlineTtlMillis;
    private final String backupCdnHost;

    public SourceConfig(boolean enabled, Quality quality, boolean searchEnabled,
                        int connectTimeoutMillis, int readTimeoutMillis,
                        int outlineCacheEntries, long outlineTtlMillis) {
        this(enabled, quality, searchEnabled, connectTimeoutMillis, readTimeoutMillis,
                outlineCacheEntries, outlineTtlMillis, DEFAULT_BACKUP_CDN_HOST);
    }

    public SourceConfig(boolean enabled, Quality quality, boolean searchEnabled,
                        int connectTimeoutMillis, int readTimeoutMillis,
                        int outlineCacheEntries, long outlineTtlMillis,
                        String backupCdnHost) {
        this.enabled = enabled;
        this.quality = quality;
        this.searchEnabled = searchEnabled;
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.readTimeoutMillis = readTimeoutMillis;
        this.outlineCacheEntries = outlineCacheEntries;
        this.outlineTtlMillis = outlineTtlMillis;
        this.backupCdnHost = backupCdnHost == null ? "" : backupCdnHost;
    }

    /**
     * 缺省配置：默认关闭，接入前需显式启用。
     *
     * @return 缺省配置
     */
    public static SourceConfig defaults() {
        return new SourceConfig(false, Quality.BALANCED, true, 3000, 5000, 256, 600_000L,
                DEFAULT_BACKUP_CDN_HOST);
    }

    public boolean enabled() {
        return enabled;
    }

    public Quality quality() {
        return quality;
    }

    public boolean searchEnabled() {
        return searchEnabled;
    }

    public int connectTimeoutMillis() {
        return connectTimeoutMillis;
    }

    public int readTimeoutMillis() {
        return readTimeoutMillis;
    }

    public int outlineCacheEntries() {
        return outlineCacheEntries;
    }

    public long outlineTtlMillis() {
        return outlineTtlMillis;
    }

    /**
     * 地方缓存节点（bcache）统一改写后的官方多线 CDN 主机名；为空字符串时保留原始主机名。
     *
     * @return CDN 主机名
     */
    public String backupCdnHost() {
        return backupCdnHost;
    }
}
