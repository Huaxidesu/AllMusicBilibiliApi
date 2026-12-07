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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    private static final int CANDIDATE_CACHE_LIMIT = 16;
    private static final long CANDIDATE_CACHE_TTL_MILLIS = 15_000L;

    private final long clockOffset;
    private final CookieJar cookies = new CookieJar();
    private final Map<String, CachedCandidates> candidateCache =
            new LinkedHashMap<String, CachedCandidates>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedCandidates> eldest) {
                    return size() > CANDIDATE_CACHE_LIMIT;
                }
            };
    private volatile SourceConfig config = SourceConfig.defaults();
    private volatile CatalogGateway gateway;
    private volatile PlaybackService playback;

    private static final class CachedCandidates {
        final List<String> urls;
        final long expiresAt;

        CachedCandidates(List<String> urls, long expiresAt) {
            this.urls = urls;
            this.expiresAt = expiresAt;
        }
    }

    public BiliMusicSource() {
        this(0L);
    }

    BiliMusicSource(long clockOffset) {
        this.clockOffset = clockOffset;
        rebuild();
    }

    private void rebuild() {
        HostCommands.install(this);
        SourceConfig current = this.config;
        BiliHttp http = new BiliHttp(current.connectTimeoutMillis(), current.readTimeoutMillis());
        CatalogGateway created = new CatalogGateway(http,
                new OutlineCache(current.outlineCacheEntries(), current.outlineTtlMillis()),
                this.cookies);
        this.gateway = created;
        this.playback = new PlaybackService(created, new PlaybackPolicy(), current.backupCdnHost());
        synchronized (candidateCache) {
            candidateCache.clear();
        }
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
        cookies.importEntries(CookieStoreBridge.read());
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
        List<String> urls = resolvePlayUrls(id, true);
        return urls.isEmpty() ? null : urls.get(0);
    }

    /**
     * 获取曲目的备用播放地址列表（不含主播放地址）。
     * 故意省略 @Override，以便在旧版宿主 API 包下也能正常编译。
     *
     * @param id 曲目编号
     * @return 按优先级排序的备用播放地址列表
     */
    public List<String> getPlayBackupUrls(String id) {
        List<String> urls = resolvePlayUrls(id, false);
        if (urls.size() <= 1) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(urls.subList(1, urls.size())));
    }

    private List<String> resolvePlayUrls(String id, boolean logOnEmpty) {
        if (!config.enabled()) {
            return Collections.emptyList();
        }
        PartRef ref = PartRef.parse(id);
        if (ref == null) {
            return Collections.emptyList();
        }
        long currentTime = now();
        VideoOutline outline = gateway.outline(ref.videoId(), currentTime);
        if (outline == null) {
            return Collections.emptyList();
        }
        VideoPage page = outline.page(ref.page());
        if (page == null) {
            if (logOnEmpty) {
                log("<red>稿件没有第 " + ref.page() + " 分 P：" + ref.videoId());
            }
            return Collections.emptyList();
        }
        SourceConfig current = this.config;
        String cacheKey = outline.bvid() + "#p" + page.number() + "#" + current.quality();
        synchronized (candidateCache) {
            CachedCandidates cached = candidateCache.get(cacheKey);
            if (cached != null && cached.expiresAt > currentTime) {
                return cached.urls;
            }
        }
        List<String> urls = playback.resolveCandidates(outline.bvid(), page, current.quality(), currentTime);
        if (urls.isEmpty()) {
            if (logOnEmpty) {
                log("<red>没有可用音轨：" + ref.queueId());
            }
            return Collections.emptyList();
        }
        synchronized (candidateCache) {
            candidateCache.put(cacheKey, new CachedCandidates(urls, currentTime + CANDIDATE_CACHE_TTL_MILLIS));
        }
        return urls;
    }

    @Override
    public Map<String, String> getPlayHeaders(String id, String url) {
        if (!config.enabled()) {
            return Collections.emptyMap();
        }
        return HostProfile.headersFor(url);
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
        if (!canManage(sender)) {
            reply(sender, "<red>只有管理员可以管理 B 站 Cookie");
            return;
        }
        CookieCommand command = CookieCommand.parse(args);
        if (command == null) {
            reply(sender, "<red>用法：/music " + HostCommands.NAME + " set <名称> <值>");
            return;
        }
        switch (command.action()) {
            case SET:
                applySet(sender, command);
                break;
            case REMOVE:
                applyRemove(sender, command);
                break;
            case CLEAR:
                cookies.clear();
                persist();
                reply(sender, "<yellow>已清空 B 站 Cookie");
                break;
            case STATUS:
                reply(sender, "<yellow>B 站 Cookie：" + cookies.describe());
                break;
            case IMPORT:
                applyImport(sender, command);
                break;
            default:
                reply(sender, "<yellow>/music " + HostCommands.NAME
                        + " set <名称> <值> | remove <名称> | import <name=value; ...>"
                        + " | clear | status");
                break;
        }
    }

    /**
     * 判断执行者是否有权修改 Cookie。
     *
     * @param sender 执行者
     * @return 允许时返回 true
     */
    private boolean canManage(Object sender) {
        if (sender == null) {
            // 控制台调用时宿主没有玩家对象。
            return true;
        }
        boolean op = AllMusic.side != null && AllMusic.side.checkPermission(sender);
        String playerName = null;
        try {
            java.lang.reflect.Method method = sender.getClass().getMethod("getName");
            Object value = method.invoke(sender);
            playerName = value == null ? null : value.toString();
        } catch (Exception ignored) {
            playerName = null;
        }
        java.util.Set<String> admins = AllMusic.getConfig() == null
                ? null : AllMusic.getConfig().adminList;
        return CookieGate.allowed(playerName, admins, op, false);
    }

    private void applySet(Object sender, CookieCommand command) {
        if (!cookies.set(command.name(), command.value())) {
            reply(sender, "<red>名称或值为空");
            return;
        }
        persist();
        reply(sender, "<green>已写入 " + command.name() + "，当前共 " + cookies.size() + " 项");
    }

    private void applyRemove(Object sender, CookieCommand command) {
        if (!cookies.remove(command.name())) {
            reply(sender, "<red>没有名为 " + command.name() + " 的 Cookie");
            return;
        }
        persist();
        reply(sender, "<green>已移除 " + command.name() + "，当前共 " + cookies.size() + " 项");
    }

    private void applyImport(Object sender, CookieCommand command) {
        if (!cookies.applyRaw(command.value())) {
            reply(sender, "<red>没有可导入的内容");
            return;
        }
        persist();
        reply(sender, "<green>已导入，当前共 " + cookies.size() + " 项");
    }

    private void persist() {
        CookieStoreBridge.write(cookies.exportEntries());
        gateway.invalidateSearchKey();
    }

    private void reply(Object sender, String message) {
        log(message);
        if (AllMusic.side != null && sender != null) {
            AllMusic.side.sendMessage(sender, "<light_purple>[Bilibili]" + message);
        }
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