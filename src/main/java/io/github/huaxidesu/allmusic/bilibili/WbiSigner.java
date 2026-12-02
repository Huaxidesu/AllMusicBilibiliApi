package io.github.huaxidesu.allmusic.bilibili;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.TreeMap;

/**
 * B 站搜索接口的签名工具。
 * <p>
 * 搜索接口要求把参数按固定顺序拼接后与混淆串做摘要，缺少签名的请求只会返回凭证占位。
 */
public final class WbiSigner {

    /**
     * 取键时的置换表，属接口约定常量，与任何具体实现的代码结构无关。
     */
    static final int[] PERMUTATION = {
        46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
        27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
        37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
        22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
    };

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private WbiSigner() {
    }

    /**
     * 取混淆键。
     *
     * @param imageUrl 导航接口给出的图片地址
     * @param subUrl   导航接口给出的子地址
     * @return 混淆键；参数不完整时返回 null
     */
    public static String mixinKey(String imageUrl, String subUrl) {
        String image = keyName(imageUrl);
        String sub = keyName(subUrl);
        if (image == null || sub == null) {
            return null;
        }
        String raw = image + sub;
        StringBuilder builder = new StringBuilder(32);
        for (int i = 0; i < 32; i++) {
            int index = PERMUTATION[i];
            if (index >= raw.length()) {
                return null;
            }
            builder.append(raw.charAt(index));
        }
        return builder.toString();
    }

    /**
     * 取键名：地址取文件名，裸键名按原样使用。
     *
     * @param value 地址或键名
     * @return 键名；为空时返回 null
     */
    static String keyName(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.indexOf('/') < 0) {
            return trimmed;
        }
        return keyFromUrl(trimmed);
    }

    /**
     * 从图片地址取键名。
     *
     * @param url 图片地址
     * @return 去掉扩展名的文件名；无法取出时返回 null
     */
    public static String keyFromUrl(String url) {
        if (url == null) {
            return null;
        }
        int slash = url.lastIndexOf('/');
        if (slash < 0 || slash + 1 >= url.length()) {
            return null;
        }
        String name = url.substring(slash + 1);
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.isEmpty() ? null : name;
    }

    /**
     * 计算签名。
     *
     * @param params    查询参数
     * @param mixinKey  混淆键
     * @param timestamp 秒级时间戳
     * @return 32 位摘要
     */
    public static String signature(Map<String, String> params, String mixinKey, long timestamp) {
        Map<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            if ("w_rid".equals(key) || "wts".equals(key)) {
                continue;
            }
            String value = entry.getValue() == null ? "" : entry.getValue();
            sorted.put(key, value.replace("!", "").replace("'", "")
                    .replace("(", "").replace(")", "").replace("*", ""));
        }
        sorted.put("wts", Long.toString(timestamp));
        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            if (query.length() > 0) {
                query.append('&');
            }
            query.append(entry.getKey()).append('=').append(encode(entry.getValue()));
        }
        return md5(query.toString() + mixinKey);
    }

    /**
     * 按搜索接口要求编码参数值。
     *
     * @param value 原值
     * @return 编码结果
     */
    static String encode(String value) {
        try {
            String encoded = URLEncoder.encode(value, "UTF-8");
            return encoded.replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return value;
        }
    }

    private static String md5(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            char[] out = new char[bytes.length * 2];
            for (int i = 0; i < bytes.length; i++) {
                int v = bytes[i] & 0xFF;
                out[i * 2] = HEX[v >>> 4];
                out[i * 2 + 1] = HEX[v & 0x0F];
            }
            return new String(out);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 unavailable", e);
        }
    }
}