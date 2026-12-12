package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.ConsentGrantDto;
import com.itxinfei.eldercare.entity.ConsentAudit;
import com.itxinfei.eldercare.entity.ConsentRecord;
import com.itxinfei.eldercare.service.ConsentService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 个人信息授权管理（FR-3.28.01 / 14.5.106）。
 *
 * <p>管理端代操作入口：授权 / 撤回 / 记录查询 / 留痕查询。
 * 家属端入口见 {@code CustomerConsentController}（/customer/consent）。
 * 叠加在现有鉴权与归属校验之上，不改动 FR-3.01 登录 / RBAC。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/consent")
@Api(tags = "个人信息授权")
@Validated
public class ConsentController {

    @Resource
    private ConsentService consentService;

    @GetMapping("/page")
    @ApiOperation("授权记录分页")
    public ResponseResult<PageResponse<ConsentRecord>> page(
            @ApiParam(value = "老人 id") @RequestParam(required = false) Long elderId,
            @ApiParam(value = "用途编码") @RequestParam(required = false) String purpose,
            @ApiParam(value = "状态：0 未授权 / 1 已同意 / 2 已撤回 / 3 已过期") @RequestParam(required = false) Integer status,
            @ApiParam(value = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @ApiParam(value = "每页大小") @RequestParam(defaultValue = "10") Integer pageSize) {
        ConsentRecord query = new ConsentRecord();
        query.setElderId(elderId);
        query.setPurpose(purpose);
        query.setStatus(status);
        return ResponseResult.success(consentService.page(query, pageNum, pageSize));
    }

    @GetMapping("/list")
    @ApiOperation("某老人的授权记录列表（按用途筛选）")
    public ResponseResult<List<ConsentRecord>> list(
            @ApiParam(value = "老人 id", required = true) @RequestParam Long elderId,
            @ApiParam(value = "用途编码") @RequestParam(required = false) String purpose) {
        return ResponseResult.success(consentService.listAccessible(elderId, purpose));
    }

    @GetMapping("/history")
    @ApiOperation("某条授权记录的留痕")
    public ResponseResult<List<ConsentAudit>> history(
            @ApiParam(value = "授权记录 id", required = true) @RequestParam Long consentId) {
        return ResponseResult.success(consentService.history(consentId));
    }

    @OperationLog(module = "个人信息授权", operation = "授权（单独同意）")
@PostMapping("/grant")
    @ApiOperation("授权（单独同意）")
    public ResponseResult<Void> grant(@RequestBody ConsentGrantDto dto) {
        consentService.grant(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "个人信息授权", operation = "撤回授权")
@PostMapping("/withdraw")
    @ApiOperation("撤回")
    public ResponseResult<Void> withdraw(@RequestBody ConsentGrantDto dto) {
        consentService.withdraw(dto);
        return ResponseResult.success();
    }
}
