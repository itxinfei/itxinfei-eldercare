package com.itxinfei.eldercare.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.HazardCheckDto;
import com.itxinfei.eldercare.dto.HazardElementSaveDto;
import com.itxinfei.eldercare.dto.HazardRectifyUpdateDto;
import com.itxinfei.eldercare.entity.HazardCheckRecord;
import com.itxinfei.eldercare.entity.HazardElement;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.HazardService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.HazardCheckRecordVo;
import com.itxinfei.eldercare.vo.HazardElementVo;
import com.itxinfei.eldercare.vo.UserVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;

/**
 * 重大事故隐患判定工作流控制器（管理端，14.5.124 / FR-3.30.07）。
 * <p>
 * 接口归并到 /hazard 前缀：要素库分页/详情/保存、核查提交、记录分页/详情、整改填报与销项。
 * 本卡不新增鉴权，复用 FR-3.01；系统只留痕 + 提示，不输出「自动判定合规」结论。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "隐患判定")
@RestController
@Validated
@RequestMapping("/hazard")
public class HazardController {

    @Resource
    private HazardService hazardService;

    @GetMapping("/element/page")
    @ApiOperation(value = "隐患要素库分页")
    public ResponseResult<PageResponse<HazardElementVo>> elementPage(
            HazardElement query,
            @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(hazardService.elementPage(query, pageNum, pageSize));
    }

    @GetMapping("/element/{id}")
    @ApiOperation(value = "隐患要素详情")
    public ResponseResult<HazardElementVo> elementDetail(@PathVariable("id") Long id) {
        return ResponseResult.success(hazardService.elementDetail(id));
    }

    @OperationLog(module = "隐患判定", operation = "保存隐患要素")
    @PostMapping("/element/save")
    @ApiOperation(value = "新增/修改隐患要素（后台可配）")
    public ResponseResult<Long> saveElement(@RequestBody @Validated HazardElementSaveDto dto) {
        return ResponseResult.success(hazardService.saveElement(dto, operatorId(), operatorName()));
    }

    @OperationLog(module = "隐患判定", operation = "提交隐患核查")
    @PostMapping("/check")
    @ApiOperation(value = "提交核查（命中自动生成整改提示工单；同要素同周期重复拒绝）")
    public ResponseResult<Long> check(@RequestBody @Validated HazardCheckDto dto) {
        return ResponseResult.success(hazardService.check(dto, operatorId(), operatorName()));
    }

    @GetMapping("/record/page")
    @ApiOperation(value = "隐患核查记录分页（含工单信息）")
    public ResponseResult<PageResponse<HazardCheckRecordVo>> recordPage(
            HazardCheckRecord query,
            @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(hazardService.recordPage(query, pageNum, pageSize));
    }

    @GetMapping("/record/{id}")
    @ApiOperation(value = "隐患核查记录详情")
    public ResponseResult<HazardCheckRecordVo> recordDetail(@PathVariable("id") Long id) {
        return ResponseResult.success(hazardService.recordDetail(id));
    }

    @OperationLog(module = "隐患判定", operation = "填报整改措施")
    @PostMapping("/rectify/{id}")
    @ApiOperation(value = "填报整改措施/期限（0/1 状态允许）")
    public ResponseResult<Void> updateRectify(@PathVariable("id") Long id,
                                              @RequestBody @Validated HazardRectifyUpdateDto dto) {
        hazardService.updateRectify(id, dto, operatorId());
        return ResponseResult.success();
    }

    @OperationLog(module = "隐患判定", operation = "隐患整改销项")
    @PostMapping("/rectify/close/{id}")
    @ApiOperation(value = "销项闭环（0/1 → 2，核查记录同步置已销项）")
    public ResponseResult<Void> closeRectify(@PathVariable("id") Long id,
                                             @RequestParam(required = false) String closeRemark) {
        hazardService.closeRectify(id, closeRemark, operatorId(), operatorName());
        return ResponseResult.success();
    }

    private Long operatorId() {
        Long id = UserThreadLocal.getMgtUserId();
        if (id == null) {
            throw new BaseException("未获取到操作人信息，请重新登录");
        }
        return id;
    }

    private String operatorName() {
        String subject = UserThreadLocal.getSubject();
        if (StrUtil.isBlank(subject)) {
            return null;
        }
        try {
            UserVo user = JSONUtil.toBean(subject, UserVo.class);
            if (user == null) {
                return null;
            }
            return StrUtil.isNotBlank(user.getNickName()) ? user.getNickName() : user.getRealName();
        } catch (Exception e) {
            log.warn("解析当前用户姓名失败", e);
            return null;
        }
    }
}
