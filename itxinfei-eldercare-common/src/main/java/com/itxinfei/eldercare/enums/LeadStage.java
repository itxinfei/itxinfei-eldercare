package com.itxinfei.eldercare.enums;

import lombok.Getter;

/**
 * 线索漏斗阶段枚举（14.5.96 / FR-3.23.01）。
 * <p>
 * 阶段枚举与迁移表为**建议值**（竞品原文未给，Q-188 待业务确认），
 * 2026-11-25 拍板采用 0～5 含「已关闭」终态。迁移只允许沿
 * {@link #canTransitTo(LeadStage)} 限定的边前进，禁止回退与跳级
 * （如 0 → 4 直接拒绝，见 F14-1 否定断言）。
 *
 * @author itxinfei-eldercare
 */
@Getter
public enum LeadStage {

    /** 0 新线索 */
    NEW(0, "新线索"),

    /** 1 已联系 */
    CONTACTED(1, "已联系"),

    /** 2 意向 */
    INTENT(2, "意向"),

    /** 3 到访 */
    VISITED(3, "到访"),

    /** 4 转化 */
    CONVERTED(4, "转化"),

    /** 5 已关闭（终态，不计入转化） */
    CLOSED(5, "已关闭");

    /** 阶段码（库内存储值） */
    private final int code;

    /** 阶段名称 */
    private final String name;

    LeadStage(int code, String name) {
        this.code = code;
        this.name = name;
    }

    /**
     * 按阶段码解析。
     *
     * @param code 阶段码
     * @return 对应阶段；无法匹配返回 null
     */
    public static LeadStage ofCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (LeadStage s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }

    /**
     * 判断从当前阶段迁移到目标阶段是否合法（建议迁移表，待 Q-188）。
     * <ul>
     *   <li>0 → 1 / 2 / 5；1 → 2 / 3 / 5；2 → 3 / 4 / 5；3 → 4 / 5；4 → 5；</li>
     *   <li>5 已关闭为终态，不可再迁移；</li>
     *   <li>不允许回退、不允许同阶段重复变更、不允许跨级（如 0 → 4）。</li>
     * </ul>
     */
    public boolean canTransitTo(LeadStage target) {
        if (target == null || target == this) {
            return false;
        }
        switch (this) {
            case NEW:
                return target == CONTACTED || target == INTENT || target == CLOSED;
            case CONTACTED:
                return target == INTENT || target == VISITED || target == CLOSED;
            case INTENT:
                return target == VISITED || target == CONVERTED || target == CLOSED;
            case VISITED:
                return target == CONVERTED || target == CLOSED;
            case CONVERTED:
                return target == CLOSED;
            default:
                return false;
        }
    }
}
