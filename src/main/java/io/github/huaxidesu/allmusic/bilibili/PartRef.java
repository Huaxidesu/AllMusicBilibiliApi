package io.github.huaxidesu.allmusic.bilibili;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 一次点歌所指向的视频与分 P。
 * <p>
 * 输入可能是裸编号，也可能带 {@code p} 参数。全部分析都在这里完成，其他组件只接收
 * 已规范化的结果。
 */
public final class PartRef {

    private static final Pattern BV = Pattern.compile("BV[0-9A-Za-z]{10}");
    private static final Pattern AV = Pattern.compile("av[0-9]{1,20}", Pattern.CASE_INSENSITIVE);
    private static final Pattern PAGE = Pattern.compile("[?&]p=([0-9]{1,9})(?:[&#]|$)");

    private final String videoId;
    private final int page;

    private PartRef(String videoId, int page) {
        this.videoId = videoId;
        this.page = page;
    }

    /**
     * 分析点歌输入。
     *
     * @param raw 玩家输入的编号或链接
     * @return 规范化的引用；输入不是 B 站视频时返回 null
     */
    public static PartRef parse(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }

        Matcher bv = BV.matcher(text);
        if (bv.find()) {
            Integer page = readPage(text);
            if (page == null) {
                return null;
            }
            return new PartRef(bv.group(), page);
        }

        Matcher av = AV.matcher(text);
        if (av.find()) {
            Integer page = readPage(text);
            if (page == null) {
                return null;
            }
            return new PartRef(av.group().toLowerCase(Locale.ROOT), page);
        }
        return null;
    }

    private static Integer readPage(String text) {
        int marker = text.indexOf("p=");
        if (marker < 0) {
            return 1;
        }
        // 参数存在却读不出正整数时拒绝，避免把错误输入当成第 1 页。
        Matcher matcher = PAGE.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        try {
            int page = Integer.parseInt(matcher.group(1));
            return page > 0 ? page : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String videoId() {
        return videoId;
    }

    public int page() {
        return page;
    }

    public boolean isAvAlias() {
        return videoId.startsWith("av");
    }

    /**
     * 队列中保存的歌曲编号。
     *
     * @return 首页沿用裸编号，其余分 P 附带 {@code p} 参数
     */
    public String queueId() {
        return page == 1 ? videoId : videoId + "?p=" + page;
    }
}
