package io.github.huaxidesu.allmusic.bilibili;

import java.util.Collections;
import java.util.List;

/**
 * 一个稿件的概况。
 */
public final class VideoOutline {

    private final String bvid;
    private final String title;
    private final String author;
    private final String cover;
    private final List<VideoPage> pages;

    public VideoOutline(String bvid, String title, String author, String cover,
                        List<VideoPage> pages) {
        this.bvid = bvid;
        this.title = title;
        this.author = author;
        this.cover = cover;
        this.pages = Collections.unmodifiableList(pages);
    }

    public String bvid() {
        return bvid;
    }

    public String title() {
        return title;
    }

    public String author() {
        return author;
    }

    public String cover() {
        return cover;
    }

    public List<VideoPage> pages() {
        return pages;
    }

    /**
     * 取指定分 P。
     *
     * @param number 分 P 序号
     * @return 对应分 P；不存在时返回 null
     */
    public VideoPage page(int number) {
        for (VideoPage page : pages) {
            if (page.number() == number) {
                return page;
            }
        }
        return null;
    }
}
