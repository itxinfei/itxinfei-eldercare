package com.itxinfei.eldercare.enums;

import lombok.Getter;

/**
 * 床位预定状态枚举（14.5.97 / FR-3.23.02）。
 * <p>
 * 状态枚举为**建议值**（Q-189 待业务确认）。其中「已转化」本期仅预留，
 * 由未来入住流程（FR-3.04.04）回填，本系统不产生该状态的写入入口。
 *
 * @author itxinfei-eldercare
 */
@Getter
public enum BedReservationStatus {

    /** 0 待确认 */
    PENDING(0, "待确认"),

    /** 1 已预定 */
    CONFIRMED(1, "已预定"),

    /** 2 已转化（预留：FR-3.04 入住流程回填） */
    CONVERTED(2, "已转化"),

    /** 3 已取消 */
    CANCELLED(3, "已取消"),

    /** 4 已过期 */
    EXPIRED(4, "已过期");

    /** 状态码（库内存储值） */
    private final int code;

    /** 状态名称 */
    private final String name;

    BedReservationStatus(int code, String name) {
        this.code = code;
        this.name = name;
    }

    /**
     * 按状态码解析。
     *
     * @param code 状态码
     * @return 对应状态；无法匹配返回 null
     */
    public static BedReservationStatus ofCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (BedReservationStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return null;
    }
}
