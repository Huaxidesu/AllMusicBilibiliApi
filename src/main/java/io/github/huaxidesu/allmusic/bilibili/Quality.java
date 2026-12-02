package io.github.huaxidesu.allmusic.bilibili;

import java.util.Locale;

/**
 * 音质档位。
 */
public enum Quality {

    /**
     * 一般听感与体积均衡。
     */
    BALANCED,

    /**
     * 取可用音轨中的最高码率。
     */
    HIGH;

    /**
     * 分析配置中的档位名。
     *
     * @param raw 配置值
     * @return 匹配的档位；无法识别时返回 null
     */
    public static Quality parse(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim().toLowerCase(Locale.ROOT);
        if ("balanced".equals(text)) {
            return BALANCED;
        }
        if ("high".equals(text)) {
            return HIGH;
        }
        return null;
    }
}
