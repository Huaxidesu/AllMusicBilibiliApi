package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PlaybackServiceTest {

    private static final long NOW = 1_700_000_000_000L;
    private static final long DEADLINE_SEC = 1_700_005_000L;

    private static String cdnUrl(String host, String path, String extraQuery) {
        String base = "https://" + host + path + "?deadline=" + DEADLINE_SEC;
        return extraQuery == null ? base : base + "&" + extraQuery;
    }

    @Test
    public void keepsRewrittenCnMirrorOfficialFallbacksOriginalCnAndMcdnInOrder() {
        String cnUrl = cdnUrl("cn-hbcd-cu-01-01.bilivideo.cn", "/upgcxcode/1/2/a.m4a", "os=bcache");
        String cosUrl = cdnUrl("upos-sz-mirrorcos.bilivideo.com", "/upgcxcode/1/2/a.m4a", "os=upos");
        String hwUrl = cdnUrl("upos-sz-mirrorhw.bilivideo.com", "/upgcxcode/1/2/a.m4a", "os=upos");
        String mcdnUrl = cdnUrl("xy220x1.mcdn.bilivideo.cn:8082", "/v1/resource/a.m4a", "os=mcdn");

        AudioTrack track = new AudioTrack(30280L, "mp4a.40.2", 96_000L,
                Arrays.asList(cnUrl, cosUrl, hwUrl, mcdnUrl));
        PlaybackService service = new PlaybackService(null, new PlaybackPolicy(),
                SourceConfig.DEFAULT_BACKUP_CDN_HOST);

        List<String> resolved = service.resolveFromTracks(
                Collections.singletonList(track), 180_000L, Quality.BALANCED, NOW);

        assertEquals(5, resolved.size());
        assertTrue(resolved.get(0).startsWith("https://upos-sz-mirrorali.bilivideo.com/"));
        assertEquals(cosUrl, resolved.get(1));
        assertEquals(hwUrl, resolved.get(2));
        assertEquals(cnUrl, resolved.get(3));
        assertEquals(mcdnUrl, resolved.get(4));
    }

    @Test
    public void capsCandidateListAtMaximumLimit() {
        List<String> urls = Arrays.asList(
                cdnUrl("upos-sz-mirrorcos.bilivideo.com", "/upgcxcode/1.m4a", "os=upos"),
                cdnUrl("upos-sz-mirrorali.bilivideo.com", "/upgcxcode/1.m4a", "os=upos"),
                cdnUrl("upos-sz-mirrorhw.bilivideo.com", "/upgcxcode/1.m4a", "os=upos"),
                cdnUrl("upos-sz-mirrorbd.bilivideo.com", "/upgcxcode/1.m4a", "os=upos"),
                cdnUrl("upos-sz-estgcos.bilivideo.com", "/upgcxcode/1.m4a", "os=upos"),
                cdnUrl("upos-sz-estgoss.bilivideo.com", "/upgcxcode/1.m4a", "os=upos"),
                cdnUrl("cn-sh-ct-01-01.bilivideo.cn", "/upgcxcode/1.m4a", "os=bcache"),
                cdnUrl("xy220x2.mcdn.bilivideo.cn:8082", "/v1/resource/1.m4a", "os=mcdn"));
        AudioTrack track = new AudioTrack(30280L, "mp4a.40.2", 96_000L, urls);
        PlaybackService service = new PlaybackService(null, new PlaybackPolicy(),
                SourceConfig.DEFAULT_BACKUP_CDN_HOST);

        List<String> resolved = service.resolveFromTracks(
                Collections.singletonList(track), 180_000L, Quality.BALANCED, NOW);

        assertEquals(PlaybackService.MAX_CANDIDATES, resolved.size());
    }
}
