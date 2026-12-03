package io.github.huaxidesu.allmusic.bilibili;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 从候选地址中选出本次播放使用的那一条。
 * <p>
 * 该类只做数据决策，不访问网络也不读取系统时间，便于离线验证。
 */
public final class PlaybackPolicy {

    /**
     * 均衡档的目标码率，单位 bit/s。
     */
    static final long BALANCED_TARGET = 96_000L;

    /**
     * 地址有效期相对曲目时长的余量，单位毫秒。
     */
    static final long VALIDITY_MARGIN = 120_000L;

    /**
     * 优先使用的标准 HTTPS 端口。
     */
    static final int STANDARD_PORT = 443;

    /**
     * 选择地址。
     *
     * @param candidates 接口返回的全部候选
     * @param quality    音质档位
     * @param nowMillis  判定时刻
     * @param durationMillis 曲目时长
     * @return 选中的候选；没有合格地址时返回 null
     */
    public AudioCandidate choose(List<AudioCandidate> candidates, Quality quality,
                                 long nowMillis, long durationMillis) {
        List<AudioCandidate> eligible = filter(candidates, nowMillis, durationMillis);
        if (eligible.isEmpty()) {
            return null;
        }
        // 优先官方 CDN 节点（避开易卡死/限速的 mcdn PCDN 节点）；客户端已支持携带 Referer。
        List<AudioCandidate> officialCdn = new ArrayList<>();
        for (AudioCandidate candidate : eligible) {
            if (candidate.needsReferer()) {
                officialCdn.add(candidate);
            }
        }
        List<AudioCandidate> base = officialCdn.isEmpty() ? eligible : officialCdn;

        List<AudioCandidate> standard = new ArrayList<>();
        for (AudioCandidate candidate : base) {
            if (candidate.port() == STANDARD_PORT) {
                standard.add(candidate);
            }
        }
        List<AudioCandidate> pool = standard.isEmpty() ? base : standard;
        Collections.sort(pool, ordering(quality == Quality.HIGH ? Quality.HIGH : Quality.BALANCED));
        return pool.get(0);
    }

    private List<AudioCandidate> filter(List<AudioCandidate> candidates, long nowMillis,
                                        long durationMillis) {
        List<AudioCandidate> eligible = new ArrayList<>();
        if (candidates == null) {
            return eligible;
        }
        long requiredUntil = nowMillis + durationMillis + VALIDITY_MARGIN;
        for (AudioCandidate candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            if (!candidate.https() || !candidate.trustedHost()) {
                continue;
            }
            if (candidate.bandwidthBits() <= 0L) {
                continue;
            }
            if (candidate.usableUntilMillis() < requiredUntil) {
                continue;
            }
            eligible.add(candidate);
        }
        return eligible;
    }

    private Comparator<AudioCandidate> ordering(final Quality quality) {
        return new Comparator<AudioCandidate>() {
            @Override
            public int compare(AudioCandidate left, AudioCandidate right) {
                if (quality == Quality.HIGH) {
                    int byBandwidth = Long.compare(right.bandwidthBits(), left.bandwidthBits());
                    if (byBandwidth != 0) {
                        return byBandwidth;
                    }
                } else {
                    long leftDistance = Math.abs(left.bandwidthBits() - BALANCED_TARGET);
                    long rightDistance = Math.abs(right.bandwidthBits() - BALANCED_TARGET);
                    if (leftDistance != rightDistance) {
                        return Long.compare(leftDistance, rightDistance);
                    }
                    int byBandwidth = Long.compare(left.bandwidthBits(), right.bandwidthBits());
                    if (byBandwidth != 0) {
                        return byBandwidth;
                    }
                }
                int byValidity = Long.compare(right.usableUntilMillis(), left.usableUntilMillis());
                if (byValidity != 0) {
                    return byValidity;
                }
                return Integer.compare(left.order(), right.order());
            }
        };
    }
}