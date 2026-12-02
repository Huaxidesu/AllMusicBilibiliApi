package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class OutlineCacheTest {

    private static VideoOutline sample(String bvid) {
        List<VideoPage> pages = new ArrayList<>();
        pages.add(new VideoPage(1, 11L, "p1", 60L));
        pages.add(new VideoPage(2, 22L, "p2", 90L));
        return new VideoOutline(bvid, "t", "a", "c", pages);
    }

    @Test
    public void secondLookupUsesCache() {
        AtomicInteger loads = new AtomicInteger();
        OutlineCache cache = new OutlineCache(4, 60_000L);
        VideoOutline first = cache.get("BV1", 0L, new OutlineCache.Loader() {
            @Override
            public VideoOutline load(String bvid) {
                loads.incrementAndGet();
                return sample(bvid);
            }
        });
        VideoOutline second = cache.get("BV1", 10L, new OutlineCache.Loader() {
            @Override
            public VideoOutline load(String bvid) {
                loads.incrementAndGet();
                return sample(bvid);
            }
        });
        assertTrue(first == second);
        assertEquals(1, loads.get());
    }

    @Test
    public void expiredEntryReloads() {
        AtomicInteger loads = new AtomicInteger();
        OutlineCache cache = new OutlineCache(4, 1_000L);
        OutlineCache.Loader loader = new OutlineCache.Loader() {
            @Override
            public VideoOutline load(String bvid) {
                loads.incrementAndGet();
                return sample(bvid);
            }
        };
        cache.get("BV1", 0L, loader);
        cache.get("BV1", 5_000L, loader);
        assertEquals(2, loads.get());
    }

    @Test
    public void failedLoadIsNotCached() {
        AtomicInteger loads = new AtomicInteger();
        OutlineCache cache = new OutlineCache(4, 60_000L);
        OutlineCache.Loader failing = new OutlineCache.Loader() {
            @Override
            public VideoOutline load(String bvid) {
                loads.incrementAndGet();
                return null;
            }
        };
        assertNull(cache.get("BV1", 0L, failing));
        assertNull(cache.get("BV1", 1L, failing));
        assertEquals(2, loads.get());
    }

    @Test
    public void sizeLimitEvictsOldest() {
        OutlineCache cache = new OutlineCache(2, 60_000L);
        OutlineCache.Loader loader = new OutlineCache.Loader() {
            @Override
            public VideoOutline load(String bvid) {
                return sample(bvid);
            }
        };
        cache.get("A", 0L, loader);
        cache.get("B", 1L, loader);
        cache.get("C", 2L, loader);
        assertEquals(2, cache.size());
    }

    @Test
    public void concurrentLookupsIssueOneLoad() throws Exception {
        final AtomicInteger loads = new AtomicInteger();
        final CountDownLatch inside = new CountDownLatch(1);
        final OutlineCache cache = new OutlineCache(4, 60_000L);
        OutlineCache.Loader slow = new OutlineCache.Loader() {
            @Override
            public VideoOutline load(String bvid) {
                loads.incrementAndGet();
                inside.countDown();
                try {
                    Thread.sleep(200L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return sample(bvid);
            }
        };
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<VideoOutline>> futures = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            futures.add(pool.submit(new java.util.concurrent.Callable<VideoOutline>() {
                @Override
                public VideoOutline call() {
                    return cache.get("BV1", 0L, slow);
                }
            }));
        }
        inside.await(2, TimeUnit.SECONDS);
        for (Future<VideoOutline> future : futures) {
            assertTrue(future.get(5, TimeUnit.SECONDS) != null);
        }
        pool.shutdownNow();
        assertEquals(1, loads.get());
    }
}
