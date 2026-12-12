package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 线索列表项（14.5.96 / FR-3.23.01）。
 * <p>
 * phone 按调用场景脱敏（列表/导出）或明文（详情，需 GET /lead/** 权限），
 * 口径为建议值待 Q-188。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索列表项")
public class LeadItemVo {

    /** 线索ID */
    @ApiModelProperty("线索ID")
    private Long id;

    /** 线索编号 */
    @ApiModelProperty("线索编号")
    private String leadNo;

    /** 意向客户姓名/称呼 */
    @ApiModelProperty("意向客户姓名/称呼")
    private String leadName;

    /** 联系电话（列表脱敏 / 详情明文） */
    @ApiModelProperty("联系电话")
    private String phone;

    /** 来源渠道 */
    @ApiModelProperty("来源渠道")
    private String source;

    /** 漏斗阶段码 */
    @ApiModelProperty("漏斗阶段码")
    private Integer stage;

    /** 漏斗阶段名 */
    @ApiModelProperty("漏斗阶段名")
    private String stageName;

    /** 跟进人ID */
    @ApiModelProperty("跟进人ID")
    private Long ownerId;

    /** 跟进人姓名 */
    @ApiModelProperty("跟进人姓名")
    private String ownerName;

    /** 最近跟进时间 */
    @ApiModelProperty("最近跟进时间")
    private LocalDateTime lastFollowTime;

    /** 标签集合 */
    @ApiModelProperty("标签集合")
    private List<String> tags;

    /** 备注 */
    @ApiModelProperty("备注")
    private String remark;

    /** 创建时间 */
    @ApiModelProperty("创建时间")
    private LocalDateTime createTime;
}
