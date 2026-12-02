package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class WbiSignerTest {

    @Test
    public void extractsKeyFromUrlPath() {
        assertEquals("7cd084941338484aae1ad9425b84077c",
                WbiSigner.keyFromUrl("https://i0.hdslb.com/bfs/wbi/7cd084941338484aae1ad9425b84077c.png"));
    }

    @Test
    public void rejectsUrlWithoutName() {
        assertNull(WbiSigner.keyFromUrl("https://i0.hdslb.com/bfs/wbi/"));
        assertNull(WbiSigner.keyFromUrl(null));
    }

    @Test
    public void mixinKeyFollowsPermutation() {
        String img = "7cd084941338484aae1ad9425b84077c7cd084941338484a";
        String sub = "4932caff0ff746eab6f01bf08b70ac454932caff0ff746ea";
        String raw = img + sub;
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            expected.append(raw.charAt(WbiSigner.PERMUTATION[i]));
        }
        assertEquals(expected.toString(), WbiSigner.mixinKey(img, sub));
        assertEquals(32, WbiSigner.mixinKey(img, sub).length());
    }

    @Test
    public void mixinKeyNullWhenSourceTooShort() {
        assertNull(WbiSigner.mixinKey("short", "also-short"));
    }

    @Test
    public void signatureIsStableAndIgnoresWbiKeyField() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("keyword", "晴天");
        params.put("page", "1");
        params.put("w_rid", "old");
        params.put("wts", "old");
        String k = "0123456789abcdef0123456789abcdef";
        String signed = WbiSigner.signature(params, k, 1700000000L);
        assertEquals(signed, WbiSigner.signature(params, k, 1700000000L));
        assertEquals(32, signed.length());
    }

    @Test
    public void differentTimestampChangesSignature() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("keyword", "a");
        String k = "0123456789abcdef0123456789abcdef";
        assertEquals(true, !WbiSigner.signature(params, k, 1L)
                .equals(WbiSigner.signature(params, k, 2L)));
    }

    @Test
    public void spaceIsEncodedAsPercentTwenty() {
        assertEquals("a%20b", WbiSigner.encode("a b"));
    }

    @Test
    public void unreservedCharactersArePreserved() {
        assertEquals("a-b_c.d", WbiSigner.encode("a-b_c.d"));
    }

    @Test
    public void parenthesesAreEncoded() {
        assertEquals("%28x%29", WbiSigner.encode("(x)"));
    }
}