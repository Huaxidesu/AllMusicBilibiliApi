package io.github.huaxidesu.allmusic.bilibili;

/**
 * 一条候选音频地址。
 * <p>
 * 同一个音轨可能给出同源的多个地址，因此候选以地址为单位，而不是以音轨为单位。
 */
public final class AudioCandidate {

    private final long bandwidthBits;
    private final String url;
    private final boolean https;
    private final boolean trustedHost;
    private final int port;
    private final long usableUntilMillis;
    private final int order;
    private final boolean needsReferer;

    public AudioCandidate(long bandwidthBits, String url, boolean https, boolean trustedHost,
                          int port, long usableUntilMillis, int order) {
        this(bandwidthBits, url, https, trustedHost, port, usableUntilMillis, order, false);
    }

    public AudioCandidate(long bandwidthBits, String url, boolean https, boolean trustedHost,
                          int port, long usableUntilMillis, int order, boolean needsReferer) {
        this.bandwidthBits = bandwidthBits;
        this.url = url;
        this.https = https;
        this.trustedHost = trustedHost;
        this.port = port;
        this.usableUntilMillis = usableUntilMillis;
        this.order = order;
        this.needsReferer = needsReferer;
    }

    public long bandwidthBits() {
        return bandwidthBits;
    }

    public String url() {
        return url;
    }

    public boolean https() {
        return https;
    }

    public boolean trustedHost() {
        return trustedHost;
    }

    public int port() {
        return port;
    }

    public long usableUntilMillis() {
        return usableUntilMillis;
    }

    public int order() {
        return order;
    }

    /**
     * 该地址是否需要站内来源请求头。
     *
     * @return 需要时返回 true
     */
    public boolean needsReferer() {
        return needsReferer;
    }
}