package com.itxinfei.eldercare.entity;

import com.itxinfei.eldercare.base.BaseEntity;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 合同模板（FR-3.20.01 / 14.5.94，表 contract_template_suggested）
 * 建议值待业务确认（Q-181/Q-182）：状态 0 草稿 / 1 启用 / 2 停用
 *
 * @author itxinfei-eldercare
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(description = "合同模板")
public class ContractTemplate extends BaseEntity {

    @ApiModelProperty(value = "模板名称")
    private String templateName;

    @ApiModelProperty(value = "模板编码（唯一）")
    private String templateCode;

    @ApiModelProperty(value = "模板正文（支持 ${变量} 占位）")
    private String contentText;

    @ApiModelProperty(value = "模板附件 URL")
    private String fileUrl;

    @ApiModelProperty(value = "变量清单 JSON 数组字符串，如 [\"elderName\"]")
    private String variables;

    @ApiModelProperty(value = "版本号，发布时末位 +1")
    private String version;

    @ApiModelProperty(value = "状态：0 草稿 / 1 启用 / 2 停用")
    private Integer status;

    @ApiModelProperty(value = "逻辑删除")
    private String delFlag;
}
