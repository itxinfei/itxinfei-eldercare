package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.TrainingPlanSaveDto;
import com.itxinfei.eldercare.dto.TrainingRecordSaveDto;
import com.itxinfei.eldercare.entity.TrainingPlanSuggested;
import com.itxinfei.eldercare.entity.TrainingRecordSuggested;
import com.itxinfei.eldercare.service.TrainingService;
import com.itxinfei.eldercare.vo.TrainingPlanVo;
import com.itxinfei.eldercare.vo.TrainingRecordVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

/**
 * 培训 Controller（14.5.101 / FR-3.24.02）：计划 + 参训记录。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/training")
@Api(tags = "培训管理")
@Validated
public class TrainingController {

    @Resource
    private TrainingService trainingService;

    // ---------- 培训计划 ----------

    @GetMapping("/plan/page")
    @ApiOperation(value = "培训计划分页")
    public ResponseResult<PageResponse<TrainingPlanVo>> planPage(TrainingPlanSuggested query,
                                                                @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                                @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(trainingService.planPage(query, pageNum, pageSize));
    }

    @GetMapping("/plan/{id}")
    @ApiOperation(value = "培训计划详情")
    public ResponseResult<TrainingPlanVo> planDetail(@PathVariable Long id) {
        return ResponseResult.success(trainingService.planDetail(id));
    }

    @OperationLog(module = "员工人事", operation = "新建培训计划")
    @PostMapping("/plan")
    @ApiOperation(value = "新建培训计划")
    public ResponseResult<Long> planSave(@RequestBody TrainingPlanSaveDto dto) {
        return ResponseResult.success("保存成功", trainingService.planSave(dto));
    }

    @OperationLog(module = "员工人事", operation = "修改培训计划")
    @PutMapping("/plan")
    @ApiOperation(value = "修改培训计划")
    public ResponseResult planUpdate(@RequestBody TrainingPlanSaveDto dto) {
        trainingService.planUpdate(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "结束培训")
    @PutMapping("/plan/{id}/finish")
    @ApiOperation(value = "结束培训（PLAN→FINISHED）")
    public ResponseResult planFinish(@PathVariable Long id) {
        trainingService.planFinish(id);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "删除培训计划")
    @DeleteMapping("/plan/{ids}")
    @ApiOperation(value = "删除培训计划")
    public ResponseResult planRemove(@PathVariable Long[] ids) {
        trainingService.planRemove(ids);
        return ResponseResult.success();
    }

    // ---------- 参训记录 ----------

    @GetMapping("/record/page")
    @ApiOperation(value = "参训记录分页")
    public ResponseResult<PageResponse<TrainingRecordVo>> recordPage(TrainingRecordSuggested query,
                                                                    @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                                    @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(trainingService.recordPage(query, pageNum, pageSize));
    }

    @GetMapping("/record/{id}")
    @ApiOperation(value = "参训记录详情")
    public ResponseResult<TrainingRecordVo> recordDetail(@PathVariable Long id) {
        return ResponseResult.success(trainingService.recordDetail(id));
    }

    @OperationLog(module = "员工人事", operation = "登记参训记录")
    @PostMapping("/record")
    @ApiOperation(value = "登记参训记录（同计划同员工去重）")
    public ResponseResult<Long> recordSave(@RequestBody TrainingRecordSaveDto dto) {
        return ResponseResult.success("保存成功", trainingService.recordSave(dto));
    }

    @OperationLog(module = "员工人事", operation = "修改参训记录")
    @PutMapping("/record")
    @ApiOperation(value = "修改参训记录")
    public ResponseResult recordUpdate(@RequestBody TrainingRecordSaveDto dto) {
        trainingService.recordUpdate(dto);
        return ResponseResult.success();
    }

    @OperationLog(module = "员工人事", operation = "删除参训记录")
    @DeleteMapping("/record/{ids}")
    @ApiOperation(value = "删除参训记录")
    public ResponseResult recordRemove(@PathVariable Long[] ids) {
        trainingService.recordRemove(ids);
        return ResponseResult.success();
    }
}
