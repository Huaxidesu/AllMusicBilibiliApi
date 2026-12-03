package io.github.huaxidesu.allmusic.bilibili;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Gson;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * 读取并校验 {@code bilibili-source.json}。
 * <p>
 * 缺失或损坏时一律回落到缺省配置，并在日志中给出一次说明。
 */
public final class SourceConfigLoader {

    private static final String FILE_NAME = "bilibili-source.json";

    private SourceConfigLoader() {
    }

    /**
     * 读取配置。
     *
     * @param folder 数据目录
     * @param notice 提示输出，可为 null
     * @return 有效配置
     */
    public static SourceConfig load(File folder, Notice notice) {
        SourceConfig defaults = SourceConfig.defaults();
        if (folder == null) {
            return defaults;
        }
        File file = new File(folder, FILE_NAME);
        if (!file.isFile()) {
            return defaults;
        }
        String text;
        try {
            text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            say(notice, "读取 " + FILE_NAME + " 失败，使用缺省配置");
            return defaults;
        }
        JsonObject root;
        try {
            JsonElement element = new Gson().fromJson(text, JsonElement.class);
            root = element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            root = null;
        }
        if (root == null) {
            say(notice, FILE_NAME + " 格式无效，使用缺省配置");
            return defaults;
        }

        Quality quality = Quality.parse(string(root, "quality"));
        if (quality == null) {
            quality = defaults.quality();
        }

        boolean searchEnabled = bool(root, "searchEnabled", defaults.searchEnabled());
        int connect = (int) clamp(number(root, "connectTimeoutMillis",
                defaults.connectTimeoutMillis()), 500L, 30_000L);
        int read = (int) clamp(number(root, "readTimeoutMillis",
                defaults.readTimeoutMillis()), 500L, 30_000L);
        int entries = (int) clamp(number(root, "outlineCacheEntries",
                defaults.outlineCacheEntries()), 1L, 4096L);
        long ttl = clamp(number(root, "outlineTtlMillis", defaults.outlineTtlMillis()),
                1_000L, 86_400_000L);
        String backupCdnHost = resolveBackupCdnHost(root, defaults.backupCdnHost(), notice);
        return new SourceConfig(bool(root, "enabled", defaults.enabled()), quality,
                searchEnabled, connect, read, entries, ttl, backupCdnHost);
    }

    private static String resolveBackupCdnHost(JsonObject root, String fallback, Notice notice) {
        String configured = string(root, "backupCdnHost");
        if (configured == null) {
            return fallback;
        }
        String trimmed = configured.trim().toLowerCase(java.util.Locale.ROOT);
        if (trimmed.isEmpty()) {
            return "";
        }
        if (!CdnUrl.isSimpleHost(trimmed) || !CdnUrl.isAllowedHost(trimmed) || trimmed.contains("mcdn.")) {
            say(notice, "backupCdnHost 配置无效，使用默认镜像：" + fallback);
            return fallback;
        }
        return trimmed;
    }

    private static void say(Notice notice, String message) {
        if (notice != null) {
            notice.warn(message);
        }
    }

    private static long clamp(long value, long min, long max) {
        return value < min ? min : (value > max ? max : value);
    }

    private static boolean bool(JsonObject root, String key, boolean fallback) {
        JsonElement element = root.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return element.getAsBoolean();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static long number(JsonObject root, String key, long fallback) {
        JsonElement element = root.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return element.getAsLong();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static String string(JsonObject root, String key) {
        JsonElement element = root.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        return element.getAsString();
    }

    /**
     * 提示输出。
     */
    public interface Notice {
        /**
         * @param message 提示内容
         */
        void warn(String message);
    }
}