package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.entity.SafetyEvent;
import com.itxinfei.eldercare.entity.SafetyEventHandle;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 安全事件详情 VO（事件 + 处置轨迹）（14.5.115 / FR-3.30.04）
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel(value = "SafetyEventDetailVo", description = "安全事件详情")
public class SafetyEventDetailVo {

    @ApiModelProperty(value = "事件")
    private SafetyEvent event;

    @ApiModelProperty(value = "处置轨迹（按时间升序）")
    private List<SafetyEventHandle> handles;
}
