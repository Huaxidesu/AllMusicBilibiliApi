package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PlaybackPolicyTest {

    private static final long NOW = 1_000_000L;
    private static final long DURATION = 180_000L;

    private static AudioCandidate ok(long bandwidth, String url, int order) {
        return new AudioCandidate(bandwidth, url, true, true, 443,
                NOW + DURATION + 600_000L, order);
    }

    @Test
    public void balancedPrefersClosestToNinetySixKbps() {
        List<AudioCandidate> pool = Arrays.asList(
                ok(320_000, "a", 0), ok(132_000, "b", 1), ok(99_000, "c", 2));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("c", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void balancedTiesChooseLowerBandwidth() {
        List<AudioCandidate> pool = Arrays.asList(
                ok(90_000, "low", 0), ok(102_000, "high", 1));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("low", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void highTakesHighestBandwidth() {
        List<AudioCandidate> pool = Arrays.asList(
                ok(96_000, "a", 0), ok(192_000, "b", 1), ok(64_000, "c", 2));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("b", policy.choose(pool, Quality.HIGH, NOW, DURATION).url());
    }

    @Test
    public void insecureAndUntrustedCandidatesAreDropped() {
        List<AudioCandidate> pool = Arrays.asList(
                new AudioCandidate(96_000, "http", false, true, 443, NOW + 10_000_000L, 0),
                new AudioCandidate(96_000, "host", true, false, 443, NOW + 10_000_000L, 1),
                ok(96_000, "good", 2));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("good", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void expiredCandidateIsDropped() {
        List<AudioCandidate> pool = Arrays.asList(
                new AudioCandidate(96_000, "soon", true, true, 443, NOW + 60_000L, 0),
                ok(96_000, "later", 1));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("later", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void standardPortWinsOverHighPort() {
        List<AudioCandidate> pool = Arrays.asList(
                new AudioCandidate(96_000, "high-port", true, true, 8082, NOW + 20_000_000L, 0),
                new AudioCandidate(96_000, "standard", true, true, 443, NOW + 10_000_000L, 1));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("standard", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void highPortUsedWhenNoStandardPortCandidate() {
        List<AudioCandidate> pool = Arrays.asList(
                new AudioCandidate(96_000, "high-port", true, true, 8082, NOW + 20_000_000L, 0));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("high-port", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void longerValidityWinsWithinSameBandwidth() {
        List<AudioCandidate> pool = Arrays.asList(
                new AudioCandidate(96_000, "short", true, true, 443, NOW + DURATION + 300_000L, 0),
                new AudioCandidate(96_000, "long", true, true, 443, NOW + DURATION + 900_000L, 1));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("long", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void responseOrderBreaksRemainingTies() {
        List<AudioCandidate> pool = Arrays.asList(
                ok(96_000, "first", 0), ok(96_000, "second", 1));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertEquals("first", policy.choose(pool, Quality.BALANCED, NOW, DURATION).url());
    }

    @Test
    public void emptyPoolReturnsNull() {
        PlaybackPolicy policy = new PlaybackPolicy();
        assertNull(policy.choose(new ArrayList<AudioCandidate>(), Quality.BALANCED, NOW, DURATION));
    }

    @Test
    public void nullPoolReturnsNull() {
        PlaybackPolicy policy = new PlaybackPolicy();
        assertNull(policy.choose(null, Quality.BALANCED, NOW, DURATION));
    }

    @Test
    public void expiryMustCoverDurationAndMargin() {
        List<AudioCandidate> pool = Arrays.asList(
                new AudioCandidate(96_000, "barely", true, true, 443, NOW + DURATION + 1_000L, 0));
        PlaybackPolicy policy = new PlaybackPolicy();
        assertNull(policy.choose(pool, Quality.BALANCED, NOW, DURATION));
    }

    @Test
    public void qualityParsesKnownNames() {
        assertEquals(Quality.BALANCED, Quality.parse("balanced"));
        assertEquals(Quality.HIGH, Quality.parse("high"));
        assertEquals(Quality.HIGH, Quality.parse(" HIGH "));
        assertNull(Quality.parse("unknown"));
        assertNull(Quality.parse(null));
    }

    @Test
    public void chooseAllPrioritizesDistinctHostsBeforeDuplicatesAndMcdn() {
        List<AudioCandidate> pool = Arrays.asList(
                new AudioCandidate(96_000, "https://upos-sz-mirrorcos.bilivideo.com/96.m4a",
                        true, true, 443, NOW + DURATION + 600_000L, 0, true),
                new AudioCandidate(132_000, "https://upos-sz-mirrorcos.bilivideo.com/132.m4a",
                        true, true, 443, NOW + DURATION + 600_000L, 1, true),
                new AudioCandidate(132_000, "https://upos-sz-mirrorali.bilivideo.com/132.m4a",
                        true, true, 443, NOW + DURATION + 600_000L, 2, true),
                new AudioCandidate(96_000, "https://xy220.mcdn.bilivideo.cn:8082/mcdn.m4a",
                        true, true, 8082, NOW + DURATION + 600_000L, 3, false),
                new AudioCandidate(64_000, "https://upos-sz-mirrorhw.bilivideo.com/64.m4a",
                        true, true, 443, NOW + DURATION + 600_000L, 4, true));
        PlaybackPolicy policy = new PlaybackPolicy();
        List<AudioCandidate> ranked = policy.chooseAll(pool, Quality.BALANCED, NOW, DURATION);
        assertEquals(5, ranked.size());
        assertEquals("https://upos-sz-mirrorcos.bilivideo.com/96.m4a", ranked.get(0).url());
        assertEquals("https://upos-sz-mirrorhw.bilivideo.com/64.m4a", ranked.get(1).url());
        assertEquals("https://upos-sz-mirrorali.bilivideo.com/132.m4a", ranked.get(2).url());
        assertEquals("https://xy220.mcdn.bilivideo.cn:8082/mcdn.m4a", ranked.get(3).url());
        assertEquals("https://upos-sz-mirrorcos.bilivideo.com/132.m4a", ranked.get(4).url());
        assertTrue(ranked.get(3).url().contains("mcdn."));
    }
}
