package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class RefererFreePreferenceTest {

    private static final long NOW = 1_000_000L;
    private static final long DURATION = 120_000L;

    private static AudioCandidate cand(String url, int port, long bw, boolean needsReferer, int order) {
        return new AudioCandidate(bw, url, true, true, port,
                NOW + DURATION + 600_000L, order, needsReferer);
    }

    @Test
    public void refererFreeHostWinsOverStandardPort() {
        // 443 主机需要 Referer，8082 的 mcdn 不需要；旧客户端没有该头时应选后者。
        List<AudioCandidate> pool = Arrays.asList(
                cand("https://upos-sz-mirrorcos.bilivideo.com/a", 443, 96_000, true, 0),
                cand("https://xy220.mcdn.bilivideo.cn:8082/b", 8082, 96_000, false, 1));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("https://xy220.mcdn.bilivideo.cn:8082/b",
                policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void refererHostUsedWhenNothingElseAvailable() {
        List<AudioCandidate> pool = Arrays.asList(
                cand("https://upos-sz-mirrorcos.bilivideo.com/a", 443, 96_000, true, 0));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("https://upos-sz-mirrorcos.bilivideo.com/a",
                policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void refererFreeBeatsRefererEvenAtLowerBandwidth() {
        List<AudioCandidate> pool = Arrays.asList(
                cand("https://upos-sz-mirrorcos.bilivideo.com/a", 443, 154_000, true, 0),
                cand("https://xy1.mcdn.bilivideo.cn:8082/b", 8082, 87_000, false, 1));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("https://xy1.mcdn.bilivideo.cn:8082/b",
                policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }
}
