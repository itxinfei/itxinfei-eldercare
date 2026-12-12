package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link UserThreadLocal} 线程局部变量工具单元测试。
 *
 * <p>固化行为（含历史安全修复点）：
 * <ol>
 *   <li>同一线程 set/get 隔离；remove 后回到初始 null；</li>
 *   <li>getMgtUserId 对非法 JSON / 空串容错返回 null（不抛异常，防串号）；</li>
 *   <li>clearAll() 同时清理两套 ThreadLocal（管理端 subject + 小程序端 user）；</li>
 *   <li>两套 ThreadLocal 互不影响，避免越权/用户串号。</li>
 * </ol>
 *
 * @author itxinfei-eldercare
 */
@DisplayName("UserThreadLocal 线程变量")
class UserThreadLocalTest {

    @AfterEach
    void tearDown() {
        UserThreadLocal.clearAll();
    }

    @Test
    @DisplayName("set/get：同一线程可读回写入值")
    void setAndGet_sameThread() {
        UserThreadLocal.set(123L);
        assertEquals(123L, UserThreadLocal.get());
        assertEquals(123L, UserThreadLocal.getUserId());
    }

    @Test
    @DisplayName("remove：清理后读取回归 null")
    void remove_returnsNullAfterRemove() {
        UserThreadLocal.set(1L);
        UserThreadLocal.remove();
        assertNull(UserThreadLocal.get());
        assertNull(UserThreadLocal.getUserId());
    }

    @Test
    @DisplayName("subject set/get：管理端用户主题隔离")
    void subject_setAndGet() {
        String subject = "{\"id\":42}";
        UserThreadLocal.setSubject(subject);
        assertEquals(subject, UserThreadLocal.getSubject());
    }

    @Test
    @DisplayName("getMgtUserId：合法 JSON 解析出 id")
    void getMgtUserId_validJson() {
        UserThreadLocal.setSubject("{\"id\":88}");
        assertEquals(88L, UserThreadLocal.getMgtUserId());
    }

    @Test
    @DisplayName("getMgtUserId：空/非法 JSON 容错返回 null（不抛异常）")
    void getMgtUserId_invalidJsonReturnsNull() {
        UserThreadLocal.setSubject("");
        assertNull(UserThreadLocal.getMgtUserId(), "空串应容错返回 null");

        UserThreadLocal.setSubject("not-a-json");
        assertNull(UserThreadLocal.getMgtUserId(), "非法 JSON 应容错返回 null");

        UserThreadLocal.setSubject(null);
        assertNull(UserThreadLocal.getMgtUserId(), "未设置应返回 null");
    }

    @Test
    @DisplayName("clearAll：同时清理 subject 与 user 两套 ThreadLocal")
    void clearAll_clearsBoth() {
        UserThreadLocal.setSubject("{\"id\":1}");
        UserThreadLocal.set(999L);
        UserThreadLocal.clearAll();
        assertNull(UserThreadLocal.getSubject(), "clearAll 应清理 subject");
        assertNull(UserThreadLocal.get(), "clearAll 应清理 user");
        assertNull(UserThreadLocal.getMgtUserId(), "clearAll 后管理端 id 应为 null");
    }

    @Test
    @DisplayName("两套 ThreadLocal 相互独立（小程序端不影响管理端）")
    void twoThreadLocals_independent() {
        UserThreadLocal.set(111L);          // 小程序端
        assertNull(UserThreadLocal.getMgtUserId(), "未设置 subject 时管理端 id 应为 null");
        UserThreadLocal.setSubject("{\"id\":222}"); // 管理端
        assertEquals(111L, UserThreadLocal.get(), "小程序端 id 不应被管理端覆盖");
        assertEquals(222L, UserThreadLocal.getMgtUserId(), "管理端 id 应独立解析");
    }
}
