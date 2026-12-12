package com.itxinfei.eldercare.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * 线索标签变更入参（14.5.96 / FR-3.23.01）。
 * <p>
 * 语义为全量覆盖：先删后插，空列表即清空标签。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("线索标签变更入参")
public class LeadTagsDto {

    /** 标签集合（全量覆盖） */
    @ApiModelProperty("标签集合（全量覆盖）")
    private List<String> tags;
}
