package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

public class BiliPlayHeadersTest {

    @Rule
    public TemporaryFolder tempDir = new TemporaryFolder();

    private BiliMusicSource newEnabledSource() throws IOException {
        File folder = tempDir.newFolder("allmusic-bili");
        Files.write(new File(folder, "bilibili-source.json").toPath(),
                "{\"enabled\":true,\"quality\":\"balanced\",\"searchEnabled\":true}"
                        .getBytes(StandardCharsets.UTF_8));
        BiliMusicSource source = new BiliMusicSource(0L);
        source.reload(folder);
        return source;
    }

    @Test
    public void returnsRefererAndOriginForUposBilibiliCdn() throws IOException {
        BiliMusicSource source = newEnabledSource();

        Map<String, String> comHeaders = source.getPlayHeaders(
                "BV1GJ411x7h7", "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/a.m4a");
        Assert.assertEquals(2, comHeaders.size());
        Assert.assertEquals("https://www.bilibili.com/", comHeaders.get("Referer"));
        Assert.assertEquals("https://www.bilibili.com", comHeaders.get("Origin"));

        Map<String, String> cnHeaders = source.getPlayHeaders(
                "BV1GJ411x7h7", "https://upos-sz-302.bilivideo.cn/a.m4a");
        Assert.assertEquals("https://www.bilibili.com/", cnHeaders.get("Referer"));
        Assert.assertEquals("https://www.bilibili.com", cnHeaders.get("Origin"));
    }

    @Test
    public void returnsEmptyForMcdnAndNonBilibiliUrls() throws IOException {
        BiliMusicSource source = newEnabledSource();

        Assert.assertTrue(source.getPlayHeaders(
                "BV1GJ411x7h7", "https://xy112x34mcdn.bilivideo.cn/a.m4a").isEmpty());
        Assert.assertTrue(source.getPlayHeaders(
                "BV1GJ411x7h7", "https://music.163.com/1.mp3").isEmpty());
        Assert.assertTrue(source.getPlayHeaders(
                "BV1GJ411x7h7", "https://example.com/?q=https://upos.bilivideo.com/a.m4a").isEmpty());
        Assert.assertTrue(source.getPlayHeaders("BV1GJ411x7h7", null).isEmpty());
    }

    @Test
    public void returnsEmptyWhenSourceDisabled() {
        BiliMusicSource disabled = new BiliMusicSource(0L);
        Assert.assertTrue(disabled.getPlayHeaders(
                "BV1GJ411x7h7", "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/a.m4a").isEmpty());
    }

    @Test
    public void signatureUsesOnlyStandardJdkTypes() throws NoSuchMethodException {
        Method method = BiliMusicSource.class.getDeclaredMethod(
                "getPlayHeaders", String.class, String.class);
        Assert.assertEquals(Map.class, method.getReturnType());

        Method backupMethod = BiliMusicSource.class.getDeclaredMethod(
                "getPlayBackupUrls", String.class);
        Assert.assertEquals(List.class, backupMethod.getReturnType());

        for (Method declared : BiliMusicSource.class.getDeclaredMethods()) {
            Assert.assertNotEquals("getPlayHeaderRules", declared.getName());
        }
    }
}
