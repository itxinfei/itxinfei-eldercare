package com.itxinfei.eldercare.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.MealExecuteDto;
import com.itxinfei.eldercare.dto.MealItemSaveDto;
import com.itxinfei.eldercare.dto.MealPlanGenerateDto;
import com.itxinfei.eldercare.entity.MealExecuteRecord;
import com.itxinfei.eldercare.entity.MealPlan;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.MealService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.MealExecuteRecordVo;
import com.itxinfei.eldercare.vo.MealGenerateResultVo;
import com.itxinfei.eldercare.vo.MealPlanVo;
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
import java.util.List;

/**
 * 机构膳食营养配餐控制器（管理端，14.5.125 / FR-3.30.10）。
 * <p>
 * 接口归并到 /meal 前缀：计划分页/详情/生成/发布/明细保存、执行登记、执行记录分页/详情。
 * 边界：不涉及 FR-3.10 点餐下单；本卡不新增鉴权，复用 FR-3.01。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Api(tags = "膳食配餐")
@RestController
@Validated
@RequestMapping("/meal")
public class MealController {

    @Resource
    private MealService mealService;

    @GetMapping("/level/options")
    @ApiOperation(value = "在住老人当前有效等级（FR-3.30.03 评估结论，去重）")
    public ResponseResult<List<String>> levelOptions() {
        return ResponseResult.success(mealService.levelOptions());
    }

    @GetMapping("/plan/page")
    @ApiOperation(value = "配餐计划分页")
    public ResponseResult<PageResponse<MealPlanVo>> planPage(
            MealPlan query,
            @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(mealService.planPage(query, pageNum, pageSize));
    }

    @GetMapping("/plan/{id}")
    @ApiOperation(value = "配餐计划详情（含明细）")
    public ResponseResult<MealPlanVo> planDetail(@PathVariable("id") Long id) {
        return ResponseResult.success(mealService.planDetail(id));
    }

    @OperationLog(module = "膳食配餐", operation = "生成周配餐计划")
    @PostMapping("/plan/generate")
    @ApiOperation(value = "生成周配餐计划（幂等；缺膳食类别配置整体拒绝并告警）")
    public ResponseResult<MealGenerateResultVo> generate(@RequestBody @Validated MealPlanGenerateDto dto) {
        return ResponseResult.success(mealService.generate(dto, operatorId(), operatorName()));
    }

    @OperationLog(module = "膳食配餐", operation = "发布配餐计划")
    @PostMapping("/plan/publish/{id}")
    @ApiOperation(value = "发布配餐计划（0→1，仅草稿可发布）")
    public ResponseResult<Void> publish(@PathVariable("id") Long id) {
        mealService.publish(id, operatorId(), operatorName());
        return ResponseResult.success();
    }

    @OperationLog(module = "膳食配餐", operation = "保存配餐明细")
    @PostMapping("/item/save")
    @ApiOperation(value = "保存计划明细（按餐次全量覆盖，仅草稿可改）")
    public ResponseResult<Void> saveItems(@RequestBody @Validated MealItemSaveDto dto) {
        mealService.saveItems(dto, operatorId());
        return ResponseResult.success();
    }

    @OperationLog(module = "膳食配餐", operation = "配餐执行登记")
    @PostMapping("/execute")
    @ApiOperation(value = "执行登记（需计划已发布；追加写）")
    public ResponseResult<Long> execute(@RequestBody @Validated MealExecuteDto dto) {
        return ResponseResult.success(mealService.execute(dto, operatorId(), operatorName()));
    }

    @GetMapping("/record/page")
    @ApiOperation(value = "执行记录分页")
    public ResponseResult<PageResponse<MealExecuteRecordVo>> recordPage(
            MealExecuteRecord query,
            @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(mealService.recordPage(query, pageNum, pageSize));
    }

    @GetMapping("/record/{id}")
    @ApiOperation(value = "执行记录详情")
    public ResponseResult<MealExecuteRecordVo> recordDetail(@PathVariable("id") Long id) {
        return ResponseResult.success(mealService.recordDetail(id));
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
