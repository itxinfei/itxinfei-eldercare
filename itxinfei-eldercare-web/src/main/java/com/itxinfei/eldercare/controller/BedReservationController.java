package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.annotation.OperationLog;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.BedReservationSaveDto;
import com.itxinfei.eldercare.entity.BedReservationSuggested;
import com.itxinfei.eldercare.service.BedReservationService;
import com.itxinfei.eldercare.vo.BedReservationConversionVo;
import com.itxinfei.eldercare.vo.BedReservationVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

import java.util.List;

/**
 * 床位预定 Controller（14.5.97 / FR-3.23.02）。
 * <p>
 * 不改写 bed.status；同一床位保留期内仅允许一笔有效预定（并发由条件插入保证）。
 *
 * @author itxinfei-eldercare
 */
@RestController
@RequestMapping("/bed-reservation")
@Api(tags = "床位预定")
@Validated
public class BedReservationController {

    @Resource
    private BedReservationService bedReservationService;

    @OperationLog(module = "营销获客", operation = "提交床位预定")
    @PostMapping
    @ApiOperation(value = "提交预定（0 待确认；床位占用不改写 bed.status）")
    public ResponseResult<BedReservationVo> save(@RequestBody BedReservationSaveDto dto) {
        return ResponseResult.success(bedReservationService.save(dto));
    }

    @OperationLog(module = "营销获客", operation = "确认床位预定")
    @PutMapping("/{id}/confirm")
    @ApiOperation(value = "确认预定（CAS 0→1，已过期不可确认）")
    public ResponseResult confirm(@PathVariable Long id) {
        bedReservationService.confirm(id);
        return ResponseResult.success();
    }

    @OperationLog(module = "营销获客", operation = "取消床位预定")
    @PutMapping("/{id}/cancel")
    @ApiOperation(value = "取消预定（CAS 0/1→3，释放占用）")
    public ResponseResult cancel(@PathVariable Long id) {
        bedReservationService.cancel(id);
        return ResponseResult.success();
    }

    @GetMapping("/page")
    @ApiOperation(value = "分页列表（联查线索姓名/床位编号）")
    public ResponseResult<PageResponse<BedReservationVo>> page(BedReservationSuggested query,
                                                               @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                               @RequestParam(required = false, defaultValue = "10") Integer pageSize) {
        return ResponseResult.success(bedReservationService.page(query, pageNum, pageSize));
    }

    @GetMapping("/conversion")
    @ApiOperation(value = "预定转化统计")
    public ResponseResult<BedReservationConversionVo> conversion() {
        return ResponseResult.success(bedReservationService.conversion());
    }

    @GetMapping("/beds")
    @ApiOperation(value = "可选床位列表（含状态，仅空闲可提交）")
    public ResponseResult<List<com.itxinfei.eldercare.entity.Bed>> beds() {
        return ResponseResult.success(bedReservationService.listBeds());
    }

    @OperationLog(module = "营销获客", operation = "手动过期扫描")
    @PostMapping("/scanExpired")
    @ApiOperation(value = "手动触发过期扫描（定时任务同款逻辑）")
    public ResponseResult<Integer> scanExpired() {
        return ResponseResult.success(bedReservationService.scanExpired());
    }
}
