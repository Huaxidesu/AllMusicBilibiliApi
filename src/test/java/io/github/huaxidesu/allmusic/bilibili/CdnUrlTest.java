package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CdnUrlTest {

    private static final long NOW = 1_700_000_000_000L;

    @Test
    public void acceptsKnownCdnHost() {
        CdnUrl url = CdnUrl.parse("https://xy1.mcdn.bilivideo.cn:8082/v1/x.m4s?deadline=1", NOW);
        assertTrue(url.trustedHost());
        assertTrue(url.https());
        assertEquals(8082, url.port());
    }

    @Test
    public void rejectsLookAlikeHost() {
        CdnUrl url = CdnUrl.parse("https://bilivideo.cn.evil.example/x.m4s", NOW);
        assertFalse(url.trustedHost());
    }

    @Test
    public void rejectsSuffixTrap() {
        CdnUrl url = CdnUrl.parse("https://notbilivideo.cn/x.m4s", NOW);
        assertFalse(url.trustedHost());
    }

    @Test
    public void rejectsSubdomainOfUnexpectedHost() {
        CdnUrl url = CdnUrl.parse("https://evil.bilibili.com.cn/x.m4s", NOW);
        assertFalse(url.trustedHost());
    }

    @Test
    public void readsDeadlineSeconds() {
        long deadline = NOW / 1000L + 3600L;
        CdnUrl url = CdnUrl.parse("https://xy1.mcdn.bilivideo.cn/v1/x.m4s?deadline=" + deadline, NOW);
        assertEquals(deadline * 1000L, url.usableUntil());
    }

    @Test
    public void missingDeadlineLeavesNoValidity() {
        CdnUrl url = CdnUrl.parse("https://xy1.mcdn.bilivideo.cn/v1/x.m4s", NOW);
        assertEquals(0L, url.usableUntil());
    }

    @Test
    public void defaultsToStandardPort() {
        CdnUrl url = CdnUrl.parse("https://xy1.mcdn.bilivideo.cn/x.m4s", NOW);
        assertEquals(443, url.port());
    }

    @Test
    public void plainHttpIsNotSecure() {
        CdnUrl url = CdnUrl.parse("http://xy1.mcdn.bilivideo.cn/x.m4s", NOW);
        assertFalse(url.https());
        assertNull(url.secureUrl());
    }

    @Test
    public void secureUrlKeepsQuery() {
        CdnUrl url = CdnUrl.parse("https://a.bilivideo.com/x.m4s?token=1&deadline=2", NOW);
        assertEquals("https://a.bilivideo.com/x.m4s?token=1&deadline=2", url.secureUrl());
    }

    @Test
    public void malformedInputReturnsNull() {
        assertNull(CdnUrl.parse(null, NOW));
        assertNull(CdnUrl.parse("", NOW));
        assertNull(CdnUrl.parse("not a url", NOW));
        assertNull(CdnUrl.parse("ftp://a.bilivideo.com/x", NOW));
    }
}
