package io.github.huaxidesu.allmusic.bilibili;

/**
 * 一条搜索命中。
 */
public final class SearchHit {

    private final String videoId;
    private final String title;
    private final String author;
    private final String duration;

    public SearchHit(String videoId, String title, String author, String duration) {
        this.videoId = videoId;
        this.title = title;
        this.author = author;
        this.duration = duration;
    }

    public String videoId() {
        return videoId;
    }

    public String title() {
        return title;
    }

    public String author() {
        return author;
    }

    public String duration() {
        return duration;
    }
}
