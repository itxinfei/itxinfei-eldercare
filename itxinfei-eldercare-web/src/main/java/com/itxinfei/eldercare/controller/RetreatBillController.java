package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.RefundVoucherDto;
import com.itxinfei.eldercare.service.RetreatBillService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/retreat_bills")
@Api(tags = "退住账单")
@Validated
public class RetreatBillController {

    @Autowired
    private RetreatBillService retreatBillService;

    @ApiOperation(value = "上传退款凭证", notes = "用于上传退款凭证文件")
    @PutMapping("/uploadRefundVoucher")
    public ResponseResult uploadRefundVoucher(@Valid @RequestBody RefundVoucherDto refundVoucherDto) {
        return retreatBillService.uploadRefundVoucher(refundVoucherDto);
    }

    @ApiOperation(value = "上传退款凭证数据回显")
    @GetMapping
    public ResponseResult getRetreatBill(Long retreatId){
        return retreatBillService.getRetreatBill(retreatId);
    }


}
