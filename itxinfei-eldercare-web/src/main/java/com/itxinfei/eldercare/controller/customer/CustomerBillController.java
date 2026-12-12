package com.itxinfei.eldercare.controller.customer;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.dto.BillDto;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.security.ElderOwnershipGuard;
import com.itxinfei.eldercare.service.BillService;
import com.itxinfei.eldercare.vo.BillVo;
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
@Api(tags = "客户账单")
@RestController
@Validated
@RequestMapping("/customer/bill")
public class CustomerBillController {

    @Autowired
    private BillService billService;

    /**
     * 修改点：注入老人归属校验器，用于拦截 C 端账单详情接口的 IDOR 越权。
     */
    @Autowired
    private ElderOwnershipGuard elderOwnershipGuard;

    /**
     * 支付账单
     */
    @ApiOperation("支付账单")
    @PutMapping
    public ResponseResult<TradingVo> pay(@RequestBody BillDto billDto) {
        TradingVo pay = billService.pay(billDto);
        return ResponseResult.success(pay);
    }

    /**
     * 根据id查询账单
     *
     * <p>修改点：查询到账单后校验其所属老人是否为当前会员绑定的家人。
     * 原实现仅凭账单 id 即可遍历查看任意老人的账单金额与欠费明细（IDOR 越权）。
     * 分页接口的归属过滤已在 {@code BillServiceImpl#getBillPage} 中统一处理。
     */
    @ApiOperation("根据id查询账单")
    @GetMapping("/{id}")
    public ResponseResult<BillVo> getById(@PathVariable Long id) {
        BillVo billVo = billService.selectByPrimaryKey(id);
        if (billVo == null) {
            throw new BaseException("账单不存在");
        }
        elderOwnershipGuard.assertOwns(billVo.getElderId());
        return ResponseResult.success(billVo);
    }

    /**
     * 分页查询账单
     */
    @ApiOperation("分页查询账单")
    @GetMapping("/page/")
    public ResponseResult<PageResponse<BillVo>> getBillPage(
                                                        @ApiParam(value = "支付状态") @RequestParam(name = "transactionStatus", required = false)  Integer transactionStatus,
                                                        @ApiParam(value = "老人Id") @RequestParam(name = "elderId", required = false) Long elderId,
                                                        @ApiParam(value = "页码（默认为1）") @RequestParam(name = "pageNum", defaultValue = "1") Integer pageNum,
                                                        @ApiParam(value = "每页数量（默认为10）") @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        PageResponse<BillVo> billPage = billService.getBillPage(null, null, null, null, null, transactionStatus, elderId, pageNum, pageSize);
        return ResponseResult.success(billPage);
    }
}
