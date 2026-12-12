package com.itxinfei.eldercare.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.PatrolGenerateDto;
import com.itxinfei.eldercare.dto.PatrolOverdueHandleDto;
import com.itxinfei.eldercare.dto.PatrolRecordSaveDto;
import com.itxinfei.eldercare.entity.PatrolOverdue;
import com.itxinfei.eldercare.entity.PatrolPlan;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.PatrolService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.PatrolGenerateResultVo;
import com.itxinfei.eldercare.vo.PatrolOverdueVo;
import com.itxinfei.eldercare.vo.PatrolPlanVo;
import com.itxinfei.eldercare.vo.UserVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.time.LocalDate;

/**
 * 分级巡查控制器（管理端，14.5.123 / FR-3.30.06）。
 * <p>
 * 接口按需求 F03 建议口径归并到 /patrol 前缀：计划分页/详情/生成、执行留痕、逾期明细分页/扫描/处理。
 * 本卡不新增鉴权，复用 FR-3.01；逾期通知按拍板 q2_a 只做记录与待办可见，不发外部消息。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "安全巡查")
@RestController
@Validated
@RequestMapping("/patrol")
public class PatrolController {

    @Resource
    private PatrolService patrolService;

    @GetMapping("/plan/page")
    @ApiOperation(value = "巡查计划分页")
    public ResponseResult<PageResponse<PatrolPlanVo>> planPage(
            PatrolPlan query,
            @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(patrolService.planPage(query, pageNum, pageSize));
    }

    @GetMapping("/plan/{id}")
    @ApiOperation(value = "巡查计划详情（含执行留痕）")
    public ResponseResult<PatrolPlanVo> planDetail(@PathVariable("id") Long id) {
        return ResponseResult.success(patrolService.planDetail(id));
    }

    @OperationLog(module = "安全巡查", operation = "生成巡查计划")
    @PostMapping("/plan/generate")
    @ApiOperation(value = "生成巡查计划（按日期+班次批量，幂等）")
    public ResponseResult<PatrolGenerateResultVo> generate(@RequestBody @Validated PatrolGenerateDto dto) {
        return ResponseResult.success(patrolService.generate(dto, operatorId(), operatorName()));
    }

    @OperationLog(module = "安全巡查", operation = "执行巡查")
    @PostMapping("/record")
    @ApiOperation(value = "执行巡查并留痕")
    public ResponseResult<Long> record(@RequestBody @Validated PatrolRecordSaveDto dto) {
        return ResponseResult.success(patrolService.execute(dto, operatorId(), operatorName()));
    }

    @GetMapping("/overdue/page")
    @ApiOperation(value = "逾期明细分页")
    public ResponseResult<PageResponse<PatrolOverdueVo>> overduePage(
            PatrolOverdue query,
            @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(patrolService.overduePage(query, pageNum, pageSize));
    }

    @GetMapping("/overdue/{id}")
    @ApiOperation(value = "逾期明细详情")
    public ResponseResult<PatrolOverdueVo> overdueDetail(@PathVariable("id") Long id) {
        return ResponseResult.success(patrolService.overdueDetail(id));
    }

    @OperationLog(module = "安全巡查", operation = "扫描逾期")
    @PostMapping("/overdue/scan")
    @ApiOperation(value = "扫描到期未执行计划并转逾期（幂等）")
    public ResponseResult<Integer> scanOverdue(
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate shiftDate) {
        return ResponseResult.success(patrolService.scanOverdue(shiftDate));
    }

    @OperationLog(module = "安全巡查", operation = "处理逾期")
    @PostMapping("/overdue/handle/{id}")
    @ApiOperation(value = "处理逾期（0→1）")
    public ResponseResult<Void> handleOverdue(@PathVariable("id") Long id,
                                              @RequestBody PatrolOverdueHandleDto dto) {
        patrolService.handleOverdue(id, dto, operatorId(), operatorName());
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
