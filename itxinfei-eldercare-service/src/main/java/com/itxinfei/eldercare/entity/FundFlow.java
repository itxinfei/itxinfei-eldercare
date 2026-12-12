package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import lombok.Data;

import java.math.BigDecimal;


/**
 * 资金流水实体类。
 *
 * <p><b>FR-3.08.06 资金流水：按需求正文不纳入首版，本类当前未接线。</b>
 * 依据：docs/archive/细化卡分册-已合并/细化卡_W1_财务与订单.md 中 FR-3.08.01 / FR-3.08.02 /
 * FR-3.08.05 的 F02 均声明「不生成资金流水表记录（FR-3.08.06 不纳入首版）」；
 * docs/业务口径确认单.md D-05 亦为「引用，本单不立项」。
 *
 * <p>现状：无对应数据库表、无 Mapper/Service/Controller，字段定义为早期预留草稿。
 * 若后续决定实现，需先补：建表 DDL、幂等键口径（防重复入账）、与 balance 预交款/押金/
 * 欠费的联动规则、审计留痕要求——以上均属待业务确认项，不得凭猜测落库。
 */
@Data
public class FundFlow extends BaseEntity {
    /**
     * 主键id
     */
    private Long id;

    /**
     * 余额类型
     */
    private Integer balanceType;

    /**
     * 资金流向
     */
    private Integer fundDirection;

    /**
     * 相关单据号
     */
    private String relatedBillNo;

    /**
     * 流水原因
     */
    private String flowReason;

    /**
     * 金额
     */
    private BigDecimal amount;

    /**
     * 老人id
     */
    private Long elderId;

    /**
     * 老人姓名
     */
    private String elderName;

    /**
     * 床位号
     */
    private String bedNo;
}

