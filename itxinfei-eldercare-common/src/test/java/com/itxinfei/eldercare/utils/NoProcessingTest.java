package com.itxinfei.eldercare.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link NoProcessing} 层级编号补全逻辑的单元测试。
 *
 * <p>编号固定 15 位、5 层（每层 3 位），例如：
 * <pre>
 *   第一层：100000000000000
 *   第二层：100001000000000
 *   第三层：100001001000000
 *   第四层：100001001001000
 *   第五层：100001001001001
 * </pre>
 *
 * <p>该类纯字符串运算、不依赖 Spring/Redis，适合作为单测固化行为，防止编号生成回归。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("NoProcessing 层级编号处理")
class NoProcessingTest {

    @Test
    @DisplayName("processString：截掉末尾连续的 000 尾零")
    void processString_stripTrailingZeros() {
        assertEquals("100001001001", NoProcessing.processString("100001001001000"));
        assertEquals("100001001", NoProcessing.processString("100001001000000"));
        assertEquals("100", NoProcessing.processString("100000000000000"));
    }

    @Test
    @DisplayName("processString：末尾非 000 不截断")
    void processString_keepNonZeroTail() {
        assertEquals("100001001001200", NoProcessing.processString("100001001001200"));
        assertEquals("100001001001001", NoProcessing.processString("100001001001001"));
    }

    @Test
    @DisplayName("processString：无尾零编号原样返回")
    void processString_noTrailingZeroAsIs() {
        assertEquals("100001", NoProcessing.processString("100001"));
    }

    @Test
    @DisplayName("createNo：非同级节点（子节点）在末尾补 001")
    void createNo_childNodeAppends001() {
        // 第一层 100 下生成第一个子节点 -> 100001
        assertEquals("100001000000000", NoProcessing.createNo("100000000000000", false));
        // 第四层 100001001001 下生成子节点 -> 100001001001001
        assertEquals("100001001001001", NoProcessing.createNo("100001001001000", false));
    }

    @Test
    @DisplayName("createNo：同级节点（peerNode）末位 +1")
    void createNo_peerNodeIncrements() {
        // 第二层 100001 的同级 -> 100002
        assertEquals("100002000000000", NoProcessing.createNo("100001000000000", true));
        // 第五层 100001001001001 的同级 -> 100001001001002
        assertEquals("100001001001002", NoProcessing.createNo("100001001001001", true));
    }

    @Test
    @DisplayName("createNo：第三层同级递增保持层级宽度")
    void createNo_peerNodeKeepsWidth() {
        assertEquals("100001002000000", NoProcessing.createNo("100001001000000", true));
    }
}
