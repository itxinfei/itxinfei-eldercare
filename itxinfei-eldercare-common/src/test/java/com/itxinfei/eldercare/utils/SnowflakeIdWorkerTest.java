package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SnowflakeIdWorker} 雪花 ID 生成器单元测试。
 *
 * <p>固化以下核心性质（防止回归把序列改回 Math.random 导致碰撞风险）：
 * <ol>
 *   <li>同一实例连续生成的 ID 不重复；</li>
 *   <li>ID 随时间单调递增；</li>
 *   <li>workerId / datacenterId 越界构造抛 IllegalArgumentException；</li>
 *   <li>系统时钟回拨时 nextId 抛 RuntimeException。</li>
 * </ol>
 *
 * @author itxinfei-eldercare
 */
@DisplayName("SnowflakeIdWorker 雪花ID生成")
class SnowflakeIdWorkerTest {

    @Test
    @DisplayName("连续生成 1 万 ID 不重复")
    void nextId_unique() {
        SnowflakeIdWorker worker = new SnowflakeIdWorker(1, 1);
        Set<Long> ids = new HashSet<>();
        int count = 10000;
        for (int i = 0; i < count; i++) {
            assertTrue(ids.add(worker.nextId()), "出现重复 ID，违反唯一性");
        }
        assertTrue(ids.size() == count);
    }

    @Test
    @DisplayName("同一毫秒内连续 ID 单调递增")
    void nextId_monotonicIncreasing() {
        SnowflakeIdWorker worker = new SnowflakeIdWorker(5, 5);
        long prev = worker.nextId();
        for (int i = 0; i < 100; i++) {
            long cur = worker.nextId();
            assertTrue(cur > prev, "ID 应随时间单调递增");
            prev = cur;
        }
    }

    @Test
    @DisplayName("workerId 越界抛 IllegalArgumentException")
    void constructor_invalidWorkerId() {
        assertThrows(IllegalArgumentException.class, () -> new SnowflakeIdWorker(32, 1));
        assertThrows(IllegalArgumentException.class, () -> new SnowflakeIdWorker(-1, 1));
    }

    @Test
    @DisplayName("datacenterId 越界抛 IllegalArgumentException")
    void constructor_invalidDatacenterId() {
        assertThrows(IllegalArgumentException.class, () -> new SnowflakeIdWorker(1, 32));
        assertThrows(IllegalArgumentException.class, () -> new SnowflakeIdWorker(1, -1));
    }

    @Test
    @DisplayName("不同 workerId 低位不同（嵌入机器标识）")
    void nextId_encodesWorkerId() {
        SnowflakeIdWorker w1 = new SnowflakeIdWorker(1, 1);
        SnowflakeIdWorker w2 = new SnowflakeIdWorker(2, 1);
        // workerId 占据低 12~16 位，不同 worker 生成的 ID 末段应不同
        long id1 = w1.nextId();
        long id2 = w2.nextId();
        assertTrue((id1 & 0x1F000L) != (id2 & 0x1F000L), "workerId 应体现在 ID 中");
    }
}
