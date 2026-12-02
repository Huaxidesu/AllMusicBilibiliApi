package io.github.huaxidesu.allmusic.bilibili;

import java.util.HashMap;
import java.util.Map;

/**
 * 稿件概况的有界缓存。
 * <p>
 * 同一稿件的并发查询只发出一次加载请求；加载失败不写入缓存。
 */
public final class OutlineCache {

    /**
     * 加载一个稿件的概况。
     */
    public interface Loader {
        /**
         * @param bvid 规范化的稿件编号
         * @return 概况；失败时返回 null
         */
        VideoOutline load(String bvid);
    }

    private static final class Entry {
        private final VideoOutline outline;
        private final long expiresAt;

        private Entry(VideoOutline outline, long expiresAt) {
            this.outline = outline;
            this.expiresAt = expiresAt;
        }
    }

    private final int capacity;
    private final long ttlMillis;
    private final Map<String, Entry> entries = new HashMap<>();
    private final Map<String, Object> loading = new HashMap<>();

    public OutlineCache(int capacity, long ttlMillis) {
        this.capacity = capacity;
        this.ttlMillis = ttlMillis;
    }

    /**
     * 取稿件概况，必要时加载。
     *
     * @param bvid   规范化的稿件编号
     * @param now    当前时刻，用于判断过期
     * @param loader 加载器
     * @return 概况；加载失败时返回 null
     */
    public VideoOutline get(String bvid, long now, Loader loader) {
        if (bvid == null) {
            return null;
        }
        synchronized (this) {
            Entry existing = entries.get(bvid);
            if (existing != null && existing.expiresAt > now) {
                return existing.outline;
            }
            entries.remove(bvid);
        }

        Object gate;
        boolean owner = false;
        synchronized (this) {
            gate = loading.get(bvid);
            if (gate == null) {
                gate = new Object();
                loading.put(bvid, gate);
                owner = true;
            }
        }
        if (!owner) {
            // 等待正在进行的加载结束，避免同一稿件重复请求。
            synchronized (gate) {
                while (true) {
                    synchronized (this) {
                        Entry shared = entries.get(bvid);
                        if (shared != null) {
                            return shared.outline;
                        }
                        if (!loading.containsKey(bvid)) {
                            return null;
                        }
                    }
                    try {
                        gate.wait(1000L);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return null;
                    }
                }
            }
        }

        VideoOutline loaded = null;
        try {
            loaded = loader.load(bvid);
        } finally {
            synchronized (this) {
                loading.remove(bvid);
                if (loaded != null) {
                    if (entries.size() >= capacity) {
                        evictOldest();
                    }
                    entries.put(bvid, new Entry(loaded, now + ttlMillis));
                }
            }
            synchronized (gate) {
                gate.notifyAll();
            }
        }
        return loaded;
    }

    private void evictOldest() {
        String oldestKey = null;
        long oldestExpiry = Long.MAX_VALUE;
        for (Map.Entry<String, Entry> entry : entries.entrySet()) {
            if (entry.getValue().expiresAt < oldestExpiry) {
                oldestExpiry = entry.getValue().expiresAt;
                oldestKey = entry.getKey();
            }
        }
        if (oldestKey != null) {
            entries.remove(oldestKey);
        }
    }

    public synchronized int size() {
        return entries.size();
    }
}
