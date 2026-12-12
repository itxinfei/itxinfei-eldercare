package com.itxinfei.eldercare.dto;

import com.itxinfei.eldercare.base.BaseDto;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 授权 / 撤回请求（FR-3.28.01 / 14.5.106 F05-1）。
 *
 * <p>授权主体（subjectType / subjectId）不由前端传入，由服务端按当前登录态解析：
 * 家属端登录 → family（会员 id，须已绑定该老人）；管理端登录 → admin（代操作留痕）。
 *
 * @author itxinfei-eldercare
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class ConsentGrantDto extends BaseDto {

    @ApiModelProperty(value = "被采集健康数据的老人 id", required = true)
    private Long elderId;

    @ApiModelProperty(value = "用途编码：VITAL_SIGNS / HEALTH_WEEKLY / AI_HEALTH_REPORT", required = true)
    private String purpose;

    @ApiModelProperty(value = "授权书版本，为空则用用途当前默认版本")
    private String consentVersion;

    @ApiModelProperty(value = "原因（撤回原因等）")
    private String reason;
}
