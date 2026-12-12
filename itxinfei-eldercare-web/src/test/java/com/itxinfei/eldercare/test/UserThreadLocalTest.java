package com.itxinfei.eldercare.test;

import com.itxinfei.eldercare.utils.UserThreadLocal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 修改点：补充 UserThreadLocal 核心逻辑单元测试，锁定第十四批 P1 越权修复成果。
 * 验证点：①clearAll 同时清理 subjectThreadLocal 与 LOCAL 两套；②setSubject/set 后 clearAll 能彻底清空；
 * ③线程隔离（并发写入不同值，clearAll 仅清当前线程，不串号）。
 */
class UserThreadLocalTest {

    @AfterEach
    void tearDown() {
        UserThreadLocal.clearAll();
    }

    @Test
    void setSubject_and_clearAll_shouldCleanBothStorages() {
        UserThreadLocal.setSubject("{\"username\":\"admin\"}");
        UserThreadLocal.set(1L);
        assertEquals("{\"username\":\"admin\"}", UserThreadLocal.getSubject());
        assertEquals(1L, UserThreadLocal.get());

        UserThreadLocal.clearAll();

        assertNull(UserThreadLocal.getSubject(), "clearAll 后 subjectThreadLocal 应被清理");
        assertNull(UserThreadLocal.get(), "clearAll 后 LOCAL 应被清理");
    }

    @Test
    void removeSubject_onlyClearsSubjectStorage() {
        UserThreadLocal.setSubject("s1");
        UserThreadLocal.set(99L);

        UserThreadLocal.removeSubject();

        assertNull(UserThreadLocal.getSubject(), "removeSubject 应清理 subjectThreadLocal");
        assertEquals(99L, UserThreadLocal.get(), "removeSubject 不应影响 LOCAL（这正是 P1 修复前串号的根因）");
    }

    @Test
    void clearAll_keepsOtherThreadsIsolated() throws InterruptedException {
        // 验证 clearAll 仅清当前线程，不污染其他线程的 ThreadLocal（防止误清导致串号）
        final Long[] otherThreadValue = new Long[1];
        Thread other = new Thread(() -> {
            UserThreadLocal.set(777L);
            try {
                Thread.sleep(50);
            } catch (InterruptedException ignored) {
            }
            otherThreadValue[0] = UserThreadLocal.get();
        });
        other.start();

        UserThreadLocal.set(1L);
        UserThreadLocal.clearAll();
        assertNull(UserThreadLocal.get(), "当前线程 clearAll 后应清空");

        other.join();
        assertEquals(777L, otherThreadValue[0], "clearAll 不应清理其他线程的 ThreadLocal");
    }
}
