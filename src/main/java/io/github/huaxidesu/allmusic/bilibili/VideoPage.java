package io.github.huaxidesu.allmusic.bilibili;

/**
 * 稿件中的一个分 P。
 */
public final class VideoPage {

    private final int number;
    private final long cid;
    private final String part;
    private final long durationSeconds;

    public VideoPage(int number, long cid, String part, long durationSeconds) {
        this.number = number;
        this.cid = cid;
        this.part = part;
        this.durationSeconds = durationSeconds;
    }

    public int number() {
        return number;
    }

    public long cid() {
        return cid;
    }

    public String part() {
        return part;
    }

    public long durationSeconds() {
        return durationSeconds;
    }

    public long durationMillis() {
        return durationSeconds * 1000L;
    }
}
