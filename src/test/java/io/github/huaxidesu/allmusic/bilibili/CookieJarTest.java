package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CookieJarTest {

    private static CookieJar sample() {
        return new CookieJar();
    }

    @Test
    public void emptyJarHasNoHeader() {
        CookieJar jar = sample();
        assertNull(jar.header());
        assertEquals(0, jar.size());
    }

    @Test
    public void setBuildsHeader() {
        CookieJar jar = sample();
        assertTrue(jar.set("SESSDATA", "abc"));
        assertEquals("SESSDATA=abc", jar.header());
    }

    @Test
    public void overwriteReplacesValue() {
        CookieJar jar = sample();
        jar.set("SESSDATA", "old");
        jar.set("SESSDATA", "new");
        assertEquals("SESSDATA=new", jar.header());
        assertEquals(1, jar.size());
    }

    @Test
    public void pairsAreJoinedWithSemicolons() {
        CookieJar jar = sample();
        jar.set("a", "1");
        jar.set("b", "2");
        assertEquals("a=1; b=2", jar.header());
    }

    @Test
    public void blankInputRejected() {
        CookieJar jar = sample();
        assertFalse(jar.set("", "v"));
        assertFalse(jar.set("k", "  "));
        assertFalse(jar.set(null, "v"));
        assertEquals(0, jar.size());
    }

    @Test
    public void valueIsTrimmed() {
        CookieJar jar = sample();
        jar.set("k", "  v  ");
        assertEquals("k=v", jar.header());
    }

    @Test
    public void removeAndClear() {
        CookieJar jar = sample();
        jar.set("a", "1");
        jar.set("b", "2");
        assertTrue(jar.remove("a"));
        assertFalse(jar.remove("a"));
        assertEquals(1, jar.size());
        jar.clear();
        assertEquals(0, jar.size());
        assertNull(jar.header());
    }

    @Test
    public void describeDoesNotLeakValue() {
        CookieJar jar = sample();
        jar.set("SESSDATA", "supersecretvalue");
        String info = jar.describe();
        assertTrue(info.contains("SESSDATA"));
        assertFalse(info.contains("supersecretvalue"));
    }

    @Test
    public void parseRawHeader() {
        CookieJar jar = sample();
        assertTrue(jar.applyRaw("buvid3=x; SESSDATA=y; bili_jct=z"));
        assertEquals(3, jar.size());
        assertEquals("buvid3=x; SESSDATA=y; bili_jct=z", jar.header());
    }

    @Test
    public void parseSkipsBrokenSegments() {
        CookieJar jar = sample();
        assertTrue(jar.applyRaw("SESSDATA=ok; broken; =novalue; other=1"));
        assertEquals(2, jar.size());
    }

    @Test
    public void parseEmptyReturnsFalse() {
        CookieJar jar = sample();
        assertFalse(jar.applyRaw(""));
        assertFalse(jar.applyRaw(null));
    }

    @Test
    public void entriesRoundTrip() {
        CookieJar source = sample();
        source.set("a", "1");
        source.set("b", "2");
        CookieJar target = sample();
        target.importEntries(source.exportEntries());
        assertEquals(source.header(), target.header());
    }

    @Test
    public void entriesKeepInsertionOrder() {
        CookieJar jar = sample();
        jar.set("z", "1");
        jar.set("a", "2");
        List<String> names = new ArrayList<String>();
        for (CookieJar.Entry entry : jar.exportEntries()) {
            names.add(entry.name());
        }
        assertEquals("z", names.get(0));
        assertEquals("a", names.get(1));
    }
}
