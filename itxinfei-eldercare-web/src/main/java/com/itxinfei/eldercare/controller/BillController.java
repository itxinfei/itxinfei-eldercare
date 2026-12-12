package com.itxinfei.eldercare.controller;

import cn.hutool.core.date.LocalDateTimeUtil;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.BillDto;
import com.itxinfei.eldercare.dto.PrepaidRechargeRecordDto;
import com.itxinfei.eldercare.service.BalanceService;
import com.itxinfei.eldercare.service.BillService;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.BalanceVo;
import com.itxinfei.eldercare.vo.BillVo;
import com.itxinfei.eldercare.vo.PrepaidRechargeRecordVo;
import com.itxinfei.eldercare.vo.TradingVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

/**
 * Bill控制器
 */
@Api(tags = "账单管理")
@RestController
@Validated
@RequestMapping("/bill")
public class BillController {

    @Autowired
    private BillService billService;

    @Autowired
    private BalanceService balanceService;
    /**
     * 创建账单
     */
    @ApiOperation("创建账单")
    @PostMapping
    public ResponseResult create(@Valid @RequestBody BillDto bill) {
        billService.createMonthBill(bill);
        return ResponseResult.success();
    }

    /**
     * 创建账单线下支付记录
     */
    @ApiOperation("创建账单线下支付记录")
    @PostMapping("payRecord")
    public ResponseResult payRecord(@Valid @RequestBody TradingVo tradingVo) {
        this.billService.payRecord(tradingVo);
        return ResponseResult.success();
    }

    /**
     * 取消账单
     */
    @ApiOperation("取消账单")
    @PutMapping("cancel/{id}")
    public ResponseResult cancelById(@Valid @RequestBody BillDto billDto, @PathVariable("id") Long id) {
        billDto.setId(id);
        return ResponseResult.success(billService.cancelById(billDto));
    }

    /**
     * 根据id查询账单
     * 路径说明：详情接口放在 /bill/detail/{id} 而不是 /bill/{id}，
     * 是因为鉴权资源按 AntPathMatcher 匹配，单层通配（/bill/**、/bill/{id}、/bill/*）
     * 无法把详情与同级的 page/arrears/balance/prepaidRechargeRecord 区分开
     * （尾斜杠会被 trim，/bill/page 会被 /bill/{id} 命中）。
     * 挪到多段路径后，「查看」权限才能精确收窄为 GET/bill/detail/**。
     */
    @ApiOperation("根据id查询账单")
    @GetMapping("/detail/{id}")
    public ResponseResult<BillVo> getById(@PathVariable Long id) {
        BillVo billVo = billService.selectByPrimaryKey(id);
        return ResponseResult.success(billVo);
    }

    /**
     * 分页查询账单
     */
    @ApiOperation("分页查询账单")
    @GetMapping("/page/")
    public ResponseResult<PageResponse<BillVo>> getBillPage(@ApiParam(value = "账单编号") @RequestParam(name = "billNo", required = false) String billNo,
                                                            @ApiParam(value = "老人姓名") @RequestParam(name = "elderName", required = false) String elderName,
                                                            @ApiParam(value = "老人身份证号") @RequestParam(name = "elderIdCard", required = false) String elderIdCard,
                                                            Long startTime,
                                                            Long endTime,
                                                            @ApiParam(value = "支付状态") @RequestParam(name = "transactionStatus", required = false)  Integer transactionStatus,
                                                            @ApiParam(value = "页码（默认为1）") @RequestParam(name = "pageNum", defaultValue = "1") Integer pageNum,
                                                            @ApiParam(value = "每页数量（默认为10）") @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        PageResponse<BillVo> billPage = billService.getBillPage(billNo, elderName, elderIdCard, ObjectUtil.isEmpty(startTime)? null : LocalDateTimeUtil.of(startTime), ObjectUtil.isEmpty(endTime)? null : LocalDateTimeUtil.of(endTime), transactionStatus, null, pageNum, pageSize);
        return ResponseResult.success(billPage);
    }

    /**
     * 分页查询欠费账单
     */
    @ApiOperation("分页查询欠费账单")
    @GetMapping("/arrears/")
    public ResponseResult<PageResponse<BillVo>> arrears(@ApiParam(value = "床位编号") @RequestParam(name = "bedNo", required = false) String bedNo,
                                                        @ApiParam(value = "老人姓名") @RequestParam(name = "elderName", required = false) String elderName,
                                                        @ApiParam(value = "页码（默认为1）") @RequestParam(name = "pageNum", defaultValue = "1") Integer pageNum,
                                                        @ApiParam(value = "每页数量（默认为10）") @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        PageResponse<BillVo> arrears = billService.arrears(bedNo, elderName, pageNum, pageSize);
        return ResponseResult.success(arrears);
    }

    /**
     * 分页查询余额
     */
    @ApiOperation("分页查询余额")
    @GetMapping("/balance/")
    public ResponseResult<PageResponse<BalanceVo>> balance(@ApiParam(value = "床位编号") @RequestParam(name = "bedNo", required = false) String bedNo,
                                                           @ApiParam(value = "老人姓名") @RequestParam(name = "elderName", required = false) String elderName,
                                                           @ApiParam(value = "页码（默认为1）") @RequestParam(name = "pageNum", defaultValue = "1") Integer pageNum,
                                                           @ApiParam(value = "每页数量（默认为10）") @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        PageResponse<BalanceVo> balanceVoPageResponse = balanceService.page(bedNo, elderName, pageNum, pageSize);
        return ResponseResult.success(balanceVoPageResponse);
    }

    /**
     * 创建预付费充值记录
     */
    @ApiOperation("创建预付费充值记录")
    @PostMapping("prepaidRechargeRecord")
    public ResponseResult createPrepaidRechargeRecord(@Valid @RequestBody PrepaidRechargeRecordDto dto) {
        billService.savePrepaidRechargeRecord(dto);
        return ResponseResult.success();
    }


    /**
     * 分页查询预付费充值记录
     */
    @ApiOperation("分页查询预付费充值记录")
    @GetMapping("/prepaidRechargeRecord/page")
    public ResponseResult<PageResponse<PrepaidRechargeRecordVo>> prepaidRechargeRecordPage(@ApiParam(value = "床位编号") @RequestParam(name = "bedNo", required = false) String bedNo,
                                                                                           @ApiParam(value = "老人姓名") @RequestParam(name = "elderName", required = false) String elderName,
                                                                                           @ApiParam(value = "页码（默认为1）") @RequestParam(name = "pageNum", defaultValue = "1") Integer pageNum,
                                                                                           @ApiParam(value = "每页数量（默认为10）") @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        PageResponse<PrepaidRechargeRecordVo> prepaidRechargeRecordVoPageResponse = billService.prepaidRechargeRecordPage(bedNo, elderName, pageNum, pageSize);
        return ResponseResult.success(prepaidRechargeRecordVoPageResponse);
    }

}
