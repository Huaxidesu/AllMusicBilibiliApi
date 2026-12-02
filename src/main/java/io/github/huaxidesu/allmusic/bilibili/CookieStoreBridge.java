package io.github.huaxidesu.allmusic.bilibili;

import com.coloryr.allmusic.server.core.AllMusic;
import com.coloryr.allmusic.server.core.objs.CookieObj;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 把 B 站的 Cookie 存入宿主已有的 Cookie 存储。
 * <p>
 * 宿主已在 {@code cookie.json} 持久化该列表并在所有请求中回放，这里复用同一份存储，
 * 避免再维护一套独立的凭据文件。
 */
final class CookieStoreBridge {

    /**
     * 允许写入的域。
     */
    private static final String DOMAIN = "bilibili.com";
    private static final String PATH = "/";

    private CookieStoreBridge() {
    }

    /**
     * 读取当前属于 B 站的条目。
     *
     * @return 条目列表
     */
    static List<CookieJar.Entry> read() {
        List<CookieJar.Entry> entries = new ArrayList<CookieJar.Entry>();
        List<CookieObj> shared = AllMusic.cookie;
        if (shared == null) {
            return entries;
        }
        for (CookieObj item : shared) {
            if (item == null || item.name == null || item.value == null) {
                continue;
            }
            if (!DOMAIN.equalsIgnoreCase(item.domain)) {
                continue;
            }
            entries.add(new CookieJar.Entry(item.name, item.value));
        }
        return entries;
    }

    /**
     * 用一个条目替换全部 B 站条目，并写回宿主存储。
     *
     * @param entries 新条目
     */
    static void write(List<CookieJar.Entry> entries) {
        List<CookieObj> shared = AllMusic.cookie;
        if (shared == null) {
            shared = new ArrayList<CookieObj>();
            AllMusic.cookie = shared;
        }
        Iterator<CookieObj> iterator = shared.iterator();
        while (iterator.hasNext()) {
            CookieObj item = iterator.next();
            if (item != null && DOMAIN.equalsIgnoreCase(item.domain)) {
                iterator.remove();
            }
        }
        for (CookieJar.Entry entry : entries) {
            CookieObj item = new CookieObj();
            item.domain = DOMAIN;
            item.path = PATH;
            item.name = entry.name();
            item.value = entry.value();
            item.hostOnly = false;
            item.httpOnly = true;
            shared.add(item);
        }
        try {
            AllMusic.saveCookie();
        } catch (RuntimeException e) {
            // 宿主未能写盘时保留内存中的条目，回放仍然生效。
            if (AllMusic.log != null) {
                AllMusic.log.data("<light_purple>[Bilibili]<red>写入 cookie.json 失败：" + e.getMessage());
            }
        }
    }
}