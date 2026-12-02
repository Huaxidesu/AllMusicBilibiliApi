package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class PartRefTest {

    @Test
    public void bareBvKeepsFirstPage() {
        PartRef ref = PartRef.parse("BV1GJ411x7h7");
        assertNotNull(ref);
        assertEquals("BV1GJ411x7h7", ref.videoId());
        assertEquals(1, ref.page());
        assertEquals("BV1GJ411x7h7", ref.queueId());
    }

    @Test
    public void bareBvKeepsOriginalCase() {
        PartRef ref = PartRef.parse("BV1GJ411x7H7");
        assertNotNull(ref);
        assertEquals("BV1GJ411x7H7", ref.videoId());
    }

    @Test
    public void fullUrlKeepsPage() {
        PartRef ref = PartRef.parse("https://www.bilibili.com/video/BV1GJ411x7h7?p=3");
        assertNotNull(ref);
        assertEquals("BV1GJ411x7h7", ref.videoId());
        assertEquals(3, ref.page());
        assertEquals("BV1GJ411x7h7?p=3", ref.queueId());
    }

    @Test
    public void explicitFirstPageKeepsPlainId() {
        PartRef ref = PartRef.parse("https://www.bilibili.com/video/BV1GJ411x7h7?p=1");
        assertNotNull(ref);
        assertEquals(1, ref.page());
        assertEquals("BV1GJ411x7h7", ref.queueId());
    }

    @Test
    public void avAliasIsRecognised() {
        PartRef ref = PartRef.parse("av170001");
        assertNotNull(ref);
        assertEquals("av170001", ref.videoId());
        assertEquals(1, ref.page());
    }

    @Test
    public void zeroAndNegativePagesAreRejected() {
        assertNull(PartRef.parse("BV1GJ411x7h7?p=0"));
        assertNull(PartRef.parse("BV1GJ411x7h7?p=-2"));
    }

    @Test
    public void nonPositivePageTextIsRejected() {
        assertNull(PartRef.parse("BV1GJ411x7h7?p=abc"));
    }

    @Test
    public void unrelatedInputReturnsNull() {
        assertNull(PartRef.parse("晴天"));
        assertNull(PartRef.parse(""));
        assertNull(PartRef.parse(null));
    }

    @Test
    public void queueIdRoundTrips() {
        PartRef ref = PartRef.parse("BV1GJ411x7h7?p=4");
        assertNotNull(ref);
        PartRef again = PartRef.parse(ref.queueId());
        assertNotNull(again);
        assertEquals(4, again.page());
        assertEquals("BV1GJ411x7h7", again.videoId());
    }
}
