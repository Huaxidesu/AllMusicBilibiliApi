package io.github.huaxidesu.allmusic.bilibili;

import com.coloryr.allmusic.server.core.AllMusic;
import com.coloryr.allmusic.server.core.IMusicApi;
import com.coloryr.allmusic.server.core.music.LyricSave;
import com.coloryr.allmusic.server.core.objs.SearchMusicObj;
import com.coloryr.allmusic.server.core.objs.music.SearchPageObj;
import com.coloryr.allmusic.server.core.objs.music.SongInfoObj;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * AllMusic 的 B 站音乐源。
 * <p>
 * 只实现宿主接口所需的适配工作；输入解析、接口访问与选轨分别在各自组件内完成。
 */
public final class BiliMusicSource implements IMusicApi {

    /**
     * 宿主使用的音乐源编号。
     */
    static final String SOURCE_ID = "bilibili";

    private static final int PAGE_SIZE = 10;

    private final long clockOffset;
    private volatile SourceConfig config = SourceConfig.defaults();
    private volatile CatalogGateway gateway;
    private volatile PlaybackService playback;

    public BiliMusicSource() {
        this(0L);
    }

    BiliMusicSource(long clockOffset) {
        this.clockOffset = clockOffset;
        rebuild();
    }

    private void rebuild() {
        SourceConfig current = this.config;
        BiliHttp http = new BiliHttp(current.connectTimeoutMillis(), current.readTimeoutMillis());
        CatalogGateway created = new CatalogGateway(http,
                new OutlineCache(current.outlineCacheEntries(), current.outlineTtlMillis()));
        this.gateway = created;
        this.playback = new PlaybackService(created, new PlaybackPolicy());
    }

    @Override
    public void reload(File path) {
        SourceConfig loaded = SourceConfigLoader.load(path, new SourceConfigLoader.Notice() {
            @Override
            public void warn(String message) {
                log("<yellow>" + message);
            }
        });
        this.config = loaded;
        rebuild();
        log("<yellow>子源状态：" + (loaded.enabled() ? "已启用" : "未启用")
                + "，音质档位：" + loaded.quality().name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public String getId() {
        return SOURCE_ID;
    }

    @Override
    public SongInfoObj getMusic(String id, String player, boolean isList) {
        if (!config.enabled()) {
            log("<red>子源未启用，请在 bilibili-source.json 中开启");
            return null;
        }
        PartRef ref = PartRef.parse(id);
        if (ref == null) {
            return null;
        }
        VideoOutline outline = gateway.outline(ref.videoId(), now());
        if (outline == null) {
            log("<red>无法读取稿件信息：" + ref.videoId());
            return null;
        }
        VideoPage page = outline.page(ref.page());
        if (page == null) {
            log("<red>稿件没有第 " + ref.page() + " 分 P：" + ref.videoId());
            return null;
        }
        String name = page.part() == null || page.part().isEmpty()
                ? outline.title() : outline.title() + " - " + page.part();
        return new SongInfoObj(outline.author(), name, ref.queueId(), "", player,
                "Bilibili", isList, page.durationMillis(), outline.cover(),
                false, null, SOURCE_ID);
    }

    @Override
    public SearchPageObj search(String[] args) {
        String keyword = join(args);
        if (!config.enabled() || !config.searchEnabled() || keyword.isEmpty()) {
            return new SearchPageObj(new ArrayList<SearchMusicObj>(), 0, SOURCE_ID);
        }
        List<SearchHit> hits = gateway.search(keyword);
        List<SearchMusicObj> music = new ArrayList<>();
        for (SearchHit hit : hits) {
            music.add(new SearchMusicObj(hit.videoId(), hit.title(), hit.author(), hit.duration()));
        }
        int pages = music.isEmpty() ? 0 : Math.max(1, (music.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        return new SearchPageObj(music, pages, SOURCE_ID);
    }

    @Override
    public void setList(String id, Object sender) {
        log("<yellow>暂不支持 B 站歌单");
    }

    @Override
    public LyricSave getLyric(String id) {
        return new LyricSave();
    }

    @Override
    public String getPlayUrl(String id) {
        if (!config.enabled()) {
            return null;
        }
        PartRef ref = PartRef.parse(id);
        if (ref == null) {
            return null;
        }
        VideoOutline outline = gateway.outline(ref.videoId(), now());
        if (outline == null) {
            return null;
        }
        VideoPage page = outline.page(ref.page());
        if (page == null) {
            log("<red>稿件没有第 " + ref.page() + " 分 P：" + ref.videoId());
            return null;
        }
        String url = playback.resolve(outline.bvid(), page, config.quality(), now());
        if (url == null) {
            log("<red>没有可用音轨：" + ref.queueId());
        }
        return url;
    }

    @Override
    public String getMusicId(String arg) {
        PartRef ref = PartRef.parse(arg);
        return ref == null ? arg : ref.queueId();
    }

    @Override
    public boolean checkId(String id) {
        return PartRef.parse(id) != null;
    }

    @Override
    public boolean isBusy() {
        return false;
    }

    @Override
    public void command(Object sender, String name, String[] args) {
        log("<yellow>B 站子源没有自定义命令");
    }

    @Override
    public List<String> tab(Object sender, String name, String[] args) {
        return Collections.emptyList();
    }

    private long now() {
        return System.currentTimeMillis() + clockOffset;
    }

    private static String join(String[] args) {
        if (args == null || args.length == 0) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString().trim();
    }

    private static void log(String message) {
        if (AllMusic.log != null) {
            AllMusic.log.data("<light_purple>[Bilibili]" + message);
        }
    }
}