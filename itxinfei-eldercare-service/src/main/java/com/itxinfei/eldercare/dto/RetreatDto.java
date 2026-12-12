package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.entity.AccraditationRecord;
import com.itxinfei.eldercare.entity.RescissionContract;
import com.itxinfei.eldercare.vo.retreat.RetreatBillVo;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * @author itxinfei-eldercare
 */
@Data
public class RetreatDto {

    /**
     * 审核记录
     */
    private AccraditationRecord accraditationRecord;
    /**
     * 解除协议
     */
    private RescissionContract rescissionContract;

    /**
     * 退住编码
     */
    @ApiModelProperty(value = "退住编码")
    private String code;

    /**
     * 操作人id
     */
    /**
     * 退住编码
     */
    @ApiModelProperty(value = "操作人id")
    private String assigneeId;

    /**
     * 账单相关
     */
    private RetreatBillVo retreatBillVo;

    /**
     * 退住账单数据
     */
    @ApiModelProperty(value = "退住账单数据")
    private String billJson;

    /**
     * 任务ID
     */
    @ApiModelProperty(value = "任务ID")
    private String taskId;
}
