package io.github.huaxidesu.allmusic.bilibili;

/**
 * 子源配置。
 */
public final class SourceConfig {

    private final boolean enabled;
    private final Quality quality;
    private final boolean searchEnabled;
    private final int connectTimeoutMillis;
    private final int readTimeoutMillis;
    private final int outlineCacheEntries;
    private final long outlineTtlMillis;

    public SourceConfig(boolean enabled, Quality quality, boolean searchEnabled,
                        int connectTimeoutMillis, int readTimeoutMillis,
                        int outlineCacheEntries, long outlineTtlMillis) {
        this.enabled = enabled;
        this.quality = quality;
        this.searchEnabled = searchEnabled;
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.readTimeoutMillis = readTimeoutMillis;
        this.outlineCacheEntries = outlineCacheEntries;
        this.outlineTtlMillis = outlineTtlMillis;
    }

    /**
     * 缺省配置：默认关闭，接入前需显式启用。
     *
     * @return 缺省配置
     */
    public static SourceConfig defaults() {
        return new SourceConfig(false, Quality.BALANCED, true, 3000, 5000, 256, 600_000L);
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
}
