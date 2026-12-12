package com.itxinfei.eldercare.vo;

import com.itxinfei.eldercare.entity.ConsultationSuggested;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 线索详情（14.5.96 / FR-3.23.01）：基本信息（手机号明文）+ 咨询/跟进记录。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索详情")
public class LeadDetailVo {

    /** 线索基本信息（phone 明文） */
    @ApiModelProperty("线索基本信息")
    private LeadItemVo lead;

    /** 咨询 / 跟进记录（按时间升序） */
    @ApiModelProperty("咨询与跟进记录")
    private List<ConsultationSuggested> consultations;
}
