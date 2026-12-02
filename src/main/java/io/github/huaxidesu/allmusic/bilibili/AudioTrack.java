package io.github.huaxidesu.allmusic.bilibili;

import java.util.Collections;
import java.util.List;

/**
 * 一条未加密的 AAC-LC 音轨及其可用地址。
 */
public final class AudioTrack {

    private final long id;
    private final String codecs;
    private final long bandwidth;
    private final List<String> urls;

    public AudioTrack(long id, String codecs, long bandwidth, List<String> urls) {
        this.id = id;
        this.codecs = codecs;
        this.bandwidth = bandwidth;
        this.urls = Collections.unmodifiableList(urls);
    }

    public long id() {
        return id;
    }

    public String codecs() {
        return codecs;
    }

    public long bandwidth() {
        return bandwidth;
    }

    public List<String> urls() {
        return urls;
    }
}
