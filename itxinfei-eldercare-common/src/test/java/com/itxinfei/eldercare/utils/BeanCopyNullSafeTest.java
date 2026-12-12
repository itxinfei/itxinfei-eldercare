package com.itxinfei.eldercare.utils;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 护理计划更新逻辑的回归测试。
 *
 * <p>本次修复前 {@code NursingPlanServiceImpl.update} 直接将 DTO 转成的实体做全字段 UPDATE，
 * 当 DTO 未传 {@code planName}/{@code sortNo} 等字段时会被 {@code BeanUtil.toBean} 置为 null，
 * 进而把数据库中已有字段覆盖为 NULL。
 *
 * <p>修复方案：以数据库现有对象为基底，仅用 {@code BeanUtil.copyProperties(dto, base, true)}
 * （ignoreNullValue=true）覆盖非空字段。本测试固化「忽略 null 值、保留原有值」的性质，
 * 防止回归把未传字段清零。
 *
 * @author itxinfei-eldercare
 */
@DisplayName("Bean 拷贝忽略 null 值")
class BeanCopyNullSafeTest {

    /** 模拟护理计划实体 */
    public static class Plan {
        private String planName;
        private Integer sortNo;
        private Integer status;

        public String getPlanName() {
            return planName;
        }

        public void setPlanName(String planName) {
            this.planName = planName;
        }

        public Integer getSortNo() {
            return sortNo;
        }

        public void setSortNo(Integer sortNo) {
            this.sortNo = sortNo;
        }

        public Integer getStatus() {
            return status;
        }

        public void setStatus(Integer status) {
            this.status = status;
        }
    }

    @Test
    @DisplayName("以DB值为基，仅覆盖DTO非空字段，不把未传字段置NULL")
    void copyProperties_keepExistingWhenSourceNull() {
        // 数据库现有对象（已有值）
        Plan existing = new Plan();
        existing.setPlanName("基础护理计划");
        existing.setSortNo(3);
        existing.setStatus(1);

        // DTO 只传了 status，未传 planName / sortNo（应为 null）
        Plan dto = new Plan();
        dto.setPlanName(null);
        dto.setSortNo(null);
        dto.setStatus(2);

        // 修复后的等价逻辑：以 existing 为基底，只覆盖非空字段
        Plan merged = BeanUtil.toBean(existing, Plan.class);
        BeanUtil.copyProperties(dto, merged, CopyOptions.create().ignoreNullValue());

        // 未传字段必须保留 DB 原值，不能为 NULL
        assertEquals("基础护理计划", merged.getPlanName(), "planName 不应被清空为 NULL");
        assertEquals(3, merged.getSortNo(), "sortNo 不应被清空为 NULL");
        // 已传字段应被更新
        assertEquals(2, merged.getStatus(), "status 应更新为新值");
    }

    @Test
    @DisplayName("DTO 全量非空时正常覆盖所有字段")
    void copyProperties_overrideAllWhenSourceNonNull() {
        Plan existing = new Plan();
        existing.setPlanName("旧名称");
        existing.setSortNo(1);
        existing.setStatus(1);

        Plan dto = new Plan();
        dto.setPlanName("新名称");
        dto.setSortNo(9);
        dto.setStatus(2);

        Plan merged = BeanUtil.toBean(existing, Plan.class);
        BeanUtil.copyProperties(dto, merged, CopyOptions.create().ignoreNullValue());

        assertEquals("新名称", merged.getPlanName());
        assertEquals(9, merged.getSortNo());
        assertEquals(2, merged.getStatus());
    }
}
