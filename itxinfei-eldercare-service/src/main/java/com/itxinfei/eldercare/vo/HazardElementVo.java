package com.itxinfei.eldercare.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 重大事故隐患要素视图（14.5.124 / FR-3.30.07）。时间字段统一 yyyy-MM-dd HH:mm:ss。
 *
 * @author itxinfei-eldercare
 */
@Data
@ApiModel("重大事故隐患要素")
public class HazardElementVo {

    @ApiModelProperty("主键")
    private Long id;

    @ApiModelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @ApiModelProperty("更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    @ApiModelProperty("要素编码")
    private String elementCode;

    @ApiModelProperty("要素名称")
    private String elementName;

    @ApiModelProperty("类型：1直接判定/2综合判定/3排除")
    private String elementType;

    @ApiModelProperty("分类")
    private String category;

    @ApiModelProperty("核查周期（天）")
    private Integer checkCycleDays;

    @ApiModelProperty("是否启用：0启用/1停用")
    private String enabled;

    @ApiModelProperty("排序")
    private Integer sortNo;

    @ApiModelProperty("依据出处")
    private String sourceBasis;

    @ApiModelProperty("备注")
    private String remark;
}
