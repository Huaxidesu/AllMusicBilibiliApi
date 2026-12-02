package io.github.huaxidesu.allmusic.bilibili;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

/**
 * 把 B 站接口响应转换为本子源的数据结构。
 * <p>
 * 只在解析失败时返回空值或空列表，不抛出异常，调用方按有无线索决定后续行为。
 */
public final class CatalogParser {

    /**
     * AAC-LC 的编码标识。
     */
    private static final String AAC_LC = "mp4a.40.2";

    private CatalogParser() {
    }

    /**
     * 解析稿件信息。
     *
     * @param body 接口返回的 JSON
     * @return 稿件概况；无有效分 P 时返回 null
     */
    public static VideoOutline parseView(String body) {
        JsonObject root = readObject(body);
        if (root == null || !isSuccess(root)) {
            return null;
        }
        JsonObject data = object(root, "data");
        if (data == null) {
            return null;
        }
        String bvid = string(data, "bvid");
        if (bvid == null || bvid.isEmpty()) {
            return null;
        }
        JsonArray pages = array(data, "pages");
        if (pages == null) {
            return null;
        }
        List<VideoPage> parsed = new ArrayList<>();
        for (JsonElement element : pages) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject page = element.getAsJsonObject();
            long cid = number(page, "cid");
            if (cid <= 0L) {
                continue;
            }
            parsed.add(new VideoPage((int) number(page, "page"), cid,
                    text(string(page, "part")), number(page, "duration")));
        }
        if (parsed.isEmpty()) {
            return null;
        }
        JsonObject owner = object(data, "owner");
        return new VideoOutline(bvid, text(string(data, "title")),
                text(owner == null ? null : string(owner, "name")),
                toHttps(string(data, "pic")), parsed);
    }

    /**
     * 解析音轨列表。
     *
     * @param body 接口返回的 JSON
     * @return 未加密 AAC-LC 音轨；没有可用轨时返回空列表
     */
    public static List<AudioTrack> parseAudio(String body) {
        List<AudioTrack> tracks = new ArrayList<>();
        JsonObject root = readObject(body);
        if (root == null || !isSuccess(root)) {
            return tracks;
        }
        JsonObject data = object(root, "data");
        JsonObject dash = data == null ? null : object(data, "dash");
        JsonArray audio = dash == null ? null : array(dash, "audio");
        if (audio == null) {
            return tracks;
        }
        for (JsonElement element : audio) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject item = element.getAsJsonObject();
            String codecs = string(item, "codecs");
            if (!isAacLc(codecs)) {
                continue;
            }
            List<String> urls = new ArrayList<>();
            addUrl(urls, string(item, "baseUrl"));
            addUrl(urls, string(item, "base_url"));
            JsonArray backups = array(item, "backupUrl");
            if (backups == null) {
                backups = array(item, "backup_url");
            }
            if (backups != null) {
                for (JsonElement backup : backups) {
                    if (backup.isJsonPrimitive()) {
                        addUrl(urls, backup.getAsString());
                    }
                }
            }
            if (urls.isEmpty()) {
                continue;
            }
            tracks.add(new AudioTrack(number(item, "id"), codecs, number(item, "bandwidth"), urls));
        }
        return tracks;
    }

    /**
     * 解析搜索结果。
     *
     * @param body 接口返回的 JSON
     * @return 命中列表；失败时返回空列表
     */
    public static List<SearchHit> parseSearch(String body) {
        List<SearchHit> hits = new ArrayList<>();
        JsonObject root = readObject(body);
        if (root == null || !isSuccess(root)) {
            return hits;
        }
        JsonObject data = object(root, "data");
        JsonArray result = data == null ? null : array(data, "result");
        if (result == null) {
            return hits;
        }
        for (JsonElement element : result) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject item = element.getAsJsonObject();
            String bvid = string(item, "bvid");
            String aid = string(item, "aid");
            String id = bvid;
            if (id == null || id.isEmpty()) {
                id = aid == null || aid.isEmpty() ? null : "av" + aid;
            }
            if (id == null) {
                continue;
            }
            hits.add(new SearchHit(id, stripTags(string(item, "title")),
                    text(string(item, "author")), text(string(item, "duration"))));
        }
        return hits;
    }

    /**
     * 去除搜索结果标题中的高亮标记。
     *
     * @param raw 原始标题
     * @return 纯文本标题
     */
    private static String stripTags(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("<[^>]*>", "").replace("&amp;", "&").trim();
    }

    /**
     * 读取 data 对象中的字段。
     *
     * @param body 接口返回的 JSON
     * @param key  字段名
     * @return 字段值；无法读取时返回 null
     */
    public static String dataField(String body, String key) {
        JsonObject root = readObject(body);
        if (root == null) {
            return null;
        }
        JsonObject data = object(root, "data");
        return data == null ? null : string(data, key);
    }

    /**
     * 读取导航响应中的字段。
     *
     * @param body 接口返回的 JSON
     * @param key  字段名
     * @return 字段值；无法读取时返回 null
     */
    public static String navField(String body, String key) {
        JsonObject root = readObject(body);
        if (root == null) {
            return null;
        }
        // 未登录时接口返回 -101，但混淆键仍会给出，不按登录状态过滤。
        JsonObject data = object(root, "data");
        JsonObject wbi = data == null ? null : object(data, "wbi_img");
        return wbi == null ? null : string(wbi, key);
    }

    /**
     * 判断编码标识是否为 AAC-LC。
     *
     * @param codecs 编码标识
     * @return 是 AAC-LC 时返回 true
     */
    public static boolean isAacLc(String codecs) {
        return codecs != null && codecs.toLowerCase(java.util.Locale.ROOT).contains(AAC_LC);
    }

    private static void addUrl(List<String> urls, String url) {
        if (url == null) {
            return;
        }
        String trimmed = url.trim();
        if (trimmed.isEmpty() || urls.contains(trimmed)) {
            return;
        }
        urls.add(toHttps(trimmed));
    }

    private static String toHttps(String url) {
        if (url == null) {
            return null;
        }
        if (url.startsWith("http://")) {
            return "https://" + url.substring("http://".length());
        }
        return url;
    }

    private static JsonObject readObject(String body) {
        if (body == null) {
            return null;
        }
        String text = body.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            JsonElement element = new Gson().fromJson(text, JsonElement.class);
            return element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean isSuccess(JsonObject root) {
        return number(root, "code") == 0L;
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static JsonArray array(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
    }

    private static String string(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : null;
    }

    private static long number(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return 0L;
        }
        try {
            return element.getAsLong();
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}