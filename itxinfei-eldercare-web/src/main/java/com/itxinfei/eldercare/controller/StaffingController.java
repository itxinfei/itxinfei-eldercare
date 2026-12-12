package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.StaffingCheckDto;
import com.itxinfei.eldercare.entity.StaffingAlert;
import com.itxinfei.eldercare.service.StaffingCheckService;
import com.itxinfei.eldercare.vo.StaffingCheckVo;
import com.itxinfei.eldercare.vo.StaffingThresholdVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 配备校验 Controller（14.5.119 / FR-3.30.05）。
 * <p>
 * 阈值维护入口在「运营配置中心 > 运营规则」（rule_config_suggested，
 * staffing.threshold.{等级}）；此处只读取与展示，数值均可在后台修改（待 Q-231 书面确认）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/staffing")
@Api(tags = "配备校验")
@Validated
public class StaffingController {

    @Resource
    private StaffingCheckService staffingCheckService;

    @PostMapping("/check")
    @ApiOperation(value = "配备校验（不足则生成缺口预警并留痕）")
    public ResponseResult<StaffingCheckVo> check(@RequestBody StaffingCheckDto dto) {
        return ResponseResult.success(staffingCheckService.check(dto));
    }

    @GetMapping("/thresholds")
    @ApiOperation(value = "当前各等级阈值（来自运营规则配置）")
    public ResponseResult<List<StaffingThresholdVo>> thresholds() {
        return ResponseResult.success(staffingCheckService.listThresholds());
    }

    @GetMapping("/alert/page")
    @ApiOperation(value = "配比缺口预警分页")
    public ResponseResult<PageResponse<StaffingAlert>> alertPage(StaffingAlert query,
                                                                 @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                                 @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(staffingCheckService.alertPage(query, pageNum, pageSize));
    }

    @OperationLog(module = "安全监测", operation = "豁免配比预警")
    @PostMapping("/alert/{id}/exempt")
    @ApiOperation(value = "豁免留痕（原因必填）")
    public ResponseResult exempt(@PathVariable Long id, @RequestBody StaffingAlert entity) {
        staffingCheckService.exempt(id, entity.getExemptReason());
        return ResponseResult.success();
    }
}
