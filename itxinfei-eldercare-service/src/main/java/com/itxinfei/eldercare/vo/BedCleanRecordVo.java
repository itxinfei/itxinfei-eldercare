package com.itxinfei.eldercare.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 床位清洁交接留痕视图（14.5 FR-3.27.01）。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(description = "床位清洁交接留痕")
public class BedCleanRecordVo {

    @ApiModelProperty(value = "主键")
    private Long id;

    @ApiModelProperty(value = "床位ID")
    private Long bedId;

    @ApiModelProperty(value = "床位号快照")
    private String bedNumber;

    @ApiModelProperty(value = "房间ID")
    private Long roomId;

    @ApiModelProperty(value = "房间编号")
    private String roomCode;

    @ApiModelProperty(value = "记录类型：1进入待打扫/2清洁完成")
    private String recordType;

    @ApiModelProperty(value = "记录类型名称")
    private String recordTypeName;

    @ApiModelProperty(value = "操作人ID")
    private Long operatorId;

    @ApiModelProperty(value = "操作人姓名")
    private String operatorName;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createTime;
}
