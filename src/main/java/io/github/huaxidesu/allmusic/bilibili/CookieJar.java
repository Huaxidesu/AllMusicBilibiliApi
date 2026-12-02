package io.github.huaxidesu.allmusic.bilibili;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 一组按插入顺序保存的 Cookie。
 * <p>
 * 只负责拼装请求头与记录条目，不涉及磁盘读写；持久化由宿主完成。
 */
public final class CookieJar {

    private final Map<String, String> entries = new LinkedHashMap<String, String>();

    /**
     * 设置一个 Cookie。
     *
     * @param name  名称
     * @param value 值
     * @return 写入成功时返回 true
     */
    public synchronized boolean set(String name, String value) {
        if (name == null || value == null) {
            return false;
        }
        String key = name.trim();
        String text = value.trim();
        if (key.isEmpty() || text.isEmpty()) {
            return false;
        }
        entries.put(key, text);
        return true;
    }

    /**
     * 删除一个 Cookie。
     *
     * @param name 名称
     * @return 原本存在时返回 true
     */
    public synchronized boolean remove(String name) {
        if (name == null) {
            return false;
        }
        return entries.remove(name.trim()) != null;
    }

    /**
     * 清空全部 Cookie。
     */
    public synchronized void clear() {
        entries.clear();
    }

    /**
     * 批量写入形如 {@code name=value; name2=value2} 的内容。
     *
     * @param raw 原始内容
     * @return 至少写入一条时返回 true
     */
    public synchronized boolean applyRaw(String raw) {
        if (raw == null) {
            return false;
        }
        boolean changed = false;
        for (String segment : raw.split(";")) {
            int split = segment.indexOf('=');
            if (split <= 0) {
                continue;
            }
            if (set(segment.substring(0, split), segment.substring(split + 1))) {
                changed = true;
            }
        }
        return changed;
    }

    /**
     * 导入条目。
     *
     * @param source 条目列表
     */
    public synchronized void importEntries(List<Entry> source) {
        if (source == null) {
            return;
        }
        for (Entry entry : source) {
            set(entry.name, entry.value);
        }
    }

    /**
     * 导出条目。
     *
     * @return 当前条目副本
     */
    public synchronized List<Entry> exportEntries() {
        List<Entry> copy = new ArrayList<Entry>();
        for (Map.Entry<String, String> item : entries.entrySet()) {
            copy.add(new Entry(item.getKey(), item.getValue()));
        }
        return copy;
    }

    /**
     * 生成请求头。
     *
     * @return 请求头的值；没有条目时返回 null
     */
    public synchronized String header() {
        if (entries.isEmpty()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> item : entries.entrySet()) {
            if (builder.length() > 0) {
                builder.append("; ");
            }
            builder.append(item.getKey()).append('=').append(item.getValue());
        }
        return builder.toString();
    }

    /**
     * 判断是否含有某个 Cookie。
     *
     * @param name 名称
     * @return 存在时返回 true
     */
    public synchronized boolean has(String name) {
        return name != null && entries.containsKey(name.trim());
    }

    public synchronized int size() {
        return entries.size();
    }

    /**
     * 生成不含值的描述，便于输出到日志。
     *
     * @return 名称与长度
     */
    public synchronized String describe() {
        if (entries.isEmpty()) {
            return "未设置";
        }
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> item : entries.entrySet()) {
            if (builder.length() > 0) {
                builder.append('、');
            }
            builder.append(item.getKey()).append("(长度 ")
                    .append(item.getValue().length()).append(')');
        }
        return builder.toString();
    }

    /**
     * 一个 Cookie 条目。
     */
    public static final class Entry {
        private final String name;
        private final String value;

        Entry(String name, String value) {
            this.name = name;
            this.value = value;
        }

        public String name() {
            return name;
        }

        public String value() {
            return value;
        }
    }
}
