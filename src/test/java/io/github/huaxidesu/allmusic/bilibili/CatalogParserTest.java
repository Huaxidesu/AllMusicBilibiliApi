package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CatalogParserTest {

    private static final String VIEW = "{\"code\":0,\"data\":{"
            + "\"bvid\":\"BV1GJ411x7h7\",\"title\":\"示例稿件\","
            + "\"owner\":{\"name\":\"作者\"},\"pic\":\"http://i0.hdslb.com/a.jpg\","
            + "\"pages\":["
            + "{\"page\":1,\"cid\":111,\"part\":\"第一段\",\"duration\":120},"
            + "{\"page\":2,\"cid\":222,\"part\":\"第二段\",\"duration\":95}]}}";

    @Test
    public void parsesPagesWithCidAndDuration() {
        VideoOutline outline = CatalogParser.parseView(VIEW);
        assertNotNull(outline);
        assertEquals("BV1GJ411x7h7", outline.bvid());
        assertEquals("示例稿件", outline.title());
        assertEquals("作者", outline.author());
        assertEquals("https://i0.hdslb.com/a.jpg", outline.cover());
        List<VideoPage> pages = outline.pages();
        assertEquals(2, pages.size());
        assertEquals(1, pages.get(0).number());
        assertEquals(111L, pages.get(0).cid());
        assertEquals(120L, pages.get(0).durationSeconds());
        assertEquals(2, pages.get(1).number());
        assertEquals(222L, pages.get(1).cid());
    }

    @Test
    public void selectsExistingPage() {
        VideoOutline outline = CatalogParser.parseView(VIEW);
        assertNotNull(outline);
        assertNotNull(outline.page(2));
        assertEquals(222L, outline.page(2).cid());
        assertNull(outline.page(3));
        assertNull(outline.page(0));
    }

    @Test
    public void rejectsNonZeroCode() {
        String body = "{\"code\":-404,\"message\":\"not found\"}";
        assertNull(CatalogParser.parseView(body));
    }

    @Test
    public void rejectsMissingPages() {
        String body = "{\"code\":0,\"data\":{\"bvid\":\"BV1\",\"pages\":[]}}";
        assertNull(CatalogParser.parseView(body));
    }

    @Test
    public void rejectsBrokenJson() {
        assertNull(CatalogParser.parseView("{not json"));
        assertNull(CatalogParser.parseView(""));
        assertNull(CatalogParser.parseView(null));
    }

    private static final String PLAYURL = "{\"code\":0,\"data\":{\"dash\":{\"audio\":["
            + "{\"id\":30216,\"baseUrl\":\"https://a.example.com/x.m4s\",\"codecs\":\"mp4a.40.5\","
            + "\"bandwidth\":67000,\"backupUrl\":[\"https://b.example.com/x.m4s\"]},"
            + "{\"id\":30232,\"baseUrl\":\"https://a.example.com/y.m4s\",\"codecs\":\"mp4a.40.2\","
            + "\"bandwidth\":99000,\"backupUrl\":[]},"
            + "{\"id\":30280,\"baseUrl\":\"https://a.example.com/z.m4s\",\"codecs\":\"mp4a.40.2\","
            + "\"bandwidth\":192000,\"backupUrl\":[\"https://b.example.com/z.m4s\"]}]}}}";

    @Test
    public void keepsOnlyAacLcTracks() {
        List<AudioTrack> tracks = CatalogParser.parseAudio(PLAYURL);
        assertEquals(2, tracks.size());
        for (AudioTrack track : tracks) {
            assertEquals("mp4a.40.2", track.codecs());
        }
    }

    @Test
    public void collectsPrimaryAndBackupUrls() {
        List<AudioTrack> tracks = CatalogParser.parseAudio(PLAYURL);
        AudioTrack high = tracks.get(1);
        assertEquals(30280L, high.id());
        assertEquals(192000L, high.bandwidth());
        assertEquals(2, high.urls().size());
        assertEquals("https://a.example.com/z.m4s", high.urls().get(0));
    }

    @Test
    public void fallsBackToSnakeCaseUrlField() {
        String body = "{\"code\":0,\"data\":{\"dash\":{\"audio\":["
                + "{\"id\":1,\"base_url\":\"https://a.example.com/s.m4s\","
                + "\"codecs\":\"mp4a.40.2\",\"bandwidth\":96000}]}}}";
        List<AudioTrack> tracks = CatalogParser.parseAudio(body);
        assertEquals(1, tracks.size());
        assertEquals("https://a.example.com/s.m4s", tracks.get(0).urls().get(0));
    }

    @Test
    public void skipsTracksWithoutUsableUrl() {
        String body = "{\"code\":0,\"data\":{\"dash\":{\"audio\":["
                + "{\"id\":1,\"baseUrl\":\"\",\"codecs\":\"mp4a.40.2\",\"bandwidth\":96000},"
                + "{\"id\":2,\"baseUrl\":\"https://a.example.com/t.m4s\","
                + "\"codecs\":\"mp4a.40.2\",\"bandwidth\":96000}]}}}";
        List<AudioTrack> tracks = CatalogParser.parseAudio(body);
        assertEquals(1, tracks.size());
        assertEquals(2L, tracks.get(0).id());
    }

    @Test
    public void emptyAudioListWhenDashMissing() {
        assertTrue(CatalogParser.parseAudio("{\"code\":0,\"data\":{}}").isEmpty());
        assertTrue(CatalogParser.parseAudio("{\"code\":-400,\"data\":{}}").isEmpty());
        assertTrue(CatalogParser.parseAudio(null).isEmpty());
    }

    @Test
    public void detectsAacLcCodec() {
        assertTrue(CatalogParser.isAacLc("mp4a.40.2"));
        assertFalse(CatalogParser.isAacLc("mp4a.40.5"));
        assertFalse(CatalogParser.isAacLc("ec-3"));
        assertFalse(CatalogParser.isAacLc(null));
    }
}
